package io.github.raghavsatyadev.cashbackpicker.rules

import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiCatalogBundle
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MccCategories
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantEntry
import io.github.raghavsatyadev.cashbackpicker.merchant.SpendPurpose
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.track.AlertTemplates
import kotlinx.serialization.Serializable

/** Where a number came from. Unverified numbers are shown with a warning. */
@Serializable
data class Source(val url: String, val checkedOn: String, val verified: Boolean = false)

/** How the payment reaches the partner app or merchant terminal. */
@Serializable
enum class PayMode {
  /** The user opens the partner app and scans the QR there. */
  SCAN,
  /** This app hands the payment link to the partner app. */
  HANDOFF,
  /** Direct card payment valid both at physical POS (tap/swipe) and online checkout. */
  CARD,
  /** Online-only card checkout (website or app; does not apply to physical POS swipe/tap). */
  CARD_ONLINE,
  /** Physical card swipe or tap at an in-store POS terminal. */
  CARD_POS;

  val isCard: Boolean
    get() = this == CARD || this == CARD_ONLINE || this == CARD_POS

  val isUpi: Boolean
    get() = this == SCAN || this == HANDOFF
}

/** Whether the user is paying at a physical counter/QR or checking out online. */
@Serializable
enum class SpendChannel {
  IN_STORE,
  ONLINE,
}

/** Visual surface treatment for drawn card faces, matched to each real card's industrial design. */
@Serializable
enum class CardMotif {
  CLASSIC,
  PRISM,
  METAL,
  SPLIT,
}

/** What kind of wallet instrument a [CardProduct] represents. */
@Serializable
enum class CardKind {
  CREDIT,
  DEBIT,
  BANK_ACCOUNT,
}

@Serializable
data class RewardRule(
  val ratePercent: Double,
  /** Partner app ids that earn this rate; empty means any UPI app (or any merchant for [PayMode.CARD]). */
  val viaApps: List<String> = emptyList(),
  val modes: List<PayMode> = UPI_MODES,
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
  /**
   * Dynamic cap as a multiple of the card's base cashback earned on non-dynamic rules in the same
   * window (Airtel Axis: 25% Airtel bills capped at 2.0× base cashback; 10% utilities at 1.0×).
   */
  val capMultiplierOfOtherCashback: Double? = null,
  val note: String? = null,
  val source: Source? = null,
  /** `yyyy-MM-dd` the rate was last checked against the issuer's page. */
  val lastVerified: String? = null,
  /** Higher rates unlocked by spend in the card year, lowest first. */
  val tiers: List<RateTier> = emptyList(),
  /** True when reaching a tier tops up the whole year's spend to the new rate (Kiwi Neon). */
  val tiersRetroactive: Boolean = false,
  /**
   * Cashback accrues per full block of this many rupees: ₹X earns floor(X / block) blocks (Kiwi
   * per ₹100, SimplySAVE per ₹150). Null pays on every rupee.
   */
  val blockRupees: Double? = null,
  /**
   * MCCs (4 digits) this rule applies to when the payee's MCC is known. An unknown MCC falls back to
   * [categories], so keep those set as well.
   */
  val mccs: List<String> = emptyList(),
  /**
   * Catalogue `MerchantEntry.id`s for partner-only rates. When non-empty, this replaces the
   * [categories] and [mccs] check. Keep [categories] set for older builds, which ignore this field.
   */
  val merchantIds: List<String> = emptyList(),
  /** Catalogue `MerchantEntry.id`s that never earn this rule, whatever their MCC (HSBC's 10% skips Amazon). */
  val excludedMerchantIds: List<String> = emptyList(),
  /** Card networks this rate is paid on (case-insensitive); empty means any network of the card. */
  val networks: List<String> = emptyList(),
  /**
   * Rules of one card that share a capGroup draw on one cap budget, e.g. Tata Neu's UPI NeuCoins
   * capped at 500 a month across both rules. The id must not contain `#`.
   */
  val capGroup: String? = null,
  /** Monthly cap as a percent of the card's credit limit (Kiwi 1%). Used only when the user has entered a limit. */
  val monthlyCapPercentOfLimit: Double? = null,
) {
  /**
   * Whether this rule covers a shop paid to [mcc] in [category]. A [merchantIds] rule matches on the
   * payee's brand, except wallet reloads (which are skipped unless the rule explicitly covers
   * [Category.FINANCIAL] or that MCC) and non-direct contexts outside [categories].
   */
  fun appliesTo(
    mcc: String?,
    category: Category?,
    merchantId: String? = null,
    spendPurpose: SpendPurpose? = null,
  ): Boolean {
    if (merchantId != null && merchantId in excludedMerchantIds) return false
    val isWalletLoad = spendPurpose == SpendPurpose.WALLET_LOAD || MccCategories.isWalletLoad(mcc)
    return when {
      merchantIds.isNotEmpty() -> {
        if (merchantId == null || merchantId !in merchantIds) return false
        when {
          isWalletLoad -> Category.FINANCIAL in categories || (mcc != null && mcc in mccs)
          mccs.isNotEmpty() && mcc != null -> mcc in mccs
          category != null && categories.isNotEmpty() && spendPurpose != null && spendPurpose != SpendPurpose.DIRECT ->
            category in categories
          else -> true
        }
      }
      mccs.isNotEmpty() && mcc != null -> mcc in mccs
      else -> categories.isEmpty() || category in categories
    }
  }

  /** Whether a card running on [activeNetworks] earns this rule. */
  fun appliesToNetworks(activeNetworks: List<String>): Boolean =
    networks.isEmpty() || activeNetworks.any { a -> networks.any { it.equals(a, ignoreCase = true) } }

  /** Whether this rule applies to [mode], treating [PayMode.CARD] as both POS and online card spend. */
  fun matchesMode(mode: PayMode, virtualOnly: Boolean = false): Boolean =
    when (mode) {
      PayMode.SCAN, PayMode.HANDOFF -> mode in modes
      PayMode.CARD -> modes.any { it.isCard }
      PayMode.CARD_ONLINE -> PayMode.CARD_ONLINE in modes || PayMode.CARD in modes
      PayMode.CARD_POS -> !virtualOnly && (PayMode.CARD_POS in modes || PayMode.CARD in modes)
    }

  companion object {
    val UPI_MODES: List<PayMode> = listOf(PayMode.SCAN, PayMode.HANDOFF)
  }
}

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
  /** Merchant codes (4 digits) that earn nothing here. Checked only when the payee's MCC is known. */
  val excludedMccs: List<String> = emptyList(),
  /**
   * Categories excluded only when the payee's MCC is unknown, because the app can't tell which shops
   * in the category are excluded. With a known MCC, [excludedMccs] decides instead.
   */
  val excludedWhenMccUnknown: List<Category> = emptyList(),
  val source: Source? = null,
  /** Yearly fee before tax; null for lifetime free. */
  val annualFee: Double? = null,
  val milestones: List<Milestone> = emptyList(),
  /** Card art colour as `#RRGGBB`; derived from the issuer when null. */
  val artColor: String? = null,
  /** Optional secondary gradient stop `#RRGGBB` for dual-tone card faces (e.g. HSBC Live+). */
  val artAccentColor: String? = null,
  /** Surface motif for drawn card faces (prism facets, brushed metal, diagonal split, or guilloché). */
  val artMotif: CardMotif = CardMotif.CLASSIC,
  /** What a rule's monthly cap resets on. */
  val capPeriod: CapPeriod = CapPeriod.MONTH,
  /** Rupee value of one reward point; null for straight cashback. */
  val pointValueRupees: Double? = null,
  val pointProgramme: String? = null,
  /** Network wordmark on the card art (or "UPI / IMPS" for a bank account). */
  val network: String = "RuPay",
  /** Networks the issuer lets the holder choose from; empty means [network] is fixed. */
  val availableNetworks: List<String> = emptyList(),
  /** How many of [availableNetworks] one holder can have at once (2 for dual-network cards). */
  val maxNetworks: Int = 1,
  /** Instrument type: credit card, debit card, or bank account. */
  val kind: CardKind = CardKind.CREDIT,
  /** True when the real card face is printed vertically (portrait 53.98 × 85.6 mm). */
  val portrait: Boolean = false,
  /** True for online-only / virtual-only cards issued with no physical plastic or metal card. */
  val virtualOnly: Boolean = false,
  /** Co-brand or fintech partner (e.g. "Kiwi", "Jupiter", "Swiggy", "Tata Neu", "Amazon Pay"). */
  val provider: String? = null,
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

  /**
   * The networks [owned]'s card runs on: the user's picks, else the catalogue default in [network].
   * A card with no choice always returns its [network].
   */
  fun effectiveNetworks(owned: OwnedCard?): List<String> {
    if (availableNetworks.isEmpty()) return listOf(network)
    val picked =
      owned
        ?.selectedNetworks
        ?.mapNotNull { sel -> availableNetworks.firstOrNull { it.equals(sel, ignoreCase = true) } }
        ?.distinct()
        ?.take(maxNetworks)
        ?.takeIf { it.isNotEmpty() }
    if (picked != null) return picked
    val defaults =
      network
        .split(Regex("[+/]"))
        .map { it.trim() }
        .mapNotNull { def -> availableNetworks.firstOrNull { it.equals(def, ignoreCase = true) } }
        .distinct()
        .take(maxNetworks)
    return defaults.ifEmpty { availableNetworks.take(1) }
  }

  /** The network wordmark for [owned]'s card face, e.g. "Mastercard + Amex". */
  fun displayNetwork(owned: OwnedCard?): String = effectiveNetworks(owned).joinToString(" + ")

  /** True when [owned]'s card or account can pay a UPI QR; a credit card strictly requires RuPay. */
  fun supportsUpiFor(owned: OwnedCard?): Boolean =
    kind == CardKind.BANK_ACCOUNT ||
      (kind == CardKind.CREDIT && effectiveNetworks(owned).any { it.contains("RuPay", ignoreCase = true) })

  /** [supportsUpiFor] with the catalogue's default networks. */
  val supportsUpi: Boolean
    get() = supportsUpiFor(null)

  val funding: Funding
    get() = if (kind == CardKind.CREDIT) Funding.RUPAY_CREDIT else Funding.BANK_ACCOUNT

  /** True when this card earns nothing at a shop in [category] paid to [mcc] (4 digits, or null if unknown). */
  fun excludesShop(category: Category?, mcc: String?): Boolean =
    (category != null && category in excluded) ||
      (mcc != null && mcc in excludedMccs) ||
      (mcc == null && category != null && category in excludedWhenMccUnknown)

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
  QUARTER,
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
  val modes: List<PayMode> = RewardRule.UPI_MODES,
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
  /** Server-driven scanner deep links tried first when opening the app to scan. */
  val scannerDeepLinks: List<String> = emptyList(),
  /** Server-driven exported scanner activity class names tried second before launcher fallback. */
  val scannerActivities: List<String> = emptyList(),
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
  /** Signed, bounded A2UI templates for card faces and detail sections (optional). */
  val a2ui: A2uiCatalogBundle? = null,
  /** Brand payees, laid over the built-in [io.github.raghavsatyadev.cashbackpicker.merchant.MerchantSeeds]. */
  val merchants: List<MerchantEntry> = emptyList(),
  /** Content version of [a2ui] (not its schema version); it moves apart from [version]. */
  val a2uiVersion: Int = 0,
  /** Card offers, voucher nudges and point values shown in the merchant lookup. */
  val tips: CatalogTips = CatalogTips(),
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
