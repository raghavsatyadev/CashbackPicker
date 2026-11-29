package io.github.raghavsatyadev.cashbackpicker.smart

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Funding

/** How the user paid this payee last time, for "Last time: Axis via super.money, ₹12 back". */
@Immutable
data class LastTime(
  /** Card name, or null for a bank-account payment. */
  val cardName: String?,
  val appName: String?,
  val earned: Double,
  val amount: Double,
  val atEpochMs: Long,
  val funding: Funding,
)

object MerchantMemory {
  /** The newest logged payment to [vpa] (case-insensitive); null for a blank VPA or a first visit. */
  fun last(vpa: String, payments: List<LoggedPayment>, catalog: Catalog): LastTime? {
    val k = CategoryMemory.key(vpa)
    if (k.isEmpty()) return null
    val p = payments.filter { CategoryMemory.key(it.payeeVpa) == k }.maxByOrNull { it.atEpochMs } ?: return null
    return LastTime(
      cardName = p.cardId?.let { catalog.card(it)?.name ?: it },
      appName = p.appId?.let { catalog.app(it)?.name ?: it },
      earned = p.earned,
      amount = p.amount,
      atEpochMs = p.atEpochMs,
      funding = p.funding,
    )
  }
}
