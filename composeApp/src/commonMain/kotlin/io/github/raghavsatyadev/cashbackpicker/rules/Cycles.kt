package io.github.raghavsatyadev.cashbackpicker.rules

import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.data.Wallet

/**
 * Statement cycles and cap windows, all in India time.
 *
 * A statement day `D` (1-28) means the bank generates the statement on day D, so a cycle runs from
 * 00:00 on day D+1 to the end of day D next month. With D = 28 in a 28-day February the cycle
 * starts on 1 March. No statement day means calendar months.
 */
object Cycles {
  private const val DAY_MS = 86_400_000L

  /** Epoch ms the statement cycle holding [nowMs] began. */
  fun cycleStart(nowMs: Long, statementDay: Int?): Long {
    val (y, m, _) = IndiaTime.date(nowMs)
    val day = statementDay?.coerceIn(1, 28) ?: return IndiaTime.startOfDay(y, m, 1)
    val thisMonth = IndiaTime.startOfDay(y, m, day + 1)
    return if (nowMs >= thisMonth) thisMonth else IndiaTime.startOfDay(y, m - 1, day + 1)
  }

  /** Epoch ms the next cycle begins, so the current one is `[cycleStart, cycleEnd)`. */
  fun cycleEnd(nowMs: Long, statementDay: Int?): Long =
    // Cycles last 28 to 31 days, so 31 days on is always inside the next one.
    cycleStart(cycleStart(nowMs, statementDay) + 31 * DAY_MS, statementDay)

  /** Epoch ms the cap window of [card] holding [nowMs] began, per its [CapPeriod]. */
  fun capWindowStart(card: CardProduct?, owned: OwnedCard?, nowMs: Long): Long {
    val (y, m, _) = IndiaTime.date(nowMs)
    return when (card?.capPeriod ?: CapPeriod.MONTH) {
      CapPeriod.MONTH -> IndiaTime.startOfDay(y, m, 1)
      CapPeriod.STATEMENT_CYCLE -> cycleStart(nowMs, owned?.statementDay)
      CapPeriod.QUARTER -> IndiaTime.startOfDay(y, ((m - 1) / 3) * 3 + 1, 1)
      CapPeriod.CARD_YEAR -> {
        val (sy, sm) = Milestones.cardYearStart(nowMs, owned?.yearStartMonth).split('-').map { it.toInt() }
        IndiaTime.startOfDay(sy, sm, 1)
      }
    }
  }

  /**
   * The cap key a rule's cashback counts under: `cardId#ruleIndex`, or `cardId#g:capGroup` when the
   * rule shares its cap with others on the card.
   */
  fun capKey(card: CardProduct, ruleIndex: Int): String {
    val group = card.upiRules.getOrNull(ruleIndex)?.capGroup
    return if (group != null) "${card.id}#g:$group" else "${card.id}#$ruleIndex"
  }

  /** Maps a logged `cardId#ruleIndex` key to the group key when that rule now shares a cap; other keys pass through. */
  private fun canonicalKey(card: CardProduct?, key: String): String {
    val index = key.substringAfter('#').toIntOrNull() ?: return key
    return if (card == null) key else capKey(card, index)
  }

  /**
   * Cashback earned so far in each cap's current window, by cap key (see [capKey]). Payments after
   * [nowMs] don't count, so this also works for a payment logged after the fact.
   */
  fun earnedByCap(wallet: Wallet, catalog: Catalog, payments: List<LoggedPayment>, nowMs: Long): Map<String, Double> {
    val starts = HashMap<String, Long>()
    fun start(cardId: String) =
      starts.getOrPut(cardId) {
        capWindowStart(catalog.card(cardId), wallet.cards.firstOrNull { it.cardId == cardId }, nowMs)
      }
    return payments
      .filter { it.capKey != null && it.atEpochMs <= nowMs }
      .map { it to currentKey(wallet, it.capKey!!) }
      .filter { (p, key) -> p.atEpochMs >= start(key.substringBefore('#')) }
      .groupBy { (_, key) -> canonicalKey(catalog.card(key.substringBefore('#')), key) }
      .mapValues { (_, list) -> list.sumOf { it.first.earned } }
  }

  /** A logged cap key with its card id moved to the card's current id, so a variant swap keeps its cap usage. */
  private fun currentKey(wallet: Wallet, key: String): String {
    val cardId = key.substringBefore('#')
    val current = wallet.cards.firstOrNull { cardId in it.formerIds }?.cardId ?: cardId
    return current + key.substring(cardId.length)
  }

  /** Spend on [owned] in the current statement cycle. */
  fun cycleSpend(owned: OwnedCard, payments: List<LoggedPayment>, nowMs: Long): Double {
    val start = cycleStart(nowMs, owned.statementDay)
    return payments.filter { it.cardId == owned.cardId && it.atEpochMs in start..nowMs }.sumOf { it.amount }
  }

  /** Cashback still to earn under rule [ruleIndex]'s cap this window; null when it has no cap. */
  fun capLeft(card: CardProduct, ruleIndex: Int, owned: OwnedCard?, payments: List<LoggedPayment>, nowMs: Long): Double? {
    val start = capWindowStart(card, owned, nowMs)
    // Payments logged under the card's earlier variants count against the same cap.
    val ids = setOf(card.id) + (owned?.formerIds ?: emptyList())
    val earnedByCap =
      payments
        .filter { it.capKey != null && it.capKey!!.substringBefore('#') in ids && it.atEpochMs in start..nowMs }
        .groupBy { canonicalKey(card, "${card.id}#" + it.capKey!!.substringAfter('#')) }
        .mapValues { (_, list) -> list.sumOf { it.earned } }
    val cap = effectiveCap(card, ruleIndex, earnedByCap, owned) ?: return null
    return (cap - (earnedByCap[capKey(card, ruleIndex)] ?: 0.0)).coerceAtLeast(0.0)
  }

  /**
   * Rule [ruleIndex]'s cap in the current window, given [earnedByCap] for that window (see
   * [earnedByCap]); null when it has no cap. A cap set as a share of the credit limit applies only when
   * [owned] has a limit; otherwise [RewardRule.monthlyCap] applies. A [RewardRule.capMatchesOtherCashback]
   * rule's cap is the larger of that floor and what the card's other rules earned.
   */
  fun effectiveCap(card: CardProduct, ruleIndex: Int, earnedByCap: Map<String, Double>, owned: OwnedCard? = null): Double? {
    val rule = card.upiRules.getOrNull(ruleIndex) ?: return null
    val mult = rule.capMultiplierOfOtherCashback ?: if (rule.capMatchesOtherCashback) 1.0 else null
    val floor = limitCap(rule, owned) ?: rule.monthlyCap
    if (mult == null) return floor
    if (floor == null && earnedByCap.isEmpty()) return null
    val own = capKey(card, ruleIndex)
    val dynamicKeys =
      card.upiRules.indices
        .filter { i -> card.upiRules[i].let { it.capMatchesOtherCashback || it.capMultiplierOfOtherCashback != null } }
        .mapTo(HashSet()) { capKey(card, it) }
    val other = earnedByCap.filterKeys { it != own && it !in dynamicKeys && it.substringBefore('#') == card.id }.values.sum()
    val scaled = other * mult
    return if (floor != null) maxOf(floor, scaled) else scaled
  }

  private fun limitCap(rule: RewardRule, owned: OwnedCard?): Double? {
    val percent = rule.monthlyCapPercentOfLimit ?: return null
    return owned?.creditLimit?.takeIf { it > 0.0 }?.let { it * percent / 100.0 }
  }

  /** Epoch ms of the next day-of-month [day] (00:00 India time), today included. */
  fun nextDayOfMonth(nowMs: Long, day: Int): Long {
    val (y, m, d) = IndiaTime.date(nowMs)
    val dom = day.coerceIn(1, 28)
    return if (d <= dom) IndiaTime.startOfDay(y, m, dom) else IndiaTime.startOfDay(y, m + 1, dom)
  }

  /** Whole days from today (India time) to the day starting at [dayStartMs]. */
  fun daysUntil(nowMs: Long, dayStartMs: Long): Int {
    val (y, m, d) = IndiaTime.date(nowMs)
    return ((dayStartMs - IndiaTime.startOfDay(y, m, d)) / DAY_MS).toInt()
  }
}
