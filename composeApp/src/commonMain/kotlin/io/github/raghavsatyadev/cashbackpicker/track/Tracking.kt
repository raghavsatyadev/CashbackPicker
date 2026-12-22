package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import kotlin.math.abs
import kotlinx.serialization.Serializable

/** Why the user dismissed a pending alert instead of logging it on a card. */
enum class DismissReason {
  /** User's own spend, but from a bank account, UPI, debit card, or FASTag — not a credit card. */
  NOT_A_CARD,
  /** Not a real card spend (promo, spam, failed transaction, or wrong parse). */
  FALSE_DETECTION,
}

/** An alert we think might be a card spend and need the user to confirm. */
@Serializable
data class PendingTxn(
  val id: String,
  val atEpochMs: Long,
  val amount: Double,
  val last4: String? = null,
  val bank: String? = null,
  val merchant: String? = null,
  val vpa: String? = null,
  val source: PaymentSource,
  val confidence: Double,
  val suggestedCardId: String? = null,
  /** SMS sender ID or notification package, shown with [text]. */
  val sender: String? = null,
  /**
   * The alert as received, so the user can read it while deciding. Kept on the device only while
   * the alert waits for review; dropped on log or dismiss, and never written to backups.
   */
  val text: String? = null,
  /** Whether a mail passed its sender check, null when saved before that was kept. Without a pass only the user can log it. */
  val senderVerified: Boolean? = null,
)

sealed interface Decision {
  data class Log(val cardId: String) : Decision

  data class Review(val suggestedCardId: String?) : Decision

  data object Duplicate : Decision

  data object Ignore : Decision
}

/** Decides what to do with one parsed alert. Pure, so every rule is host-tested. */
object Tracking {
  const val WINDOW_MS = 10 * 60 * 1000L
  const val AUTO_LOG_CONFIDENCE = 0.7

  fun decide(
    p: ParsedTxn,
    wallet: Wallet,
    catalog: Catalog,
    logged: List<LoggedPayment>,
    pending: List<PendingTxn>,
    templates: AlertTemplates = AlertTemplates.Default,
  ): Decision {
    // Refunds, bank-account and debit-card spends don't move card rewards; skip them for now.
    if (p.kind != TxnKind.DEBIT) return Decision.Ignore
    if (p.instrument == Instrument.BANK_ACCOUNT || p.instrument == Instrument.DEBIT_CARD) return Decision.Ignore
    if (wallet.cards.isEmpty()) return Decision.Ignore
    val (learned, candidates) = candidateCards(p, wallet, catalog, templates)
    val byLast4 = learned?.cardId
    if (isDuplicate(p, candidates, logged, pending)) return Decision.Duplicate
    // A bank + last four the user already matched is approved without asking again.
    val exact = learned != null && p.bank != null && learned.alertBank == p.bank
    if (byLast4 != null && (exact || p.confidence >= AUTO_LOG_CONFIDENCE)) return Decision.Log(byLast4)
    if (candidates.isEmpty() && p.bank != null) return Decision.Ignore
    if (candidates.isEmpty() && p.instrument != Instrument.CREDIT_CARD) return Decision.Ignore
    return Decision.Review(candidates.singleOrNull())
  }

  /** Resolves the learned card (if any) and compatible wallet card IDs for a parsed alert. */
  fun candidateCards(
    p: ParsedTxn,
    wallet: Wallet,
    catalog: Catalog,
    templates: AlertTemplates = AlertTemplates.Default,
  ): Pair<OwnedCard?, List<String>> {
    val learned = learnedCard(p.last4, p.bank, wallet)
    val candidates =
      learned?.cardId?.let { listOf(it) }
        ?: wallet.cards
          .filter { owned ->
            val card = catalog.card(owned.cardId) ?: return@filter false
            if (card.kind == CardKind.BANK_ACCOUNT || card.kind == CardKind.DEBIT) return@filter false
            p.last4 == null || owned.allLast4s.size < card.maxNetworks.coerceAtLeast(1)
          }
          .filter { owned ->
            val rule = p.bank?.let { b -> templates.senders.firstOrNull { it.bank == b } } ?: return@filter p.bank == null
            val issuer = catalog.card(owned.cardId)?.issuer?.uppercase() ?: return@filter false
            rule.issuerWords.any { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(issuer) }
          }
          .map { it.cardId }
    return learned to candidates
  }

  /**
   * The unique owned card an alert's [last4] (and [bank], when known) was matched to before.
   * Returns null when two or more cards from the same bank share the same [last4] (for example,
   * Amazon Pay ICICI and ICICI Sapphiro colliding on last4), so [decide] routes the alert to user
   * review instead of silently attributing it to the wrong card.
   */
  fun learnedCard(last4: String?, bank: String?, wallet: Wallet): OwnedCard? {
    if (last4 == null) return null
    val same = wallet.cards.filter { it.hasLast4(last4) }
    if (same.isEmpty()) return null
    val sameBank = if (bank != null) same.filter { it.alertBank == bank } else emptyList()
    if (sameBank.size > 1) return null
    if (sameBank.size == 1) return sameBank.single()
    return same.singleOrNull { bank == null || it.alertBank == null || it.alertBank == bank }
  }

  /** Same amount within ±10 minutes on a card that could be the same one. */
  fun isDuplicate(p: ParsedTxn, cardIds: List<String>, logged: List<LoggedPayment>, pending: List<PendingTxn>): Boolean {
    fun near(at: Long, amount: Double) = abs(at - p.atEpochMs) <= WINDOW_MS && abs(amount - p.amount) < 0.01
    val inLog = logged.any { near(it.atEpochMs, it.amount) && (it.cardId == null || cardIds.isEmpty() || it.cardId in cardIds) }
    val inPending = pending.any { near(it.atEpochMs, it.amount) && (it.last4 == null || p.last4 == null || it.last4 == p.last4) }
    return inLog || inPending
  }

  fun dedupeKey(p: ParsedTxn): String =
    "${(p.amount * 100).toLong()}|${p.last4 ?: "-"}|${p.atEpochMs / WINDOW_MS}"

  private val alertKey = Regex("""\d+\|(\d{4})\|\d+""")

  /** The card digits in a [dedupeKey], or null for a key made elsewhere or an alert without them. */
  fun last4InKey(key: String): String? = alertKey.matchEntire(key)?.groupValues?.get(1)

  fun nonCardKey(bank: String?, last4: String): String = "${bank.orEmpty().uppercase()}:$last4"

  fun toPayment(p: ParsedTxn, cardId: String, id: String): LoggedPayment =
    LoggedPayment(
      id = id,
      atEpochMs = p.atEpochMs,
      month = IndiaTime.monthKey(p.atEpochMs),
      payeeVpa = p.vpa.orEmpty(),
      payeeName = p.merchant,
      amount = p.amount,
      funding = Funding.RUPAY_CREDIT,
      cardId = cardId,
      source = p.source,
      dedupeKey = dedupeKey(p),
    )

  fun toPending(p: ParsedTxn, suggested: String?, id: String, sender: String? = null, text: String? = null, verified: Boolean = true): PendingTxn =
    PendingTxn(
      id, p.atEpochMs, p.amount, p.last4, p.bank, p.merchant, p.vpa, p.source, p.confidence, suggested,
      sender = sender,
      text = text?.trim()?.take(MAX_TEXT),
      senderVerified = verified,
    )

  /**
   * A queued alert that today's rules would have ignored (bank account, debit card, refund). Only
   * positive evidence counts: text that no longer parses, such as a cut-off mail, is kept.
   */
  fun isStalePending(t: PendingTxn, catalog: Catalog, templates: AlertTemplates = AlertTemplates.Default): Boolean {
    val text = t.text
    if (text.isNullOrBlank()) {
      val kind = t.suggestedCardId?.let { catalog.card(it) }?.kind
      return kind == CardKind.DEBIT || kind == CardKind.BANK_ACCOUNT
    }
    if (TxnParser.isBankAccountOrDebitCard(text) || TxnParser.isNonTransaction(text)) return true
    val p = TxnParser.parse(RawAlert(t.source, t.sender.orEmpty(), text, t.atEpochMs), templates) ?: return false
    return p.kind != TxnKind.DEBIT || p.instrument == Instrument.BANK_ACCOUNT || p.instrument == Instrument.DEBIT_CARD
  }

  /** Longest alert text kept for review; SMS fit easily, long mails are cut. */
  const val MAX_TEXT = 1_000

  /** A confirmed review: logged on [cardId], with the alert's last four remembered for next time. */
  fun confirm(t: PendingTxn, cardId: String): LoggedPayment =
    LoggedPayment(
      id = t.id,
      atEpochMs = t.atEpochMs,
      month = IndiaTime.monthKey(t.atEpochMs),
      payeeVpa = t.vpa.orEmpty(),
      payeeName = t.merchant,
      amount = t.amount,
      funding = Funding.RUPAY_CREDIT,
      cardId = cardId,
      source = t.source,
    )
}
