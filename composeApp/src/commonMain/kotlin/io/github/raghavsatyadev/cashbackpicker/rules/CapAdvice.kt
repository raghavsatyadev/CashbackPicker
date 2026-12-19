package io.github.raghavsatyadev.cashbackpicker.rules

import androidx.compose.runtime.Immutable

/**
 * "₹180 cap left on Axis; it covers ₹6,000. For a payment above ₹12,000, Kiwi earns more." Shown when
 * a card only partly fits under its cap. The switch point compares the whole payment on each card.
 */
@Immutable
data class CapAdvice(
  val cardName: String,
  /** Cashback left under the cap before this payment. */
  val capLeft: Double,
  /** Spend that cashback covers at the top pick's rate. */
  val coversSpend: Double,
  /** The option that overtakes the capped card first as the payment grows; null when none does. */
  val better: PayOption?,
  /** Payment size above which [better] earns more than the capped card. */
  val betterAbove: Double?,
)

object CapAdvisor {
  fun advise(rec: Recommendation, amount: Double?): CapAdvice? {
    if (amount == null || amount <= 0.0) return null
    val top = rec.options.firstOrNull() ?: return null
    val left = top.capLeft ?: return null
    if (OptionWarning.CAP_PARTIAL !in top.warnings || top.ratePercent <= 0.0) return null
    val covers = left * 100.0 / top.ratePercent
    val better = overtaking(top, rec.options)
    return CapAdvice(top.cardName ?: return null, left, covers, better?.first, better?.second)
  }

  /**
   * The first option to earn more than [capped] on one whole payment, with the size it does so from.
   * The capped card stays at its full cap, so the other card's own cap must allow more than that.
   */
  fun overtaking(capped: PayOption, options: List<PayOption>): Pair<PayOption, Double>? {
    val most = capped.rewardRupees ?: capped.capLeft ?: return null
    return options
      .filter { it.key != capped.key && it.ratePercent > 0.0 }
      // Another way of paying with the same capped rule stops at the same cap.
      .filter { capped.capKey == null || it.capKey != capped.capKey }
      .filter { it.capLeft == null || it.capLeft > most }
      .map { it to most * 100.0 / it.ratePercent }
      .minByOrNull { it.second }
  }

  /** Short name for an option in the advice line: the card, or the app for bank-account UPI. */
  fun name(option: PayOption): String =
    when {
      option.cardName != null && option.appName != null -> "${option.cardName} · ${option.appName}"
      else -> option.cardName ?: option.appName ?: ""
    }
}
