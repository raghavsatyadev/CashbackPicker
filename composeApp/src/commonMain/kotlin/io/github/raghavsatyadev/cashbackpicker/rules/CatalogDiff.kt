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
  /** Human-readable field-level diffs shown when the user expands the card in [CatalogDiffSheet]. */
  val details: List<String> = emptyList(),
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
          if (rates.isEmpty() && !other) null
          else CardChange(n.id, n.name, rates, other, cardDetails(o, n))
        }
      return CatalogDiff(
        fromVersion = old.version,
        toVersion = new.version,
        added = new.cards.filter { it.id !in oldById }.map { it.name },
        removed = old.cards.filter { it.id !in newById }.map { it.name },
        changed = changed,
      )
    }

    private fun cardDetails(o: CardProduct, n: CardProduct): List<String> {
      val out = mutableListOf<String>()
      if (o.capPeriod != n.capPeriod) out += "Cap window: ${label(o.capPeriod)} → ${label(n.capPeriod)}"
      if (o.annualFee != n.annualFee) out += "Annual fee: ${rupee(o.annualFee)} → ${rupee(n.annualFee)}"
      if (o.pointValueRupees != n.pointValueRupees) {
        out += "Point value: ${rupee(o.pointValueRupees)} → ${rupee(n.pointValueRupees)}"
      }
      if (o.excluded != n.excluded) {
        val add = n.excluded.toSet() - o.excluded.toSet()
        val rm = o.excluded.toSet() - n.excluded.toSet()
        if (add.isNotEmpty()) out += "Now excluded: ${add.joinToString { label(it) }}"
        if (rm.isNotEmpty()) out += "No longer excluded: ${rm.joinToString { label(it) }}"
      }
      if (o.excludedMccs != n.excludedMccs) {
        val add = n.excludedMccs.toSet() - o.excludedMccs.toSet()
        val rm = o.excludedMccs.toSet() - n.excludedMccs.toSet()
        if (add.isNotEmpty()) out += "Added ${add.size} excluded MCC${if (add.size == 1) "" else "s"}"
        if (rm.isNotEmpty()) out += "Removed ${rm.size} excluded MCC${if (rm.size == 1) "" else "s"}"
      }
      if (o.milestones != n.milestones) out += "Milestones updated (${o.milestones.size} → ${n.milestones.size})"
      val maxRules = maxOf(o.upiRules.size, n.upiRules.size)
      for (i in 0 until maxRules) {
        val a = o.upiRules.getOrNull(i)
        val b = n.upiRules.getOrNull(i)
        val prefix = "Rule ${i + 1}"
        if (a == null && b != null) {
          out += "$prefix added (${b.ratePercent}%)"
        } else if (a != null && b == null) {
          out += "$prefix removed (${a.ratePercent}%)"
        } else if (a != null && b != null) {
          if (a.monthlyCap != b.monthlyCap) out += "$prefix cap: ${rupee(a.monthlyCap)} → ${rupee(b.monthlyCap)}"
          if (a.minAmount != b.minAmount) out += "$prefix min spend: ${rupee(a.minAmount)} → ${rupee(b.minAmount)}"
          if (a.modes != b.modes) out += "$prefix modes: ${b.modes.joinToString { label(it) }}"
          if (a.categories != b.categories) out += "$prefix categories updated"
          if (a.merchantIds != b.merchantIds || a.excludedMerchantIds != b.excludedMerchantIds) {
            out += "$prefix eligible merchants updated"
          }
          if (a.note != b.note && b.note != null && out.none { it.startsWith(prefix) }) {
            out += "$prefix: ${b.note}"
          }
        }
      }
      return out
    }

    private fun label(value: Enum<*>): String =
      value.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

    private fun rupee(value: Double?): String {
      if (value == null) return "none"
      val whole = value.toLong()
      return if (value == whole.toDouble()) "₹$whole" else "₹$value"
    }
  }
}
