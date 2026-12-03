package io.github.raghavsatyadev.cashbackpicker.rules

import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.track.AlertTemplates
import kotlinx.serialization.Serializable

/** Where a number came from. Unverified numbers are shown with a warning. */
@Serializable
data class Source(val url: String, val checkedOn: String, val verified: Boolean = false)

/** How the payment reaches the partner app. */
@Serializable
enum class PayMode {
  /** The user opens the partner app and scans the QR there. */
  SCAN,
  /** This app hands the payment link to the partner app. */
  HANDOFF,
}

@Serializable
data class RewardRule(
  val ratePercent: Double,
  /** Partner app ids that earn this rate; empty means any UPI app. */
  val viaApps: List<String> = emptyList(),
  val modes: List<PayMode> = PayMode.entries,
  /** Empty means every category the card doesn't exclude. */
  val categories: List<Category> = emptyList(),
  val minAmount: Double? = null,
  /** Most cashback this rule pays in a calendar month, in rupees. */
  val monthlyCap: Double? = null,
  /**
   * True when [monthlyCap] is only a floor: each window the cap rises to the cashback the card
   * earned under its other rules (Axis SUPERMONEY: 3% via super.money is capped at the other
   * cashback in the statement cycle, never below ₹100). See [Cycles.effectiveCap].
   */
  val capMatchesOtherCashback: Boolean = false,
  val note: String? = null,
  val source: Source? = null,
  /** `yyyy-MM-dd` the rate was last checked against the issuer's page. */
  val lastVerified: String? = null,
  /** Higher rates unlocked by spend in the card year, lowest first. */
  val tiers: List<RateTier> = emptyList(),
  /** True when reaching a tier tops up the whole year's spend to the new rate (Kiwi Neon). */
  val tiersRetroactive: Boolean = false,
)

/** From [fromSpend] rupees spent in the card year, the rule pays [ratePercent]. */
@Serializable
data class RateTier(val fromSpend: Double, val ratePercent: Double)

@Serializable
enum class MilestoneKind {
  /** The annual fee is reversed. */
  FEE_WAIVER,
  /** A one-off bonus worth [Milestone.valueRupees]. */
  BONUS,
}

/** Something the card gives once yearly spend reaches [spend]. */
@Serializable
data class Milestone(
  val spend: Double,
  val kind: MilestoneKind,
  val valueRupees: Double? = null,
  val note: String? = null,
)

@Serializable
data class CardProduct(
  val id: String,
  val name: String,
  val issuer: String,
  val upiRules: List<RewardRule> = emptyList(),
  val excluded: List<Category> = emptyList(),
  val source: Source? = null,
  /** Yearly fee before tax; null for lifetime free. */
  val annualFee: Double? = null,
  val milestones: List<Milestone> = emptyList(),
  /** Card art colour as `#RRGGBB`; derived from the issuer when null. */
  val artColor: String? = null,
  /** What a rule's monthly cap resets on. */
  val capPeriod: CapPeriod = CapPeriod.MONTH,
  /** Rupee value of one reward point; null for straight cashback. */
  val pointValueRupees: Double? = null,
  val pointProgramme: String? = null,
  /** Network wordmark on the card art. */
  val network: String = "RuPay",
  /** True for a card the user built in the app: its numbers are theirs, not a source's. */
  val custom: Boolean = false,
  /** [CardGroup] id when this card is one version of a product; a wallet holds one version at a time. */
  val group: String? = null,
  /** Short name of this version inside its group, e.g. "Infinity" or "Neon membership". */
  val variant: String? = null,
) {
  /** What the user actually pays a year: [annualFee] plus 18% GST. Null for lifetime free. */
  val feeWithGst: Double?
    get() = annualFee?.let { it * (1 + GST_RATE) }

  companion object {
    /** GST on Indian card fees. */
    const val GST_RATE = 0.18
  }
}

/** How a group's versions relate: pick one, or a base card with an optional paid add-on. */
@Serializable
enum class VariantKind {
  ONE_OF,
  ADD_ON,
}

/** Versions of one product shown as a single card; its cards come in catalogue order, base first. */
@Serializable
data class CardGroup(val id: String, val name: String, val kind: VariantKind = VariantKind.ONE_OF)

@Serializable
enum class CapPeriod {
  MONTH,
  STATEMENT_CYCLE,
  CARD_YEAR,
}

@Serializable
enum class Funding {
  BANK_ACCOUNT,
  RUPAY_CREDIT,
}

/** An app's own cashback, paid whatever the card. */
@Serializable
data class AppOffer(
  val funding: Funding,
  val payees: List<PayeeKind> = PayeeKind.entries,
  val ratePercent: Double,
  val modes: List<PayMode> = PayMode.entries,
  val minAmount: Double? = null,
  val monthlyCap: Double? = null,
  val note: String? = null,
  val source: Source? = null,
)

@Serializable
data class PayApp(
  val id: String,
  val name: String,
  /** Known Play Store package names. */
  val packages: List<String> = emptyList(),
  /** Lower-case words that match the app's launcher label, for apps whose package is unknown. */
  val matchNames: List<String> = emptyList(),
  val acceptsRupayCredit: Boolean = true,
  val offers: List<AppOffer> = emptyList(),
)

@Serializable
data class Catalog(
  val version: Int,
  val updatedOn: String,
  val cards: List<CardProduct>,
  val apps: List<PayApp>,
  /** Bank alert senders, shipped with the catalogue so new sender IDs need no app update. */
  val alertTemplates: AlertTemplates? = null,
  val groups: List<CardGroup> = emptyList(),
) {
  fun card(id: String): CardProduct? = cards.firstOrNull { it.id == id }

  fun app(id: String): PayApp? = apps.firstOrNull { it.id == id }

  fun group(id: String?): CardGroup? = id?.let { g -> groups.firstOrNull { it.id == g } }

  /** The card's versions in catalogue order; just the card when it has none. */
  fun variantsOf(card: CardProduct): List<CardProduct> =
    card.group?.let { g -> cards.filter { it.group == g } }?.takeIf { it.isNotEmpty() } ?: listOf(card)

  /** This catalogue plus the user's own cards; a catalogue id always wins over a custom one. */
  fun withCustom(custom: List<CardProduct>): Catalog =
    if (custom.isEmpty()) this
    else copy(cards = cards + custom.filter { c -> cards.none { it.id == c.id } })
}
