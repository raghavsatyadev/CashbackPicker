package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.RewardRule
import kotlinx.serialization.Serializable

/**
 * What the user types into the "add your own card or account" form. Text stays text so half-typed
 * numbers like "1." survive; [toCard] turns it into an ordinary [CardProduct] the engine ranks like
 * any catalogue card or account.
 */
@Serializable
data class CustomCardDraft(
  val id: String? = null,
  val kind: CardKind = CardKind.CREDIT,
  val name: String = "",
  val bank: String = "",
  val network: String = "RuPay",
  val virtualOnly: Boolean = false,
  val portrait: Boolean = false,
  val rate: String = "",
  val cap: String = "",
  val capPeriod: CapPeriod = CapPeriod.MONTH,
  val bonusRate: String = "",
  val bonusCap: String = "",
  val bonusCategories: Set<Category> = emptySet(),
  val excluded: Set<Category> = emptySet(),
  val annualFee: String = "",
) {
  private val rateValue get() = rate.toDoubleOrNull()?.takeIf { it in 0.0..100.0 }
  private val bonusValue get() = bonusRate.toDoubleOrNull()?.takeIf { it in 0.0..100.0 }

  /** A name, a bank, and (for credit cards) some way to earn; debit cards & bank accounts may have 0% base reward. */
  val canSave: Boolean
    get() =
      name.isNotBlank() &&
        bank.isNotBlank() &&
        (kind != CardKind.CREDIT ||
          (rateValue ?: 0.0) > 0.0 ||
          ((bonusValue ?: 0.0) > 0.0 && bonusCategories.isNotEmpty()))

  fun toCard(newId: String): CardProduct? {
    if (!canSave) return null
    val cardModes =
      if (virtualOnly) listOf(PayMode.CARD_ONLINE)
      else listOf(PayMode.CARD_POS, PayMode.CARD_ONLINE)
    val modes =
      when {
        kind == CardKind.BANK_ACCOUNT -> listOf(PayMode.SCAN, PayMode.HANDOFF)
        kind == CardKind.CREDIT && network.contains("RuPay", ignoreCase = true) ->
          listOf(PayMode.SCAN, PayMode.HANDOFF) + cardModes
        else -> cardModes
      }
    val rules = buildList {
      rateValue?.takeIf { it > 0.0 }?.let { add(RewardRule(ratePercent = it, modes = modes, monthlyCap = cap.positive())) }
      bonusValue?.takeIf { it > 0.0 && bonusCategories.isNotEmpty() }?.let {
        add(
          RewardRule(
            ratePercent = it,
            modes = modes,
            categories = Category.entries.filter { c -> c in bonusCategories },
            monthlyCap = bonusCap.positive(),
          )
        )
      }
    }
    val effectiveNetwork =
      if (kind == CardKind.BANK_ACCOUNT) "UPI"
      else network.trim().ifEmpty { "RuPay" }
    return CardProduct(
      id = id ?: newId,
      name = name.trim(),
      issuer = bank.trim(),
      network = effectiveNetwork,
      kind = kind,
      portrait = kind != CardKind.BANK_ACCOUNT && portrait,
      virtualOnly = kind != CardKind.BANK_ACCOUNT && virtualOnly,
      upiRules = rules,
      excluded = Category.entries.filter { it in excluded },
      annualFee = if (kind == CardKind.BANK_ACCOUNT) null else annualFee.positive(),
      capPeriod = capPeriod,
      custom = true,
    )
  }

  companion object {
    /** Categories a user can pick; OTHER is the catch-all and never named in card terms. */
    val pickable: List<Category> = Category.entries.filter { it != Category.OTHER }

    val networks: List<String> = listOf("RuPay", "Visa", "Mastercard", "Amex", "Diners Club")

    val debitNetworks: List<String> = listOf("RuPay", "RuPay Select", "Visa", "Mastercard")

    val debitTiers: List<String> =
      listOf(
        "Classic / Standard",
        "Platinum / Titanium",
        "Signature / World / Select",
        "Wealth / Burgundy / Premier",
        "Zero-Forex / Travel",
      )

    /** Major Indian card issuers & banks across all networks; named so bank alerts can match. */
    val banks: List<String> =
      listOf(
        "HDFC Bank", "State Bank of India", "SBI Card", "ICICI Bank", "Axis Bank", "HSBC",
        "American Express", "Kotak Mahindra Bank", "IDFC FIRST Bank", "YES Bank", "IndusInd Bank",
        "Bank of Baroda (BOBCARD)", "AU Small Finance Bank", "Standard Chartered", "Federal Bank",
        "RBL Bank", "OneCard", "Slice Small Finance Bank", "Unity Small Finance Bank",
        "Suryoday Small Finance Bank", "Punjab National Bank", "Union Bank of India", "Canara Bank",
        "Bank of India", "Indian Bank", "IDBI Bank", "CSB Bank", "South Indian Bank", "DBS Bank",
        "Central Bank of India", "Indian Overseas Bank", "UCO Bank", "Bank of Maharashtra",
        "Karnataka Bank", "Saraswat Bank",
      )

    /** Sentinel for "the sheet is open for a new card". */
    const val NEW = "new"

    fun from(card: CardProduct): CustomCardDraft {
      val base = card.upiRules.firstOrNull { it.categories.isEmpty() }
      val bonus = card.upiRules.firstOrNull { it.categories.isNotEmpty() }
      return CustomCardDraft(
        id = card.id,
        kind = card.kind,
        name = card.name,
        bank = card.issuer,
        network = card.network,
        virtualOnly = card.virtualOnly,
        portrait = card.portrait,
        rate = base?.ratePercent?.let(::plain).orEmpty(),
        cap = base?.monthlyCap?.let(::whole).orEmpty(),
        capPeriod = card.capPeriod,
        bonusRate = bonus?.ratePercent?.let(::plain).orEmpty(),
        bonusCap = bonus?.monthlyCap?.let(::whole).orEmpty(),
        bonusCategories = bonus?.categories.orEmpty().toSet(),
        excluded = card.excluded.toSet(),
        annualFee = card.annualFee?.let(::whole).orEmpty(),
      )
    }

    private fun String.positive(): Double? = toDoubleOrNull()?.takeIf { it > 0.0 }

    private fun whole(v: Double) = v.toLong().toString()

    private fun plain(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
  }
}
