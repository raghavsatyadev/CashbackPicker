package io.github.raghavsatyadev.cashbackpicker.lookup

import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiValidator
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantClassifier
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantSuggestion
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.merchant.SpendPurpose
import io.github.raghavsatyadev.cashbackpicker.merchant.search
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.EngineInput
import io.github.raghavsatyadev.cashbackpicker.rules.Fees
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.rules.PointValues
import io.github.raghavsatyadev.cashbackpicker.rules.RewardEngine
import kotlin.math.floor
import kotlin.math.min
import kotlinx.collections.immutable.toImmutableList

/** Ranks the user's cards for a merchant typed by name. Pure and offline. */
object MerchantLookupEngine {
  fun rank(
    query: String,
    resolvedMerchant: MerchantSuggestion?,
    category: Category?,
    amount: Double?,
    mode: LookupMode,
    wallet: Wallet,
    catalog: Catalog,
    payments: List<LoggedPayment>,
    installed: Map<String, String>,
    nowMs: Long,
    spendContextId: String? = null,
  ): LookupRanking {
    val merchant = resolvedMerchant ?: MerchantClassifier.search(query, catalog.merchants).firstOrNull()
    val entry = MerchantClassifier.entryById(merchant?.entryId, catalog.merchants)
    val context = entry?.contextById(spendContextId) ?: entry?.defaultContext()
    val spendCategory = context?.category ?: category ?: merchant?.category
    val spendMcc = context?.mcc ?: entry?.mcc ?: merchant?.mcc
    val spendPurpose = context?.purpose ?: if (entry != null) SpendPurpose.DIRECT else null
    val input =
      EngineInput(
        guess = PayeeGuess(PayeeKind.SHOP, Confidence.SURE, GuessReason.USER_SAID),
        category = spendCategory,
        amount = amount,
        wallet = wallet,
        catalog = catalog,
        installed = installed,
        earnedInWindow = Cycles.earnedByCap(wallet, catalog, payments, nowMs),
        yearSpend = Milestones.yearSpend(wallet.cards, payments, nowMs),
        mcc = spendMcc,
        channel = mode.channel,
        merchantId = merchant?.entryId,
        spendPurpose = spendPurpose,
      )
    val options =
      RewardEngine.recommend(input).options.filter { it.cardId != null && mode.allows(it.mode) }.groupBy { it.cardId }

    val noReward = mutableListOf<String>()
    val results =
      wallet.cards.mapNotNull { owned ->
        val raw = catalog.card(owned.cardId) ?: return@mapNotNull null
        val card = PointValues.apply(raw, owned)
        val best =
          options[raw.id]
            ?.map { evaluate(it, card, owned, input) }
            ?.maxWithOrNull(compareBy<Evaluated> { it.reward ?: it.rate }.thenBy { it.rate })
        if (best == null) {
          if (canPay(card, owned, mode)) noReward += card.name
          return@mapNotNull null
        }
        result(best, raw, card, owned, mode, input)
      }
    val ranking =
      if (amount != null) {
        compareByDescending<LookupCardResult> { it.rewardRupees ?: 0.0 }.thenByDescending { it.ratePercent }
      } else {
        compareByDescending<LookupCardResult> { it.ratePercent }
      }
    return LookupRanking(results.sortedWith(ranking).toImmutableList(), noReward.toImmutableList())
  }

  private class Evaluated(val option: PayOption, val rate: Double, val reward: Double?)

  /** The engine picks rules by rate alone, so a used-up cap is swapped for what the card still pays. */
  private fun evaluate(option: PayOption, card: CardProduct, owned: OwnedCard, input: EngineInput): Evaluated {
    val left = option.capLeft
    if (option.capKey == null || left == null || left > 0.0) {
      return Evaluated(option, option.ratePercent, option.rewardRupees)
    }
    val spent = input.yearSpend[card.id] ?: 0.0
    val networks = card.effectiveNetworks(owned)
    val amount = input.amount
    val fallbacks =
      card.upiRules.withIndex().mapNotNull { (i, rule) ->
        val key = Cycles.capKey(card, i)
        val applies =
          key != option.capKey &&
            rule.appliesToNetworks(networks) &&
            (rule.viaApps.isEmpty() || option.appId in rule.viaApps) &&
            rule.matchesMode(option.mode, card.virtualOnly) &&
            rule.appliesTo(input.mcc, input.category, input.merchantId, input.spendPurpose) &&
            (rule.minAmount == null || amount == null || amount >= rule.minAmount)
        if (!applies) return@mapNotNull null
        val capLeft =
          Cycles.effectiveCap(card, i, input.earnedInWindow, owned)?.minus(input.earnedInWindow[key] ?: 0.0)
        if (capLeft != null && capLeft <= 0.0) return@mapNotNull null
        val rate = Milestones.tierRate(rule, spent)
        val reward =
          amount?.let {
            val paid = rule.blockRupees?.let { block -> floor(it / block) * block } ?: it
            min(paid * rate / 100.0, capLeft ?: Double.MAX_VALUE)
          }
        rate to reward
      }
    val best = fallbacks.maxWithOrNull(compareBy<Pair<Double, Double?>> { it.second ?: it.first }.thenBy { it.first })
    // The partner app's own cashback doesn't draw on the card's cap.
    val offer = appOfferRate(option, card, input)
    return Evaluated(
      option,
      (best?.first ?: 0.0) + offer,
      amount?.let { (best?.second ?: 0.0) + it * offer / 100.0 },
    )
  }

  private fun appOfferRate(option: PayOption, card: CardProduct, input: EngineInput): Double {
    if (option.mode.isCard) return 0.0
    val app = option.appId?.let { input.catalog.app(it) } ?: return 0.0
    return app.offers
      .filter { offer ->
        offer.funding == card.funding &&
          input.guess.kind in offer.payees &&
          option.mode in offer.modes &&
          (offer.minAmount == null || input.amount == null || input.amount >= offer.minAmount)
      }
      .sumOf { it.ratePercent }
  }

  private fun result(
    best: Evaluated,
    raw: CardProduct,
    card: CardProduct,
    owned: OwnedCard,
    mode: LookupMode,
    input: EngineInput,
  ): LookupCardResult =
    LookupCardResult(
      card = card,
      owned = owned,
      option = best.option,
      ratePercent = best.rate,
      rewardRupees = best.reward,
      cap = capStatus(best, card, owned, input),
      redemption = PointRedemptions.breakdown(raw, owned, best.reward),
      milestone = milestone(best.option, card, owned, input),
      perks = CardPerks.matching(card.id, input.merchantId, card.effectiveNetworks(owned)).toImmutableList(),
      voucher = VoucherHints.forSpend(card.id, input.merchantId, mode, best.rate, input.spendPurpose),
      face =
        input.catalog.a2ui?.cardFaces?.let {
          A2uiValidator.validateFace(it[card.id] ?: it[CatalogRepository.DEFAULT_TEMPLATE_KEY])
        },
    )

  private fun capStatus(best: Evaluated, card: CardProduct, owned: OwnedCard, input: EngineInput): CapStatus? {
    val key = best.option.capKey ?: return null
    val left = best.option.capLeft ?: return null
    val used = input.earnedInWindow[key] ?: 0.0
    // Rules sharing a cap group can state different limits; take the one the option was measured on.
    val limits =
      card.upiRules.indices
        .filter { Cycles.capKey(card, it) == key }
        .mapNotNull { Cycles.effectiveCap(card, it, input.earnedInWindow, owned) }
    val limit = limits.firstOrNull { (it - used).coerceAtLeast(0.0) == left } ?: limits.firstOrNull() ?: return null
    return CapStatus(limit, left, card.capPeriod, fallbackRatePercent = best.rate.takeIf { left <= 0.0 })
  }

  private fun milestone(option: PayOption, card: CardProduct, owned: OwnedCard, input: EngineInput): MilestoneBoost? {
    val spent = input.yearSpend[card.id] ?: 0.0
    val feeCard = Fees.apply(card, owned)
    val next = option.next?.takeIf { it.ratePercent != null } ?: Milestones.next(feeCard, null, spent) ?: return null
    val value = if (next.kind == MilestoneKind.FEE_WAIVER) feeCard.feeWithGst else next.valueRupees
    val target = spent + next.spendLeft
    return MilestoneBoost(
      spendLeft = next.spendLeft,
      kind = next.kind,
      ratePercent = next.ratePercent,
      valueRupees = value,
      boostPercent = value?.takeIf { target > 0.0 }?.let { it / target * 100.0 },
      unlockedByThis = input.amount != null && input.amount >= next.spendLeft,
    )
  }

  private fun canPay(card: CardProduct, owned: OwnedCard, mode: LookupMode): Boolean =
    when (mode) {
      LookupMode.UPI_QR -> card.supportsUpiFor(owned)
      LookupMode.POS -> card.kind != CardKind.BANK_ACCOUNT && !card.virtualOnly
      LookupMode.ONLINE -> card.kind != CardKind.BANK_ACCOUNT
    }
}
