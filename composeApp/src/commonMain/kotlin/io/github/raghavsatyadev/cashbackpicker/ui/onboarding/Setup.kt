package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.rules.CardGroup
import io.github.raghavsatyadev.cashbackpicker.rules.CardGroups
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.ui.filter.LEGACY_OTHER_CARD
import io.github.raghavsatyadev.cashbackpicker.ui.filter.matches

/** Pure rules for first-run setup; host-tested in SetupTest. */
object Setup {
  /** Pager pages: three intro scenes, then cards, apps, and a last "you're set" page. */
  enum class Page { RANKED, SCAN, REDIRECT, CARDS, APPS, RESTRICTED, DONE }

  /** Setup pages in order; [Page.RESTRICTED] only when Android probably blocks auto-tracking. */
  fun pages(showRestricted: Boolean): List<Page> = Page.entries.filter { showRestricted || it != Page.RESTRICTED }

  /**
   * Installed catalogue apps to add on first sight. Only when the user owns no apps yet, so a
   * deliberate removal in Wallet is never undone.
   */
  fun appsToPreselect(installedIds: Set<String>, wallet: Wallet): Set<String> =
    if (wallet.apps.isNotEmpty()) emptySet() else installedIds

  /** Issuer chips: the short bank name, most cards first, then A to Z. */
  fun issuers(cards: List<CardProduct>): List<String> =
    cards
      .distinctBy { it.group ?: it.id }
      .groupingBy { issuerKey(it.issuer) }
      .eachCount()
      .entries
      .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
      .map { it.key }

  /** Cards for the search text and chosen issuer chip; owned cards first so picks stay in view. */
  fun filterCards(
    cards: List<CardProduct>,
    text: String,
    issuer: String?,
    wallet: Wallet,
    groups: List<CardGroup> = emptyList(),
  ): List<CardProduct> {
    val ownedGroups = cards.filter { it.group != null && wallet.ownsCard(it.id) }.mapNotNull { it.group }.toSet()
    val listed =
      cards
        .filter { it.id != LEGACY_OTHER_CARD || wallet.ownsCard(it.id) }
        .filter {
          matches(text, it.name, it.issuer, it.variant, CardGroups.title(it, groups).takeIf { _ -> it.group != null }) &&
            (issuer == null || issuerKey(it.issuer) == issuer)
        }
        .sortedWith(
          compareByDescending<CardProduct> { wallet.ownsCard(it.id) || it.group in ownedGroups }
            .thenBy { CardGroups.title(it, groups).lowercase() }
        )
    return CardGroups.collapse(listed, cards, wallet)
  }

  /** "HDFC Bank" → "HDFC", "Bank of Baroda (BOBCARD)" → "Bank of Baroda". */
  fun issuerKey(issuer: String): String {
    val clean = issuer.substringBefore('(').trim()
    return if (clean.startsWith("Bank of", ignoreCase = true)) clean else clean.removeSuffix(" Bank").trim()
  }

  /**
   * Whether to show setup at launch. Someone who set up a wallet before onboarding existed is
   * treated as done, so an update never drops them into the intro.
   */
  fun shouldShow(onboardingDone: Boolean, wallet: Wallet): Boolean =
    !onboardingDone && wallet.cards.isEmpty() && wallet.apps.isEmpty()
}
