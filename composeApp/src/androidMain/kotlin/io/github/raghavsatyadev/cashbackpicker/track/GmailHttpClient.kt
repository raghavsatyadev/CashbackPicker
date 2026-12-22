package io.github.raghavsatyadev.cashbackpicker.track

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.appJson
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Base64
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

actual fun createMailClient(config: MailConfig, settings: Settings): MailClient = GmailHttpClient(config, settings)

/**
 * Gmail API over HttpURLConnection: paginated `users.messages.list` (`q=-in:spam` + `includeSpamTrash=true`)
 * and `users.messages.get`, with polite exponential backoff on HTTP 429 and 5xx.
 */
internal class GmailHttpClient(private val config: MailConfig, private val settings: Settings) : MailClient {

  override suspend fun signIn(): Boolean {
    if (config.googleSignIn) {
      val token = GoogleGmailAuth.token(interactive = true) ?: return false
      settings.putString(TOKEN_KEY, token)
      return true
    }
    return withContext(Dispatchers.IO) {
      val res = request("POST", "/token", null, "grant_type=authorization_code&code=debug-mock".encodeToByteArray())
      if (res.code != 200) return@withContext false
      val t = appJson.decodeFromString(TokenResponse.serializer(), res.body)
      settings.putString(TOKEN_KEY, t.access_token)
      true
    }
  }

  override suspend fun signedIn(): Boolean =
    if (config.googleSignIn) GoogleGmailAuth.token(interactive = false) != null
    else settings.getStringOrNull(TOKEN_KEY) != null

  override fun signOut() {
    if (config.googleSignIn) settings.getStringOrNull(TOKEN_KEY)?.let(GoogleGmailAuth::clear)
    settings.remove(TOKEN_KEY)
  }

  override suspend fun listPage(sinceMs: Long?, pageToken: String?, maxResults: Int): MailPage =
    list(if (sinceMs != null) "after:${sinceMs / 1000}" else "", pageToken, maxResults)

  override suspend fun search(query: String, max: Int): List<String> = list(query, null, max).ids

  private suspend fun list(filter: String, pageToken: String?, maxResults: Int): MailPage =
    withContext(Dispatchers.IO) {
      // Many people delete bank mail once read; Gmail keeps it in the bin for 30 days.
      val query = "-in:spam $filter".trim()
      val q = URLEncoder.encode(query, "UTF-8")
      val path = buildString {
        append("/gmail/v1/users/me/messages?q=")
        append(q)
        append("&includeSpamTrash=true&maxResults=")
        append(maxResults.coerceIn(1, 500))
        if (!pageToken.isNullOrBlank()) {
          append("&pageToken=")
          append(URLEncoder.encode(pageToken, "UTF-8"))
        }
      }
      val res = authed(path)
      val decoded = appJson.decodeFromString(ListResponse.serializer(), res)
      MailPage(
        ids = decoded.messages.map { it.id },
        nextPageToken = decoded.nextPageToken?.takeIf { it.isNotBlank() },
        resultSizeEstimate = decoded.resultSizeEstimate,
      )
    }

  override suspend fun get(id: String): MailItem? =
    withContext(Dispatchers.IO) {
      val m = appJson.decodeFromString(Message.serializer(), authed("/gmail/v1/users/me/messages/$id?format=full"))
      val header = { name: String -> m.payload.headers.firstOrNull { it.name.equals(name, true) }?.value.orEmpty() }
      val body = decoded(m.payload, "text/plain") ?: m.snippet
      val auth =
        m.payload.headers.firstOrNull { it.name.equals("Authentication-Results", true) }?.value
          ?: m.payload.headers.firstOrNull { it.name.equals("ARC-Authentication-Results", true) }?.value
      val attachments = mutableListOf<MailAttachment>()
      collectPdfAttachments(m.payload, attachments)
      MailItem(
        from = header("From"),
        subject = header("Subject"),
        body = body,
        atEpochMs = m.internalDate.toLongOrNull() ?: return@withContext null,
        authResults = auth,
        attachments = attachments,
        statementText = if (attachments.isEmpty()) null else decoded(m.payload, "text/html")?.let(PasswordHints::htmlToText),
        to = header("To"),
      )
    }

  override suspend fun getAttachment(messageId: String, attachmentId: String): ByteArray? =
    withContext(Dispatchers.IO) {
      val encodedId = URLEncoder.encode(attachmentId, "UTF-8")
      val raw = authed("/gmail/v1/users/me/messages/$messageId/attachments/$encodedId")
      val decoded = appJson.decodeFromString(AttachmentResponse.serializer(), raw)
      if (decoded.size > MAX_PDF_ATTACHMENT_BYTES) return@withContext null
      val data = decoded.data?.takeIf { it.isNotBlank() } ?: return@withContext null
      val bytes = runCatching { Base64.getUrlDecoder().decode(data) }.getOrNull() ?: return@withContext null
      if (bytes.size > MAX_PDF_ATTACHMENT_BYTES) null else bytes
    }

  private fun collectPdfAttachments(p: Part, out: MutableList<MailAttachment>) {
    val attId = p.body?.attachmentId?.takeIf { it.isNotBlank() }
    val size = p.body?.size ?: 0L
    val isPdf =
      p.mimeType.equals("application/pdf", ignoreCase = true) ||
        p.filename.lowercase().endsWith(".pdf")
    if (isPdf && attId != null && size in 0L..MAX_PDF_ATTACHMENT_BYTES) {
      out.add(
        MailAttachment(
          attachmentId = attId,
          filename = p.filename.ifBlank { "statement.pdf" },
          mimeType = p.mimeType.ifBlank { "application/pdf" },
          sizeBytes = size,
        )
      )
    }
    p.parts.forEach { collectPdfAttachments(it, out) }
  }

  private fun decoded(p: Part, mimeType: String): String? {
    if (p.mimeType == mimeType && p.body?.data != null) {
      return runCatching { String(Base64.getUrlDecoder().decode(p.body.data)) }.getOrNull()
    }
    return p.parts.firstNotNullOfOrNull { decoded(it, mimeType) }
  }

  private suspend fun authed(path: String): String {
    var attempt = 0
    var tokenRenewed = false
    while (true) {
      val token = accessToken()
      val res = request("GET", path, token, null)
      if (res.code == 200) return res.body
      val isGmailRateLimit403 =
        res.code == 403 &&
          (res.body.contains("rateLimitExceeded", ignoreCase = true) ||
            res.body.contains("userRateLimitExceeded", ignoreCase = true) ||
            res.body.contains("quotaExceeded", ignoreCase = true))
      if (res.code == 401) {
        // Play services can hand out a cached token Google no longer accepts: drop it and ask once more.
        if (!config.googleSignIn || tokenRenewed) error(MailClient.NOT_SIGNED_IN)
        tokenRenewed = true
        GoogleGmailAuth.clear(token)
      }
      val retryable = res.code == 401 || res.code == 429 || isGmailRateLimit403 || res.code in 500..599
      if (!retryable || attempt >= MAX_RETRIES) {
        error("gmail http-${res.code}")
      }
      val retryAfterMs = res.retryAfterSec?.times(1000L)?.coerceIn(500L, MAX_BACKOFF_MS)
      val expMs = (BASE_BACKOFF_MS shl attempt).coerceAtMost(MAX_BACKOFF_MS)
      val waitMs = retryAfterMs ?: (expMs + Random.nextLong(0L, 250L))
      delay(waitMs)
      attempt++
    }
  }

  /** Google access tokens last about an hour, so each call asks Play services for a current one (no UI). */
  private suspend fun accessToken(): String {
    if (config.googleSignIn) {
      val fresh = GoogleGmailAuth.token(interactive = false) ?: error(MailClient.NOT_SIGNED_IN)
      settings.putString(TOKEN_KEY, fresh)
      return fresh
    }
    return settings.getStringOrNull(TOKEN_KEY) ?: error(MailClient.NOT_SIGNED_IN)
  }

  private fun request(method: String, path: String, token: String?, body: ByteArray?): HttpResponse {
    val conn = URL(config.baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
    try {
      conn.requestMethod = method
      conn.connectTimeout = 15_000
      conn.readTimeout = 20_000
      conn.instanceFollowRedirects = false
      token?.let { conn.setRequestProperty("Authorization", "Bearer $it") }
      if (body != null) {
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        conn.outputStream.use { it.write(body) }
      }
      val code = conn.responseCode
      val retryAfterSec = conn.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
      val text =
        (if (code >= 400) conn.errorStream else conn.inputStream)?.use { it.readBytes().decodeToString() }.orEmpty()
      return HttpResponse(code, text, retryAfterSec)
    } finally {
      conn.disconnect()
    }
  }

  private class HttpResponse(val code: Int, val body: String, val retryAfterSec: Long?)

  @Suppress("PropertyName") @Serializable private class TokenResponse(val access_token: String)

  @Serializable private class Ref(val id: String)

  @Serializable
  private class ListResponse(
    val messages: List<Ref> = emptyList(),
    val nextPageToken: String? = null,
    val resultSizeEstimate: Int = 0,
  )

  @Serializable private class Header(val name: String, val value: String)

  @Serializable
  private class Body(
    val data: String? = null,
    val attachmentId: String? = null,
    val size: Long = 0L,
  )

  @Serializable
  private class Part(
    val mimeType: String = "",
    val filename: String = "",
    val headers: List<Header> = emptyList(),
    val body: Body? = null,
    val parts: List<Part> = emptyList(),
  )

  @Serializable private class AttachmentResponse(val size: Long = 0L, val data: String? = null)

  @Serializable private class Message(val snippet: String = "", val internalDate: String = "", val payload: Part = Part())

  private companion object {
    const val TOKEN_KEY = "gmail.token.v1"
    const val MAX_RETRIES = 4
    const val BASE_BACKOFF_MS = 1_000L
    const val MAX_BACKOFF_MS = 30_000L
    const val MAX_PDF_ATTACHMENT_BYTES = 15L * 1024 * 1024
  }
}
