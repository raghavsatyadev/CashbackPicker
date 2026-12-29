package io.github.raghavsatyadev.cashbackpicker.track

/**
 * Deterministic cashback & reward-point extraction helpers for bank/card statements:
 * tabular reward column detection, trailing column parsing, standalone cashback credit / summary
 * filtering, and point-to-rupee conversion.
 */
internal object StatementCashbackParser {
  private const val MAX_CASHBACK_RATIO = 0.25

  enum class TableRewardMode {
    NONE,
    CASHBACK_RUPEES,
    REWARD_POINTS,
    NEUCOINS,
    KIWIS,
  }

  private val tableContextRx =
    Regex(
      """\b(?:date|description|particulars|narration|merchant|transaction|amount|debit)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val headerNeuCoinsRx = Regex("""\bneucoins?\b""", RegexOption.IGNORE_CASE)
  private val headerKiwisRx = Regex("""\bkiwis?\b""", RegexOption.IGNORE_CASE)
  private val headerPointsRx =
    Regex("""\b(?:reward\s+points?|points?\s+earned|reward\s+pts|points|pts|rp)\b""", RegexOption.IGNORE_CASE)
  private val headerCashbackRx =
    Regex("""\b(?:cashback|cb|earned|rewards?)\b""", RegexOption.IGNORE_CASE)

  private val cashbackCreditRowRx =
    Regex(
      """\b(?:cashback\s+credit|reward\s+cashback|cashback\s+reversal|cashback\s+reversed|statement\s+cashback|reward\s+redemption|cashback\s+adjustment|credit\s+cashback)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val cashbackSummaryLineRx =
    Regex(
      """^\s*(?:total\s+cashback|cashback\s+earned|total\s+reward\s+points?|reward\s+points?\s+earned|points?\s+earned(?:\s+this\s+month)?|total\s+rewards?\s+earned|neucoins?\s+earned|kiwis?\s+earned)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val cashbackCueRx =
    Regex(
      """\b(?:cashback|reward\s+points?|points?\s+earned|neucoins?|kiwis?|jewels?|cb|rewards?\s+earned|\d+\s*(?:pts|rp))\b""",
      RegexOption.IGNORE_CASE,
    )
  private val inlineGenericPointsRx =
    Regex(
      """(?:\+\s*)?\b([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:reward\s+points?|points?|pts|rp)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val trailingNumberRx =
    Regex("""(?:\+\s*)?(?:₹|rs\.?|inr)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:pts|rp|cb|cr)?\s*$""", RegexOption.IGNORE_CASE)
  private val crSuffixRx = Regex("""^\s*(?:cr|credit)\b""", RegexOption.IGNORE_CASE)

  fun detectTableRewardMode(line: String): TableRewardMode? {
    if (!tableContextRx.containsMatchIn(line)) return null
    return when {
      headerNeuCoinsRx.containsMatchIn(line) -> TableRewardMode.NEUCOINS
      headerKiwisRx.containsMatchIn(line) -> TableRewardMode.KIWIS
      headerPointsRx.containsMatchIn(line) -> TableRewardMode.REWARD_POINTS
      headerCashbackRx.containsMatchIn(line) -> TableRewardMode.CASHBACK_RUPEES
      else -> null
    }
  }

  fun isCashbackCreditOrSummaryRow(line: String): Boolean =
    cashbackCreditRowRx.containsMatchIn(line) || cashbackSummaryLineRx.containsMatchIn(line)

  fun hasCashbackCues(rawText: String): Boolean = cashbackCueRx.containsMatchIn(rawText)

  fun isFollowedByCredit(line: String, endExclusive: Int): Boolean {
    if (endExclusive >= line.length) return false
    return crSuffixRx.containsMatchIn(line.substring(endExclusive))
  }

  fun extractInlineGenericPoints(
    text: String,
    pointValueRupees: Double?,
  ): Pair<Double?, IntRange?> {
    if (pointValueRupees == null || pointValueRupees <= 0.0) return null to null
    val match = inlineGenericPointsRx.find(text) ?: return null to null
    val pts = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null to null
    if (pts < 0.0) return null to null
    return (pts * pointValueRupees) to match.range
  }

  fun extractTrailingTableCashback(
    line: String,
    amountEndInclusive: Int,
    txnAmount: Double,
    mode: TableRewardMode,
    pointValueRupees: Double?,
  ): Double? {
    if (mode == TableRewardMode.NONE || txnAmount <= 0.0) return null
    val start = amountEndInclusive + 1
    if (start >= line.length) return null
    val tail = line.substring(start).trim()
    if (tail.isEmpty() || tail == "-" || tail == "--") return null
    val match = trailingNumberRx.find(tail) ?: return null
    val rawVal = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
    if (rawVal <= 0.0) return null
    val rupees = convertValue(rawVal, mode, pointValueRupees) ?: return null
    return rupees.takeIf { it > 0.0 && it <= txnAmount * MAX_CASHBACK_RATIO }
  }

  fun convertCsvCell(
    rawVal: Double,
    headerLower: String,
    pointValueRupees: Double?,
  ): Double? {
    if (rawVal < 0.0) return null
    val mode =
      when {
        headerNeuCoinsRx.containsMatchIn(headerLower) -> TableRewardMode.NEUCOINS
        headerKiwisRx.containsMatchIn(headerLower) -> TableRewardMode.KIWIS
        headerPointsRx.containsMatchIn(headerLower) -> TableRewardMode.REWARD_POINTS
        else -> TableRewardMode.CASHBACK_RUPEES
      }
    return convertValue(rawVal, mode, pointValueRupees)
  }

  fun convertTableValue(
    rawVal: Double,
    mode: TableRewardMode,
    pointValueRupees: Double?,
  ): Double? = convertValue(rawVal, mode, pointValueRupees)

  private fun convertValue(
    rawVal: Double,
    mode: TableRewardMode,
    pointValueRupees: Double?,
  ): Double? =
    when (mode) {
      TableRewardMode.NONE -> null
      TableRewardMode.CASHBACK_RUPEES -> rawVal
      TableRewardMode.REWARD_POINTS ->
        pointValueRupees?.takeIf { it > 0.0 }?.let { rawVal * it }
      TableRewardMode.NEUCOINS -> rawVal * (pointValueRupees?.takeIf { it > 0.0 } ?: 1.0)
      TableRewardMode.KIWIS -> rawVal * (pointValueRupees?.takeIf { it > 0.0 } ?: 0.25)
    }
}
