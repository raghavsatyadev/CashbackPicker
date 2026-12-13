package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import kotlin.math.abs
import kotlin.math.roundToLong

data class ImportedTxn(
  val amount: Double,
  val dateEpochMs: Long?,
  val merchant: String?,
  val cashback: Double?,
)

data class ReconcileMatch(
  val payment: LoggedPayment,
  val imported: ImportedTxn,
  val proposedPayee: String?,
  val proposedEarned: Double?,
)

/**
 * On-device parser and matcher for bank/card statements (PDF text, CSV, or app screenshot text).
 * Never touches the network or leaves the device.
 */
object StatementReconciler {
  private const val DAY_MS = 86_400_000L
  private const val AMOUNT_TOLERANCE = 0.01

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
    Regex("""^\s*(?:opening\s+balance|closing\s+balance|total\s+amount\s+due|minimum\s+amount\s+due|statement\s+period|page\s+\d+|credit\s+limit|available\s+credit)""", RegexOption.IGNORE_CASE)
  private val billPaymentRx =
    Regex("""\b(?:bill\s+payment|payment\s+received|neft\s+payment|bbps\s+payment|autopay\s+thank\s+you)\b""", RegexOption.IGNORE_CASE)
  private val noisePrefixRx =
    Regex("""^(?:upi[-/]|p2m[-/]|p2a[-/]|imps[-/]|neft[-/]|pos\s+|ecom\s+|pur\s+)""", RegexOption.IGNORE_CASE)
  private val longDigitsRx = Regex("""\b\d{7,}\b""")
  private val dateOrRefTokenRx = Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\s*(?:am|pm)?\b""", RegexOption.IGNORE_CASE)

  fun parse(rawText: String): List<ImportedTxn> {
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
      val parsedCsv = lines.drop(1).mapNotNull { parseCsvRow(it, csvHeader) }
      if (parsedCsv.isNotEmpty()) return parsedCsv
    }

    val result = mutableListOf<ImportedTxn>()
    var pendingMerchant: String? = null
    var pendingDate: Long? = null

    var i = 0
    while (i < lines.size) {
      val line = lines[i]
      if (skipLineRx.containsMatchIn(line) || billPaymentRx.containsMatchIn(line)) {
        pendingMerchant = null
        pendingDate = null
        i++
        continue
      }

      val (cashback, cbRanges) = extractCashback(line)
      val dateMatch = extractDate(line)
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

      var finalCashback = cashback
      if (finalCashback == null && i + 1 < lines.size) {
        val next = lines[i + 1]
        val (nextCb, nextCbRanges) = extractCashback(next)
        val nextDate = extractDate(next)
        val nextAmt = extractTransactionAmount(next, nextCbRanges, hasDate = nextDate != null)
        if (nextCb != null && nextAmt == null) {
          finalCashback = nextCb
          i++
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

  fun reconcile(existing: List<LoggedPayment>, imported: List<ImportedTxn>): List<ReconcileMatch> {
    if (existing.isEmpty() || imported.isEmpty()) return emptyList()

    val usedPaymentIds = HashSet<String>()
    val matches = mutableListOf<ReconcileMatch>()

    val dated = imported.filter { it.dateEpochMs != null }
    val dateless = imported.filter { it.dateEpochMs == null }

    for (txn in dated) {
      val txnDay = istDay(txn.dateEpochMs!!)
      val candidates =
        existing.filter { p ->
          p.id !in usedPaymentIds &&
            abs(p.amount - txn.amount) <= AMOUNT_TOLERANCE &&
            abs(istDay(p.atEpochMs) - txnDay) <= 2L
        }
      val best =
        candidates.minWithOrNull(
          compareBy<LoggedPayment> { abs(istDay(it.atEpochMs) - txnDay) }
            .thenByDescending { improvementScore(it, txn) }
            .thenByDescending { it.atEpochMs }
        ) ?: continue
      usedPaymentIds.add(best.id)
      buildMatch(best, txn)?.let(matches::add)
    }

    for (txn in dateless) {
      val candidates =
        existing.filter { p ->
          p.id !in usedPaymentIds && abs(p.amount - txn.amount) <= AMOUNT_TOLERANCE
        }
      val best =
        candidates.maxWithOrNull(
          compareBy<LoggedPayment> { improvementScore(it, txn) }
            .thenBy { it.atEpochMs }
        ) ?: continue
      usedPaymentIds.add(best.id)
      buildMatch(best, txn)?.let(matches::add)
    }

    return matches
  }

  private fun buildMatch(payment: LoggedPayment, imported: ImportedTxn): ReconcileMatch? {
    val cleanImportedName = imported.merchant?.trim()?.takeIf { it.isNotBlank() }
    val currentName = payment.payeeName?.trim()?.takeIf { it.isNotBlank() }
    val proposedPayee =
      if (cleanImportedName != null && !namesEquivalent(currentName, cleanImportedName)) {
        cleanImportedName
      } else {
        null
      }
    val proposedEarned =
      if (imported.cashback != null && imported.cashback >= 0.0 && abs(imported.cashback - payment.earned) > AMOUNT_TOLERANCE) {
        roundPaise(imported.cashback)
      } else {
        null
      }
    if (proposedPayee == null && proposedEarned == null) return null
    return ReconcileMatch(
      payment = payment,
      imported = imported,
      proposedPayee = proposedPayee,
      proposedEarned = proposedEarned,
    )
  }

  private fun improvementScore(payment: LoggedPayment, imported: ImportedTxn): Int {
    var score = 0
    val merchant = imported.merchant?.trim()
    val current = payment.payeeName?.trim()
    if (!merchant.isNullOrBlank()) {
      if (current.isNullOrBlank()) score += 4
      else if (namesEquivalent(current, merchant)) score += 3
      else if (merchant.contains(current, ignoreCase = true) || current.contains(merchant, ignoreCase = true)) score += 2
    }
    if (imported.cashback != null && abs(imported.cashback - payment.earned) > AMOUNT_TOLERANCE) {
      score += if (payment.earned == 0.0) 3 else 1
    }
    return score
  }

  private fun namesEquivalent(a: String?, b: String): Boolean {
    if (a == null) return false
    val normA = a.lowercase().replace(Regex("""\s+"""), " ").trim()
    val normB = b.lowercase().replace(Regex("""\s+"""), " ").trim()
    return normA == normB
  }

  private data class CsvColumns(val date: Int, val merchant: Int, val amount: Int, val cashback: Int)

  private fun parseCsvHeader(line: String): CsvColumns? {
    val cells = splitCsv(line).map { it.trim().lowercase() }
    if (cells.size < 2) return null
    val amountIdx = cells.indexOfFirst { it in setOf("amount", "debit", "spent", "amt", "transaction amount") }
    if (amountIdx < 0) return null
    val dateIdx = cells.indexOfFirst { it in setOf("date", "txn date", "transaction date", "day") }
    val merchantIdx =
      cells.indexOfFirst { it in setOf("payee", "merchant", "description", "narration", "particulars", "details", "name") }
    val cashbackIdx =
      cells.indexOfFirst { it in setOf("earned", "cashback", "reward", "rewards", "cb") }
    return CsvColumns(dateIdx, merchantIdx, amountIdx, cashbackIdx)
  }

  private fun parseCsvRow(line: String, cols: CsvColumns): ImportedTxn? {
    val cells = splitCsv(line)
    val rawAmt = cells.getOrNull(cols.amount)?.trim() ?: return null
    val amount = parseNumber(rawAmt.replace(Regex("""[₹+\s]|rs\.?|inr|dr|cr""", RegexOption.IGNORE_CASE), "")) ?: return null
    if (amount <= 0.0) return null
    val dateMs = cols.date.takeIf { it >= 0 }?.let { cells.getOrNull(it) }?.let { extractDate(it)?.epochMs }
    val merchant =
      cols.merchant
        .takeIf { it >= 0 }
        ?.let { cells.getOrNull(it)?.trim() }
        ?.takeIf { it.isNotBlank() }
        ?.let { cleanMerchant(it, emptyList()) ?: it }
    val cashback =
      cols.cashback
        .takeIf { it >= 0 }
        ?.let { cells.getOrNull(it)?.trim() }
        ?.takeIf { it.isNotBlank() }
        ?.let { cell ->
          extractCashback(cell).first
            ?: parseNumber(cell.replace(Regex("""[₹+\s]|rs\.?|inr""", RegexOption.IGNORE_CASE), ""))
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

  private fun extractDate(text: String): DateMatch? {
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
    return null
  }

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

  private fun extractCashback(text: String): Pair<Double?, List<IntRange>> {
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
        when {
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
          .filterNot { overlaps(it.range) || isBalanceContext(it.range.first) }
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
    for (r in excluded) {
      for (idx in r.first..r.last) {
        if (idx in chars.indices) chars[idx] = ' '
      }
    }
    var cleaned =
      String(chars)
        .replace(dateOrRefTokenRx, " ")
        .replace(longDigitsRx, " ")
        .replace(Regex("""\b(?:dr|cr|debit|credit|upi|pos|imps|neft|p2m|p2a|txn|ref|utr|avl|bal)\b""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""[|/•·]+"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim(' ', '-', '_', ':', ';', ',', '.')
    cleaned = noisePrefixRx.replace(cleaned, "").trim()
    if (cleaned.length < 2) return null
    if (cleaned.all { !it.isLetter() }) return null
    return cleaned.take(60)
  }

  private fun parseNumber(raw: String): Double? = raw.replace(",", "").toDoubleOrNull()

  private fun roundPaise(value: Double): Double = (value * 100.0).roundToLong() / 100.0

  private fun istDay(epochMs: Long): Long {
    val (y, m, d) = IndiaTime.date(epochMs)
    return IndiaTime.startOfDay(y, m, d) / DAY_MS
  }
}
