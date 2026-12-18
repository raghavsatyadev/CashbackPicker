package io.github.raghavsatyadev.cashbackpicker.smart

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MccCategories
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantClassifier
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantContext
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantEntry
import io.github.raghavsatyadev.cashbackpicker.merchant.SpendPurpose

/** The category/MCC/context the engine uses, and whether it came from the user rather than the QR's MCC. */
@Immutable
data class CategoryPick(
  val category: Category?,
  val fromUser: Boolean,
  val merchantId: String? = null,
  /** Real QR MCC when present, otherwise the chosen/default context's likely MCC. */
  val mcc: String? = null,
  val spendContextId: String? = null,
  val spendPurpose: SpendPurpose? = null,
  /** Non-empty only when QR has no real MCC and the brand has multiple spend contexts. */
  val availableContexts: List<MerchantContext> = emptyList(),
)

/**
 * Per-payee category & spend-context learning. Banks pay on the MCC, so a real MCC always wins;
 * the user's pick only fills in for QRs with no MCC (most small-shop and P2M QRs).
 */
object CategoryMemory {
  /** Asked first when nothing better is known: the categories card terms care about most. */
  private val COMMON =
    listOf(Category.GROCERY, Category.DINING, Category.FUEL, Category.SHOPPING, Category.HEALTH, Category.UTILITIES, Category.TRAVEL, Category.OTHER)

  fun key(vpa: String): String = vpa.trim().lowercase()

  /**
   * Real QR MCC first (always wins), then remembered spend context for this VPA, then remembered
   * category for this VPA, then known brand default context (never a shop word).
   */
  fun effective(
    mcc: String?,
    vpa: String,
    wallet: Wallet,
    payeeName: String? = null,
    merchants: List<MerchantEntry> = emptyList(),
    contextIdOverride: String? = null,
  ): CategoryPick {
    val brand = MerchantClassifier.classify(payeeName, vpa, merchants)?.takeIf { it.isBrand }
    val entry = MerchantClassifier.entryById(brand?.entryId, merchants)
    MccCategories.of(mcc)?.let { qrCat ->
      return CategoryPick(
        category = qrCat,
        fromUser = false,
        merchantId = brand?.entryId,
        mcc = mcc,
        spendContextId = null,
        spendPurpose = if (MccCategories.isWalletLoad(mcc)) SpendPurpose.WALLET_LOAD else null,
        availableContexts = emptyList(),
      )
    }
    val k = key(vpa)
    val contexts = entry?.contexts.orEmpty()
    val pickedContextId = contextIdOverride ?: if (k.isEmpty()) null else wallet.contextOverrides[k]
    val pickedContext = entry?.contextById(pickedContextId)
    if (pickedContext != null) {
      return CategoryPick(
        category = pickedContext.category,
        fromUser = true,
        merchantId = brand?.entryId,
        mcc = pickedContext.mcc,
        spendContextId = pickedContext.id,
        spendPurpose = pickedContext.purpose,
        availableContexts = contexts,
      )
    }
    val user = if (k.isEmpty()) null else wallet.categoryOverrides[k]
    if (user != null) {
      return CategoryPick(
        category = user,
        fromUser = true,
        merchantId = brand?.entryId,
        mcc = null,
        spendContextId = null,
        spendPurpose = null,
        availableContexts = contexts,
      )
    }
    val defCtx = entry?.defaultContext()
    return CategoryPick(
      category = defCtx?.category ?: brand?.category,
      fromUser = false,
      merchantId = brand?.entryId,
      mcc = defCtx?.mcc ?: brand?.mcc,
      spendContextId = defCtx?.id,
      spendPurpose = defCtx?.purpose ?: if (brand != null) SpendPurpose.DIRECT else null,
      availableContexts = contexts,
    )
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
    if (k.isEmpty() || MccCategories.of(mcc) != null || k in wallet.categoryOverrides || k in wallet.contextOverrides) return null
    val last = payments.filter { key(it.payeeVpa) == k }.maxByOrNull { it.atEpochMs } ?: return null
    return last.takeIf { it.category == null && it.spendContextId == null }
  }
}
