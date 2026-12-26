package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import io.github.raghavsatyadev.cashbackpicker.ui.components.CardMeter
import io.github.raghavsatyadev.cashbackpicker.ui.components.cardMetersOf
import kotlinx.collections.immutable.ImmutableMap
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedApp
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantContext
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeClassifier
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp
import io.github.raghavsatyadev.cashbackpicker.rules.AppMatcher
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.EngineInput
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.Recommendation
import io.github.raghavsatyadev.cashbackpicker.rules.RewardEngine
import io.github.raghavsatyadev.cashbackpicker.rules.SpendChannel
import io.github.raghavsatyadev.cashbackpicker.rules.WhyNot
import io.github.raghavsatyadev.cashbackpicker.rules.WhyNotItem
import io.github.raghavsatyadev.cashbackpicker.smart.CategoryMemory
import io.github.raghavsatyadev.cashbackpicker.ui.home.CardChoice
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import io.github.raghavsatyadev.cashbackpicker.upi.UpiQr
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

internal class RecommendDerived(
  val rec: Recommendation,
  val why: List<WhyNotItem>,
  val fromUser: Boolean,
  val ask: CategoryAsk?,
  val swipeCards: ImmutableList<CardChoice>,
  val defaultSwipe: String?,
  val availableContexts: ImmutableList<MerchantContext>,
  val selectedContextId: String?,
  val plainPay: PlainPay,
  val catalogMissing: Boolean,
  val cardMeters: ImmutableMap<String, CardMeter>,
)

/**
 * Ranks only what this phone can do now; ways through missing apps land in
 * [Recommendation.notInstalled]. When none of the wallet's apps is on the phone, the UPI apps that
 * are here stand in for them.
 */
private fun recommendUsable(input: EngineInput): Recommendation {
  val rec = RewardEngine.recommend(input).splitMissingApps()
  if (rec.options.any { it.mode.isUpi }) return rec
  val owned = input.wallet.apps.map { it.appId }
  val here = input.installed.keys.filter { it !in owned }.map { OwnedApp(it) }
  if (here.isEmpty()) return rec
  val wider = input.copy(wallet = input.wallet.copy(apps = input.wallet.apps + here))
  return RewardEngine.recommend(wider).splitMissingApps()
}

internal fun computeRecommendDerived(
  qr: UpiQr,
  wallet: Wallet,
  payments: List<LoggedPayment>,
  amount: Double?,
  apps: List<InstalledApp>,
  dismissed: Boolean,
  channel: SpendChannel,
  catalog: Catalog,
  nowMs: Long,
  payAppPackage: String?,
  origin: QrOrigin,
): RecommendDerived {
  val override = wallet.payeeOverrides[qr.payeeVpa.lowercase()]
  val pick = CategoryMemory.effective(qr.mcc, qr.payeeVpa, wallet, qr.payeeName, catalog.merchants)
  val input =
    EngineInput(
      guess = PayeeClassifier.classify(qr, override),
      category = pick.category,
      amount = amount,
      wallet = wallet,
      catalog = catalog,
      installed = AppMatcher.resolve(catalog, apps),
      earnedInWindow = Cycles.earnedByCap(wallet, catalog, payments, nowMs),
      yearSpend = Milestones.yearSpend(wallet.cards, payments, nowMs),
      mcc = pick.mcc,
      channel = channel,
      merchantId = pick.merchantId,
      spendPurpose = pick.spendPurpose,
      noCreditOnUpi = qr.payeeVpa.lowercase() in wallet.noCreditPayees,
      upiOnly = true,
      upiMode = origin.payMode,
      noMerchantCode = qr.mcc == null,
    )
  val ranked = recommendUsable(input)
  val plainPay = PlainPay.of(ranked.options, apps, payAppPackage)
  val rec = ranked.copy(options = PlainPay.routeAnyApp(ranked.options, plainPay.app, catalog).toImmutableList())
  val ask =
    if (dismissed || input.guess.kind != PayeeKind.SHOP) null
    else
      CategoryMemory.paymentToAsk(qr.payeeVpa, qr.mcc, wallet, payments)?.let { p ->
        val guess = CategoryMemory.guess(qr.payeeVpa, qr.payeeName, payments, catalog.merchants)
        CategoryAsk(p.id, guess, CategoryMemory.choices(guess))
      }
  val posOptions =
    if (input.guess.kind == PayeeKind.SHOP) {
      RewardEngine.recommend(input.copy(upiOnly = false, channel = SpendChannel.IN_STORE)).options
    } else {
      emptyList()
    }
  val posRank =
    posOptions
      .filter { it.mode.isCard && it.appName == null && it.cardId != null }
      .mapNotNull { it.cardId }
      .distinct()
  val anyRank = rec.options.mapNotNull { it.cardId }.distinct()
  val orderedIds = (posRank + anyRank).distinct()
  val swipeCards =
    wallet.cards
      .mapNotNull { owned ->
        val card = catalog.card(owned.cardId) ?: return@mapNotNull null
        if (card.kind == CardKind.BANK_ACCOUNT) return@mapNotNull null
        CardChoice(
          id = card.id,
          name = owned.nickname ?: card.name,
          issuer = card.issuer,
          network = card.displayNetwork(owned),
          artColor = card.artColor,
          last4 = owned.displayLast4,
          artAccentColor = card.artAccentColor,
          artMotif = card.artMotif,
          portrait = card.portrait,
        )
      }
      .sortedBy { choice ->
        val idx = orderedIds.indexOf(choice.id)
        if (idx >= 0) idx else Int.MAX_VALUE
      }
      .toImmutableList()
  val defaultSwipe =
    posRank.firstOrNull { id -> swipeCards.any { it.id == id } }
      ?: anyRank.firstOrNull { id -> swipeCards.any { it.id == id } }
      ?: swipeCards.firstOrNull()?.id
  return RecommendDerived(
    rec = rec,
    why = WhyNot.explain(input, rec),
    fromUser = pick.fromUser,
    ask = ask,
    swipeCards = swipeCards,
    defaultSwipe = defaultSwipe,
    availableContexts = pick.availableContexts.toImmutableList(),
    selectedContextId = pick.spendContextId,
    plainPay = plainPay,
    catalogMissing = catalog.version == 0,
    cardMeters = cardMetersOf(wallet.cards, catalog, payments, nowMs),
  )
}
