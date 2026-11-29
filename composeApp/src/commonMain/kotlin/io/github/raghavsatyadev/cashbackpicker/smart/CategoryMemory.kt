package io.github.raghavsatyadev.cashbackpicker.smart

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MccCategories

/** The category the engine uses, and whether it came from the user rather than the QR's MCC. */
@Immutable
data class CategoryPick(val category: Category?, val fromUser: Boolean)

/**
 * Per-payee category learning. Banks pay on the MCC, so a real MCC always wins; the user's pick
 * only fills in for QRs with no MCC (most small-shop and P2M QRs).
 */
object CategoryMemory {
  /** Asked first when nothing better is known: the categories card terms care about most. */
  private val COMMON =
    listOf(Category.GROCERY, Category.DINING, Category.FUEL, Category.SHOPPING, Category.HEALTH, Category.UTILITIES, Category.TRAVEL, Category.OTHER)

  private val NAME_WORDS: Map<String, Category> =
    mapOf(
      "kirana" to Category.GROCERY,
      "mart" to Category.GROCERY,
      "supermarket" to Category.GROCERY,
      "grocery" to Category.GROCERY,
      "provision" to Category.GROCERY,
      "provisions" to Category.GROCERY,
      "dairy" to Category.GROCERY,
      "vegetables" to Category.GROCERY,
      "restaurant" to Category.DINING,
      "cafe" to Category.DINING,
      "hotel" to Category.DINING,
      "dhaba" to Category.DINING,
      "bakery" to Category.DINING,
      "sweets" to Category.DINING,
      "foods" to Category.DINING,
      "tea" to Category.DINING,
      "medical" to Category.HEALTH,
      "pharmacy" to Category.HEALTH,
      "chemist" to Category.HEALTH,
      "clinic" to Category.HEALTH,
      "hospital" to Category.HEALTH,
      "petroleum" to Category.FUEL,
      "fuels" to Category.FUEL,
      "petrol" to Category.FUEL,
      "electronics" to Category.ELECTRONICS,
      "mobiles" to Category.ELECTRONICS,
      "jewellers" to Category.JEWELLERY,
      "jewellery" to Category.JEWELLERY,
    )

  fun key(vpa: String): String = vpa.trim().lowercase()

  /** MCC first, then the user's remembered pick for this VPA. */
  fun effective(mcc: String?, vpa: String, wallet: Wallet): CategoryPick {
    MccCategories.of(mcc)?.let { return CategoryPick(it, fromUser = false) }
    val k = key(vpa)
    val user = if (k.isEmpty()) null else wallet.categoryOverrides[k]
    return CategoryPick(user, fromUser = user != null)
  }

  /** Best guess to ask "Was this X?" about: what this payee was tagged before, else a word in its name. */
  fun guess(vpa: String, payeeName: String?, payments: List<LoggedPayment>): Category? {
    val k = key(vpa)
    if (k.isNotEmpty()) {
      payments
        .filter { it.category != null && key(it.payeeVpa) == k }
        .groupingBy { it.category!! }
        .eachCount()
        .maxWithOrNull(compareBy<Map.Entry<Category, Int>> { it.value }.thenBy { -it.key.ordinal })
        ?.let { return it.key }
    }
    val words = payeeName?.lowercase()?.split(Regex("[^a-z]+")).orEmpty()
    return words.firstNotNullOfOrNull { NAME_WORDS[it] }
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
