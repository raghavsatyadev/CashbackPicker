package io.github.raghavsatyadev.cashbackpicker.ui.filter

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.rules.CardGroup
import io.github.raghavsatyadev.cashbackpicker.rules.CardGroups
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.rules.PayApp
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption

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

/** Search, filters and sort for the wallet's cards and apps. */
@Immutable
data class WalletQuery(
  val text: String = "",
  /** Only cards and apps the user has switched on. */
  val mineOnly: Boolean = false,
  val installedOnly: Boolean = false,
  val verifiedOnly: Boolean = false,
  /** Optional card network filter (e.g. "RuPay", "Visa", "Mastercard", "Amex", "Diners Club"). */
  val network: String? = null,
  val sort: WalletSort = WalletSort.NAME,
) {
  val isActive: Boolean
    get() = text.isNotBlank() || mineOnly || installedOnly || verifiedOnly || network != null

  /** Installed-only applies to apps; cards are never installed, so it leaves them alone. */
  fun cards(cards: List<CardProduct>, wallet: Wallet, groups: List<CardGroup> = emptyList()): List<CardProduct> {
    // Versions of one card stand or fall together, so "mine" and search see the whole group.
    val ownedGroups = cards.filter { it.group != null && wallet.ownsCard(it.id) }.mapNotNull { it.group }.toSet()
    val kept =
      cards.filter { c ->
        matches(text, c.name, c.issuer, c.network, c.variant, CardGroups.title(c, groups).takeIf { c.group != null }) &&
          (c.id != LEGACY_OTHER_CARD || wallet.ownsCard(c.id)) &&
          (!mineOnly || wallet.ownsCard(c.id) || c.group in ownedGroups) &&
          (!verifiedOnly || c.source?.verified == true) &&
          (network == null || c.matchesNetwork(network))
      }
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

  companion object {
    val networks: List<String> = listOf("RuPay", "Visa", "Mastercard", "Amex", "Diners Club")
  }
}

private fun CardProduct.matchesNetwork(target: String): Boolean =
  network.split('/', ',', '+').any { part ->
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
