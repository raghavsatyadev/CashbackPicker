package io.github.raghavsatyadev.cashbackpicker.rules

import androidx.compose.runtime.Immutable

/**
 * "₹180 cap left on Axis; above ₹6,000, Kiwi earns more." Shown when the top pick only partly fits
 * under its cap, so the user can split the payment or knows where the rest earns more.
 */
@Immutable
data class CapAdvice(
  val cardName: String,
  /** Cashback left under the cap before this payment. */
  val capLeft: Double,
  /** Spend that cashback covers at the top pick's rate. */
  val coversSpend: Double,
  /** The option that earns most on spend above the cap; null when nothing else earns. */
  val spillOver: PayOption?,
)

object CapAdvisor {
  fun advise(rec: Recommendation, amount: Double?): CapAdvice? {
    if (amount == null || amount <= 0.0) return null
    val top = rec.options.firstOrNull() ?: return null
    val left = top.capLeft ?: return null
    if (OptionWarning.CAP_PARTIAL !in top.warnings || top.ratePercent <= 0.0) return null
    val covers = left * 100.0 / top.ratePercent
    val spill =
      rec.options
        .filter { it.key != top.key && it.ratePercent > 0.0 }
        // Another way of paying with the same capped rule earns nothing more above the cap.
        .filter { top.capKey == null || it.capKey != top.capKey }
        .filter { it.capLeft == null || it.capLeft > 0.0 }
        .maxByOrNull { it.ratePercent }
    return CapAdvice(top.cardName ?: return null, left, covers, spill)
  }

  /** Short name for an option in the advice line: the card, or the app for bank-account UPI. */
  fun name(option: PayOption): String =
    when {
      option.cardName != null && option.appName != null -> "${option.cardName} · ${option.appName}"
      else -> option.cardName ?: option.appName ?: ""
    }
}
