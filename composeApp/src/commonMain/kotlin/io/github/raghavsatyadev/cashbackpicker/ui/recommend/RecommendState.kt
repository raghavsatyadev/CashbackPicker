package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantContext
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.rules.Recommendation
import io.github.raghavsatyadev.cashbackpicker.rules.SpendChannel
import io.github.raghavsatyadev.cashbackpicker.rules.WhyNotItem
import io.github.raghavsatyadev.cashbackpicker.smart.LastTime
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardMeter
import io.github.raghavsatyadev.cashbackpicker.ui.components.CoinFlightEvent
import io.github.raghavsatyadev.cashbackpicker.ui.filter.OptionQuery
import io.github.raghavsatyadev.cashbackpicker.ui.home.CardChoice
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import io.github.raghavsatyadev.cashbackpicker.upi.UpiQr
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

@Immutable data class PendingPayment(val option: PayOption, val stage: PayStage)

/** "Was this Grocery?" for a logged payment to a payee whose QR has no MCC. */
@Immutable
data class CategoryAsk(val paymentId: String, val guess: Category?, val choices: List<Category>)

@Immutable
data class RecommendUiState(
  val qr: UpiQr? = null,
  /** Decides how the payment is made: scanned again in the UPI app, or handed over as a link. */
  val origin: QrOrigin = QrOrigin.CAMERA,
  val problem: ParseProblem? = null,
  val amountText: String = "",
  val recommendation: Recommendation? = null,
  /** True until the card list is downloaded: rewards can't be worked out, whatever the wallet holds. */
  val catalogMissing: Boolean = false,
  /** Why each other owned card or app lost; for the "Why not?" sheet. */
  val whyNot: List<WhyNotItem> = emptyList(),
  val pending: PendingPayment? = null,
  /** This month's standing of each wallet card, by card id. */
  val cardMeters: ImmutableMap<String, CardMeter> = persistentMapOf(),
  /** The last logged reward, on its way to its card or landed there. */
  val coinFlight: CoinFlightEvent? = null,
  val query: OptionQuery = OptionQuery(),
  /** True when the category is the user's remembered pick, not the QR's MCC. */
  val categoryFromUser: Boolean = false,
  /** How this payee was paid before this visit. */
  val lastTime: LastTime? = null,
  val ask: CategoryAsk? = null,
  val channel: SpendChannel = SpendChannel.IN_STORE,
  /** Owned cards available for one-tap "Paid by card swipe" logging from this QR screen. */
  val walletCards: ImmutableList<CardChoice> = persistentListOf(),
  /** Pre-selected card for the swipe sheet (best POS card if any, else top recommended card). */
  val defaultSwipeCardId: String? = null,
  /** Spend contexts for a multi-MCC brand when the QR has no real MCC. */
  val availableContexts: ImmutableList<MerchantContext> = persistentListOf(),
  val selectedContextId: String? = null,
  /** The plain pay button and the preferred payment app behind it. */
  val plainPay: PlainPay = PlainPay(),
) {
  val amountFixed: Boolean
    get() = qr?.amount != null

  val amount: Double?
    get() = amountText.toDoubleOrNull()?.takeIf { it > 0 }

  /** The UPI app asks for the amount when the scanned QR has none, so offer it on the clipboard. */
  val canCopyAmount: Boolean
    get() = origin != QrOrigin.LINK && !amountFixed && amount != null

  /** The same photo works in the UPI app, up to the limit UPI apps set for photos. */
  val reusePhoto: Boolean
    get() = origin == QrOrigin.PHOTO && (amount ?: 0.0) <= PHOTO_QR_LIMIT
}
