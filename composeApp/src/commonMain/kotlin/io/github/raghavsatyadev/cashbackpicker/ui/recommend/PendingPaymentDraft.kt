package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.appJson
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.rules.SpendChannel
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import kotlinx.serialization.Serializable

/** Minimal state saved across process death while a UPI/card payment is in progress. */
@Serializable
internal data class PendingPaymentDraft(
  val raw: String,
  val amountText: String,
  val optionKey: String,
  val plainAppPackage: String? = null,
  val channel: SpendChannel = SpendChannel.IN_STORE,
  val stage: PayStage,
  val savedAtEpochMs: Long = 0,
  /** Null in drafts from before origins were kept. */
  val origin: QrOrigin? = null,
) {
  /** Where the question picks up: whatever the app answered died with the process. */
  val restoredStage: PayStage
    get() = if (stage == PayStage.WAITING || stage == PayStage.NO_ANSWER) PayStage.NO_ANSWER else PayStage.ASK
}

internal class PendingPaymentDraftStore(private val settings: Settings) {
  /**
   * The draft for [raw], unless it is too old: a shop's QR never changes, so a later visit is a new
   * payment. The same code scanned and pasted are two different ways to pay.
   */
  fun load(raw: String, origin: QrOrigin, nowMs: Long): PendingPaymentDraft? {
    val text = settings.getStringOrNull(KEY) ?: return null
    val draft = runCatching { appJson.decodeFromString(PendingPaymentDraft.serializer(), text) }.getOrNull()
    if (draft == null || nowMs - draft.savedAtEpochMs !in 0..MAX_AGE_MS) {
      clear()
      return null
    }
    return draft.takeIf { it.raw == raw && (it.origin ?: origin).payMode == origin.payMode }
  }

  fun save(draft: PendingPaymentDraft) {
    runCatching { settings.putString(KEY, appJson.encodeToString(PendingPaymentDraft.serializer(), draft)) }
  }

  fun clear() {
    settings.remove(KEY)
  }

  fun resolveOption(draft: PendingPaymentDraft, derived: RecommendDerived, catalog: Catalog?, origin: QrOrigin): PayOption? {
    if (draft.optionKey == PLAIN_KEY) {
      val app = derived.plainPay.apps.firstOrNull { it.packageName == draft.plainAppPackage } ?: derived.plainPay.app
      return PlainPay.option(app, catalog, origin.payMode)
    }
    return derived.rec.options.firstOrNull { it.key == draft.optionKey }
  }

  private companion object {
    const val KEY = "recommend.pending.v1"
    const val MAX_AGE_MS = 30L * 60 * 1000
  }
}
