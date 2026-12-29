package io.github.raghavsatyadev.cashbackpicker.track

import kotlin.time.Clock

/**
 * Purchases in the text of a credit card statement. Every bank prints one as a line that starts with its date and
 * ends with its amount; the summary, the terms and their worked examples never do, so no other line is read.
 * Money coming in (refunds, cashback, bill payments), fees and EMI instalments are not purchases.
 */
internal object CardStatementRows {
  private const val DAY_MS = 86_400_000L
  private const val MAX_NAME = 60

  private const val DATE = """(\d{1,2})[-/ ](\d{1,2}|[A-Za-z]{3,9})[-/ ,]{1,2}(\d{4}|\d{2})\b"""
  private const val AMOUNT = """(\d[\d,]*\.\d{2})"""

  /** "75% 25/10/2026": a chart label can run into the row. HDFC adds "| 18:26". A second date is the posting date. */
  private val rowStart =
    Regex("""^(?:\d{1,3}%\s+)?$DATE[\s|]*(?:\d{1,2}:\d{2}(?::\d{2})?\s+)?(?:\d{1,2}[-/]\d{1,2}[-/]\d{2,4}\s+)?""")

  /** The rupee sign often comes out as "C", "r" or "`". BOBCARD prints the amount twice; HDFC ends rows with an "l". */
  private val rowEnd =
    Regex("""(?:^|\s)(?:(?:INR|Rs\.?|[₹`Cr])\s*)?$AMOUNT(?:\s+$AMOUNT)?\s*(Dr|Cr|D|C)?\.?(?:\s+l)?$""", RegexOption.IGNORE_CASE)

  /** HDFC marks money coming in with a "+" by the amount. "+ 19" there is reward points on a purchase. */
  private val creditSign = Regex("""\+\s*$""")
  /** A purchase abroad prints its own currency first, then the rupees. */
  private val foreignCurrency = Regex("""\s(?:USD|EUR|GBP|AED|SGD|THB|JPY|AUD|CAD|CHF|HKD|MYR|IDR|VND|LKR|NPR|SAR|QAR|OMR|KWD|BHD|CNY|KRW|NZD|ZAR|TRY)$""")
  private val pointsColumn = Regex("""\s+([+-])?\s*(\d{1,5}(?:\.\d{1,2})?)\s*$""")
  private val trailingReward =
    Regex("""\s+([+-])?\s*(?:₹|rs\.?|inr)?\s*(\d{1,5}(?:\.\d{1,2})?)\s*(?:pts|rp|cb)?\s*$""", RegexOption.IGNORE_CASE)
  private const val MAX_CASHBACK_RATIO = 0.25

  private val notPurchase =
    Regex(
      """\b(?:[ics]?gst|emi[ ,]*(?:prin|int)\w*|(?:prin|int) n\w*:|payment received|payment/|bbps|bppy|netbanking|net banking|""" +
        """credit card payment|bill payment|auto ?pay|auto ?debit|refund(?:s|ed)?\b|reversal|cashback|reward points|""" +
        """statement date|due date|payment due|amount due|minimum due|total dues?|credit limit|(?:opening|closing|previous|outstanding) balance|""" +
        """finance charges?|interest charge\w*|fuel surcharge|cash advance|""" +
        """(?:late|annual|joining|renewal|redemption|convenience|processing|over ?limit|membership|payment|transaction|withdrawal|mark-?up)\s+(?:fees?|charges?))""",
      RegexOption.IGNORE_CASE,
    )

  /** YES Bank prints the shop's trade after the reference, and moves a long name to the line above. */
  private val yesReference = Regex("""\s*(?:\bIN[D]?)?\s*-\s*Ref\s*No\b.*$""", RegexOption.IGNORE_CASE)
  private val trade = Regex("""^[A-Za-z&, ]*(?:Stores?|Services|Restaurants?|Merchants?)$""")
  /** IDFC FIRST splits a UPI row over two lines, with the shop on the first. */
  private val idfcUpi = Regex("""^UPICC/[DC]R/\d+/([^/]+)""", RegexOption.IGNORE_CASE)

  private val hdfcReference = Regex("""\s*\(Ref#.*$""", RegexOption.IGNORE_CASE)
  private val leadingReference = Regex("""^(?:[A-Z]\d{4}[A-Z]|\d{6,})\s+""")
  private val upiPrefix = Regex("""^UPI\s*[-_/]\s*""", RegexOption.IGNORE_CASE)
  private val emiPrefix = Regex("""^EMI\s+""", RegexOption.IGNORE_CASE)
  private val gateway = Regex("""^(?:[A-Z]{2,5}\*\s*|(?:RAZ|PYU|RSP|CAS|PTM)\s+)""", RegexOption.IGNORE_CASE)
  private val convertButton = Regex("""\s+Convert$""")
  private val viaCard = Regex("""\s+CREDIT CARD$""", RegexOption.IGNORE_CASE)
  private val country = Regex("""\s+IN(?:D)?$""")
  /** Banks glue the city to the name ("SwiggyBENGALURU"). */
  private val city =
    Regex(
      """\s*(?:BANGALORE|BENGALURU|MUMBAI|NAVI MUMBAI|PUNE|GURGAON|GURUGRAM|NOIDA|NEW DELHI|DELHI|CHENNAI|HYDERABAD|KOLKATA|""" +
        """AHMEDABAD|RAJKOT|SURAT|VADODARA|GANDHINAGAR|JAIPUR|INDORE|LUCKNOW|NAGPUR|THANE|KOCHI|CHANDIGARH)$""",
      RegexOption.IGNORE_CASE,
    )
  /** "PVT LTD", also cut short ("PRIVATE LI"). */
  private val company =
    Regex("""\s+(?:A UNIT OF\b.*|(?:PV|PVT|PRI|PRIV|PRIVA|PRIVAT|PRIVATE)\b.*|LTD|LIM|LIMI|LIMIT|LIMITE|LIMITED)\.?$""", RegexOption.IGNORE_CASE)
  private val spaces = Regex("""\s+""")

  fun parse(
    text: String,
    nowMs: Long = Clock.System.now().toEpochMilliseconds(),
    pointValueRupees: Double? = null,
  ): List<ImportedTxn> {
    val lines = text.lines().map { MaskedAmounts.reveal(it.replace(spaces, " ").trim()) }.filter { it.isNotEmpty() }
    var rewardMode = StatementCashbackParser.TableRewardMode.NONE
    val out = mutableListOf<ImportedTxn>()
    for (i in lines.indices) {
      val line = lines[i]
      val detected = StatementCashbackParser.detectTableRewardMode(line)
      if (detected != null) {
        rewardMode = detected
        continue
      }
      purchase(line, lines.getOrNull(i - 1), nowMs, rewardMode, pointValueRupees)?.let(out::add)
    }
    return out
  }

  private fun purchase(
    line: String,
    above: String?,
    nowMs: Long,
    rewardMode: StatementCashbackParser.TableRewardMode,
    pointValueRupees: Double?,
  ): ImportedTxn? {
    val start = rowStart.find(line) ?: return null
    val (day, month, year) = start.destructured
    val date = StatementTextParser.dateOf(day, month, year)?.takeIf { it <= nowMs + DAY_MS } ?: return null
    var rest = line.substring(start.range.last + 1)
    var trailingRewardVal: Double? = null
    var end = rowEnd.find(rest)
    if (end == null && rewardMode != StatementCashbackParser.TableRewardMode.NONE) {
      val trail = trailingReward.find(rest)
      if (trail != null) {
        val beforeTrail = rest.substring(0, trail.range.first)
        val trimmedEnd = rowEnd.find(beforeTrail)
        if (trimmedEnd != null) {
          end = trimmedEnd
          rest = beforeTrail
          if (trail.groupValues[1] != "-") {
            trailingRewardVal = trail.groupValues[2].toDoubleOrNull()
          }
        }
      }
    }
    if (end == null) return null
    if (end.groupValues[3].startsWith("c", ignoreCase = true)) return null
    val abroad = foreignCurrency.containsMatchIn(rest.substring(0, end.range.first))
    val printed = end.groupValues[2].takeIf { abroad && it.isNotEmpty() } ?: end.groupValues[1]
    val amount = printed.replace(",", "").toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null

    var body = rest.substring(0, end.range.first)
    if (creditSign.containsMatchIn(body)) return null
    if (abroad) body = body.replace(foreignCurrency, "")
    val preAmountReward = pointsColumn.find(body)
    body = body.replace(pointsColumn, "").trim()
    val wrapped = above?.takeIf { rowStart.find(it) == null }
    val upiShop = wrapped?.let { idfcUpi.find(it)?.groupValues?.get(1) }
    val raw =
      when {
        upiShop != null -> upiShop
        body.isEmpty() || trade.matches(body) && wrapped != null && yesReference.containsMatchIn(wrapped) -> wrapped ?: return null
        else -> idfcUpi.find(body)?.groupValues?.get(1) ?: body
      }
    if (notPurchase.containsMatchIn(raw)) return null
    val name = shopName(raw) ?: return null

    val secondAmtVal =
      if (!abroad && end.groupValues[2].isNotEmpty()) end.groupValues[2].replace(",", "").toDoubleOrNull() else null
    val cashback =
      extractRowCashback(
        amount = amount,
        rewardMode = rewardMode,
        pointValueRupees = pointValueRupees,
        preAmount = preAmountReward,
        secondAmount = secondAmtVal,
        trailingVal = trailingRewardVal,
      )
    return ImportedTxn(
      amount = StatementTextParser.roundPaise(amount),
      dateEpochMs = date,
      merchant = name,
      cashback = cashback?.let(StatementTextParser::roundPaise),
    )
  }

  private fun extractRowCashback(
    amount: Double,
    rewardMode: StatementCashbackParser.TableRewardMode,
    pointValueRupees: Double?,
    preAmount: MatchResult?,
    secondAmount: Double?,
    trailingVal: Double?,
  ): Double? {
    fun toRupees(rawVal: Double?, mode: StatementCashbackParser.TableRewardMode): Double? {
      if (rawVal == null || rawVal <= 0.0) return null
      val rupees = StatementCashbackParser.convertTableValue(rawVal, mode, pointValueRupees) ?: return null
      return rupees.takeIf { it > 0.0 && it <= amount * MAX_CASHBACK_RATIO }
    }
    if (rewardMode != StatementCashbackParser.TableRewardMode.NONE) {
      trailingVal?.let { toRupees(it, rewardMode) }?.let { return it }
      if (secondAmount != null && secondAmount != amount) {
        toRupees(secondAmount, rewardMode)?.let { return it }
      }
      if (preAmount != null && preAmount.groupValues[1] != "-") {
        toRupees(preAmount.groupValues[2].toDoubleOrNull(), rewardMode)?.let { return it }
      }
      return null
    }
    // Without a recognized header, only an explicit "+ N" points/cashback column before the amount is trusted.
    if (preAmount != null && preAmount.groupValues[1] == "+") {
      val fallbackMode =
        if (pointValueRupees != null && pointValueRupees > 0.0) StatementCashbackParser.TableRewardMode.REWARD_POINTS
        else StatementCashbackParser.TableRewardMode.CASHBACK_RUPEES
      return toRupees(preAmount.groupValues[2].toDoubleOrNull(), fallbackMode)
    }
    return null
  }

  private fun shopName(raw: String): String? {
    var name = raw.replace(yesReference, "").replace(hdfcReference, "").replace(leadingReference, "")
    name = name.replace(upiPrefix, "").replace(emiPrefix, "").replace(gateway, "").replace('_', ' ')
    name = name.replace(convertButton, "").replace(viaCard, "").replace(country, "")
    // "NAVI MUMBAI" on its own stays: a name is never cut down to nothing.
    name.replace(city, "").takeIf { hasLetters(it) }?.let { name = it.replace(country, "") }
    name.replace(company, "").takeIf { hasLetters(it) }?.let { name = it }
    name = name.replace(spaces, " ").trim(' ', '-', ':', ',', '.', '*', '/')
    return name.take(MAX_NAME).takeIf(::hasLetters)
  }

  private fun hasLetters(s: String) = s.count { it.isLetter() } >= 2

  private val rupeeGlyph = Regex("""\sC l$""")
  /** Lines of the terms, fee tables and account summary. */
  private val statementText =
    Regex(
      """inform you that|i understand|lakhs|maximum|minimum of|up to \d|illustration|per (?:statement|charge slip)|calculated as|multiples of|""" +
        """less than none|platform ?fee|surcharge on|amount payable|previous (?:balance|statement)|download your bill|\brs\.? ?\d|(?-i:^(?:[a-z]|i{2,3}|iv|vi{1,3}|ix)\. )""",
      RegexOption.IGNORE_CASE,
    )
  private val yesTrades = setOf("retailoutletservices", "miscellaneousstores", "businessservices", "contractedservices", "utilityservices", "clothingstores", "agriculturalservices")
  /** "UPI_KALKI ENTERPRISE IND - No: RT26..." or "75% NETFLIX DI SI MUMBAI IN 0": the shop with the rest of its row. */
  private val oldYesReference = Regex("""\s*(?:\bIND?)?\s*-\s*(?:Ref\s*)?No:.*$""", RegexOption.IGNORE_CASE)
  private val percentLabel = Regex("""^\d{1,3}%\s+""")

  /** What an older version should have put on a payment instead of [name]: the shop alone, or null for text that names none. */
  fun repairedPayee(name: String): String? {
    if (
      rupeeGlyph.containsMatchIn(name) ||
        statementText.containsMatchIn(name) ||
        !StatementReconciler.isCleanPdfMerchant(name) ||
        name.lowercase().filter { it.isLetter() } in yesTrades
    )
      return null
    val row = name.replace(percentLabel, "").replace(pointsColumn, "")
    if (row != name && city.containsMatchIn(row.replace(country, ""))) return shopName(row)
    val shop = name.replace(oldYesReference, "")
    return if (shop != name || shop.startsWith("UPI_")) shopName(shop) else name
  }
}
