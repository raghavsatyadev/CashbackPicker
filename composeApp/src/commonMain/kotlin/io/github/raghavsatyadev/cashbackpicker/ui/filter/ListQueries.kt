package io.github.raghavsatyadev.cashbackpicker.ui.filter

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.CardGroup
import io.github.raghavsatyadev.cashbackpicker.rules.CardGroups
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.rules.PayApp
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap

/**
 * The old one-off "Other RuPay credit card". Users now add their own cards instead, so it only
 * shows for wallets that already have it.
 */
internal const val LEGACY_OTHER_CARD = "other_rupay"

/** True when every word of [query] appears in one of [fields], ignoring case. */
internal fun matches(query: String, vararg fields: String?): Boolean {
  val words = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
  if (words.isEmpty()) return true
  val hay = fields.filterNotNull().joinToString(" ").lowercase()
  return words.all { it in hay }
}

enum class OptionSort {
  /** The engine's ranking: most rupees (or highest rate) first. */
  BEST,
  RATE,
  APP,
}

/** Search, filters and sort for the ranked ways to pay. */
@Immutable
data class OptionQuery(
  val text: String = "",
  /** Null shows both cards and bank account. */
  val funding: Funding? = null,
  val installedOnly: Boolean = false,
  val verifiedOnly: Boolean = false,
  val sort: OptionSort = OptionSort.BEST,
) {
  val isActive: Boolean
    get() = text.isNotBlank() || funding != null || installedOnly || verifiedOnly

  fun apply(options: List<PayOption>): List<PayOption> {
    val kept =
      options.filter { o ->
        matches(text, o.cardName, o.appName) &&
          (funding == null || o.funding == funding) &&
          (!installedOnly || OptionWarning.NOT_INSTALLED !in o.warnings) &&
          (!verifiedOnly || (OptionWarning.UNVERIFIED !in o.warnings && OptionWarning.USER_RATE !in o.warnings))
      }
    return when (sort) {
      OptionSort.BEST -> kept
      OptionSort.RATE -> kept.sortedByDescending { it.ratePercent }
      OptionSort.APP -> kept.sortedWith(compareBy({ it.appName?.lowercase() ?: "~" }, { it.cardName.orEmpty() }))
    }
  }
}

enum class WalletSort {
  NAME,
  RATE,
}

enum class CardFormFilter {
  PHYSICAL,
  ONLINE_ONLY,
}

/** One option inside a shopping-app filter dimension with its live matching item count. */
@Immutable
data class FacetCount<T>(val value: T, val count: Int)

/** Live faceted counts for every selectable and applied filter in [ManageWalletScreen]. */
@Immutable
data class WalletFacets(
  val totalMatching: Int = 0,
  val kinds: ImmutableMap<CardKind, Int> = persistentMapOf(),
  val forms: ImmutableMap<CardFormFilter, Int> = persistentMapOf(),
  val networks: ImmutableList<FacetCount<String>> = persistentListOf(),
  val banks: ImmutableList<FacetCount<String>> = persistentListOf(),
  val providers: ImmutableList<FacetCount<String>> = persistentListOf(),
  val verifiedCount: Int = 0,
  val upiCount: Int = 0,
  val ltfCount: Int = 0,
  val installedAppCount: Int = 0,
) {
  companion object {
    fun compute(
      catalog: Catalog,
      wallet: Wallet,
      installedIds: Set<String>,
      query: WalletQuery,
    ): WalletFacets {
      val unowned =
        catalog.cards.filter { card ->
          (card.id != LEGACY_OTHER_CARD || wallet.ownsCard(card.id)) &&
            catalog.variantsOf(card).none { wallet.ownsCard(it.id) }
        }
      val groups = catalog.groups
      fun countFor(q: WalletQuery): Int {
        val seen = HashSet<String>()
        for (c in unowned) {
          if (q.matchesCard(c, wallet, emptySet(), groups)) {
            seen.add(c.group ?: c.id)
          }
        }
        return seen.size
      }

      val allBanks = unowned.map { it.issuer }.distinct()
      val allProviders = unowned.mapNotNull { it.effectiveProvider() }.distinct()

      val kindMap =
        listOf(CardKind.CREDIT, CardKind.DEBIT)
          .associateWith { k -> countFor(query.copy(kinds = setOf(k))) }
          .toImmutableMap()
      val formMap =
        CardFormFilter.entries
          .associateWith { f -> countFor(query.copy(formFactor = f)) }
          .toImmutableMap()
      val netList =
        WalletQuery.networkOptions
          .map { n -> FacetCount(n, countFor(query.copy(networks = setOf(n)))) }
          .toImmutableList()
      val bankList =
        allBanks
          .map { b -> FacetCount(b, countFor(query.copy(banks = setOf(b)))) }
          .sortedWith(
            compareByDescending<FacetCount<String>> { it.value in query.banks }
              .thenByDescending { it.count }
              .thenBy { it.value.lowercase() }
          )
          .toImmutableList()
      val providerList =
        allProviders
          .map { p -> FacetCount(p, countFor(query.copy(providers = setOf(p)))) }
          .sortedWith(
            compareByDescending<FacetCount<String>> { it.value in query.providers }
              .thenByDescending { it.count }
              .thenBy { it.value.lowercase() }
          )
          .toImmutableList()

      return WalletFacets(
        totalMatching = countFor(query),
        kinds = kindMap,
        forms = formMap,
        networks = netList,
        banks = bankList,
        providers = providerList,
        verifiedCount = countFor(query.copy(verifiedOnly = true)),
        upiCount = countFor(query.copy(upiOnly = true)),
        ltfCount = countFor(query.copy(ltfOnly = true)),
        installedAppCount = query.copy(installedOnly = true).apps(catalog.apps, wallet, installedIds).size,
      )
    }
  }
}

/** Search, filters and sort for the wallet's cards, accounts and apps. */
@Immutable
data class WalletQuery(
  val text: String = "",
  /** Only cards and apps the user has switched on. */
  val mineOnly: Boolean = false,
  val installedOnly: Boolean = false,
  val verifiedOnly: Boolean = false,
  val upiOnly: Boolean = false,
  val ltfOnly: Boolean = false,
  val kinds: Set<CardKind> = emptySet(),
  val formFactor: CardFormFilter? = null,
  val networks: Set<String> = emptySet(),
  val banks: Set<String> = emptySet(),
  val providers: Set<String> = emptySet(),
  val sort: WalletSort = WalletSort.NAME,
) {
  /** Number of non-search filters applied. */
  val activeFilterCount: Int
    get() =
      kinds.size +
        (if (formFactor != null) 1 else 0) +
        networks.size +
        banks.size +
        providers.size +
        (if (verifiedOnly) 1 else 0) +
        (if (upiOnly) 1 else 0) +
        (if (ltfOnly) 1 else 0) +
        (if (installedOnly) 1 else 0)

  val isActive: Boolean
    get() = text.isNotBlank() || mineOnly || activeFilterCount > 0

  internal fun matchesCard(
    c: CardProduct,
    wallet: Wallet,
    ownedGroups: Set<String>,
    groups: List<CardGroup>,
  ): Boolean {
    val prov = c.effectiveProvider()
    return matches(
        text,
        c.name,
        c.issuer,
        c.network,
        c.availableNetworks.joinToString(" "),
        c.variant,
        prov,
        CardGroups.title(c, groups).takeIf { c.group != null },
      ) &&
      (c.id != LEGACY_OTHER_CARD || wallet.ownsCard(c.id)) &&
      (!mineOnly || wallet.ownsCard(c.id) || c.group in ownedGroups) &&
      (!verifiedOnly || c.source?.verified == true) &&
      (!upiOnly || c.offersUpi(wallet)) &&
      (!ltfOnly || c.annualFee == null) &&
      (kinds.isEmpty() || c.kind in kinds) &&
      (formFactor == null ||
        when (formFactor) {
          CardFormFilter.PHYSICAL -> !c.virtualOnly && c.kind != CardKind.BANK_ACCOUNT
          CardFormFilter.ONLINE_ONLY -> c.virtualOnly
        }) &&
      (networks.isEmpty() || networks.any { c.matchesNetwork(it) }) &&
      (banks.isEmpty() || c.issuer in banks) &&
      (providers.isEmpty() || (prov != null && prov in providers))
  }

  /** Installed-only applies to apps; cards are never installed, so it leaves them alone. */
  fun cards(cards: List<CardProduct>, wallet: Wallet, groups: List<CardGroup> = emptyList()): List<CardProduct> {
    // Versions of one card stand or fall together, so "mine" and search see the whole group.
    val ownedGroups = cards.filter { it.group != null && wallet.ownsCard(it.id) }.mapNotNull { it.group }.toSet()
    val kept = cards.filter { c -> matchesCard(c, wallet, ownedGroups, groups) }
    val sorted =
      when (sort) {
        WalletSort.NAME -> kept.sortedBy { CardGroups.title(it, groups).lowercase() }
        WalletSort.RATE -> kept.sortedByDescending { c -> c.upiRules.maxOfOrNull { r -> r.tiers.maxOfOrNull { it.ratePercent } ?: r.ratePercent } ?: 0.0 }
      }
    return CardGroups.collapse(sorted, cards, wallet)
  }

  fun apps(apps: List<PayApp>, wallet: Wallet, installed: Set<String>): List<PayApp> {
    val kept =
      apps.filter { a ->
        matches(text, a.name, *a.matchNames.toTypedArray()) &&
          (!mineOnly || wallet.ownsApp(a.id)) &&
          (!installedOnly || a.id in installed) &&
          (!verifiedOnly || a.offers.any { it.source?.verified == true })
      }
    return when (sort) {
      WalletSort.NAME -> kept.sortedBy { it.name.lowercase() }
      WalletSort.RATE -> kept.sortedByDescending { a -> a.offers.maxOfOrNull { it.ratePercent } ?: 0.0 }
    }
  }

  fun clearFilters(): WalletQuery =
    copy(
      installedOnly = false,
      verifiedOnly = false,
      upiOnly = false,
      ltfOnly = false,
      kinds = emptySet(),
      formFactor = null,
      networks = emptySet(),
      banks = emptySet(),
      providers = emptySet(),
    )

  companion object {
    val networkOptions: List<String> = listOf("RuPay", "Visa", "Mastercard", "Amex", "Diners Club")
  }
}

/** Explicit [CardProduct.provider], or inferred from co-branded product names for custom/legacy entries. */
internal fun CardProduct.effectiveProvider(): String? {
  provider?.takeIf { it.isNotBlank() }?.let { return it }
  if (issuer.equals("OneCard", ignoreCase = true)) return "OneCard"
  return KNOWN_PROVIDERS.firstOrNull { (needle, _) -> name.contains(needle, ignoreCase = true) }?.second
}

private val KNOWN_PROVIDERS: List<Pair<String, String>> =
  listOf(
    "Kiwi" to "Kiwi",
    "Jupiter" to "Jupiter",
    "SUPER.MONEY" to "super.money",
    "SuperMoney" to "super.money",
    "Swiggy" to "Swiggy",
    "Tata Neu" to "Tata Neu",
    "Amazon Pay" to "Amazon Pay",
    "Flipkart" to "Flipkart",
    "PhonePe" to "PhonePe",
    "Google Pay" to "Google Pay",
    "Airtel" to "Airtel",
    "Scapia" to "Scapia",
    "OneCard" to "OneCard",
    "POP-CLUB" to "POP",
    "POP Club" to "POP",
    "Uni Gold" to "Uni",
    "Slice" to "Slice",
    "Roarbank" to "Roarbank",
    "Fibe" to "Fibe",
    "ixigo" to "ixigo",
    "MakeMyTrip" to "MakeMyTrip",
    "IndiGo" to "IndiGo",
    "6E Rewards" to "IndiGo",
    "IRCTC" to "IRCTC",
    "EazyDiner" to "EazyDiner",
    "IndianOil" to "IndianOil",
    "BPCL" to "BPCL",
    "HPCL" to "HPCL",
    "Myntra" to "Myntra",
    "Adani One" to "Adani One",
    "Marriott" to "Marriott Bonvoy",
    "Samsung" to "Samsung",
    "Shoppers Stop" to "Shoppers Stop",
    "Snapdeal" to "Snapdeal",
    "Paytm" to "Paytm",
    "Reliance" to "Reliance",
    "Air India" to "Air India",
    "Taj" to "Taj",
  )

/** An owned card answers for the networks picked; a catalogue card for any it can be issued on. */
private fun CardProduct.offersUpi(wallet: Wallet): Boolean {
  val owned = wallet.cards.firstOrNull { it.cardId == id }
  if (owned != null) return supportsUpiFor(owned)
  return supportsUpi || (kind == CardKind.CREDIT && availableNetworks.any { it.equals("RuPay", ignoreCase = true) })
}

private fun CardProduct.matchesNetwork(target: String): Boolean =
  (network.split('/', ',', '+') + availableNetworks).any { part ->
    val clean = part.trim()
    clean.equals(target, ignoreCase = true) ||
      (target.equals("Diners Club", ignoreCase = true) && clean.startsWith("Diners", ignoreCase = true))
  }

enum class HistorySort {
  NEWEST,
  OLDEST,
  EARNED,
  AMOUNT,
}

/** Search, filters and sort for logged payments. */
@Immutable
data class HistoryQuery(
  val text: String = "",
  val funding: Funding? = null,
  /** `yyyy-MM`, or null for every month. */
  val month: String? = null,
  val sort: HistorySort = HistorySort.NEWEST,
) {
  val isActive: Boolean
    get() = text.isNotBlank() || funding != null || month != null

  /** [names] turns a card or app id into its display name so those can be searched too. */
  fun apply(payments: List<LoggedPayment>, names: (String) -> String?): List<LoggedPayment> {
    val kept =
      payments.filter { p ->
        matches(text, p.payeeName, p.payeeVpa, p.cardId?.let(names), p.appId?.let(names), p.txnId) &&
          (funding == null || p.funding == funding) &&
          (month == null || p.month == month)
      }
    return when (sort) {
      HistorySort.NEWEST -> kept.sortedByDescending { it.atEpochMs }
      HistorySort.OLDEST -> kept.sortedBy { it.atEpochMs }
      HistorySort.EARNED -> kept.sortedByDescending { it.earned }
      HistorySort.AMOUNT -> kept.sortedByDescending { it.amount }
    }
  }
}
