package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.MccCategories
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantClassifier
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.merchant.SpendPurpose
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.EngineInput
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.RewardEngine
import io.github.raghavsatyadev.cashbackpicker.smart.CategoryMemory

/**
 * What a payment seen outside the app probably earned, so it counts against caps like an in-app
 * payment. When the payee's category/brand/context is known (e.g. from SMS merchant name, VPA
 * memory, or QR MCC), evaluates matching rules across channels so capped category spend is tracked;
 * when unknown, falls back conservatively to the card's lowest shop reward.
 */
object Estimate {
  internal data class ResolvedSpend(
    val category: Category?,
    val mcc: String?,
    val merchantId: String?,
    val spendPurpose: SpendPurpose?,
  )

  /** A payment whose alert says UPI earns only the card's UPI rates, unless [ignoreUpi]. */
  fun onCard(
    p: LoggedPayment,
    wallet: Wallet,
    catalog: Catalog,
    payments: List<LoggedPayment>,
    ignoreUpi: Boolean = false,
  ): LoggedPayment {
    val cardId = p.cardId ?: return p
    if (p.isFullyRefunded) return p.copy(earned = 0.0)
    val owned = wallet.cards.filter { it.cardId == cardId }
    if (owned.isEmpty()) return p
    val card = catalog.card(cardId) ?: return p
    val resolved = resolveSpend(p, wallet, catalog)
    if (card.excludesShop(resolved.category, resolved.mcc)) {
      return p.copy(earned = 0.0, capKey = null)
    }
    // Caps count from the payment's own window, so a backfilled alert lands in the right cycle.
    val earnedByCap = Cycles.earnedByCap(Wallet(cards = owned), catalog, payments, p.atEpochMs)
    val rec =
      RewardEngine.recommend(
        EngineInput(
          guess = PayeeGuess(PayeeKind.SHOP, Confidence.SURE, GuessReason.USER_SAID),
          category = resolved.category,
          mcc = resolved.mcc,
          merchantId = resolved.merchantId,
          spendPurpose = resolved.spendPurpose,
          amount = p.netAmount,
          wallet = Wallet(cards = owned),
          catalog = catalog,
          installed = emptyMap(),
          earnedInWindow = earnedByCap,
          yearSpend = Milestones.yearSpend(owned, payments, p.atEpochMs),
          channel = null,
          // The app is unknown, so app-only boosts don't count when the card has a plain rate. The card keeps
          // all its rules: cap keys are rule indices.
          anyAppOnly = card.upiRules.any { it.viaApps.isEmpty() },
        )
      )
    val upiOnly = !ignoreUpi && p.alertSaysUpi && owned.any(card::supportsUpiFor)
    val cardOptions =
      rec.options.filter { it.cardId == cardId && it.rewardRupees != null && (!upiOnly || it.mode.isUpi) }
    if (upiOnly && cardOptions.isEmpty()) return p.copy(earned = 0.0, capKey = null)
    val chosen =
      if (resolved.category != null || resolved.mcc != null) {
        // Known category/brand/MCC: pick the matching rule (preferring capped category rules over base fallback).
        cardOptions.maxByOrNull { it.rewardRupees!! }
      } else {
        // Unknown payee: stay conservative so caps don't over-count.
        cardOptions.minByOrNull { it.rewardRupees!! }
      }
    return chosen?.let { p.copy(earned = it.rewardRupees!!, capKey = it.capKey) } ?: p
  }

  /** The cap [p]'s cashback counts under on its card; null when the card gives it none. */
  fun capKeyFor(p: LoggedPayment, wallet: Wallet, catalog: Catalog): String? =
    onCard(p.copy(capKey = null, refunded = 0.0), wallet, catalog, emptyList()).capKey

  /** Real QR MCC wins; else logged/remembered spend context, user category, or brand default context. */
  internal fun resolveSpend(p: LoggedPayment, wallet: Wallet, catalog: Catalog): ResolvedSpend {
    val brand = MerchantClassifier.classify(p.payeeName, p.payeeVpa, catalog.merchants)?.takeIf { it.isBrand }
    val realMcc = p.mcc?.takeIf { it.isNotBlank() }
    MccCategories.of(realMcc)?.let { qrCat ->
      return ResolvedSpend(
        category = qrCat,
        mcc = realMcc,
        merchantId = brand?.entryId,
        spendPurpose = if (MccCategories.isWalletLoad(realMcc)) SpendPurpose.WALLET_LOAD else null,
      )
    }
    val k = CategoryMemory.key(p.payeeVpa)
    val entry = MerchantClassifier.entryById(brand?.entryId, catalog.merchants)
    val ctxId = p.spendContextId ?: if (k.isEmpty()) null else wallet.contextOverrides[k]
    val ctx = entry?.contextById(ctxId) ?: entry?.defaultContext()
    val category =
      ctx?.category ?: p.category ?: (if (k.isEmpty()) null else wallet.categoryOverrides[k]) ?: brand?.category
    return ResolvedSpend(
      category = category,
      mcc = ctx?.mcc ?: brand?.mcc,
      merchantId = brand?.entryId,
      spendPurpose = ctx?.purpose ?: if (brand != null) SpendPurpose.DIRECT else null,
    )
  }
}
