package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.rules.SpendChannel
import io.github.raghavsatyadev.cashbackpicker.ui.filter.OptionQuery
import io.github.raghavsatyadev.cashbackpicker.upi.PaymentResult

sealed interface RecommendEvent {
  data class InstalledApps(val apps: List<InstalledApp>) : RecommendEvent

  data class AmountChanged(val text: String) : RecommendEvent

  data class SetKind(val kind: PayeeKind, val noCredit: Boolean = false) : RecommendEvent

  data class Pay(val option: PayOption) : RecommendEvent

  /** Pays in the preferred app with no reward. */
  data object PayPlain : RecommendEvent

  /**
   * Remembers the preferred payment app and, with [payNow], opens it: for [option] when that one
   * works in any app, else as a plain payment.
   */
  data class PickPayApp(val packageName: String, val payNow: Boolean, val option: PayOption? = null) : RecommendEvent

  /** Opens the app of the payment in progress, so the user can finish inside it. */
  data object OpenPayApp : RecommendEvent

  data class Copy(val item: CopyItem) : RecommendEvent

  data class Returned(val result: PaymentResult) : RecommendEvent

  data object ConfirmPaid : RecommendEvent

  data object NotPaid : RecommendEvent

  data object SimulateSuccess : RecommendEvent

  /** The logged reward reached its card (or had nowhere to fly). */
  data class CoinFlightLanded(val id: Long) : RecommendEvent

  data class Query(val query: OptionQuery) : RecommendEvent

  data class Preset(val amount: Double) : RecommendEvent

  data class PickCategory(val category: Category) : RecommendEvent

  data class PickContext(val contextId: String) : RecommendEvent

  data object DismissAsk : RecommendEvent

  data class SetChannel(val channel: SpendChannel) : RecommendEvent

  /** User scanned a QR but chose to swipe any owned card at POS: log directly with QR details. */
  data class LogCardSwipe(val cardId: String, val amount: Double) : RecommendEvent
}

/** What the user can take along to the UPI app. */
enum class CopyItem {
  AMOUNT,
  UPI_ID,
}

sealed interface RecommendEffect {
  /** [text] goes to the clipboard and nowhere else: not into a message or a log. */
  data class Copy(val item: CopyItem, val text: String) : RecommendEffect

  data class OpenPayment(val uri: String, val packageName: String?) : RecommendEffect

  data class OpenApp(
    val packageName: String,
    val scannerDeepLinks: List<String> = emptyList(),
    val scannerActivities: List<String> = emptyList(),
  ) : RecommendEffect

  /** The store page of an app this phone doesn't have. */
  data class OpenStore(val url: String) : RecommendEffect

  /** Logged with nothing earned: said quietly, with no coin. */
  data object SavedNoReward : RecommendEffect

  /** The payment couldn't be written, and there is no pay panel to bring back. */
  data object SaveFailed : RecommendEffect
}
