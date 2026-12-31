package io.github.raghavsatyadev.cashbackpicker.insights

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MccCategories
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantClassifier
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantEntry
import io.github.raghavsatyadev.cashbackpicker.smart.CategoryMemory
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** One month of payments, as the Insights summary card shows it. */
@Immutable
data class MonthSummary(
  /** `yyyy-MM` in India time. */
  val month: String,
  val count: Int,
  val spent: Double,
  val earned: Double,
  /** Rupees left on the table by not taking the top pick. */
  val missed: Double,
  /** Share (0..1) of rated payments made with the top pick; null when none were rated. */
  val hitRate: Double?,
  /** Extra cashback that needed apps missing from the phone, on top of [missed]. */
  val missingApps: Double = 0.0,
  /** Those apps' catalogue ids, biggest loss first. */
  val missingAppIds: ImmutableList<String> = persistentListOf(),
)

/**
 * Pure maths behind the Insights tab. Payments read from bank alerts or added by hand have no
 * ranking (null `tookBest`/`bestOptionReward`), so they count toward totals but never toward
 * missed, hit rate or streak.
 */
object Insights {
  /** Streak lengths that play the streak animation. */
  val STREAK_MILESTONES = listOf(5, 10, 25, 50)

  /** Same month test as the History filter (stored `month`), so the totals match it. */
  fun monthSummary(payments: List<LoggedPayment>, month: String): MonthSummary {
    val inMonth = payments.filter { it.month == month }
    val missing = missingApps(inMonth)
    return MonthSummary(
      month = month,
      count = inMonth.size,
      spent = inMonth.sumOf { it.netAmount },
      earned = inMonth.sumOf { it.earned },
      missed = missed(inMonth),
      hitRate = hitRate(inMonth),
      missingApps = missing.sumOf { it.second },
      missingAppIds = missing.map { it.first }.toImmutableList(),
    )
  }

  /** Sum of `bestOptionReward − earned` where the user didn't take the top pick; never negative. */
  fun missed(payments: List<LoggedPayment>): Double =
    payments
      .filter { it.tookBest == false && it.bestOptionReward != null }
      .sumOf { (it.bestOptionReward!! - it.earned).coerceAtLeast(0.0) }

  /**
   * Extra cashback per app that wasn't on the phone, biggest first. Counted over the best way that
   * did work, so nothing here is also in [missed].
   */
  private fun missingApps(payments: List<LoggedPayment>): List<Pair<String, Double>> =
    payments
      .mapNotNull { p ->
        val reward = p.missingAppReward ?: return@mapNotNull null
        p.missingAppId?.let { it to reward - maxOf(p.earned, p.bestOptionReward ?: 0.0) }
      }
      .filter { it.second >= 0.01 }
      .groupBy({ it.first }, { it.second })
      .map { (app, extra) -> app to extra.sum() }
      .sortedByDescending { it.second }

  /** Share of rated payments made with the top pick; null when no payment was rated. */
  fun hitRate(payments: List<LoggedPayment>): Double? {
    val rated = payments.filter { it.tookBest != null }
    if (rated.isEmpty()) return null
    return rated.count { it.tookBest == true }.toDouble() / rated.size
  }

  /** Consecutive best-pick payments, newest back; unrated payments neither count nor break it. */
  fun streak(payments: List<LoggedPayment>): Int =
    payments
      .asSequence()
      .filter { it.tookBest != null }
      .sortedByDescending { it.atEpochMs }
      .takeWhile { it.tookBest == true }
      .count()

  /** The highest streak milestone reached and not yet celebrated, or null. */
  fun streakToCelebrate(streak: Int, celebrated: Int): Int? =
    STREAK_MILESTONES.lastOrNull { streak >= it }?.takeIf { it > celebrated }

  /**
   * Infers the best category for a logged payment when [LoggedPayment.category] was not explicitly
   * stored (e.g. bank SMS, notification, Gmail, or PDF statement rows). Order: explicit category,
   * real QR MCC, spend-context / brand default, remembered VPA override, then brand or shop-word
   * match from [MerchantClassifier]. Returns null if genuinely unknown.
   */
  fun effectiveCategoryOrNull(
    p: LoggedPayment,
    wallet: Wallet,
    merchants: List<MerchantEntry>,
  ): Category? {
    p.category?.let { return it }
    MccCategories.of(p.mcc?.takeIf { it.isNotBlank() })?.let { return it }
    val match = MerchantClassifier.classify(p.payeeName, p.payeeVpa, merchants)
    val k = CategoryMemory.key(p.payeeVpa)
    if (match != null && match.isBrand) {
      val entry = MerchantClassifier.entryById(match.entryId, merchants)
      val ctxId = p.spendContextId ?: if (k.isEmpty()) null else wallet.contextOverrides[k]
      val ctx = entry?.contextById(ctxId) ?: entry?.defaultContext()
      ctx?.category?.let { return it }
    }
    if (k.isNotEmpty()) wallet.categoryOverrides[k]?.let { return it }
    return match?.category
  }

  /** Same as [effectiveCategoryOrNull], folding unknown payees into [Category.OTHER]. */
  fun effectiveCategory(
    p: LoggedPayment,
    wallet: Wallet,
    merchants: List<MerchantEntry>,
  ): Category = effectiveCategoryOrNull(p, wallet, merchants) ?: Category.OTHER

  /**
   * Earned by category, highest first. Unknown category goes to [Category.OTHER]; anything past
   * [top] categories folds into it too, so the chart never needs more than [top] + 1 bars.
   */
  fun byCategory(
    payments: List<LoggedPayment>,
    top: Int = 6,
    categoryOf: (LoggedPayment) -> Category = { it.category ?: Category.OTHER },
  ): List<Pair<Category, Double>> {
    val sums =
      payments
        .groupBy(categoryOf)
        .mapValues { (_, list) -> list.sumOf { it.earned } }
        .filterValues { it > 0.0 }
    val named = sums.filterKeys { it != Category.OTHER }.toList().sortedByDescending { it.second }
    val kept = named.take(top)
    val other = (sums[Category.OTHER] ?: 0.0) + named.drop(top).sumOf { it.second }
    return if (other > 0.0) kept + (Category.OTHER to other) else kept
  }

  /** `yyyy-MM` moved by [delta] months. */
  fun shiftMonth(month: String, delta: Int): String {
    val (y, m) = month.split('-').map { it.toInt() }
    val index = y * 12 + (m - 1) + delta
    val year = index.floorDiv(12)
    val mon = index.mod(12) + 1
    return "$year-${mon.toString().padStart(2, '0')}"
  }

  /** Whole days from [nowMs] until the card/membership year that started at [yearStart] (`yyyy-MM-dd` or `yyyy-MM`) ends. */
  fun daysLeftInCardYear(nowMs: Long, yearStart: String): Int {
    val parts = yearStart.split('-').mapNotNull { it.toIntOrNull() }
    val sy = parts.getOrNull(0) ?: return 0
    val sm = (parts.getOrNull(1) ?: 1).coerceIn(1, 12)
    val sd = (parts.getOrNull(2) ?: 1).coerceIn(1, 31)
    val endYear = sy + 1
    val endDay = daysFromCivil(endYear, sm, sd.coerceAtMost(IndiaTime.daysInMonth(endYear, sm)))
    val today = (nowMs + IST_OFFSET_MS).floorDiv(DAY_MS)
    return (endDay - today).toInt().coerceAtLeast(0)
  }

  private const val IST_OFFSET_MS = (5 * 60 + 30) * 60 * 1000L
  private const val DAY_MS = 86_400_000L

  /** Howard Hinnant's civil-to-days algorithm (days since 1970-01-01). */
  private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
    val y = (if (month <= 2) year - 1 else year).toLong()
    val era = y.floorDiv(400L)
    val yoe = y - era * 400
    val mp = (month + 9) % 12
    val doy = (153 * mp + 2) / 5 + day - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146_097 + doe - 719_468
  }
}
