package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import kotlin.math.roundToLong
import kotlin.time.Clock

internal object StatementTextParser {
  private const val DAY_MS = 86_400_000L

  private val months =
    mapOf(
      "jan" to 1, "january" to 1,
      "feb" to 2, "february" to 2,
      "mar" to 3, "march" to 3,
      "apr" to 4, "april" to 4,
      "may" to 5,
      "jun" to 6, "june" to 6,
      "jul" to 7, "july" to 7,
      "aug" to 8, "august" to 8,
      "sep" to 9, "sept" to 9, "september" to 9,
      "oct" to 10, "october" to 10,
      "nov" to 11, "november" to 11,
      "dec" to 12, "december" to 12,
    )

  private val isoDateRx = Regex("""\b(20\d{2})[-/](\d{1,2})[-/](\d{1,2})\b""")
  private val dmyNumRx = Regex("""\b(\d{1,2})[-/](\d{1,2})[-/](\d{2,4})\b""")
  private val dmyMonRx = Regex("""\b(\d{1,2})[\s,-]+([A-Za-z]{3,9})[\s,-]+(\d{2,4})\b""")
  private val mdyMonRx = Regex("""\b([A-Za-z]{3,9})\s+(\d{1,2}),?\s+(\d{2,4})\b""")
  private val dmyNoYearRx = Regex("""\b(\d{1,2})[\s,-]+([A-Za-z]{3,9})\b""")
  private val mdyNoYearRx = Regex("""\b([A-Za-z]{3,9})\s+(\d{1,2})\b""")
  private val todayRx = Regex("""\btoday\b""", RegexOption.IGNORE_CASE)
  private val yesterdayRx = Regex("""\byesterday\b""", RegexOption.IGNORE_CASE)

  private val plusRupeeRx =
    Regex("""\+\s*(?:₹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
  private val cbKeywordAfterRx =
    Regex("""(?:₹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:cashback|cb|reward|rewards|earned)\b""", RegexOption.IGNORE_CASE)
  private val cbKeywordBeforeRx =
    Regex("""\b(?:cashback|cb|reward|rewards|earned)\s*[:=-]?\s*(?:\+\s*)?(?:₹|rs\.?|inr)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
  private val pointsRx =
    Regex(
      """\b([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(kiwis?|neucoins?|jewels?)(?:\s*[/=(]\s*(?:₹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*\)?)?""",
      RegexOption.IGNORE_CASE,
    )

  private val currencyAmtRx =
    Regex("""(?:₹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)(?:\s*(dr|cr))?""", RegexOption.IGNORE_CASE)
  private val drAmtRx =
    Regex("""\b([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:dr|debit)\b""", RegexOption.IGNORE_CASE)
  private val decimalAmtRx =
    Regex("""\b([0-9]{1,3}(?:,[0-9]{2,3})*\.[0-9]{2}|[0-9]+\.[0-9]{2})\b""")

  private val balanceBeforeRx =
    Regex("""\b(?:avl|avbl|available|bal|balance|limit|opening|closing|total\s+due|min(?:imum)?\s+due)\W{0,6}$""", RegexOption.IGNORE_CASE)
  private val skipLineRx =
    Regex(
      """^\s*(?:opening\s+balance|closing\s+balance|statement\s+period|page\s+\d+|credit\s+limit|available\s+credit)|\b(?:payment\s+due\s+date|due\s+date|total\s+(?:amount\s+)?due|min(?:imum)?\.?\s+(?:amount\s+)?due|amount\s+due|auto[- ]?debit|autopay)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val billPaymentRx =
    Regex("""\b(?:bill\s+payment|payment\s+received|neft\s+payment|bbps\s+payment|autopay\s+thank\s+you)\b""", RegexOption.IGNORE_CASE)
  private val noisePrefixRx =
    Regex("""^(?:upi[-/]|p2m[-/]|p2a[-/]|imps[-/]|neft[-/]|pos\s+|ecom\s+|pur\s+)""", RegexOption.IGNORE_CASE)
  private val longDigitsRx = Regex("""\b\d{7,}\b""")
  private val dateOrRefTokenRx = Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\s*(?:am|pm)?\b""", RegexOption.IGNORE_CASE)

  fun parse(
    rawText: String,
    nowMs: Long = Clock.System.now().toEpochMilliseconds(),
    pointValueRupees: Double? = null,
  ): List<ImportedTxn> {
    val lines =
      rawText
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (lines.isEmpty()) return emptyList()

    val csvHeader = parseCsvHeader(lines.first())
    if (csvHeader != null && lines.size > 1) {
      val parsedCsv = lines.drop(1).mapNotNull { parseCsvRow(it, csvHeader, nowMs, pointValueRupees) }
      if (parsedCsv.isNotEmpty()) return parsedCsv
    }

    val result = mutableListOf<ImportedTxn>()
    var pendingMerchant: String? = null
    var pendingDate: Long? = null
    var tableRewardMode = StatementCashbackParser.TableRewardMode.NONE

    var i = 0
    while (i < lines.size) {
      val line = lines[i]
      val detectedHeader = StatementCashbackParser.detectTableRewardMode(line)
      if (detectedHeader != null) {
        tableRewardMode = detectedHeader
        pendingMerchant = null
        pendingDate = null
        i++
        continue
      }
      if (
        skipLineRx.containsMatchIn(line) ||
          billPaymentRx.containsMatchIn(line) ||
          StatementCashbackParser.isCashbackCreditOrSummaryRow(line)
      ) {
        pendingMerchant = null
        pendingDate = null
        i++
        continue
      }

      val (cashback, cbRanges) = extractCashback(line, pointValueRupees)
      val dateMatch = extractDate(line, nowMs)
      if (dateMatch != null && dateMatch.epochMs > nowMs + DAY_MS) {
        pendingMerchant = null
        pendingDate = null
        i++
        continue
      }
      val amtMatch = extractTransactionAmount(line, cbRanges, hasDate = dateMatch != null || pendingDate != null)

      if (amtMatch == null) {
        if (cashback != null && result.isNotEmpty() && result.last().cashback == null) {
          val prev = result.removeAt(result.lastIndex)
          result.add(prev.copy(cashback = roundPaise(cashback)))
          pendingMerchant = null
          pendingDate = null
        } else {
          if (dateMatch != null) pendingDate = dateMatch.epochMs
          val candidateMerchant = cleanMerchant(line, listOfNotNull(dateMatch?.range) + cbRanges)
          if (candidateMerchant != null && candidateMerchant.length >= 2) {
            pendingMerchant = candidateMerchant
          } else if (dateMatch == null) {
            pendingMerchant = null
          }
        }
        i++
        continue
      }

      val excludedRanges = buildList {
        dateMatch?.range?.let(::add)
        addAll(cbRanges)
        add(amtMatch.range)
      }
      val lineMerchant = cleanMerchant(line, excludedRanges)
      val merchant = lineMerchant ?: pendingMerchant
      val dateMs = dateMatch?.epochMs ?: pendingDate

      var finalCashback =
        cashback
          ?: StatementCashbackParser.extractTrailingTableCashback(
            line = line,
            amountEndInclusive = amtMatch.range.last,
            txnAmount = amtMatch.amount,
            mode = tableRewardMode,
            pointValueRupees = pointValueRupees,
          )
      if (finalCashback == null && i + 1 < lines.size) {
        val next = lines[i + 1]
        if (!StatementCashbackParser.isCashbackCreditOrSummaryRow(next)) {
          val (nextCb, nextCbRanges) = extractCashback(next, pointValueRupees)
          val nextDate = extractDate(next, nowMs)
          val nextAmt = extractTransactionAmount(next, nextCbRanges, hasDate = nextDate != null)
          if (nextCb != null && nextAmt == null) {
            finalCashback = nextCb
            i++
          }
        }
      }

      result.add(
        ImportedTxn(
          amount = roundPaise(amtMatch.amount),
          dateEpochMs = dateMs,
          merchant = merchant,
          cashback = finalCashback?.let(::roundPaise),
        )
      )
      pendingMerchant = null
      pendingDate = null
      i++
    }
    return result
  }

  private data class CsvColumns(
    val date: Int,
    val merchant: Int,
    val amount: Int,
    val cashback: Int,
    val cashbackHeader: String = "",
  )

  private fun parseCsvHeader(line: String): CsvColumns? {
    val cells = splitCsv(line).map { it.trim().lowercase() }
    if (cells.size < 2) return null
    val amountIdx = cells.indexOfFirst { it in setOf("amount", "debit", "spent", "amt", "transaction amount") }
    if (amountIdx < 0) return null
    val dateIdx = cells.indexOfFirst { it in setOf("date", "txn date", "transaction date", "day") }
    val merchantIdx =
      cells.indexOfFirst { it in setOf("payee", "merchant", "description", "narration", "particulars", "details", "name") }
    val cashbackIdx =
      cells.indexOfFirst {
        it in
          setOf(
            "earned",
            "cashback",
            "cashback earned",
            "reward",
            "rewards",
            "rewards earned",
            "reward points",
            "points",
            "points earned",
            "pts",
            "rp",
            "cb",
            "neucoins",
            "kiwis",
          )
      }
    val cbHeader = cashbackIdx.takeIf { it >= 0 }?.let { cells[it] }.orEmpty()
    return CsvColumns(dateIdx, merchantIdx, amountIdx, cashbackIdx, cbHeader)
  }

  private fun parseCsvRow(
    line: String,
    cols: CsvColumns,
    nowMs: Long,
    pointValueRupees: Double?,
  ): ImportedTxn? {
    val cells = splitCsv(line)
    val rawAmt = cells.getOrNull(cols.amount)?.trim() ?: return null
    if (rawAmt.endsWith("cr", ignoreCase = true)) return null
    val amount = parseNumber(rawAmt.replace(Regex("""[₹+\s]|rs\.?|inr|dr|cr""", RegexOption.IGNORE_CASE), "")) ?: return null
    if (amount <= 0.0) return null
    val dateMs = cols.date.takeIf { it >= 0 }?.let { cells.getOrNull(it) }?.let { extractDate(it, nowMs)?.epochMs }
    if (dateMs != null && dateMs > nowMs + DAY_MS) return null
    val merchant =
      cols.merchant
        .takeIf { it >= 0 }
        ?.let { cells.getOrNull(it)?.trim() }
        ?.takeIf { it.isNotBlank() }
        ?.let { cleanMerchant(it, emptyList()) ?: it }
    if (merchant != null && StatementCashbackParser.isCashbackCreditOrSummaryRow(merchant)) return null
    val cashback =
      cols.cashback
        .takeIf { it >= 0 }
        ?.let { cells.getOrNull(it)?.trim() }
        ?.takeIf { it.isNotBlank() }
        ?.let { cell ->
          extractCashback(cell, pointValueRupees).first
            ?: parseNumber(cell.replace(Regex("""[₹+\s]|rs\.?|inr""", RegexOption.IGNORE_CASE), ""))
              ?.let { StatementCashbackParser.convertCsvCell(it, cols.cashbackHeader, pointValueRupees) }
        }
    return ImportedTxn(
      amount = roundPaise(amount),
      dateEpochMs = dateMs,
      merchant = merchant,
      cashback = cashback?.let(::roundPaise),
    )
  }

  private fun splitCsv(line: String): List<String> {
    val out = mutableListOf<String>()
    val cur = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
      val ch = line[i]
      when {
        ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
          cur.append('"')
          i++
        }
        ch == '"' -> inQuotes = !inQuotes
        ch == ',' && !inQuotes -> {
          out.add(cur.toString())
          cur.clear()
        }
        else -> cur.append(ch)
      }
      i++
    }
    out.add(cur.toString())
    return out
  }

  private data class DateMatch(val epochMs: Long, val range: IntRange)
  private data class AmtMatch(val amount: Double, val range: IntRange)

  private fun extractDate(text: String, nowMs: Long): DateMatch? {
    isoDateRx.find(text)?.let { m ->
      val y = m.groupValues[1].toIntOrNull()
      val mo = m.groupValues[2].toIntOrNull()
      val d = m.groupValues[3].toIntOrNull()
      validEpoch(y, mo, d)?.let { return DateMatch(it, m.range) }
    }
    dmyMonRx.find(text)?.let { m ->
      val d = m.groupValues[1].toIntOrNull()
      val mo = months[m.groupValues[2].lowercase()]
      val y = normalizeYear(m.groupValues[3].toIntOrNull())
      validEpoch(y, mo, d)?.let { return DateMatch(it, m.range) }
    }
    mdyMonRx.find(text)?.let { m ->
      val mo = months[m.groupValues[1].lowercase()]
      val d = m.groupValues[2].toIntOrNull()
      val y = normalizeYear(m.groupValues[3].toIntOrNull())
      validEpoch(y, mo, d)?.let { return DateMatch(it, m.range) }
    }
    dmyNumRx.find(text)?.let { m ->
      val d = m.groupValues[1].toIntOrNull()
      val mo = m.groupValues[2].toIntOrNull()
      val y = normalizeYear(m.groupValues[3].toIntOrNull())
      validEpoch(y, mo, d)?.let { return DateMatch(it, m.range) }
    }
    dmyNoYearRx.find(text)?.let { m ->
      val d = m.groupValues[1].toIntOrNull()
      val mo = months[m.groupValues[2].lowercase()]
      inferredYearEpoch(mo, d, nowMs)?.let { return DateMatch(it, m.range) }
    }
    mdyNoYearRx.find(text)?.let { m ->
      val mo = months[m.groupValues[1].lowercase()]
      val d = m.groupValues[2].toIntOrNull()
      inferredYearEpoch(mo, d, nowMs)?.let { return DateMatch(it, m.range) }
    }
    todayRx.find(text)?.let { m ->
      val (y, mo, d) = IndiaTime.date(nowMs)
      validEpoch(y, mo, d)?.let { return DateMatch(it, m.range) }
    }
    yesterdayRx.find(text)?.let { m ->
      val (y, mo, d) = IndiaTime.date(nowMs - DAY_MS)
      validEpoch(y, mo, d)?.let { return DateMatch(it, m.range) }
    }
    return null
  }

  private fun inferredYearEpoch(month: Int?, day: Int?, nowMs: Long): Long? {
    if (month == null || day == null) return null
    val currentYear = IndiaTime.date(nowMs).first
    val epoch = validEpoch(currentYear, month, day) ?: return null
    return if (epoch > nowMs + 7 * DAY_MS) validEpoch(currentYear - 1, month, day) ?: epoch else epoch
  }

  /** [month] as a number or a name. */
  fun dateOf(day: String, month: String, year: String): Long? =
    validEpoch(normalizeYear(year.toIntOrNull()), month.toIntOrNull() ?: months[month.lowercase()], day.toIntOrNull())

  private fun normalizeYear(raw: Int?): Int? =
    when {
      raw == null -> null
      raw in 0..99 -> 2000 + raw
      else -> raw
    }

  private fun validEpoch(year: Int?, month: Int?, day: Int?): Long? {
    if (year == null || month == null || day == null) return null
    if (year !in 2015..2099 || month !in 1..12) return null
    val maxDay =
      when (month) {
        2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
      }
    if (day !in 1..maxDay) return null
    return IndiaTime.startOfDay(year, month, day)
  }

  private fun extractCashback(
    text: String,
    pointValueRupees: Double? = null,
  ): Pair<Double?, List<IntRange>> {
    val ranges = mutableListOf<IntRange>()
    var found: Double? = null

    for (rx in listOf(cbKeywordAfterRx, cbKeywordBeforeRx, plusRupeeRx)) {
      rx.find(text)?.let { m ->
        val value = parseNumber(m.groupValues[1])
        if (value != null && value >= 0.0) {
          if (found == null) found = value
          ranges.add(m.range)
        }
      }
    }

    pointsRx.find(text)?.let { m ->
      val explicitRupees = m.groupValues.getOrNull(3)?.takeIf { it.isNotBlank() }?.let(::parseNumber)
      val pts = parseNumber(m.groupValues[1])
      val unit = m.groupValues[2].lowercase()
      val rate =
        pointValueRupees?.takeIf { it > 0.0 }
          ?: when {
            unit.startsWith("kiwi") -> 0.25
            unit.startsWith("neucoin") -> 1.0
            unit.startsWith("jewel") -> 0.2
            else -> 0.25
          }
      val resolved = explicitRupees ?: pts?.let { it * rate }
      if (resolved != null && resolved >= 0.0) {
        if (found == null) found = resolved
        ranges.add(m.range)
      }
    }

    if (found == null) {
      val (genericPtsRupees, genericRange) =
        StatementCashbackParser.extractInlineGenericPoints(text, pointValueRupees)
      if (genericPtsRupees != null && genericRange != null) {
        found = genericPtsRupees
        ranges.add(genericRange)
      }
    }

    return found to ranges
  }

  private fun extractTransactionAmount(
    text: String,
    excluded: List<IntRange>,
    hasDate: Boolean,
  ): AmtMatch? {
    fun overlaps(range: IntRange) = excluded.any { it.first <= range.last && range.first <= it.last }
    fun isBalanceContext(start: Int): Boolean {
      val prefix = text.substring(maxOf(0, start - 28), start)
      return balanceBeforeRx.containsMatchIn(prefix)
    }

    val currencyMatch =
      currencyAmtRx
        .findAll(text)
        .filterNot { overlaps(it.range) || isBalanceContext(it.range.first) }
        .firstOrNull { m ->
          val suffix = m.groupValues[2].lowercase()
          suffix != "cr"
        }
    if (currencyMatch != null) {
      val value = parseNumber(currencyMatch.groupValues[1])
      if (value != null && value > 0.0) return AmtMatch(value, currencyMatch.range)
    }

    val drMatch =
      drAmtRx
        .findAll(text)
        .filterNot { overlaps(it.range) || isBalanceContext(it.range.first) }
        .firstOrNull()
    if (drMatch != null) {
      val value = parseNumber(drMatch.groupValues[1])
      if (value != null && value > 0.0) return AmtMatch(value, drMatch.range)
    }

    if (hasDate) {
      val decMatch =
        decimalAmtRx
          .findAll(text)
          .filterNot {
            overlaps(it.range) ||
              isBalanceContext(it.range.first) ||
              StatementCashbackParser.isFollowedByCredit(text, it.range.last + 1)
          }
          .firstOrNull()
      if (decMatch != null) {
        val value = parseNumber(decMatch.groupValues[1])
        if (value != null && value > 0.0) return AmtMatch(value, decMatch.range)
      }
    }

    return null
  }

  private fun cleanMerchant(text: String, excluded: List<IntRange>): String? {
    val chars = text.toCharArray()
    for (idx in excluded.flatten()) if (idx in chars.indices) chars[idx] = ' '
    var cleaned =
      String(chars)
        .replace(dateOrRefTokenRx, " ")
        .replace(longDigitsRx, " ")
        .replace(Regex("""\b(?:dr|cr|debit|credit|upi|pos|imps|neft|p2m|p2a|txn|ref|utr|avl|bal)\b""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""[|/•·]+"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim(' ', '-', '_', ':', ';', ',', '.')
    cleaned = noisePrefixRx.replace(cleaned, "").trim()
    if (cleaned.length < 2 || cleaned.none { it.isLetter() }) return null
    return cleaned.take(60)
  }

  private fun parseNumber(raw: String): Double? = raw.replace(",", "").toDoubleOrNull()

  fun roundPaise(value: Double): Double = (value * 100.0).roundToLong() / 100.0

  fun istDay(epochMs: Long): Long {
    val (y, m, d) = IndiaTime.date(epochMs)
    return IndiaTime.startOfDay(y, m, d) / DAY_MS
  }
}
