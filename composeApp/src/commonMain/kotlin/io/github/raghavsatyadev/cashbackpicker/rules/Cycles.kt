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
      CapPeriod.CARD_YEAR -> {
        val (sy, sm) = Milestones.cardYearStart(nowMs, owned?.yearStartMonth).split('-').map { it.toInt() }
        IndiaTime.startOfDay(sy, sm, 1)
      }
    }
  }

  /**
   * Cashback earned so far in each cap's current window, by cap key (`cardId#ruleIndex`). Payments
   * after [nowMs] don't count, so this also works for a payment logged after the fact.
   */
  fun earnedByCap(wallet: Wallet, catalog: Catalog, payments: List<LoggedPayment>, nowMs: Long): Map<String, Double> {
    val starts = HashMap<String, Long>()
    fun start(cardId: String) =
      starts.getOrPut(cardId) {
        capWindowStart(catalog.card(cardId), wallet.cards.firstOrNull { it.cardId == cardId }, nowMs)
      }
    return payments
      .filter { it.capKey != null && it.atEpochMs <= nowMs && it.atEpochMs >= start(it.capKey!!.substringBefore('#')) }
      .groupBy { it.capKey!! }
      .mapValues { (_, list) -> list.sumOf { it.earned } }
  }

  /** Spend on [owned] in the current statement cycle. */
  fun cycleSpend(owned: OwnedCard, payments: List<LoggedPayment>, nowMs: Long): Double {
    val start = cycleStart(nowMs, owned.statementDay)
    return payments.filter { it.cardId == owned.cardId && it.atEpochMs in start..nowMs }.sumOf { it.amount }
  }

  /** Cashback still to earn under rule [ruleIndex]'s cap this window; null when it has no cap. */
  fun capLeft(card: CardProduct, ruleIndex: Int, owned: OwnedCard?, payments: List<LoggedPayment>, nowMs: Long): Double? {
    val cap = card.upiRules.getOrNull(ruleIndex)?.monthlyCap ?: return null
    val start = capWindowStart(card, owned, nowMs)
    val key = "${card.id}#$ruleIndex"
    val earned = payments.filter { it.capKey == key && it.atEpochMs in start..nowMs }.sumOf { it.earned }
    return (cap - earned).coerceAtLeast(0.0)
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
