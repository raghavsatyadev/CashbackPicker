package io.github.raghavsatyadev.cashbackpicker.track

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.JsonSlot
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** Clickable reason tags captured when the user dismisses a queued alert. */
@Serializable
enum class DismissTag(val reason: DismissReason, val trainsSuppression: Boolean = true) {
  NON_CARD_UPI_BANK(DismissReason.NOT_A_CARD),
  NON_CARD_DEBIT_CARD(DismissReason.NOT_A_CARD),
  NON_CARD_FASTAG(DismissReason.NOT_A_CARD),
  NON_CARD_WALLET(DismissReason.NOT_A_CARD),
  NON_CARD_ATM_CASH(DismissReason.NOT_A_CARD),
  NON_CARD_OTHER_CARD(DismissReason.NOT_A_CARD),
  NON_CARD_OTHER(DismissReason.NOT_A_CARD),
  FALSE_PROMO_SPAM(DismissReason.FALSE_DETECTION),
  FALSE_APP_REWARDS(DismissReason.FALSE_DETECTION),
  FALSE_BILL_REMINDER(DismissReason.FALSE_DETECTION),
  FALSE_BALANCE_LIMIT(DismissReason.FALSE_DETECTION),
  FALSE_FAILED_DECLINED(DismissReason.FALSE_DETECTION),
  FALSE_REFUND_REVERSAL(DismissReason.FALSE_DETECTION),
  FALSE_DUPLICATE(DismissReason.FALSE_DETECTION, trainsSuppression = false),
  FALSE_CLOSED_CARD(DismissReason.FALSE_DETECTION),
  FALSE_NOT_PAYMENT(DismissReason.FALSE_DETECTION),
  ;

  companion object {
    fun forReason(reason: DismissReason): List<DismissTag> = entries.filter { it.reason == reason }
  }
}

/** One recorded user dismissal, kept on-device for local learning and diagnostics. */
@Serializable
data class AlertFeedbackRecord(
  val id: String,
  val atEpochMs: Long,
  val reason: DismissReason,
  val tag: DismissTag,
  val source: PaymentSource,
  val senderCore: String? = null,
  val bank: String? = null,
  val last4: String? = null,
  val merchant: String? = null,
  val amount: Double,
  val skeleton: String = "",
  val tokens: Set<String> = emptySet(),
  val hasCreditCardCue: Boolean = false,
)

/** Trained on-device suppression rule built immediately from user feedback tags. */
@Serializable
data class AlertSuppressionRule(
  val id: String,
  val reason: DismissReason,
  val tag: DismissTag,
  val source: PaymentSource,
  val senderCore: String? = null,
  val bank: String? = null,
  val last4: String? = null,
  val merchant: String? = null,
  val skeleton: String = "",
  val tokens: Set<String> = emptySet(),
  val hasCreditCardCue: Boolean = false,
  val hits: Int = 1,
  val updatedAtMs: Long = 0L,
)

@Serializable
data class AlertFeedbackState(
  val records: List<AlertFeedbackRecord> = emptyList(),
  val rules: List<AlertSuppressionRule> = emptyList(),
)

/** Normalized structural features of an alert used for template matching. */
data class AlertSignature(
  val source: PaymentSource,
  val senderCore: String?,
  val bank: String?,
  val last4: String?,
  val merchant: String?,
  val skeleton: String,
  val tokens: Set<String>,
  val hasCreditCardCue: Boolean,
)

/** On-device store of recorded false detections, bank/non-card feedback, and trained rules. */
class AlertFeedbackStore(settings: Settings) {
  private val slot = JsonSlot(settings, "alert_feedback.v1", AlertFeedbackState.serializer(), AlertFeedbackState())
  val state: StateFlow<AlertFeedbackState> = slot.flow

  /** Records the dismissal and immediately trains/updates a suppression rule when applicable. */
  fun recordAndTrain(txn: PendingTxn, tag: DismissTag, nowMs: Long): AlertSuppressionRule? {
    val sig = AlertFeedbackLearner.signatureOf(txn)
    val record =
      AlertFeedbackRecord(
        id = txn.id,
        atEpochMs = nowMs,
        reason = tag.reason,
        tag = tag,
        source = txn.source,
        senderCore = sig.senderCore,
        bank = sig.bank,
        last4 = sig.last4,
        merchant = sig.merchant,
        amount = txn.amount,
        skeleton = sig.skeleton,
        tokens = sig.tokens,
        hasCreditCardCue = sig.hasCreditCardCue,
      )
    var trained: AlertSuppressionRule? = null
    slot.update { cur ->
      val nextRecords = (listOf(record) + cur.records).take(MAX_RECORDS)
      if (!tag.trainsSuppression) {
        cur.copy(records = nextRecords)
      } else {
        val existingIdx = cur.rules.indexOfFirst { AlertFeedbackLearner.isSameRule(it, sig, tag) }
        val nextRules =
          if (existingIdx >= 0) {
            val prev = cur.rules[existingIdx]
            val merged =
              prev.copy(
                tag = tag,
                hits = prev.hits + 1,
                updatedAtMs = nowMs,
                tokens = if (prev.tokens.size >= sig.tokens.size) prev.tokens else sig.tokens,
              )
            trained = merged
            listOf(merged) + cur.rules.filterIndexed { i, _ -> i != existingIdx }
          } else {
            val created =
              AlertSuppressionRule(
                id = "${nowMs}-${tag.name}",
                reason = tag.reason,
                tag = tag,
                source = sig.source,
                senderCore = sig.senderCore,
                bank = sig.bank,
                last4 = sig.last4,
                merchant = sig.merchant,
                skeleton = sig.skeleton,
                tokens = sig.tokens,
                hasCreditCardCue = sig.hasCreditCardCue,
                hits = 1,
                updatedAtMs = nowMs,
              )
            trained = created
            (listOf(created) + cur.rules).take(MAX_RULES)
          }
        cur.copy(records = nextRecords, rules = nextRules)
      }
    }
    return trained
  }

  /** Returns true if an incoming or queued alert matches any trained suppression rule. */
  fun isSuppressed(sig: AlertSignature): Boolean =
    state.value.rules.any { AlertFeedbackLearner.matches(it, sig) }

  /** Removes any trained rule that would conflict with an alert the user explicitly confirmed. */
  fun unlearnMatching(sig: AlertSignature) {
    slot.update { cur ->
      val kept = cur.rules.filterNot { AlertFeedbackLearner.matches(it, sig) }
      if (kept.size == cur.rules.size) cur else cur.copy(rules = kept)
    }
  }

  /** Rules for a backup file. The shop name is only needed to match alerts that had no text. */
  fun exportRules(): List<AlertSuppressionRule> =
    state.value.rules.map { if (it.skeleton.isBlank()) it else it.copy(merchant = null) }

  /** Restore: swaps the learned rules; this phone's own dismissal records stay. */
  fun replaceRules(rules: List<AlertSuppressionRule>) = slot.update { it.copy(rules = rules.take(MAX_RULES)) }

  /**
   * One-time idempotent repair: reclassifies previously dismissed HP Pay / Happy Coin feedback
   * records (e.g. ones earlier tagged Duplicate) into [DismissTag.FALSE_APP_REWARDS] and ensures a
   * suppression rule exists for each pattern.
   */
  fun repairHpPayCoinFeedback(nowMs: Long) {
    slot.update { cur ->
      var changed = false
      val updatedRecords =
        cur.records.map { r ->
          if (
            !r.hasCreditCardCue &&
              r.tag != DismissTag.FALSE_APP_REWARDS &&
              AlertFeedbackLearner.isHpPayCoin(r.senderCore, r.skeleton, r.tokens)
          ) {
            changed = true
            r.copy(reason = DismissReason.FALSE_DETECTION, tag = DismissTag.FALSE_APP_REWARDS)
          } else {
            r
          }
        }
      val updatedRules =
        cur.rules
          .map { rule ->
            if (
              !rule.hasCreditCardCue &&
                rule.tag != DismissTag.FALSE_APP_REWARDS &&
                AlertFeedbackLearner.isHpPayCoin(rule.senderCore, rule.skeleton, rule.tokens)
            ) {
              changed = true
              rule.copy(reason = DismissReason.FALSE_DETECTION, tag = DismissTag.FALSE_APP_REWARDS, updatedAtMs = nowMs)
            } else {
              rule
            }
          }
          .toMutableList()
      for (r in updatedRecords) {
        if (r.tag != DismissTag.FALSE_APP_REWARDS) continue
        if (!AlertFeedbackLearner.isHpPayCoin(r.senderCore, r.skeleton, r.tokens)) continue
        val sig =
          AlertSignature(
            source = r.source,
            senderCore = r.senderCore,
            bank = r.bank,
            last4 = r.last4,
            merchant = r.merchant,
            skeleton = r.skeleton,
            tokens = r.tokens,
            hasCreditCardCue = r.hasCreditCardCue,
          )
        if (updatedRules.none { AlertFeedbackLearner.matches(it, sig) }) {
          changed = true
          updatedRules.add(
            0,
            AlertSuppressionRule(
              id = "${nowMs}-REPAIR-${r.id}",
              reason = DismissReason.FALSE_DETECTION,
              tag = DismissTag.FALSE_APP_REWARDS,
              source = r.source,
              senderCore = r.senderCore,
              bank = r.bank,
              last4 = r.last4,
              merchant = r.merchant,
              skeleton = r.skeleton,
              tokens = r.tokens,
              hasCreditCardCue = r.hasCreditCardCue,
              hits = 1,
              updatedAtMs = nowMs,
            ),
          )
        }
      }
      if (!changed) cur else cur.copy(records = updatedRecords, rules = updatedRules.take(MAX_RULES))
    }
  }

  private companion object {
    const val MAX_RECORDS = 500
    const val MAX_RULES = 250
  }
}

/** Pure, offline template extractor and matcher for immediate in-app alert learning. */
object AlertFeedbackLearner {
  private val dltPrefixRx = Regex("""^[A-Z]{2}-""")
  private val dltSuffixRx = Regex("""-[SPTG]$""")
  private val amountRx = Regex("""(?:rs\.?|inr|₹)\s*[0-9][0-9,]*(?:\.[0-9]{1,2})?""", RegexOption.IGNORE_CASE)
  private val numericDateRx = Regex("""\b\d{1,2}[-/]\d{1,2}[-/]\d{2,4}\b""")
  private val textDateRx =
    Regex("""\b\d{1,2}[ -](?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*[ -]\d{2,4}\b""", RegexOption.IGNORE_CASE)
  private val timeRx = Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\s*(?:am|pm)?\b""", RegexOption.IGNORE_CASE)
  private val vehicleRx = Regex("""\b[a-z]{2}\d{1,2}[a-z]{1,3}\d{3,4}\b""", RegexOption.IGNORE_CASE)
  private val maskedRx = Regex("""(?:x{2,}|\*{2,}|•{2,})\d{2,6}""", RegexOption.IGNORE_CASE)
  private val alphaNumIdRx = Regex("""\b(?=[a-z0-9]*\d)(?=[a-z0-9]*[a-z])[a-z0-9]{6,}\b""", RegexOption.IGNORE_CASE)
  private val numberRx = Regex("""\b\d+(?:\.\d+)?\b""")
  private val whitespaceRx = Regex("""\s+""")
  private val wordRx = Regex("""[a-z]{3,}""")
  private val creditCardCueRx = Regex("""\bcredit\s*card\b""", RegexOption.IGNORE_CASE)

  private val stopWords =
    setOf(
      "amt",
      "date",
      "time",
      "veh",
      "mask",
      "num",
      "vpa",
      "the",
      "and",
      "for",
      "with",
      "from",
      "your",
      "you",
      "has",
      "have",
      "been",
      "was",
      "are",
      "this",
      "that",
      "call",
      "dispute",
      "please",
      "dear",
      "customer",
      "regards",
      "not",
      "via",
      "using",
    )

  fun normalizeSender(sender: String?): String? {
    val clean = sender?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: return null
    val core = clean.replace(dltPrefixRx, "").replace(dltSuffixRx, "").trim()
    return core.takeIf { it.isNotEmpty() } ?: clean
  }

  fun signatureOf(txn: PendingTxn): AlertSignature =
    signatureOf(
      source = txn.source,
      sender = txn.sender,
      bank = txn.bank,
      last4 = txn.last4,
      merchant = txn.merchant,
      vpa = txn.vpa,
      text = txn.text,
    )

  fun signatureOf(alert: RawAlert, parsed: ParsedTxn): AlertSignature =
    signatureOf(
      source = alert.source,
      sender = alert.sender,
      bank = parsed.bank,
      last4 = parsed.last4,
      merchant = parsed.merchant,
      vpa = parsed.vpa,
      text = alert.text,
    )

  fun signatureOf(
    source: PaymentSource,
    sender: String?,
    bank: String?,
    last4: String?,
    merchant: String?,
    vpa: String?,
    text: String?,
  ): AlertSignature {
    val raw = text?.replace('\n', ' ')?.trim().orEmpty()
    val skeleton = if (raw.isEmpty()) "" else normalizeSkeleton(raw, merchant, vpa)
    val tokens = if (skeleton.isEmpty()) emptySet() else extractTokens(skeleton)
    return AlertSignature(
      source = source,
      senderCore = normalizeSender(sender),
      bank = bank?.uppercase(),
      last4 = last4,
      merchant = merchant?.trim()?.takeIf { it.isNotEmpty() },
      skeleton = skeleton,
      tokens = tokens,
      hasCreditCardCue = creditCardCueRx.containsMatchIn(raw),
    )
  }

  fun normalizeSkeleton(raw: String, merchant: String? = null, vpa: String? = null): String {
    var s = raw.lowercase()
    vpa?.trim()?.takeIf { it.length >= 3 }?.let { s = s.replace(it.lowercase(), "<vpa>") }
    merchant?.trim()?.takeIf { it.length >= 3 }?.let { s = s.replace(it.lowercase(), "<m>") }
    s = amountRx.replace(s, "<amt>")
    s = textDateRx.replace(s, "<date>")
    s = numericDateRx.replace(s, "<date>")
    s = timeRx.replace(s, "<time>")
    s = vehicleRx.replace(s, "<veh>")
    s = maskedRx.replace(s, "<mask>")
    s = alphaNumIdRx.replace(s, "<id>")
    s = numberRx.replace(s, "<num>")
    return whitespaceRx.replace(s, " ").trim()
  }

  private fun extractTokens(skeleton: String): Set<String> =
    wordRx
      .findAll(skeleton)
      .map { it.value }
      .filter { it !in stopWords }
      .toSet()

  fun isSameRule(rule: AlertSuppressionRule, sig: AlertSignature, tag: DismissTag): Boolean {
    if (rule.reason != tag.reason) return false
    if (rule.last4 != null && sig.last4 != null && rule.last4 == sig.last4 && rule.bank == sig.bank) return true
    if (rule.skeleton.isNotBlank() && rule.skeleton == sig.skeleton && sameOriginOrBank(rule, sig)) return true
    return false
  }

  fun matches(rule: AlertSuppressionRule, sig: AlertSignature): Boolean {
    // Safety guard: never let a non-credit-card rule silence an explicit "credit card" alert.
    if (sig.hasCreditCardCue && !rule.hasCreditCardCue) return false

    if (
      rule.reason == DismissReason.NOT_A_CARD &&
        rule.last4 != null &&
        sig.last4 != null &&
        rule.last4 == sig.last4 &&
        (rule.bank == null || sig.bank == null || rule.bank == sig.bank)
    ) {
      return true
    }

    if (rule.skeleton.isNotBlank() && sig.skeleton.isNotBlank()) {
      if (rule.skeleton == sig.skeleton && sameOriginOrBank(rule, sig)) return true
      val sameSender = rule.senderCore != null && rule.senderCore == sig.senderCore
      val minTokens = if (sameSender) MIN_SHARED_TOKENS_SAME_SENDER else MIN_SHARED_TOKENS
      if (sameOriginOrBank(rule, sig) && rule.tokens.size >= minTokens && sig.tokens.size >= minTokens) {
        val sharedTokens = rule.tokens.intersect(sig.tokens)
        val shared = sharedTokens.size
        val union = (rule.tokens.size + sig.tokens.size - shared).coerceAtLeast(1)
        val minSize = minOf(rule.tokens.size, sig.tokens.size).coerceAtLeast(1)
        val jaccard = shared.toDouble() / union
        val overlap = shared.toDouble() / minSize
        val nonBankRewardsRule =
          sameSender &&
            rule.bank == null &&
            sig.bank == null &&
            (rule.tag == DismissTag.FALSE_APP_REWARDS || rule.tag == DismissTag.FALSE_PROMO_SPAM)
        if (
          (shared >= minTokens && jaccard >= JACCARD_THRESHOLD) ||
            (sameSender && shared >= minTokens && (jaccard >= SAME_SENDER_JACCARD || overlap >= SAME_SENDER_OVERLAP)) ||
            (nonBankRewardsRule && shared >= 1 && sharedTokens.any { it in REWARD_CUE_TOKENS })
        ) {
          return true
        }
      }
    } else if (
      rule.skeleton.isBlank() &&
        sig.skeleton.isBlank() &&
        rule.senderCore != null &&
        rule.senderCore == sig.senderCore &&
        rule.merchant != null &&
        rule.merchant.equals(sig.merchant, ignoreCase = true)
    ) {
      return true
    }

    return false
  }

  /** True when an alert signature comes from HP Pay / HPCL loyalty coin messages. */
  fun isHpPayCoin(senderCore: String?, skeleton: String, tokens: Set<String>): Boolean {
    val s = senderCore?.uppercase().orEmpty()
    val isHpSender = "HPPAY" in s || "HPCL" in s || "HPPET" in s
    val lower = skeleton.lowercase()
    val hasCoin = "coin" in lower || "coins" in tokens || "coin" in tokens || "happy" in tokens
    val mentionsHp = "hp pay" in lower || "hppay" in lower || "hpcl" in lower || "happy coin" in lower || "hp coin" in lower
    return (isHpSender && hasCoin) || (mentionsHp && hasCoin)
  }

  private fun sameOriginOrBank(rule: AlertSuppressionRule, sig: AlertSignature): Boolean {
    if (rule.senderCore != null && sig.senderCore != null && rule.senderCore == sig.senderCore) return true
    if (rule.bank != null && sig.bank != null && rule.bank == sig.bank) return true
    return rule.senderCore == null && rule.bank == null && rule.source == sig.source
  }

  private const val MIN_SHARED_TOKENS = 3
  private const val MIN_SHARED_TOKENS_SAME_SENDER = 2
  private const val JACCARD_THRESHOLD = 0.72
  private const val SAME_SENDER_JACCARD = 0.45
  private const val SAME_SENDER_OVERLAP = 0.60
  private val REWARD_CUE_TOKENS =
    setOf("coin", "coins", "happy", "cashback", "reward", "rewards", "points", "jewels", "neucoins", "supercoins", "hppay")
}
