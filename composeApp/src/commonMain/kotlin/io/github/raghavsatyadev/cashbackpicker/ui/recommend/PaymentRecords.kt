package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.EngineInput
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.rules.RewardEngine
import io.github.raghavsatyadev.cashbackpicker.rules.SpendChannel
import io.github.raghavsatyadev.cashbackpicker.smart.CategoryMemory
import io.github.raghavsatyadev.cashbackpicker.upi.UpiQr
import kotlin.random.Random

/** The history entry for a payment made with [option]. */
internal fun RecommendUiState.paymentRecord(option: PayOption, qr: UpiQr, txnId: String?, now: Long): LoggedPayment {
  val best = recommendation?.options?.firstOrNull()
  val missing = recommendation?.betterMissing
  return LoggedPayment(
    id = "$now-${Random.nextInt(1_000_000)}",
    atEpochMs = now,
    month = IndiaTime.monthKey(now),
    payeeVpa = qr.payeeVpa,
    payeeName = qr.payeeName,
    amount = amount ?: 0.0,
    earned = option.rewardRupees ?: 0.0,
    funding = option.funding,
    cardId = option.cardId,
    appId = option.appId,
    mode = option.mode,
    capKey = option.capKey,
    txnId = txnId,
    category = recommendation?.category,
    mcc = qr.mcc,
    bestOptionReward = best?.rewardRupees,
    // With nothing earning here there was no pick to take or miss.
    tookBest = best?.let { it.key == option.key },
    spendContextId = selectedContextId,
    missingAppId = missing?.appId,
    missingAppReward = missing?.rewardRupees,
  )
}

/** The history entry for a card swiped at the counter instead, and the card's name. */
internal fun RecommendUiState.swipeRecord(
  cardId: String,
  swipeAmount: Double,
  qr: UpiQr,
  wallet: Wallet,
  catalog: Catalog,
  payments: List<LoggedPayment>,
  now: Long,
): Pair<LoggedPayment, String> {
  val owned = wallet.cards.firstOrNull { it.cardId == cardId }
  val card = catalog.card(cardId)
  val pick = CategoryMemory.effective(qr.mcc, qr.payeeVpa, wallet, qr.payeeName, catalog.merchants)
  val posOption =
    if (owned != null) {
      RewardEngine.recommend(
          EngineInput(
            guess = PayeeGuess(PayeeKind.SHOP, Confidence.SURE, GuessReason.USER_SAID),
            category = recommendation?.category ?: pick.category,
            amount = swipeAmount,
            wallet = Wallet(cards = listOf(owned)),
            catalog = catalog,
            installed = emptyMap(),
            earnedInWindow = Cycles.earnedByCap(wallet, catalog, payments, now),
            yearSpend = Milestones.yearSpend(wallet.cards, payments, now),
            mcc = pick.mcc,
            channel = SpendChannel.IN_STORE,
            merchantId = pick.merchantId,
            spendPurpose = pick.spendPurpose,
          )
        )
        .options
        .firstOrNull { it.cardId == cardId && it.mode.isCard && it.appName == null }
    } else {
      null
    }
  val best = recommendation?.options?.firstOrNull()
  val payment =
    LoggedPayment(
      id = "$now-${Random.nextInt(1_000_000)}",
      atEpochMs = now,
      month = IndiaTime.monthKey(now),
      payeeVpa = qr.payeeVpa,
      payeeName = qr.payeeName,
      amount = swipeAmount,
      earned = posOption?.rewardRupees ?: 0.0,
      funding = Funding.RUPAY_CREDIT,
      cardId = cardId,
      appId = null,
      mode = PayMode.CARD_POS,
      capKey = posOption?.capKey,
      txnId = null,
      category = recommendation?.category ?: pick.category,
      mcc = qr.mcc,
      bestOptionReward = if (amount == swipeAmount) best?.rewardRupees else null,
      tookBest = best?.cardId == cardId && best.mode == PayMode.CARD_POS,
      spendContextId = selectedContextId,
    )
  return payment to (owned?.nickname ?: card?.name ?: "")
}
