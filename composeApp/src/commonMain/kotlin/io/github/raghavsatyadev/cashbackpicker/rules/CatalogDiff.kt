package io.github.raghavsatyadev.cashbackpicker.rules

import kotlinx.serialization.Serializable

/** A rate that moved between two catalogue versions; null means the rule was added or removed. */
@Serializable
data class RateChange(val ruleIndex: Int, val from: Double?, val to: Double?)

@Serializable
data class CardChange(
  val cardId: String,
  val name: String,
  val rates: List<RateChange> = emptyList(),
  /** Something other than a headline rate changed: caps, minimums, exclusions, milestones. */
  val otherTerms: Boolean = false,
)

/** What a catalogue update changed, for the "Rates updated" banner and its sheet. */
@Serializable
data class CatalogDiff(
  val fromVersion: Int,
  val toVersion: Int,
  val added: List<String> = emptyList(),
  val removed: List<String> = emptyList(),
  val changed: List<CardChange> = emptyList(),
) {
  /** Cards touched in any way. */
  val cardCount: Int
    get() = added.size + removed.size + changed.size

  val isEmpty: Boolean
    get() = cardCount == 0

  companion object {
    fun between(old: Catalog, new: Catalog): CatalogDiff {
      val oldById = old.cards.associateBy { it.id }
      val newById = new.cards.associateBy { it.id }
      val changed =
        new.cards.mapNotNull { n ->
          val o = oldById[n.id] ?: return@mapNotNull null
          if (o == n) return@mapNotNull null
          val size = maxOf(o.upiRules.size, n.upiRules.size)
          val rates =
            (0 until size).mapNotNull { i ->
              val from = o.upiRules.getOrNull(i)?.ratePercent
              val to = n.upiRules.getOrNull(i)?.ratePercent
              if (from == to) null else RateChange(i, from, to)
            }
          val other = o.copy(upiRules = emptyList(), source = null) != n.copy(upiRules = emptyList(), source = null) ||
            o.upiRules.map { it.copy(ratePercent = 0.0, source = null, lastVerified = null) } !=
            n.upiRules.map { it.copy(ratePercent = 0.0, source = null, lastVerified = null) }
          // A re-check alone (new source date) isn't worth a banner.
          if (rates.isEmpty() && !other) null else CardChange(n.id, n.name, rates, other)
        }
      return CatalogDiff(
        fromVersion = old.version,
        toVersion = new.version,
        added = new.cards.filter { it.id !in oldById }.map { it.name },
        removed = old.cards.filter { it.id !in newById }.map { it.name },
        changed = changed,
      )
    }
  }
}
