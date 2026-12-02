package io.github.raghavsatyadev.cashbackpicker.smart

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.EngineInput
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.RewardEngine

/** One catalogue card the user doesn't hold, replayed over their recent shop payments. */
@Immutable
data class WhatIfCard(
  val cardId: String,
  val name: String,
  val issuer: String,
  val network: String,
  val artColor: String?,
  /** Cashback the card would have paid, caps and tiers included. */
  val wouldEarn: Double,
  /** Yearly fee with 18% GST; null for lifetime free. */
  val annualFee: Double?,
  /** The fee's share of the period, so a ₹500 card isn't compared as if free. */
  val feeForPeriod: Double,
  /** Payments the card would have earned something on. */
  val paymentsEarning: Int,
  /** True when part of the value is reward points converted at the catalogue's rupee value. */
  val approx: Boolean,
) {
  val net: Double
    get() = wouldEarn - feeForPeriod
}

@Immutable
data class WhatIfResult(
  val days: Int,
  /** Shop payments replayed. */
  val paymentsCounted: Int,
  val spent: Double,
  /** What the user actually earned on those payments. */
  val actualEarned: Double,
  /** Neutral order: net of the fee share, then gross, then name. No affiliate links. */
  val cards: List<WhatIfCard>,
)

/**
 * "Cards you don't have would have earned ₹X on your last 90 days." Pure: replays the user's
 * logged shop payments, oldest first, through [RewardEngine] with one hypothetical card at a time,
 * so cap windows (month, statement cycle, card year) and spend tiers fill up as they would have.
 */
object WhatIf {
  const val DAYS = 90
  private const val DAY_MS = 86_400_000L

  fun whatIf(catalog: Catalog, wallet: Wallet, payments: List<LoggedPayment>, nowMs: Long, days: Int = DAYS): WhatIfResult {
    val from = nowMs - days * DAY_MS
    val eligible =
      payments
        .filter { it.atEpochMs in from..nowMs && it.amount > 0.0 }
        .mapNotNull { p -> shopCategory(p, wallet)?.let { p to it.category } }
        .sortedBy { it.first.atEpochMs }
    val cards =
      catalog.cards
        // Cards with no UPI rules (the "Other RuPay" placeholder) can never earn, so they are not a real option.
        .filter { !wallet.ownsCard(it.id) && it.upiRules.isNotEmpty() }
        .map { replay(it, catalog, wallet, eligible, days) }
        .sortedWith(compareByDescending<WhatIfCard> { it.net }.thenByDescending { it.wouldEarn }.thenBy { it.name })
    return WhatIfResult(
      days = days,
      paymentsCounted = eligible.size,
      spent = eligible.sumOf { it.first.amount },
      actualEarned = eligible.sumOf { it.first.earned },
      cards = cards,
    )
  }

  /** Wraps the category so "shop, category unknown" differs from "not a shop". */
  private class Shop(val category: Category?)

  /**
   * A payment counts when it was clearly to a shop: paid by credit card (UPI credit only reaches
   * merchants), tagged with a category, or a payee the user marked as a shop. People are skipped.
   */
  private fun shopCategory(p: LoggedPayment, wallet: Wallet): Shop? {
    val k = CategoryMemory.key(p.payeeVpa)
    val kind = if (k.isEmpty()) null else wallet.payeeOverrides[k]
    if (kind == PayeeKind.PERSON) return null
    val category = p.category ?: if (k.isEmpty()) null else wallet.categoryOverrides[k]
    val shop = p.funding == Funding.RUPAY_CREDIT || category != null || kind == PayeeKind.SHOP
    return if (shop) Shop(category) else null
  }

  private fun replay(
    card: CardProduct,
    catalog: Catalog,
    wallet: Wallet,
    eligible: List<Pair<LoggedPayment, Category?>>,
    days: Int,
  ): WhatIfCard {
    val owned = OwnedCard(card.id)
    val alone = Wallet(cards = listOf(owned), apps = wallet.apps)
    // Assume the partner apps would be installed: the question is what the card can earn.
    val installed = catalog.apps.associate { it.id to (it.packages.firstOrNull() ?: it.id) }
    val simulated = ArrayList<LoggedPayment>(eligible.size)
    var earned = 0.0
    var earning = 0
    var approx = false
    for ((p, category) in eligible) {
      val rec =
        RewardEngine.recommend(
          EngineInput(
            guess = PayeeGuess(PayeeKind.SHOP, Confidence.SURE, GuessReason.USER_SAID),
            category = category,
            amount = p.amount,
            wallet = alone,
            catalog = catalog,
            installed = installed,
            earnedInWindow = Cycles.earnedByCap(alone, catalog, simulated, p.atEpochMs),
            yearSpend = Milestones.yearSpend(listOf(owned), simulated, p.atEpochMs),
          )
        )
      val best = rec.options.firstOrNull { it.cardId == card.id }
      val reward = best?.rewardRupees ?: 0.0
      if (reward > 0.0) {
        earned += reward
        earning++
        if (best?.approx == true) approx = true
      }
      simulated +=
        p.copy(
          month = IndiaTime.monthKey(p.atEpochMs),
          cardId = card.id,
          funding = Funding.RUPAY_CREDIT,
          earned = reward,
          capKey = best?.capKey,
        )
    }
    return WhatIfCard(
      cardId = card.id,
      name = card.name,
      issuer = card.issuer,
      network = card.network,
      artColor = card.artColor,
      wouldEarn = earned,
      annualFee = card.feeWithGst,
      feeForPeriod = (card.feeWithGst ?: 0.0) * days / 365.0,
      paymentsEarning = earning,
      approx = approx,
    )
  }
}
