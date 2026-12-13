package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantClassifier
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.EngineInput
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.RewardEngine
import io.github.raghavsatyadev.cashbackpicker.smart.CategoryMemory

/**
 * What a payment seen outside the app probably earned, so it counts against caps like an in-app
 * payment. The app and category are unknown, so this ignores app-only boosts and takes the card's
 * lowest shop reward: caps and
 * totals never run ahead of what the bank pays.
 */
object Estimate {
  fun onCard(p: LoggedPayment, wallet: Wallet, catalog: Catalog, payments: List<LoggedPayment>): LoggedPayment {
    val cardId = p.cardId ?: return p
    val owned = wallet.cards.filter { it.cardId == cardId }
    if (owned.isEmpty()) return p
    val card = catalog.card(cardId) ?: return p
    // A recognised payee can only take a reward away (an excluded category), never unlock a bonus rate.
    if (p.category == null && p.mcc == null && card.excludesShop(likelyCategory(p, wallet, catalog), null)) {
      return p.copy(earned = 0.0, capKey = null)
    }
    // The app is unknown, so app-only boosts don't count when the card has a plain rate.
    val plain = card.upiRules.filter { it.viaApps.isEmpty() }
    val plainCatalog =
      if (plain.isEmpty()) catalog
      else catalog.copy(cards = catalog.cards.map { if (it.id == cardId) it.copy(upiRules = plain) else it })
    // Caps count from the payment's own window, so a backfilled alert lands in the right cycle.
    val earnedByCap = Cycles.earnedByCap(Wallet(cards = owned), catalog, payments, p.atEpochMs)
    val rec =
      RewardEngine.recommend(
        EngineInput(
          guess = PayeeGuess(PayeeKind.SHOP, Confidence.SURE, GuessReason.USER_SAID),
          category = null,
          mcc = p.mcc,
          // No merchantId on purpose: a recognised payee can only take a reward away, never unlock a bonus rate.
          amount = p.amount,
          wallet = Wallet(cards = owned),
          catalog = plainCatalog,
          installed = emptyMap(),
          earnedInWindow = earnedByCap,
          yearSpend = Milestones.yearSpend(owned, payments, p.atEpochMs),
        )
      )
    val lowest = rec.options.filter { it.cardId == cardId && it.rewardRupees != null }.minByOrNull { it.rewardRupees!! }
    return lowest?.let { p.copy(earned = it.rewardRupees!!, capKey = it.capKey) } ?: p
  }

  /** The user's pick for the VPA, else a brand match. */
  private fun likelyCategory(p: LoggedPayment, wallet: Wallet, catalog: Catalog): Category? {
    val k = CategoryMemory.key(p.payeeVpa)
    val user = if (k.isEmpty()) null else wallet.categoryOverrides[k]
    return user
      ?: MerchantClassifier.classify(p.payeeName, p.payeeVpa, catalog.merchants)?.takeIf { it.isBrand }?.category
  }
}
