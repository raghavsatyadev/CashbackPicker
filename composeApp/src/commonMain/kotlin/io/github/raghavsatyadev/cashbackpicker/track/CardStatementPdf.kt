package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource

/** Tells credit card statements from every other PDF in the mailbox, and marks the payments read from them. */
object CardStatementPdf {
  /** In the id of each payment read from a card statement PDF. */
  const val ROW_MARK = "-ccpdf-"
  /** Rows from before the statement check: policies, loan letters, food bills and bank accounts got in too. */
  private const val OLD_ROW_MARK = "-gpdf-"

  private const val SAMPLE_CHARS = 20_000
  private const val TITLE_CHARS = 2_000

  private val notLetters = Regex("[^a-z]+")
  /** Only a card bill asks for a minimum payment. */
  private val minimumDue = Regex("minimum(?:amount|amt|payment|due)|min(?:amount|amt|payment)?due")
  private val card = Regex("creditcard|creditlimit")
  /** Terms booklets and offer letters explain the minimum due with made-up sample purchases. */
  private val termsBooklet = Regex("mostimportanttermsandconditions|keyfactstatement")

  /** Compares letters only, as PDF text often comes out spaced ("M i n i m u m  D u e") or split over lines. */
  fun isCardStatement(text: String): Boolean {
    val letters = text.take(SAMPLE_CHARS).lowercase().replace(notLetters, "")
    return minimumDue.containsMatchIn(letters) &&
      card.containsMatchIn(letters) &&
      !termsBooklet.containsMatchIn(letters.take(TITLE_CHARS))
  }

  private val statement = Regex("statement|stmt|creditcardbill")
  private val cardIssuer = Regex("card|americanexpress|amex")
  private val otherCard = Regex("debitcard|forexcard|prepaidcard|giftcard|travelcard")

  /** Best guess from the mail alone, for a PDF that is still locked. */
  fun looksLikeCardStatement(from: String, subject: String, filename: String): Boolean {
    val document = "$subject $filename".lowercase().replace(notLetters, "")
    return statement.containsMatchIn(document) &&
      cardIssuer.containsMatchIn(document + from.lowercase().replace(notLetters, "")) &&
      !otherCard.containsMatchIn(document)
  }

  private val maskedCard = Regex("""[xX*•]{2,}[\s-]*\d{4}(?!\d)""")
  private val cardEnding = Regex("""[xX*•]{2,}[\s-]*(\d{4})(?!\d)""")

  /** The last four digits of each masked card number in [text]. */
  fun cardEndings(text: String): Set<String> = cardEnding.findAll(text).map { it.groupValues[1] }.toSet()

  private val fourDigits = Regex("""(?<!\d)\d{4}(?!\d)""")

  /** Every four-digit group on the statement, its card's last four among them. Empty when it prints no masked card number. */
  fun digitGroups(text: String): Set<String> =
    if (maskedCard.containsMatchIn(text)) fourDigits.findAll(text).map { it.value }.toSet() else emptySet()

  fun isStatementRow(p: LoggedPayment): Boolean = p.source == PaymentSource.EMAIL && ROW_MARK in p.id

  /** Same rule as `PaymentDao.deleteOldPdfRows`, for backup files. Rows the user gave a card or category stay. */
  fun isOldRow(p: LoggedPayment): Boolean = OLD_ROW_MARK in p.id && p.cardId == null && p.category == null
}
