package io.github.raghavsatyadev.cashbackpicker.data

import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import kotlinx.serialization.Serializable

@Serializable
data class OwnedCard(
  val cardId: String,
  /** The user's own rate, used when no catalog rule matches. */
  val userRatePercent: Double? = null,
  /** Month (1-12) the card year or membership starts: the card's anniversary or membership date. Null is January. */
  val yearStartMonth: Int? = null,
  /** Day of month (1-31) the card year or membership starts (e.g. Kiwi Neon purchase date). Null is the 1st. */
  val yearStartDay: Int? = null,
  /** Spent on this card this card year outside CashbackPicker, as the user entered it. */
  val spentElsewhere: Double? = null,
  /** `yyyy-MM-dd` (or legacy `yyyy-MM`) card-year start that [spentElsewhere] belongs to; a stale figure is ignored. */
  val spentElsewhereYear: String? = null,
  /** Day of month (1-28) the statement is generated; null means calendar months. */
  val statementDay: Int? = null,
  /** Day of month (1-28) the bill is due, for reminders. */
  val dueDay: Int? = null,
  /** Date of the statement that filled in [statementDay] or [dueDay]. Null once the user typed the day; then statements leave it alone. */
  val statementDayFrom: Long? = null,
  val dueDayFrom: Long? = null,
  /** Credit limit in rupees, as the user entered it. Needed for caps set as a share of the limit (Kiwi 1%). */
  val creditLimit: Double? = null,
  /** The user's own rupee value per reward point, over the catalogue's. */
  val pointValueOverride: Double? = null,
  /** The user's card is lifetime free: its annual fee counts as nil everywhere (see `Fees`). */
  val lifetimeFree: Boolean = false,
  val nickname: String? = null,
  /** Last four digits printed on the card, only to match bank alerts. The full number is only ever in [CardVault]. */
  val last4: String? = null,
  /** Additional last four digits for multi-variant cards (e.g. ICICI Sapphiro Mastercard + Amex). */
  val extraLast4s: List<String> = emptyList(),
  /**
   * Bank code ([io.github.raghavsatyadev.cashbackpicker.track.SenderRule.bank]) of the alert that
   * taught [last4]. Bank + last four is the key: two banks can print the same four digits.
   */
  val alertBank: String? = null,
  /** Other versions of this card the user switched from; their logged spend still counts this card year. */
  val formerIds: List<String> = emptyList(),
  /** Networks the user holds on a card that offers a choice; empty means the catalogue default. */
  val selectedNetworks: List<String> = emptyList(),
) {
  /** Every last-four digit set known for this card (primary [last4] plus any [extraLast4s]). */
  val allLast4s: List<String>
    get() = buildList {
      last4?.takeIf { it.isNotBlank() }?.let(::add)
      for (digits in extraLast4s) {
        if (digits.isNotBlank() && digits !in this) add(digits)
      }
    }

  /** Compact display of all known last-four digits, e.g. `"8001"` or `"8001 / 8002"`. */
  val displayLast4: String?
    get() = allLast4s.takeIf { it.isNotEmpty() }?.joinToString(" / ")

  fun hasLast4(digits: String): Boolean = digits == last4 || digits in extraLast4s

  /** Returns a copy with [digits] removed, promoting the next known last-four if primary was removed. */
  fun withoutLast4(digits: String): OwnedCard {
    val remaining = allLast4s.filterNot { it == digits }
    return copy(
      last4 = remaining.firstOrNull(),
      extraLast4s = remaining.drop(1),
      alertBank = if (remaining.isEmpty()) null else alertBank,
    )
  }
}

@Serializable
data class OwnedApp(
  val appId: String,
  /** Cashback this app pays on bank-account UPI, as the user sees it. */
  val bankRatePercent: Double? = null,
  /** True when that cashback also applies to payments to people. */
  val peopleToo: Boolean = false,
)

@Serializable
data class Wallet(
  val cards: List<OwnedCard> = emptyList(),
  val apps: List<OwnedApp> = emptyList(),
  /** Shop/person corrections the user made, keyed by lower-case VPA. */
  val payeeOverrides: Map<String, PayeeKind> = emptyMap(),
  /** Shops the user said don't take credit cards on UPI, by lower-case VPA. */
  val noCreditPayees: Set<String> = emptySet(),
  /** Category the user picked for a payee whose QR has no MCC, keyed by lower-case VPA. */
  val categoryOverrides: Map<String, Category> = emptyMap(),
  /** Spend context id the user picked for a multi-MCC payee whose QR has no MCC, keyed by lower-case VPA. */
  val contextOverrides: Map<String, String> = emptyMap(),
  /** Cards the user built because the catalogue doesn't list them; ids start with `custom_`. */
  val customCards: List<CardProduct> = emptyList(),
) {
  fun ownsCard(id: String) = cards.any { it.cardId == id }

  fun ownsApp(id: String) = apps.any { it.appId == id }
}

/** Where a logged payment came from. */
@Serializable
enum class PaymentSource {
  /** Paid through a hand-off or scan this app started. */
  IN_APP,
  /** "Paid elsewhere" quick-add. */
  MANUAL,
  SMS,
  NOTIFICATION,
  EMAIL,
}

/**
 * One payment that went through. Rows from bank alerts often lack a VPA or mode, so every field
 * past [amount] has a default; old JSON (v0) still decodes.
 */
@Serializable
data class LoggedPayment(
  val id: String,
  val atEpochMs: Long,
  /** `yyyy-MM` in India time. */
  val month: String,
  val payeeVpa: String = "",
  val payeeName: String? = null,
  val amount: Double,
  val earned: Double = 0.0,
  val funding: Funding = Funding.RUPAY_CREDIT,
  val cardId: String? = null,
  val appId: String? = null,
  val mode: PayMode = PayMode.HANDOFF,
  /** Rule the reward counted against, for monthly caps. */
  val capKey: String? = null,
  val txnId: String? = null,
  val source: PaymentSource = PaymentSource.IN_APP,
  /** The user's correction of the payee's category. */
  val category: Category? = null,
  /** Merchant category code (4 digits) from the QR's `mc`, when the payee sent one. Null for old rows. */
  val mcc: String? = null,
  /** What the top-ranked option would have earned, for "missed" insights. */
  val bestOptionReward: Double? = null,
  /** True when the user paid with the top-ranked option. */
  val tookBest: Boolean? = null,
  /** Key that ties the same payment seen by SMS, notification and email together. */
  val dedupeKey: String? = null,
  /** Spend context id chosen for a multi-MCC brand when QR had no MCC (e.g. `wallet_load`). */
  val spendContextId: String? = null,
  /** How much of [amount] the shop gave back. [amount] stays what was paid. */
  val refunded: Double = 0.0,
  /** Catalogue app that would have earned more but wasn't on the phone when this was paid. */
  val missingAppId: String? = null,
  /** What [missingAppId] would have earned in total. */
  val missingAppReward: Double? = null,
) {
  /** Extra cashback [missingAppId] would have brought over what this payment earned; null when none. */
  val missingAppExtra: Double?
    get() = missingAppReward?.minus(earned)?.takeIf { missingAppId != null && it >= 0.01 }

  /** What the payment really cost, so what counts as spend. */
  val netAmount: Double
    get() = (amount - refunded).coerceAtLeast(0.0)

  val isFullyRefunded: Boolean
    get() = refunded > 0.0 && netAmount < 0.005

  /** This payment with [total] refunded and its cashback reduced by the same share. */
  fun withRefund(total: Double): LoggedPayment {
    val next = copy(refunded = total)
    val share = if (netAmount > 0.0) next.netAmount / netAmount else 0.0
    return next.copy(
      earned = earned * share,
      bestOptionReward = bestOptionReward?.times(share),
      missingAppReward = missingAppReward?.times(share),
    )
  }
}
