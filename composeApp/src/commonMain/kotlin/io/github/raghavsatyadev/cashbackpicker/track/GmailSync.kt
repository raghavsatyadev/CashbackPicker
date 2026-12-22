package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Where Gmail API calls go. Blank [baseUrl] means the build has no Gmail access (release without a
 * Google OAuth client). A non-blank [oauthClientId] means real Google sign-in (`gmail.readonly`)
 * against Google's API; blank with a base URL means the local mock in server/gmail-mock (Dev only).
 */
data class MailConfig(val baseUrl: String, val oauthClientId: String = "") {
  val enabled: Boolean get() = baseUrl.isNotBlank()
  val googleSignIn: Boolean get() = enabled && oauthClientId.isNotBlank()
}

/** Metadata for a PDF attachment discovered on a Gmail message. */
data class MailAttachment(
  val attachmentId: String,
  val filename: String,
  val mimeType: String,
  val sizeBytes: Long,
)

/** One mail as the client hands it over. Only parsed fields outlive [GmailSync.run], plus the text of a mail left for review (dropped once reviewed). */
data class MailItem(
  val from: String,
  val subject: String,
  val body: String,
  val atEpochMs: Long,
  /** The top `Authentication-Results` (or `ARC-Authentication-Results`) header value, if the mail has one. */
  val authResults: String? = null,
  /** PDF attachments (<= 15 MB) present on the message. */
  val attachments: List<MailAttachment> = emptyList(),
  /** Everything a mail with PDFs says, HTML included; [body] is only the short plain part. */
  val statementText: String? = null,
  /** The `To` header. Some banks write the card holder's name there and nowhere else. */
  val to: String = "",
)

/** One page of Gmail message IDs from `users.messages.list`. */
data class MailPage(
  val ids: List<String>,
  val nextPageToken: String? = null,
  val resultSizeEstimate: Int = 0,
)

/** `gmail.readonly`: sign in, list message ids newer than a time or by page, read one message. */
interface MailClient {
  suspend fun signIn(): Boolean

  /** False when only a new [signIn] would give access. Shows no UI; throws when it cannot tell (offline). */
  suspend fun signedIn(): Boolean = true

  /** Forgets the sign-in on this device. */
  fun signOut() {}

  suspend fun listPage(sinceMs: Long?, pageToken: String?, maxResults: Int = 100): MailPage

  suspend fun listSince(sinceMs: Long): List<String> = listPage(sinceMs = sinceMs, pageToken = null, maxResults = 100).ids

  suspend fun get(id: String): MailItem?

  /** Ids of the newest [max] mails for a Gmail search. */
  suspend fun search(query: String, max: Int): List<String> = emptyList()

  /** Downloads raw bytes for a Gmail message attachment, or null if unavailable or over the size cap. */
  suspend fun getAttachment(messageId: String, attachmentId: String): ByteArray? = null

  companion object {
    /** Error message of a read that needs [signIn] first; also what a scan checkpoint keeps as its last error. */
    const val NOT_SIGNED_IN = "not signed in"
    /** Error message of a read of a mail that was deleted. */
    const val NOT_FOUND = "gmail http-404"
  }
}

/**
 * Reads bank alert mail and hands it to [Tracker], which parses it on the device (D4). Mail
 * text is never stored or logged; only the sync time is kept.
 */
class GmailSync(
  private val config: MailConfig,
  private val client: MailClient,
  private val tracker: Tracker,
  private val settings: SettingsStore,
  private val pdfProcessor: GmailPdfAttachmentProcessor? = null,
) {
  val available: Boolean get() = config.enabled

  /** True when connecting goes through real Google sign-in rather than the local mock. */
  val usesGoogle: Boolean get() = config.googleSignIn

  private val _signInNeeded = MutableStateFlow<Boolean?>(null)

  /** True when Gmail is switched on but its sign-in has gone, so scans cannot read any mail. Null until known. */
  val signInNeeded: StateFlow<Boolean?> = _signInNeeded.asStateFlow()

  /** Signs in and turns the source on. False when sign-in fails. */
  suspend fun connect(): Boolean {
    if (!available || safe { client.signIn() } != true) return false
    settings.setTracking { it.copy(gmail = true) }
    _signInNeeded.value = false
    return true
  }

  /** Updates [signInNeeded] without any UI; keeps the last answer when it cannot tell (offline). */
  suspend fun checkSignIn() {
    if (!available || !settings.settings.value.tracking.gmail) {
      _signInNeeded.value = false
      return
    }
    val signedIn = safe { client.signedIn() } ?: return
    _signInNeeded.value = !signedIn && settings.settings.value.tracking.gmail
  }

  /**
   * Turns the source off, forgets the sign-in and drops mail still waiting for review (it holds
   * alert text). The sync time stays, so re-enabling does not bring back dismissed alerts.
   */
  suspend fun disconnect() {
    settings.setTracking { it.copy(gmail = false) }
    _signInNeeded.value = false
    safe { client.signOut() }
    tracker.forgetPending(PaymentSource.EMAIL)
    pdfProcessor?.lockedStatements?.clear()
    pdfProcessor?.samples?.clear()
  }

  /** Reads mail since the last sync (first time: [firstSinceMs]); returns how many payments it added (logged or to review). */
  suspend fun run(nowMs: Long, firstSinceMs: Long): Int? {
    val prefs = settings.settings.value.tracking
    if (!available || !prefs.gmail) return null
    val sinceMs = prefs.gmailSyncedAt ?: firstSinceMs
    val allIds = mutableListOf<String>()
    var pageToken: String? = null
    var pages = 0
    while (pages < MAX_SYNC_PAGES) {
      val page = safe { client.listPage(sinceMs, pageToken, maxResults = 100) } ?: return null
      allIds.addAll(page.ids)
      pageToken = page.nextPageToken?.takeIf { it.isNotBlank() }
      pages++
      if (pageToken == null) break
    }
    var found = 0
    for (id in allIds.distinct().asReversed()) {
      // A failed read leaves syncedAt where it was, so the next run lists this mail again.
      val mail = safe { client.get(id) } ?: return found
      val alert =
        RawAlert(
          PaymentSource.EMAIL,
          mail.from,
          alertText(mail.subject, mail.body),
          mail.atEpochMs,
          senderVerified = MailAuth.verifies(mail.authResults, mail.from),
          sourceItemId = "gmail:$id",
        )
      val r = tracker.ingest(alert)
      if (r == IngestResult.LOGGED || r == IngestResult.REVIEW) found++
      if (mail.attachments.isNotEmpty() && pdfProcessor != null) {
        found += safe { pdfProcessor.process(id, mail) }?.payments ?: 0
      }
    }
    // Only advance watermark if pagination completed (not truncated at MAX_SYNC_PAGES).
    if (pageToken == null) {
      settings.setTracking { it.copy(gmailSyncedAt = nowMs) }
    }
    return found
  }

  private inline fun <T> safe(block: () -> T): T? =
    try {
      block()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      null
    }

  companion object {
    /**
     * Subject plus the first paragraph only: bank mail footers carry words such as "statement",
     * "cashback" or "OTP" that would make the parser drop a real alert.
     */
    fun alertText(subject: String, body: String): String {
      val first = body.trim().split(Regex("""\r?\n\s*\r?\n""")).firstOrNull().orEmpty()
      return "$subject. ${first.replace(Regex("""\s+"""), " ")}".take(MAX_CHARS)
    }

    private const val MAX_CHARS = 600
    private const val MAX_SYNC_PAGES = 20
  }
}

/** The platform's Gmail API client. */
expect fun createMailClient(config: MailConfig, settings: com.russhwolf.settings.Settings): MailClient
