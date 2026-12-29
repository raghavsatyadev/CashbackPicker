package io.github.raghavsatyadev.cashbackpicker.track

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import kotlin.math.abs
import kotlin.time.Clock

enum class StatementCreditKind {
  /** Combined cashback posted on Statement N+1 for purchases made in Statement Cycle N. */
  PREVIOUS_CYCLE,
  /** Statement-level cashback/points earned summary for the statement's own cycle. */
  CURRENT_CYCLE,
}

@Immutable
data class StatementLumpSumCashback(
  val amountRupees: Double,
  val kind: StatementCreditKind,
  val statementDateMs: Long?,
  val creditDateMs: Long? = null,
)

@Immutable
data class CycleCashbackPlan(
  val cardId: String,
  val kind: StatementCreditKind,
  val windowStartMs: Long,
  val windowEndMs: Long,
  val actualCashback: Double,
  val previousTotal: Double,
  val updates: Map<String, Double>,
)

/**
 * Extracts combined (lump-sum) cashback credits and cycle-earned summaries from card statements
 * and reconciles them proportionally against that statement cycle's logged payments.
 */
object StatementCycleCashback {
  private const val DAY_MS = 86_400_000L
  private const val MAX_CASHBACK_RATIO = 0.25
  private const val TOLERANCE = 0.01

  private const val DATE = """(\d{1,2})[-/ ](\d{1,2}|[A-Za-z]{3,9})[-/ ,]{1,2}(\d{4}|\d{2})\b"""
  private const val AMOUNT = """(\d[\d,]*\.\d{2})"""

  private val spaces = Regex("""\s+""")
  private val rowDate = Regex("""^(?:\d{1,3}%\s+)?$DATE""")
  private val creditRowEnd =
    Regex("""(?:^|\s)(\+\s*)?(?:(?:INR|Rs\.?|[₹`Cr])\s*)?$AMOUNT\s*(Cr|Credit|C)?\.?(?:\s+l)?$""", RegexOption.IGNORE_CASE)

  private val creditCueRx =
    Regex(
      """\b(?:cashback\s+credit|reward\s+cashback|statement\s+cashback|auto\s+cashback|credit\s+cashback|cashback\s+adjustment|cashback\s+redemption|cashback\s+for\b|swiggy\s+cashback|cashback\s+earned\s+credit)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val genericCashbackRx = Regex("""\bcashback\b""", RegexOption.IGNORE_CASE)
  private val rejectCreditLineRx =
    Regex(
      """\b(?:reversal|reversed|rev\b|debit|\bdr\b|fee|charges?|interest|gst|surcharge|maximum|up\s+to|cap\b|limit|illustration|per\s+statement|per\s+month|eligibility|terms)\b""",
      RegexOption.IGNORE_CASE,
    )

  private val summaryRupeesRx =
    Regex(
      """^\s*(?:total\s+cashback(?:\s+earned|\s+credited)?|cashback\s+earned(?:\s+this\s+(?:month|cycle|statement))?|cashback\s+credited(?:\s+this\s+(?:month|cycle))?)\s*[:=-]?\s*(?:₹|rs\.?|inr)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val summaryNeuCoinsRx =
    Regex(
      """^\s*(?:total\s+)?neucoins?\s+earned(?:\s+this\s+(?:month|cycle))?\s*[:=-]?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val summaryKiwisRx =
    Regex(
      """^\s*(?:total\s+)?kiwis?\s+earned(?:\s+this\s+(?:month|cycle))?\s*[:=-]?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val summaryPointsRx =
    Regex(
      """^\s*(?:total\s+reward\s+points?\s+earned|reward\s+points?\s+earned(?:\s+this\s+(?:month|cycle))?|points?\s+earned(?:\s+this\s+(?:month|cycle))?)\s*[:=-]?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\b""",
      RegexOption.IGNORE_CASE,
    )

  fun extract(
    rawText: String,
    pointValueRupees: Double? = null,
    hasPerRowCashback: Boolean = false,
    nowMs: Long = Clock.System.now().toEpochMilliseconds(),
  ): List<StatementLumpSumCashback> {
    if (rawText.isBlank()) return emptyList()
    val statementDateMs = CardStatementDates.find(rawText)?.statementAt
    val lines = rawText.lines().map { MaskedAmounts.reveal(it.replace(spaces, " ").trim()) }.filter { it.isNotEmpty() }

    var prevCycleSum = 0.0
    var latestCreditDateMs: Long? = null
    var summaryCashback: Double? = null

    for (line in lines) {
      if (rejectCreditLineRx.containsMatchIn(line)) continue

      // 1) Dated cashback credit row posted in this statement for the previous cycle.
      val dateMatch = rowDate.find(line)
      if (dateMatch != null) {
        val (d, m, y) = dateMatch.destructured
        val dateMs = StatementTextParser.dateOf(d, m, y)?.takeIf { it <= nowMs + DAY_MS }
        if (dateMs != null) {
          val rest = line.substring(dateMatch.range.last + 1)
          val end = creditRowEnd.find(rest)
          if (end != null) {
            val plusPrefix = end.groupValues[1].isNotEmpty()
            val amount = end.groupValues[2].replace(",", "").toDoubleOrNull()
            val crSuffix = end.groupValues[3].isNotEmpty()
            val body = rest.substring(0, end.range.first)
            val isCashbackCredit =
              creditCueRx.containsMatchIn(body) ||
                ((plusPrefix || crSuffix) && genericCashbackRx.containsMatchIn(body))
            if (isCashbackCredit && amount != null && amount > 0.0) {
              prevCycleSum += amount
              if (latestCreditDateMs == null || dateMs > latestCreditDateMs) latestCreditDateMs = dateMs
              continue
            }
          }
        }
      }

      // 2) Statement-level cashback/points earned summary for this statement's own cycle.
      if (!hasPerRowCashback && summaryCashback == null) {
        summaryCashback = extractSummaryRupees(line, pointValueRupees)
      }
    }

    return buildList {
      if (prevCycleSum > 0.0) {
        add(
          StatementLumpSumCashback(
            amountRupees = StatementTextParser.roundPaise(prevCycleSum),
            kind = StatementCreditKind.PREVIOUS_CYCLE,
            statementDateMs = statementDateMs,
            creditDateMs = latestCreditDateMs,
          )
        )
      }
      if (summaryCashback != null && summaryCashback > 0.0 && statementDateMs != null) {
        add(
          StatementLumpSumCashback(
            amountRupees = StatementTextParser.roundPaise(summaryCashback),
            kind = StatementCreditKind.CURRENT_CYCLE,
            statementDateMs = statementDateMs,
            creditDateMs = null,
          )
        )
      }
    }
  }

  private fun extractSummaryRupees(line: String, pointValueRupees: Double?): Double? {
    summaryRupeesRx.find(line)?.let { m ->
      return m.groupValues[1].replace(",", "").toDoubleOrNull()?.takeIf { it > 0.0 }
    }
    summaryNeuCoinsRx.find(line)?.let { m ->
      val v = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
      return StatementCashbackParser.convertTableValue(v, StatementCashbackParser.TableRewardMode.NEUCOINS, pointValueRupees)
        ?.takeIf { it > 0.0 }
    }
    summaryKiwisRx.find(line)?.let { m ->
      val v = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
      return StatementCashbackParser.convertTableValue(v, StatementCashbackParser.TableRewardMode.KIWIS, pointValueRupees)
        ?.takeIf { it > 0.0 }
    }
    summaryPointsRx.find(line)?.let { m ->
      val v = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
      return StatementCashbackParser.convertTableValue(v, StatementCashbackParser.TableRewardMode.REWARD_POINTS, pointValueRupees)
        ?.takeIf { it > 0.0 }
    }
    return null
  }

  /**
   * Computes proportional per-payment `earned` updates so the target statement cycle's logged
   * cashback sums to [credit.amountRupees]. Returns null if no payments exist in that cycle,
   * the amount fails the sanity cap, or the cycle is already reconciled.
   */
  fun reconcile(
    credit: StatementLumpSumCashback,
    cardId: String,
    formerIds: Set<String>,
    statementDay: Int?,
    payments: List<LoggedPayment>,
  ): CycleCashbackPlan? {
    if (credit.amountRupees <= 0.0) return null
    val anchorMs = credit.statementDateMs ?: credit.creditDateMs ?: return null
    val currStart: Long
    val currEnd: Long
    val stmtDay: Int?
    if (credit.statementDateMs != null) {
      stmtDay = statementDay?.coerceIn(1, 28) ?: IndiaTime.date(credit.statementDateMs).third.coerceIn(1, 28)
      currStart = Cycles.cycleStart(credit.statementDateMs, stmtDay)
      currEnd = credit.statementDateMs + DAY_MS
    } else if (statementDay != null) {
      stmtDay = statementDay.coerceIn(1, 28)
      currStart = Cycles.cycleStart(anchorMs, stmtDay)
      currEnd = Cycles.cycleEnd(anchorMs, stmtDay)
    } else {
      // Without a statement date or saved statement day, a credit on day D closes the cycle ending on day D-1.
      val dayOfMonth = IndiaTime.date(anchorMs).third
      stmtDay = if (dayOfMonth <= 1) null else (dayOfMonth - 1).coerceIn(1, 28)
      currStart = Cycles.cycleStart(anchorMs, stmtDay)
      currEnd = Cycles.cycleEnd(anchorMs, stmtDay)
    }
    val (windowStart, windowEnd) =
      when (credit.kind) {
        StatementCreditKind.CURRENT_CYCLE -> currStart to currEnd
        StatementCreditKind.PREVIOUS_CYCLE -> Cycles.cycleStart(currStart - DAY_MS, stmtDay) to currStart
      }

    val cardIds = formerIds + cardId
    val eligible =
      payments.filter { p ->
        p.cardId in cardIds && !p.isFullyRefunded && p.atEpochMs >= windowStart && p.atEpochMs < windowEnd
      }
    if (eligible.isEmpty()) return null

    val totalSpend = eligible.sumOf { it.netAmount }
    if (totalSpend <= 0.0 || credit.amountRupees > totalSpend * MAX_CASHBACK_RATIO) return null

    val currentTotal = StatementTextParser.roundPaise(eligible.sumOf { it.earned })
    val target = StatementTextParser.roundPaise(credit.amountRupees)
    if (abs(currentTotal - target) <= TOLERANCE) return null

    val weighted =
      if (currentTotal > 0.0) eligible.filter { it.earned > 0.0 }.map { it to it.earned }
      else eligible.map { it to it.netAmount }
    val weightSum = weighted.sumOf { it.second }
    if (weightSum <= 0.0) return null

    val allocated = LinkedHashMap<String, Double>(weighted.size)
    var runningSum = 0.0
    var maxId: String? = null
    var maxWeight = -1.0
    for ((p, w) in weighted) {
      val share = StatementTextParser.roundPaise(target * (w / weightSum))
      allocated[p.id] = share
      runningSum += share
      if (w > maxWeight) {
        maxWeight = w
        maxId = p.id
      }
    }
    val residual = StatementTextParser.roundPaise(target - runningSum)
    if (maxId != null && abs(residual) > 0.0) {
      allocated[maxId] = StatementTextParser.roundPaise((allocated[maxId] ?: 0.0) + residual).coerceAtLeast(0.0)
    }

    val byId = eligible.associateBy { it.id }
    val updates =
      allocated.filter { (id, nextEarned) ->
        val prev = byId[id]?.earned ?: return@filter false
        abs(nextEarned - prev) > 0.005
      }
    if (updates.isEmpty()) return null

    return CycleCashbackPlan(
      cardId = cardId,
      kind = credit.kind,
      windowStartMs = windowStart,
      windowEndMs = windowEnd,
      actualCashback = target,
      previousTotal = currentTotal,
      updates = updates,
    )
  }
}
