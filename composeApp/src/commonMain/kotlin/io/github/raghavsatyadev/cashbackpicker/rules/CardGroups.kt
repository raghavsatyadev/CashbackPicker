package io.github.raghavsatyadev.cashbackpicker.rules

import io.github.raghavsatyadev.cashbackpicker.data.Wallet

/** Shows each card group as one entry in card lists. */
object CardGroups {
  /**
   * One entry per group, at the place its first listed version holds. The owned version stands
   * for the group; with none owned, the base (first in catalogue order) does.
   */
  fun collapse(listed: List<CardProduct>, all: List<CardProduct>, wallet: Wallet): List<CardProduct> {
    val seen = mutableSetOf<String>()
    return listed.mapNotNull { c ->
      val g = c.group ?: return@mapNotNull c
      if (!seen.add(g)) null
      else {
        val members = all.filter { it.group == g }
        members.firstOrNull { wallet.ownsCard(it.id) } ?: members.firstOrNull() ?: c
      }
    }
  }

  /** The group's name for search and titles; the card's own name when it has no group. */
  fun title(card: CardProduct, groups: List<CardGroup>): String =
    groups.firstOrNull { it.id == card.group }?.name ?: card.name
}
