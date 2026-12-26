package io.github.raghavsatyadev.cashbackpicker.rules

import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.merchant.SpendPurpose
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.floor

/** Everything the engine needs for one payment. */
data class EngineInput(
  val guess: PayeeGuess,
  val category: Category?,
  val amount: Double?,
  val wallet: Wallet,
  val catalog: Catalog,
  /** App id to installed package. */
  val installed: Map<String, String>,
  /** Cashback already earned in each cap's current window (month, statement cycle or card year), by cap key. */
  val earnedInWindow: Map<String, Double>,
  /** Spend on each owned card this card year, for tiers and milestones. */
  val yearSpend: Map<String, Double> = emptyMap(),
  /** Merchant code of the payee's QR (4 digits), when it has one. Null means unknown. */
  val mcc: String? = null,
  /** In-store counter/QR vs online checkout; null evaluates all card rules (for historical replay). */
  val channel: SpendChannel? = SpendChannel.IN_STORE,
  /** The payee's brand id, from SURE or LIKELY classifier hits only. Unlocks partner-only rules. */
  val merchantId: String? = null,
  /** Spend purpose for multi-MCC brands (e.g. DIRECT vs WALLET_LOAD). */
  val spendPurpose: SpendPurpose? = null,
  /** The shop refuses credit cards on UPI; swiping, online and bank-account UPI still work. */
  val noCreditOnUpi: Boolean = false,
  /** The app paid with isn't known, so only rules that need no partner app count. */
  val anyAppOnly: Boolean = false,
  /** Scanner / UPI link payment: only UPI ways (RuPay credit cards and bank-account UPI) apply. */
  val upiOnly: Boolean = false,
  /** The one UPI way this payment can be made, whatever the channel; null allows both. */
  val upiMode: PayMode? = null,
  /** The QR names no merchant code: UPI takes credit cards at merchants only, so one may not work. */
  val noMerchantCode: Boolean = false,
)

/**
 * Ranks every way the user could pay: each owned card through each partner app in each mode, plus
 * apps that pay cashback on bank-account UPI. Best reward first.
 */
object RewardEngine {
  const val SMALL_SHOP_CREDIT_LIMIT = 2000.0

  fun recommend(input: EngineInput): Recommendation {
    val isShop = input.guess.kind == PayeeKind.SHOP
    val options = buildList {
      addCardOptions(input, isShop)
      addBankOptions(input)
    }
    val skipped =
      if (isShop && input.category != null) {
        input.wallet.cards
          .mapNotNull { owned ->
            input.catalog.card(owned.cardId)?.takeIf { !input.upiOnly || it.supportsUpiFor(owned) }
          }
          .filter { it.excludesShop(input.category, input.mcc) }
          .map { CardSkip(it.name, input.category) }
      } else {
        emptyList()
      }
    return Recommendation(
      guess = input.guess,
      category = input.category,
      options = options.sortedWith(ranking(input.amount != null)).toImmutableList(),
      skipped = skipped.toImmutableList(),
      creditNotAllowed = !isShop,
      shopRefusesCredit = isShop && input.noCreditOnUpi,
    )
  }

  private fun ranking(byRupees: Boolean): Comparator<PayOption> {
    fun score(o: PayOption): Double =
      if (byRupees) o.rewardRupees ?: 0.0
      else if (OptionWarning.CAP_REACHED in o.warnings && o.usedUpCapKey == null) 0.0
      else o.ratePercent
    return compareByDescending<PayOption> { score(it) }
      .thenByDescending {
        if (!byRupees && OptionWarning.CAP_REACHED in it.warnings && it.usedUpCapKey == null) 0.0 else it.ratePercent
      }
      .thenBy {
        when (it.mode) {
          PayMode.HANDOFF -> 0
          PayMode.SCAN -> 1
          PayMode.CARD, PayMode.CARD_POS, PayMode.CARD_ONLINE -> 2
        }
      }
      .thenBy { if (OptionWarning.NOT_INSTALLED in it.warnings) 1 else 0 }
      .thenBy { if (OptionWarning.UNVERIFIED in it.warnings) 1 else 0 }
  }

  private fun MutableList<PayOption>.addCardOptions(input: EngineInput, isShop: Boolean) {
    for (owned in input.wallet.cards) {
      val card = input.catalog.card(owned.cardId)?.let { PointValues.apply(it, owned) } ?: continue
      if (!isShop && card.kind != CardKind.BANK_ACCOUNT) continue
      if (isShop && card.excludesShop(input.category, input.mcc)) continue
      val activeNetworks = card.effectiveNetworks(owned)
      val supportsUpi = card.supportsUpiFor(owned)
      val rules = card.upiRules.filter { it.appliesToNetworks(activeNetworks) }
      if (supportsUpi && !(input.noCreditOnUpi && card.kind == CardKind.CREDIT)) {
        val viaApps = rules.filter { r -> r.modes.any { it.isUpi } }.flatMap { it.viaApps }
        val apps: List<String?> =
          if (input.anyAppOnly) listOf(null)
          else
            (viaApps + input.wallet.apps.map { it.appId })
              .distinct()
              .filter { card.kind != CardKind.CREDIT || input.catalog.app(it)?.acceptsRupayCredit != false }
              .ifEmpty { listOf(null) }
        val upiModes =
          when {
            input.upiMode != null -> listOf(input.upiMode)
            input.channel == SpendChannel.ONLINE -> listOf(PayMode.HANDOFF)
            else -> RewardRule.UPI_MODES
          }
        for (appId in apps) {
          val best =
            upiModes
              .mapNotNull { mode -> cardOption(input, card, owned, appId, mode) }
              .maxWithOrNull(ranking(input.amount != null).reversed())
          if (best != null) add(best)
        }
      }
      if (input.upiOnly || !isShop || card.kind == CardKind.BANK_ACCOUNT) continue
      val cardMode =
        when (input.channel) {
          SpendChannel.IN_STORE -> if (card.virtualOnly) null else PayMode.CARD_POS
          SpendChannel.ONLINE -> PayMode.CARD_ONLINE
          null -> PayMode.CARD
        }
      if (cardMode != null) {
        val hasCardRules = rules.any { it.matchesMode(cardMode, card.virtualOnly) }
        if (hasCardRules || (!supportsUpi && (owned.userRatePercent ?: 0.0) > 0.0)) {
          val cardApps: List<String?> =
            if (input.anyAppOnly) listOf(null)
            else (listOf(null) + rules.filter { it.matchesMode(cardMode, card.virtualOnly) }.flatMap { it.viaApps }).distinct()
          for (appId in cardApps) {
            cardOption(input, card, owned, appId, cardMode)?.let(::add)
          }
        }
      }
    }
  }

  private fun cardOption(
    input: EngineInput,
    card: CardProduct,
    owned: OwnedCard,
    appId: String?,
    mode: PayMode,
  ): PayOption? {
    val warnings = mutableListOf<OptionWarning>()
    val spent = input.yearSpend[card.id] ?: 0.0
    val activeNetworks = card.effectiveNetworks(owned)
    val supportsUpi = card.supportsUpiFor(owned)
    // Filtered after indexing: cap keys are rule indices.
    val candidates =
      card.upiRules
        .withIndex()
        .filter { (_, r) -> r.appliesToNetworks(activeNetworks) }
        .filter { (_, r) -> appId?.let { r.viaApps.isEmpty() || it in r.viaApps } ?: r.viaApps.isEmpty() }
        .filter { (_, r) -> r.matchesMode(mode, card.virtualOnly) }
        .filter { (_, r) -> r.appliesTo(input.mcc, input.category, input.merchantId, input.spendPurpose) }
    // Prefer the best rule whose minimum the amount meets (IDFC: 3X above ₹2,000, else 1X); only
    // when none is met does the best rule apply and show BELOW_MINIMUM.
    val eligible =
      candidates.filter { (_, r) -> r.minAmount == null || input.amount == null || input.amount >= r.minAmount }
    val top =
      eligible.maxByOrNull { (_, r) -> Milestones.tierRate(r, spent) }
        ?: candidates.maxByOrNull { (_, r) -> Milestones.tierRate(r, spent) }
    // Once that rule's cap is used up, the card goes on paying its next best rate.
    val fallback = top?.takeIf { it in eligible }?.let { afterCap(input, card, owned, mode, it, eligible, spent) }
    val match = fallback ?: top
    if (fallback != null) warnings += OptionWarning.CAP_REACHED
    var rate: Double
    var capKey: String? = null
    var cap: Double? = null
    var note: String? = null
    var source: Source? = null
    var bonus = 0.0
    var block: Double? = null
    if (match != null) {
      val rule = match.value
      rate = Milestones.tierRate(rule, spent)
      capKey = Cycles.capKey(card, match.index)
      cap = Cycles.effectiveCap(card, match.index, input.earnedInWindow, owned)
      block = rule.blockRupees
      note = rule.note
      source = rule.source ?: card.source
      if (rule.minAmount != null && input.amount != null && input.amount < rule.minAmount) {
        warnings += OptionWarning.BELOW_MINIMUM
        rate = 0.0
      } else if (input.amount != null) {
        bonus = Milestones.crossingBonus(rule, spent, input.amount)
      }
      if (card.custom) warnings += OptionWarning.USER_RATE
      else if (source?.verified != true) warnings += OptionWarning.UNVERIFIED
    } else if (
      owned.userRatePercent != null &&
        owned.userRatePercent > 0 &&
        ((mode.isCard && !supportsUpi) || (!mode.isCard && supportsUpi))
    ) {
      rate = owned.userRatePercent
      warnings += OptionWarning.USER_RATE
    } else {
      rate = 0.0
    }
    val app = appId?.let { input.catalog.app(it) }
    val offers =
      if (mode.isCard) emptyList()
      else
        app?.offers.orEmpty().filter {
          it.funding == card.funding &&
            input.guess.kind in it.payees &&
            mode in it.modes &&
            (it.minAmount == null || input.amount == null || input.amount >= it.minAmount)
        }
    rate += offers.sumOf { it.ratePercent }
    if (rate <= 0.0 && OptionWarning.BELOW_MINIMUM !in warnings) return null
    if (input.category == null && input.guess.kind == PayeeKind.SHOP) warnings += OptionWarning.UNKNOWN_CATEGORY
    if (!mode.isCard && card.kind == CardKind.CREDIT && input.noMerchantCode) warnings += OptionWarning.NO_MERCHANT_CODE
    if (!mode.isCard && card.kind == CardKind.CREDIT && input.amount != null && input.amount > SMALL_SHOP_CREDIT_LIMIT) {
      warnings += OptionWarning.SMALL_SHOP_LIMIT
    }
    val reward = reward(input, rate, capKey, cap, warnings, block)?.plus(bonus)
    val capLeft = if (cap != null && capKey != null) (cap - (input.earnedInWindow[capKey] ?: 0.0)).coerceAtLeast(0.0) else null
    if (input.amount == null && capLeft != null && capLeft <= 0.0 && OptionWarning.CAP_REACHED !in warnings) {
      warnings += OptionWarning.CAP_REACHED
    }
    val keyTarget = appId ?: if (mode.isCard) "card" else "any"
    return PayOption(
      key = "card:${card.id}:$keyTarget:$mode",
      funding = card.funding,
      cardId = card.id,
      cardName = card.name,
      cardIssuer = card.issuer,
      cardArtColor = card.artColor,
      cardArtAccentColor = card.artAccentColor,
      cardArtMotif = card.artMotif,
      cardNetwork = card.displayNetwork(owned),
      cardPortrait = card.portrait,
      cardKind = card.kind,
      appId = appId,
      appName = app?.name,
      appPackage = appId?.let { input.installed[it] },
      mode = mode,
      ratePercent = rate,
      rewardRupees = reward,
      warnings = (warnings + installWarning(input, appId)).distinct().toImmutableList(),
      note = note ?: offers.firstNotNullOfOrNull { it.note },
      sourceUrl = source?.url ?: offers.firstNotNullOfOrNull { it.source?.url },
      capKey = capKey,
      capLeft = capLeft,
      usedUpCapKey = fallback?.let { Cycles.capKey(card, top.index) },
      milestoneBonus = bonus.takeIf { it > 0.0 },
      next = Milestones.next(card, match?.value, spent),
      approx = match != null && card.pointValueRupees != null,
    )
  }

  /** The best of [eligible] with cap to spare when [top]'s cap is used up; null when it isn't, or nothing else pays. */
  private fun afterCap(
    input: EngineInput,
    card: CardProduct,
    owned: OwnedCard,
    mode: PayMode,
    top: IndexedValue<RewardRule>,
    eligible: List<IndexedValue<RewardRule>>,
    spent: Double,
  ): IndexedValue<RewardRule>? {
    fun usedUp(index: Int): Boolean {
      val cap = Cycles.effectiveCap(card, index, input.earnedInWindow, owned) ?: return false
      return cap - (input.earnedInWindow[Cycles.capKey(card, index)] ?: 0.0) <= 0.0
    }
    if (!usedUp(top.index)) return null
    return eligible
      .filter { (i, _) -> !usedUp(i) }
      // PayMode.CARD covers both channels, but an online rate doesn't fall back to an in-store one.
      .filter { (_, r) -> mode != PayMode.CARD || PayMode.CARD in r.modes + top.value.modes || r.modes.any { it in top.value.modes } }
      .filter { (_, r) -> Milestones.tierRate(r, spent) > 0.0 }
      .maxByOrNull { (_, r) -> Milestones.tierRate(r, spent) }
  }

  private fun MutableList<PayOption>.addBankOptions(input: EngineInput) {
    val kind = input.guess.kind
    for (owned in input.wallet.apps) {
      val app = input.catalog.app(owned.appId)
      val warnings = mutableListOf<OptionWarning>()
      var rate = 0.0
      var note: String? = null
      var sourceUrl: String? = null
      val userApplies = owned.bankRatePercent != null && (kind == PayeeKind.SHOP || owned.peopleToo)
      if (userApplies) {
        rate += owned.bankRatePercent ?: 0.0
        warnings += OptionWarning.USER_RATE
      }
      app?.offers.orEmpty()
        .filter {
          it.funding == Funding.BANK_ACCOUNT &&
            kind in it.payees &&
            (it.minAmount == null || input.amount == null || input.amount >= it.minAmount)
        }
        .forEach {
          rate += it.ratePercent
          note = note ?: it.note
          sourceUrl = sourceUrl ?: it.source?.url
          if (it.source?.verified != true) warnings += OptionWarning.UNVERIFIED
        }
      if (rate <= 0.0) continue
      val reward = reward(input, rate, null, null, warnings)
      add(
        PayOption(
          key = "bank:${owned.appId}",
          funding = Funding.BANK_ACCOUNT,
          cardId = null,
          cardName = null,
          cardKind = CardKind.BANK_ACCOUNT,
          appId = owned.appId,
          appName = app?.name ?: owned.appId,
          appPackage = input.installed[owned.appId],
          mode = input.upiMode ?: PayMode.HANDOFF,
          ratePercent = rate,
          rewardRupees = reward,
          warnings = (warnings + installWarning(input, owned.appId)).distinct().toImmutableList(),
          note = note,
          sourceUrl = sourceUrl,
          capKey = null,
        )
      )
    }
  }

  private fun installWarning(input: EngineInput, appId: String?): List<OptionWarning> =
    if (appId != null && appId !in input.installed) listOf(OptionWarning.NOT_INSTALLED) else emptyList()

  /** Cashback on the payment, rounded down to whole [blockRupees] blocks when the rule has them, then held to the cap. */
  private fun reward(
    input: EngineInput,
    rate: Double,
    capKey: String?,
    cap: Double?,
    warnings: MutableList<OptionWarning>,
    blockRupees: Double? = null,
  ): Double? {
    val amount = input.amount ?: return null
    val paid = blockRupees?.let { floor(amount / it) * it } ?: amount
    val raw = paid * rate / 100.0
    if (cap == null || capKey == null) return raw
    val left = (cap - (input.earnedInWindow[capKey] ?: 0.0)).coerceAtLeast(0.0)
    return when {
      left <= 0.0 -> 0.0.also { warnings += OptionWarning.CAP_REACHED }
      raw > left -> left.also { warnings += OptionWarning.CAP_PARTIAL }
      else -> raw
    }
  }
}
