package io.github.raghavsatyadev.cashbackpicker.smart

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MccCategories
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantClassifier
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantEntry

/** The category the engine uses, and whether it came from the user rather than the QR's MCC. */
@Immutable
data class CategoryPick(val category: Category?, val fromUser: Boolean, val merchantId: String? = null)

/**
 * Per-payee category learning. Banks pay on the MCC, so a real MCC always wins; the user's pick
 * only fills in for QRs with no MCC (most small-shop and P2M QRs).
 */
object CategoryMemory {
  /** Asked first when nothing better is known: the categories card terms care about most. */
  private val COMMON =
    listOf(Category.GROCERY, Category.DINING, Category.FUEL, Category.SHOPPING, Category.HEALTH, Category.UTILITIES, Category.TRAVEL, Category.OTHER)

  fun key(vpa: String): String = vpa.trim().lowercase()

  /** The catalogue id of a known brand (SURE or LIKELY hit), whatever the category turns out to be. */
  fun brandId(payeeName: String?, vpa: String?, merchants: List<MerchantEntry>): String? =
    MerchantClassifier.classify(payeeName, vpa, merchants)?.takeIf { it.isBrand }?.entryId

  /** MCC first, then the user's remembered pick for this VPA, then a known brand (never a shop word). */
  fun effective(
    mcc: String?,
    vpa: String,
    wallet: Wallet,
    payeeName: String? = null,
    merchants: List<MerchantEntry> = emptyList(),
  ): CategoryPick {
    val brand = MerchantClassifier.classify(payeeName, vpa, merchants)?.takeIf { it.isBrand }
    MccCategories.of(mcc)?.let { return CategoryPick(it, fromUser = false, merchantId = brand?.entryId) }
    val k = key(vpa)
    val user = if (k.isEmpty()) null else wallet.categoryOverrides[k]
    if (user != null) return CategoryPick(user, fromUser = true, merchantId = brand?.entryId)
    return CategoryPick(brand?.category, fromUser = false, merchantId = brand?.entryId)
  }

  /** Best guess to ask "Was this X?" about: what this payee was tagged before, else the classifier's. */
  fun guess(
    vpa: String,
    payeeName: String?,
    payments: List<LoggedPayment>,
    merchants: List<MerchantEntry> = emptyList(),
  ): Category? {
    val k = key(vpa)
    if (k.isNotEmpty()) {
      payments
        .filter { it.category != null && key(it.payeeVpa) == k }
        .groupingBy { it.category!! }
        .eachCount()
        .maxWithOrNull(compareBy<Map.Entry<Category, Int>> { it.value }.thenBy { -it.key.ordinal })
        ?.let { return it.key }
    }
    return MerchantClassifier.classify(payeeName, vpa, merchants)?.category
  }

  /** Chips for the correction row: the guess first, then the common categories, no repeats. */
  fun choices(guess: Category?, limit: Int = 6): List<Category> = (listOfNotNull(guess) + COMMON).distinct().take(limit)

  /**
   * The logged payment to ask about for this payee: its newest one, while it has no category, the
   * QR has no MCC and the user hasn't picked one for the VPA yet. Blank VPAs (bank-alert rows) never match.
   */
  fun paymentToAsk(vpa: String, mcc: String?, wallet: Wallet, payments: List<LoggedPayment>): LoggedPayment? {
    val k = key(vpa)
    if (k.isEmpty() || MccCategories.of(mcc) != null || k in wallet.categoryOverrides) return null
    val last = payments.filter { key(it.payeeVpa) == k }.maxByOrNull { it.atEpochMs } ?: return null
    return last.takeIf { it.category == null }
  }
}
