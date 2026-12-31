package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource

enum class TxnKind {
  DEBIT,
  REFUND,
}

enum class Instrument {
  CREDIT_CARD,
  DEBIT_CARD,
  BANK_ACCOUNT,
  UNKNOWN,
}

/** What one alert says, without the alert text. */
data class ParsedTxn(
  val amount: Double,
  val kind: TxnKind,
  val instrument: Instrument,
  val last4: String?,
  /** [SenderRule.bank] when known. */
  val bank: String?,
  val merchant: String?,
  val vpa: String?,
  val atEpochMs: Long,
  val source: PaymentSource,
  /** 0..1; low scores go to review instead of the log. */
  val confidence: Double,
)

/**
 * Reads Indian bank and UPI alerts (SMS, notifications, mail snippets). Pure and offline: it
 * never touches the network. Ideas from open-source SMS parsers; no code copied.
 */
object TxnParser {
  private const val AMOUNT = """(?:rs\.?|inr|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
  private val amountRx = Regex(AMOUNT, RegexOption.IGNORE_CASE)
  private val balanceBefore = Regex("""(avl|avbl|available|bal|balance|limit)\W{0,4}\w{0,8}\W{0,4}$""", RegexOption.IGNORE_CASE)
  private val notTxn =
    Regex(
      """\b(otp|one[ -]time password|total (amt |amount )?due|min(imum)?\.? (amt |amount )?due|statement|requested|request(ed)? money|will be debited|is due|scheduled|reminder|cashback|(?:happy|hp|hp\s*pay|loyalty|reward|bonus)\s*coins?|coins?\s+(?:credited|earned|added|redeemed|expired|balance|awarded)|(?:credited|earned|received|won|got)\s+(?:with\s+)?\d[\d,.]*\s+coins?|neucoins?|supercoins?|scapia\s*coins?|cred\s*coins?|jupiter\s*jewels?|xtrarewards?|bluchips?|mycash|supercash|(?:zillion|payback|cashback|reward|loyalty)\s+points?)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val refundRx = Regex("""\b(refund(ed)?|reversal|reversed)\b""", RegexOption.IGNORE_CASE)
  /** Refunds that haven't happened, and fees or interest given back, which were never a purchase. */
  private val notRefundRx =
    Regex(
      """\b(initiated|(?:will|would|shall|to) be (?:credited|refunded|reversed|processed|posted|initiated)|request(?:ed)?|declined|failed|rejected|unsuccessful|in process|under process|if debited)\b|\b(?:fees?|charges?|surcharge|interest|gst|emi)\b.{0,30}\b(?:refund|revers)|\b(?:refund(?:ed)?|reversal|reversed)\b.{0,40}\b(?:fees?|charges?|surcharge|interest|gst|emi)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val refundAmountRx =
    Regex("""\b(?:refund(?:ed)?|reversal|reversed)\b\s*(?:(?:amount|amt)\s*)?(?:(?:of|with|for|by)\s+)?$AMOUNT""", RegexOption.IGNORE_CASE)
  /** "credited to your card" names the card, so only "from", "by" and "at" name the shop. */
  private val refundMerchantRx =
    Regex(
      """\b(?:from|by|at)\s+([A-Za-z0-9][A-Za-z0-9 &._'@*-]{1,40}?)(?=\s+(?:on|via|ref|upi|avl|avbl|using|txn|for|to|has|have|is|was|dated|credited|processed|and|of|in)\b|[.,;:]|\s*$)""",
      RegexOption.IGNORE_CASE,
    )
  private val bankOrDateRx = Regex("""\b(bank|card|account)\b|^\d{1,2}\b|^(rs|inr)\b""", RegexOption.IGNORE_CASE)
  private val debitRx =
    Regex("""\b(spent|debited|paid|sent|used|purchase|charged|withdrawn|txn of|transaction of)\b""", RegexOption.IGNORE_CASE)
  private val cardLast4 =
    Regex("""\bcard\b[^0-9]{0,24}?(?:[x*•.]{1,}\s?)?(\d{4})\b""", RegexOption.IGNORE_CASE)
  private val accountLast4 =
    Regex(
      """\b(?:a/c|acct|account|ac)\b[^0-9]{0,20}?(?:[x*•.]+|ending(?:\s+(?:with|in))?|no\.?)\s?(\d{3,6})\b""",
      RegexOption.IGNORE_CASE,
    )
  private val bankAccountRx =
    Regex(
      """\b(?:from|in|via)\s+(?:your\s+)?(?:savings\s+|current\s+|salary\s+|bank\s+)?(?:a/c|acct|account|ac)\b|\b(?:savings|current|salary)\s+(?:a/c|acct|account)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val nonCardInstrumentRx = Regex("""\b(?:fastag|netc)\b""", RegexOption.IGNORE_CASE)
  private val maskedLast4 = Regex("""(?:[xX*•]{2,}|ending(?: with| in)?)\s?(\d{4})\b""")
  private val vpaRx = Regex("""\b([a-zA-Z0-9._-]{2,}@[a-zA-Z][a-zA-Z0-9]{1,})\b""")
  private val merchantRx =
    Regex(
      """\b(?:at|to|towards)\s+([A-Za-z0-9][A-Za-z0-9 &._'@-]{1,40}?)(?=\s+(?:on|via|ref|upi|avl|avbl|using|from|txn|for)\b|[.,;:]|\s*$)""",
      RegexOption.IGNORE_CASE,
    )
  private val helplineTailRx =
    Regex(
      """\b(?:(?:if\s+)?not\s+(?:you|done\s+by\s+you|authori[sz]ed)|if\s+you\s+(?:did|have)\s+not|to\s+block|sms\s+\S+.*?\bto|call\s+(?:\+?\d[\d\s-]{3,}\d|us|bank|phonebanking|helpline|toll|customer|support|immediately|at\s+once)|report\s+(?:at|to|it|this|fraud|unauthori[sz]ed|immediately|if))\b.*$""",
      RegexOption.IGNORE_CASE,
    )
  private val sentenceActionTailRx =
    Regex("""(?:[.,;!?]\s*|^)\b(?:call|report)\b.*$""", RegexOption.IGNORE_CASE)
  private val notMerchant = Regex("""^(your|you|a/c|ac|card|the|xx)\b""", RegexOption.IGNORE_CASE)
  /** "THE MITHAI COMPANY" and "The Body Shop" are shops, "the merchant" is not. */
  private val shopWithThe =
    Regex("""^(?:THE|The) (?!(?i:merchant|bank|card|account|customer|user|transaction|amount)\b)[A-Z0-9][A-Za-z0-9]""")
  /** The bank talking, not a shop: "We wish to inform you that Rs. 325", "Paid to HDFC Bank. That was fast". */
  private val proseRx =
    Regex(
      """\b(?:inform|notify|advise|let|remind|update|tell)\s+you\b|\byou that\b|\bthat (?:was|is|has|were|your|rs|inr)\b|\s(?:rs|inr)$""",
      RegexOption.IGNORE_CASE,
    )
  private val phoneOrDigitsRx = Regex("""^\d{5,}""")
  private val fraudKeywordRx =
    Regex(
      """\b(if not you|not done by you|not authori[sz]ed|block|blkcc|helpline|unauthori[sz]ed|fraud|report|toll[- ]?free)\b""",
      RegexOption.IGNORE_CASE,
    )

  fun parse(alert: RawAlert, templates: AlertTemplates = AlertTemplates.Default): ParsedTxn? {
    val text = alert.text.replace('\n', ' ').trim()
    if (notTxn.containsMatchIn(text)) return null
    val refund = refundRx.containsMatchIn(text)
    if (!refund && !debitRx.containsMatchIn(text)) return null
    if (refund && notRefundRx.containsMatchIn(text)) return null
    val amount = (if (refund) refundAmount(text) else null) ?: amount(text) ?: return null
    val rule = templates.ruleFor(alert.sender) ?: templates.bankInText(text)
    val instrument = instrument(text)
    val last4 = if (instrument == Instrument.BANK_ACCOUNT) null else last4(text)
    val vpa = vpaRx.find(text)?.groupValues?.get(1)
    val merchantText = text.replace(helplineTailRx, "").replace(sentenceActionTailRx, "").trim()
    val merchant =
      if (refund) {
        refundMerchantRx
          .findAll(merchantText)
          .map { it.groupValues[1].trim() }
          .firstOrNull { isValidMerchant(it) && !bankOrDateRx.containsMatchIn(it) }
      } else {
        merchantRx.findAll(merchantText).map { it.groupValues[1].trim().removePrefix("UPI_") }.firstOrNull(::isValidMerchant)
      }
    var confidence = 0.5
    if (templates.ruleFor(alert.sender) != null) confidence += 0.2
    if (last4 != null) confidence += 0.15
    if (merchant != null || vpa != null) confidence += 0.1
    if (instrument == Instrument.CREDIT_CARD) confidence += 0.05
    return ParsedTxn(
      amount = amount,
      kind = if (refund) TxnKind.REFUND else TxnKind.DEBIT,
      instrument = instrument,
      last4 = last4,
      bank = rule?.bank,
      merchant = merchant,
      vpa = vpa,
      atEpochMs = alert.atEpochMs,
      source = alert.source,
      confidence = confidence.coerceAtMost(1.0),
    )
  }

  /** The amount next to the word refund, for a text that also names the purchase amount. */
  private fun refundAmount(text: String): Double? =
    refundAmountRx.find(text)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()?.takeIf { it > 0 }

  /** First rupee amount that isn't a balance or limit. */
  private fun amount(text: String): Double? =
    amountRx
      .findAll(text)
      .firstOrNull { m -> !balanceBefore.containsMatchIn(text.substring(maxOf(0, m.range.first - 24), m.range.first)) }
      ?.groupValues
      ?.get(1)
      ?.replace(",", "")
      ?.toDoubleOrNull()
      ?.takeIf { it > 0 }

  /** What an alert says was paid with, without requiring the rest of it to parse. */
  fun instrumentOf(text: String): Instrument = instrument(text.replace('\n', ' '))

  fun isBankAccountOrDebitCard(text: String): Boolean =
    instrumentOf(text).let { it == Instrument.BANK_ACCOUNT || it == Instrument.DEBIT_CARD }

  /** True when [text] is clearly a non-transaction alert (OTP, coins/rewards, reminder, etc.). */
  fun isNonTransaction(text: String): Boolean = notTxn.containsMatchIn(text.replace('\n', ' '))

  private fun instrument(text: String): Instrument {
    val lower = text.lowercase()
    return when {
      "debit card" in lower -> Instrument.DEBIT_CARD
      "credit card" in lower || Regex("""\bcard\b""").containsMatchIn(lower) -> Instrument.CREDIT_CARD
      accountLast4.containsMatchIn(text) || bankAccountRx.containsMatchIn(text) || nonCardInstrumentRx.containsMatchIn(text) ->
        Instrument.BANK_ACCOUNT
      else -> Instrument.UNKNOWN
    }
  }

  fun isValidMerchant(candidate: String): Boolean {
    val trimmed = candidate.trim()
    if (trimmed.isEmpty()) return false
    if (notMerchant.containsMatchIn(trimmed) && !shopWithThe.containsMatchIn(trimmed)) return false
    if (proseRx.containsMatchIn(trimmed)) return false
    if (phoneOrDigitsRx.containsMatchIn(trimmed)) return false
    if (fraudKeywordRx.containsMatchIn(trimmed)) return false
    val digits = trimmed.count { it.isDigit() }
    val letters = trimmed.count { it.isLetter() }
    return digits < 5 || letters > digits
  }

  private fun last4(text: String): String? =
    (cardLast4.find(text) ?: maskedLast4.find(text))?.groupValues?.get(1)
}
