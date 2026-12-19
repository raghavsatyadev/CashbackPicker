package io.github.raghavsatyadev.cashbackpicker.lookup

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.rules.CapAdvice
import io.github.raghavsatyadev.cashbackpicker.rules.CapAdvisor
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning

/** Told straight under the amount: this payment goes past a card's cap, or the cap is already used up. */
@Immutable
sealed interface LookupCapNotice {
  data class Over(val advice: CapAdvice) : LookupCapNotice

  data class UsedUp(val cardName: String, val ratePercent: Double) : LookupCapNotice
}

private val LookupCardResult.displayName: String
  get() = owned.nickname ?: card.name

/** Spend that still earns the capped rate; null when the whole payment fits or no amount is known. */
val LookupCardResult.coveredSpend: Double?
  get() {
    val left = option.capLeft ?: return null
    if (OptionWarning.CAP_PARTIAL !in option.warnings || option.ratePercent <= 0.0) return null
    return left * 100.0 / option.ratePercent
  }

/** The best-ranked card this amount takes over its cap; else the best-ranked one with none left. */
fun LookupRanking.capNotice(amount: Double?): LookupCapNotice? {
  if (amount == null || amount <= 0.0) return null
  val over = results.firstOrNull { it.coveredSpend != null }
  if (over != null) {
    val better = CapAdvisor.overtaking(over.option, results.filter { it.card.id != over.card.id }.map { it.option })
    return LookupCapNotice.Over(
      CapAdvice(over.displayName, over.option.capLeft ?: 0.0, over.coveredSpend ?: 0.0, better?.first, better?.second)
    )
  }
  val used = results.firstOrNull { it.cap?.reached == true } ?: return null
  return LookupCapNotice.UsedUp(used.displayName, used.ratePercent)
}
