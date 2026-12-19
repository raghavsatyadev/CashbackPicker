package io.github.raghavsatyadev.cashbackpicker.surfaces

import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp
import io.github.raghavsatyadev.cashbackpicker.rules.AppMatcher
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.EngineInput
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.RewardEngine

/** The best card for a shop QR when the amount and category are still unknown. */
data class BestPick(val cardName: String, val appName: String?, val ratePercent: Double, val scanInApp: Boolean)

/** What the home-screen widget shows. */
data class WidgetSummary(val earnedThisMonth: Double, val paymentsThisMonth: Int, val best: BestPick?)

object WidgetSummaries {
  fun build(
    wallet: Wallet,
    catalog: Catalog,
    payments: List<LoggedPayment>,
    nowMs: Long,
    installed: List<InstalledApp> = emptyList(),
  ): WidgetSummary {
    val month = IndiaTime.monthKey(nowMs)
    val thisMonth = payments.filter { it.month == month }
    return WidgetSummary(thisMonth.sumOf { it.earned }, thisMonth.size, bestForShop(wallet, catalog, payments, nowMs, installed))
  }

  /** "Scan & Pay at a shop": the engine's top card option, skipping cards whose cap is used up. */
  fun bestForShop(
    wallet: Wallet,
    catalog: Catalog,
    payments: List<LoggedPayment>,
    nowMs: Long,
    installed: List<InstalledApp> = emptyList(),
  ): BestPick? {
    if (wallet.cards.isEmpty()) return null
    val rec =
      RewardEngine.recommend(
        EngineInput(
          guess = PayeeGuess(PayeeKind.SHOP, Confidence.SURE, GuessReason.USER_SAID),
          category = null,
          amount = null,
          wallet = wallet,
          catalog = catalog,
          installed = AppMatcher.resolve(catalog, installed),
          earnedInWindow = Cycles.earnedByCap(wallet, catalog, payments, nowMs),
          yearSpend = Milestones.yearSpend(wallet.cards, payments, nowMs),
        )
      )
    val earning =
      rec.options.filter { it.cardId != null && it.ratePercent > 0 && OptionWarning.CAP_REACHED !in it.warnings && it.capLeft != 0.0 }
    // Something this phone can do now comes before a better rate in a missing app.
    val top = earning.firstOrNull { OptionWarning.NOT_INSTALLED !in it.warnings } ?: earning.firstOrNull() ?: return null
    return BestPick(top.cardName ?: return null, top.appName, top.ratePercent, top.mode == PayMode.SCAN)
  }
}
