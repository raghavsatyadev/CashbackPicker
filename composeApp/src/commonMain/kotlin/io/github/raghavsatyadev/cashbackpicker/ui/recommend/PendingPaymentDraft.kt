package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.appJson
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.rules.SpendChannel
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
)

internal class PendingPaymentDraftStore(private val settings: Settings) {
  /** The draft for [raw], unless it is too old: a shop's QR never changes, so a later visit is a new payment. */
  fun load(raw: String, nowMs: Long): PendingPaymentDraft? {
    val text = settings.getStringOrNull(KEY) ?: return null
    val draft = runCatching { appJson.decodeFromString(PendingPaymentDraft.serializer(), text) }.getOrNull()
    if (draft == null || nowMs - draft.savedAtEpochMs !in 0..MAX_AGE_MS) {
      clear()
      return null
    }
    return draft.takeIf { it.raw == raw }
  }

  fun save(draft: PendingPaymentDraft) {
    runCatching { settings.putString(KEY, appJson.encodeToString(PendingPaymentDraft.serializer(), draft)) }
  }

  fun clear() {
    settings.remove(KEY)
  }

  fun resolveOption(draft: PendingPaymentDraft, derived: RecommendDerived, catalog: Catalog?): PayOption? {
    if (draft.optionKey == "plain") {
      val app = derived.plainPay.apps.firstOrNull { it.packageName == draft.plainAppPackage } ?: derived.plainPay.app
      return PlainPay.option(app, catalog)
    }
    return derived.rec.options.firstOrNull { it.key == draft.optionKey }
  }

  private companion object {
    const val KEY = "recommend.pending.v1"
    const val MAX_AGE_MS = 30L * 60 * 1000
  }
}
