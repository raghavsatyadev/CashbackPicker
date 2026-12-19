package io.github.raghavsatyadev.cashbackpicker.rules

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard

/** The next thing yearly spend unlocks on a card. */
@Immutable
data class NextMilestone(
  /** Rupees still to spend this card year. */
  val spendLeft: Double,
  /** Set for a rate tier: the rate it unlocks. */
  val ratePercent: Double? = null,
  /** Set for a fee waiver or bonus. */
  val kind: MilestoneKind? = null,
  val valueRupees: Double? = null,
)

/** Where a card stands against its yearly targets. */
@Immutable
data class CardProgress(
  val spent: Double,
  /** Every threshold on the card, lowest first, with whether it's reached. */
  val steps: List<Step>,
) {
  @Immutable
  data class Step(val spend: Double, val reached: Boolean, val ratePercent: Double?, val milestone: Milestone?)
}

/** Card-year spend, rate tiers and milestones. All dates are India time. */
object Milestones {
  /** `yyyy-MM-dd` the current card/membership year started, for a year starting on [startMonth]/[startDay]. */
  fun cardYearStart(nowMs: Long, startMonth: Int?, startDay: Int? = null): String {
    val (y, m, d) = cardYearStartDate(nowMs, startMonth, startDay)
    return "$y-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
  }

  /** `(year, month, day)` in India time when the current card/membership year started. */
  fun cardYearStartDate(nowMs: Long, startMonth: Int?, startDay: Int? = null): Triple<Int, Int, Int> {
    val (y, m, d) = IndiaTime.date(nowMs)
    val sm = (startMonth ?: 1).coerceIn(1, 12)
    val rawDay = (startDay ?: 1).coerceIn(1, 31)
    val dayThisYear = rawDay.coerceAtMost(IndiaTime.daysInMonth(y, sm))
    return if (m > sm || (m == sm && d >= dayThisYear)) {
      Triple(y, sm, dayThisYear)
    } else {
      val prevYear = y - 1
      Triple(prevYear, sm, rawDay.coerceAtMost(IndiaTime.daysInMonth(prevYear, sm)))
    }
  }

  /** Epoch ms (00:00 India time) when the current card/membership year started. */
  fun cardYearStartMs(nowMs: Long, startMonth: Int?, startDay: Int? = null): Long {
    val (y, m, d) = cardYearStartDate(nowMs, startMonth, startDay)
    return IndiaTime.startOfDay(y, m, d)
  }

  /** True when [spentElsewhereYear] (`yyyy-MM-dd` or legacy `yyyy-MM`) belongs to [currentStart]. */
  fun matchesCardYear(spentElsewhereYear: String?, currentStart: String): Boolean =
    spentElsewhereYear != null &&
      (spentElsewhereYear == currentStart || spentElsewhereYear == currentStart.take(7))

  /** Spend on each owned card this card year: logged payments plus what the user says they spent elsewhere. */
  fun yearSpend(cards: List<OwnedCard>, payments: List<LoggedPayment>, nowMs: Long): Map<String, Double> =
    cards.associate { owned ->
      val start = cardYearStart(nowMs, owned.yearStartMonth, owned.yearStartDay)
      val startMs = cardYearStartMs(nowMs, owned.yearStartMonth, owned.yearStartDay)
      val logged =
        payments
          .filter { (it.cardId == owned.cardId || it.cardId in owned.formerIds) && it.atEpochMs >= startMs && it.atEpochMs <= nowMs }
          .sumOf { it.netAmount }
      val elsewhere = if (matchesCardYear(owned.spentElsewhereYear, start)) owned.spentElsewhere ?: 0.0 else 0.0
      owned.cardId to logged + elsewhere
    }

  /** The rule's rate once [spent] rupees are on the card this year. */
  fun tierRate(rule: RewardRule, spent: Double): Double =
    rule.tiers.lastOrNull { spent >= it.fromSpend }?.ratePercent?.coerceAtLeast(rule.ratePercent)
      ?: rule.ratePercent

  /**
   * For a retroactive tier crossed by this payment: the top-up on spend before it, at the gap
   * between the new rate and the old one. Zero otherwise.
   */
  fun crossingBonus(rule: RewardRule, spent: Double, amount: Double): Double {
    if (!rule.tiersRetroactive || rule.tiers.isEmpty()) return 0.0
    val before = tierRate(rule, spent)
    val after = tierRate(rule, spent + amount)
    return if (after > before) spent * (after - before) / 100.0 else 0.0
  }

  /** The nearest unreached tier of [rule] or milestone of [card]. */
  fun next(card: CardProduct, rule: RewardRule?, spent: Double): NextMilestone? {
    val tier = rule?.tiers?.firstOrNull { it.fromSpend > spent }
    val milestone = card.milestones.filter { it.spend > spent }.minByOrNull { it.spend }
    return when {
      tier != null && (milestone == null || tier.fromSpend <= milestone.spend) ->
        NextMilestone(tier.fromSpend - spent, ratePercent = tier.ratePercent)
      milestone != null ->
        NextMilestone(milestone.spend - spent, kind = milestone.kind, valueRupees = milestone.valueRupees)
      else -> null
    }
  }

  /** Every tier and milestone on the card against [spent], for the wallet's progress view. */
  fun progress(card: CardProduct, spent: Double): CardProgress {
    val tiers =
      card.upiRules.flatMap { it.tiers }.distinctBy { it.fromSpend }.map {
        CardProgress.Step(it.fromSpend, spent >= it.fromSpend, it.ratePercent, null)
      }
    val milestones = card.milestones.map { CardProgress.Step(it.spend, spent >= it.spend, null, it) }
    return CardProgress(spent, (tiers + milestones).sortedBy { it.spend })
  }
}
