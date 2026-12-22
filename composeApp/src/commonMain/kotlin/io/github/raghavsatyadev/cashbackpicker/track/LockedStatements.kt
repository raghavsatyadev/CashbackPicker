package io.github.raghavsatyadev.cashbackpicker.track

import androidx.compose.runtime.Immutable
import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.JsonSlot
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** A card statement in Gmail that no saved password opens. Gmail gives attachments a new id on every read, so [filename] finds it again. */
@Immutable
@Serializable
data class LockedStatement(
  val messageId: String,
  val filename: String,
  val sender: String,
  val bankKey: String,
  val atEpochMs: Long,
  /** The mail's own words on how the password is built, when it says. */
  val hint: String? = null,
  /** The card holder's name in the mail, when the password may start with it. */
  val cardName: String? = null,
  /** Last digits of the card in the mail, for files that are not named after it. */
  val mailCardEnding: String? = null,
) {
  /** Statements with the same key most likely open with the same password; a bank can change its format. */
  val groupKey: String get() = "$bankKey|${PasswordHints.format(hint)}|${cardName?.let(PasswordHints::nameStart).orEmpty()}" +
    if (needsCardDigits) "|${cardEnding.orEmpty()}" else ""

  val needsCardDigits: Boolean get() = PasswordHints.usesCard(hint, bankKey)

  /** "14" for `4341XXXXXXXXXX14_20-12-2026.pdf`. */
  val cardEnding: String? get() = endingIn(filename) ?: mailCardEnding

  companion object {
    private val maskedCard = Regex("""^\d{4,6}[Xx*]+(\d{2,4})(?!\d)""")

    fun endingIn(filename: String): String? = maskedCard.find(filename)?.groupValues?.get(1)
  }
}

/** Locked statements from one bank with the same password format. */
@Immutable
data class LockedBank(
  val key: String,
  val name: String,
  val count: Int,
  val hint: String? = null,
  val cardEndings: List<String> = emptyList(),
  val cardName: String? = null,
  /** The password has the last digits of the card in it, so it opens this card only. */
  val needsCardDigits: Boolean = false,
) {
  /** "HDFC Bank ••96", with the digits when all the statements are for one card. */
  val title: String get() = name + cardEndings.singleOrNull()?.let { " ••$it" }.orEmpty()

  /** The digits to show with the hint, when the password has them in it. */
  val cardDigits: String? get() = cardEndings.singleOrNull()?.takeIf { needsCardDigits }
}

/** Card statements in Gmail waiting for a password, newest first. */
@Immutable
@Serializable
data class GmailLockedPdfSummary(
  val items: List<LockedStatement> = emptyList(),
  /** Statements up to this mail time were already asked about: the banner was closed, or a notification went out. */
  val dismissedUpToMs: Long = 0,
  val notifiedUpToMs: Long = 0,
) {
  val lockedCount: Int get() = items.size

  val banks: List<LockedBank>
    get() = items.groupBy { it.groupKey }.map { (key, list) ->
        LockedBank(key, list.first().sender, list.size, list.first().hint, list.mapNotNull { it.cardEnding }.distinct(), list.first().cardName, list.first().needsCardDigits)
      }

  val senders: List<String> get() = banks.map { it.name }.distinct()

  /** False once the user closed the banner, until a newer statement comes in locked. */
  val shouldAsk: Boolean get() = (items.firstOrNull()?.atEpochMs ?: 0) > dismissedUpToMs
}

class LockedStatements(settings: Settings) {
  private val slot =
    JsonSlot(settings, "gmail.locked_statements.v1", GmailLockedPdfSummary.serializer(), GmailLockedPdfSummary())

  val summary: StateFlow<GmailLockedPdfSummary> = slot.flow

  fun add(messageId: String, mail: MailItem, filename: String) =
    slot.update { cur ->
      val item = describe(messageId, mail, filename)
      if (item in cur.items) return@update cur
      val others = cur.items.filterNot { it.messageId == messageId && it.filename == filename }
      cur.copy(items = (others + item).sortedByDescending { it.atEpochMs }.take(MAX_ITEMS))
    }

  fun remove(messageId: String, filename: String) {
    if (summary.value.items.none { it.messageId == messageId && it.filename == filename }) return
    slot.update { cur -> cur.copy(items = cur.items.filterNot { it.messageId == messageId && it.filename == filename }) }
  }

  /** Before a full scan finds them all again. What the user was asked about is kept. */
  fun clearItems() = slot.update { it.copy(items = emptyList()) }

  fun clear() = slot.update { GmailLockedPdfSummary() }

  fun dismiss() = slot.update { it.copy(dismissedUpToMs = it.items.firstOrNull()?.atEpochMs ?: it.dismissedUpToMs) }

  /** True once for each batch of newly found statements the user has not been asked about. */
  fun claimNotification(): Boolean {
    val cur = summary.value
    val newest = cur.items.firstOrNull()?.atEpochMs ?: return false
    if (!cur.shouldAsk || newest <= cur.notifiedUpToMs) return false
    slot.update { it.copy(notifiedUpToMs = newest) }
    return true
  }

  internal companion object {
    private const val MAX_ITEMS = 500
    private const val MAX_NAME = 40
    /** Domain endings, with RBI's `.bank.in`, which every bank shares. */
    private val domainEndings = setOf("com", "net", "org", "co", "in", "bank")

    fun describe(messageId: String, mail: MailItem, filename: String): LockedStatement {
      val text = mail.statementText ?: mail.body
      val hint = PasswordHints.fromMail(text)
      val cardName = if (PasswordHints.usesName(hint)) PasswordHints.cardName(mail) else null
      return LockedStatement(messageId, filename, senderName(mail.from), bankKey(mail.from), mail.atEpochMs, hint, cardName, CardStatementPdf.cardEndings(text).singleOrNull())
    }

    fun senderName(from: String): String {
      val display = from.substringBefore('<').trim().trim('"').trim()
      return (if (display.isEmpty() || '@' in display) nameFromDomain(from) else display).take(MAX_NAME)
    }

    /** "ICICI Bank" for a bare `credit_cards@icici.bank.in`, as some banks send without a name. */
    private fun nameFromDomain(from: String): String {
      val name = domainName(from) ?: return address(from)
      val isBank = name.endsWith("bank") || address(from).lowercase().endsWith(".bank.in")
      val short = name.removeSuffix("bank").ifEmpty { return address(from) }.uppercase()
      return if (isBank) "$short Bank" else short
    }

    /** "icici" for `icicibank.com` as well as `mail.icici.bank.in`. */
    fun bankKey(from: String): String {
      return domainName(from)?.removeSuffix("bank")?.ifEmpty { null } ?: senderName(from).lowercase()
    }

    private fun domainName(from: String): String? =
      address(from).substringAfter('@').lowercase().split('.').dropLastWhile { it in domainEndings }.lastOrNull()?.ifEmpty { null }

    private fun address(from: String) = from.substringAfter('<').substringBefore('>').trim()
  }
}
