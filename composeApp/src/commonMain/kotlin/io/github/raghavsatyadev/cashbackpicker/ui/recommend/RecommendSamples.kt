package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.Recommendation
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardMeter
import io.github.raghavsatyadev.cashbackpicker.ui.home.CardChoice
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList

/** From a camera scan every way is paid inside the UPI app. */
private fun Recommendation.scanned() =
  copy(options = options.map { it.copy(mode = PayMode.SCAN) }.toImmutableList())

fun sampleRecommendState() =
  RecommendUiState(
    qr = PreviewFixtures.sampleQr,
    amountText = "1250",
    recommendation = PreviewFixtures.sampleRecommendation.scanned().copy(notInstalled = sampleMissingWays()),
    walletCards =
      PreviewFixtures.cards
        .map { CardChoice(it.id, it.name, it.issuer, it.network, it.artColor, last4 = "4821") }
        .toImmutableList(),
    defaultSwipeCardId = PreviewFixtures.cards.firstOrNull()?.id,
    cardMeters =
      persistentMapOf(
        PreviewFixtures.sampleRecommendation.options.first().cardId.orEmpty() to
          CardMeter(earnedThisMonth = 245.0, capUsed = 180.0, capTotal = 500.0)
      ),
  )

/** A shop QR with no amount: the first thing seen after most scans. */
fun sampleScannedState(): RecommendUiState {
  val rec = PreviewFixtures.sampleRecommendation.scanned()
  return sampleRecommendState()
    .copy(
      qr = PreviewFixtures.sampleQr.copy(amount = null, mcc = null),
      amountText = "",
      recommendation =
        rec.copy(
          options = rec.options.map { it.copy(rewardRupees = null, warnings = persistentListOf(OptionWarning.NO_MERCHANT_CODE)) }.toImmutableList(),
        ),
    )
}

/** A person, with nothing in the wallet that earns: the pay button must still be there. */
fun samplePersonState() =
  RecommendUiState(
    qr = PreviewFixtures.sampleQr,
    amountText = "500",
    recommendation =
      Recommendation(
        PayeeGuess(PayeeKind.PERSON, Confidence.SURE, GuessReason.USER_SAID),
        category = null,
        creditNotAllowed = true,
      ),
    walletCards = sampleRecommendState().walletCards,
    plainPay = samplePlainPay(),
  )

/** A pasted link: it is handed to the app, which may turn it down. */
fun sampleLinkState(): RecommendUiState =
  sampleRecommendState().let { s ->
    val rec = s.recommendation ?: return@let s
    s.copy(
      origin = QrOrigin.LINK,
      recommendation = rec.copy(options = rec.options.map { it.copy(mode = PayMode.HANDOFF) }.toImmutableList()),
    )
  }

/** Back from the UPI app after a scan: the steps and the question, over the picks. */
fun sampleScanPendingState(): RecommendUiState =
  sampleScannedState().let { s ->
    s.copy(amountText = "250", pending = s.recommendation?.options?.first()?.let { PendingPayment(it, PayStage.ASK) })
  }

/** The card list was never downloaded: say so, offer a retry, and still let the payment go through. */
fun sampleNoCardListState() =
  RecommendUiState(
    qr = PreviewFixtures.sampleQr,
    amountText = "500",
    recommendation = PreviewFixtures.sampleRecommendation.copy(options = persistentListOf()),
    catalogMissing = true,
    plainPay = samplePlainPay(),
  )
