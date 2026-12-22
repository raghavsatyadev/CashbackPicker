package io.github.raghavsatyadev.cashbackpicker.merchant

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.smart.CategoryMemory
import io.github.raghavsatyadev.cashbackpicker.track.CardStatementPdf
import kotlinx.serialization.Serializable

/** The only thing that ever leaves the phone when donating: no amounts, dates, cards or UPI IDs. */
@Serializable
data class DonatedMerchant(
  val name: String,
  val mcc: String? = null,
  val category: Category? = null,
  /** True when the app knows the brand but the user filed it under another category. */
  val correction: Boolean? = null,
)

@Immutable
data class DonationRow(
  /** `MerchantText.normalize(name)`. */
  val key: String,
  val merchant: DonatedMerchant,
  /** Ticked by default; false means "might be a person". */
  val strong: Boolean,
  val correction: Boolean,
)

/** Picks the shop names worth sending to the catalogue from the user's own history. Pure. */
object MerchantDonation {
  const val MAX_ROWS = 150
  private const val MAX_NAME = 40
  private const val MIN_LETTERS = 3

  /** Anything that smells of a handle, link, number, money, date, spaced PDF text or raw bank alert drops the name. */
  private val rejects =
    listOf(
      Regex("@|http|www\\.|\\.com/"),
      // Phone, account, reference, last4, UTR and RRN numbers.
      Regex("\\d{4,}"),
      Regex("[x*]{2,}\\d+"),
      Regex("(?:\\brs\\.?|\\binr|₹)\\s*\\d"),
      // Decimals / comma-grouped amounts (e.g. "41,238.23", "200.00") leaked from PDF statements or bills.
      Regex("\\d,\\d{2,3}|\\d\\.\\d{2}\\b"),
      Regex("\\d{1,2}[-/]\\d{1,2}[-/]\\d{2,4}"),
      // Space-separated statement dates (e.g. "01 09 24").
      Regex("\\b\\d{2}\\s+\\d{2}\\s+\\d{2}\\b"),
      Regex("\\d{1,2}[-/ ](?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)"),
      Regex("\\d{1,2}:\\d{2}"),
      Regex("^\\s*(?:upi[/-]|info:|a/c|ach\\s+d|(?:imps|neft|rtgs|ref|txn|p2a|p2m|vpa)(?![a-z]))"),
      // Gateway QR / truncated handle noise (e.g. "-PAYTMQR1RVKZS0L", "-AMZNLPA-").
      Regex("paytmqr|amznlpa|okaxis|okicici|okhdfc|oksbi|ybl\\b|ibl\\b"),
      // Spaced-out PDF text (4+ consecutive single-letter tokens like "A d d : R o a d").
      Regex("(?:\\b[a-z]\\s+){4,}"),
      // Policy / salary / receipt / sentence noise from non-transaction PDFs.
      Regex("\\b(?:salary|deductible|premium|policy|insured|hospitalization|liability|depreciation|ex-showroom|prepayment|order id|roadside|ambulance|compassionate|subtotal|total|cgst|sgst|igst|stamp duty|vaccination|maternity|coverage|repayable|cheque|demand draft|download|received|thanks|membership|canceled|cancelled|threshold|multiples|lakhs|receipt|bill|please|understand|covered|reimbursement|platform fee|delivery charge|tax calculation|t axes|t otal)\\b"),
      // First-person / legal clause sentences rather than shop names.
      Regex("\\b(?:that|which|would|inform you|up to|upto|oater|benefit payment|battery amount)\\b"),
    )

  private val generic =
    ("upi pay payment payments transfer txn ref pos merchant debit credit card bank neft imps " +
        "to at by for from via info online " +
        // A bank on its own is the alert's sender, not a shop.
        "axis icici hdfc sbi kotak hsbc idfc rbl yes indusind federal")
      .split(' ')
      .toSet()

  /** Banks cut names at a fixed width: "... private limited" ends as "p", "pr", "priva", "limit". */
  private val cutLegal = Regex("p|pv|pr|pri|priv|priva|privat|privatet|lim|limi|limit|limite")
  private val dangling = setOf("and", "of", "the", "n", "for", "in")
  /** The shortest width a bank cuts at; a shorter name's last letter is really its own. */
  private const val CUT_WIDTH = 18

  private val fourDigits = Regex("\\d{4}")

  private class Sighting(
    val name: String,
    val mcc: String?,
    val picked: Category?,
    val derived: Category?,
    val strong: Boolean,
    val correction: Boolean,
  )

  fun collect(payments: List<LoggedPayment>, wallet: Wallet, catalog: Catalog): List<DonationRow> {
    // A name marked as a person on any payment stays out, even where another copy lacks the VPA.
    val people =
      payments.filter { isPerson(it, wallet) }.mapNotNullTo(mutableSetOf()) { sanitizeName(it.payeeName) }
    return payments
      .mapNotNull { sighting(it, wallet, catalog) }
      .filterNot { it.name in people }
      .groupBy { it.name }
      .map { (name, seen) -> row(name, seen) }
      .sortedWith(
        compareByDescending<DonationRow> { it.correction }.thenByDescending { it.strong }.thenBy { it.key }
      )
      .take(MAX_ROWS)
  }

  private fun isPerson(p: LoggedPayment, wallet: Wallet): Boolean {
    if (p.mcc == "0000") return true
    val k = CategoryMemory.key(p.payeeVpa)
    return k.isNotEmpty() && wallet.payeeOverrides[k] == PayeeKind.PERSON
  }

  private fun sighting(p: LoggedPayment, wallet: Wallet, catalog: Catalog): Sighting? {
    // "Paid elsewhere" names are the user's free-text note, not a shop board.
    if (p.source == PaymentSource.MANUAL) return null
    val name = sanitizeName(p.payeeName) ?: return null
    if (isPerson(p, wallet)) return null
    val k = CategoryMemory.key(p.payeeVpa)
    // Alert rows have no VPA; a stray "" override must not vouch for all of them.
    val override = if (k.isEmpty()) null else wallet.categoryOverrides[k]
    val markedShop = k.isNotEmpty() && wallet.payeeOverrides[k] == PayeeKind.SHOP
    val mcc = validMcc(p.mcc)
    val userCategory = override ?: p.category
    val match = MerchantClassifier.classify(p.payeeName, p.payeeVpa, catalog.merchants)

    var correction = false
    if (match?.isBrand == true) {
      // Known brand: only the user's disagreement is news. A category that came from the MCC is not.
      correction = userCategory != null && userCategory != match.category && (override != null || mcc == null)
      if (!correction) return null
    }

    val strong =
      mcc != null ||
        markedShop ||
        userCategory != null ||
        match?.confidence == Confidence.GUESS
    // Small shops are often registered under the owner's name; UPI on a credit card is shop-only.
    val weak =
      p.funding == Funding.RUPAY_CREDIT && p.cardId?.let { catalog.card(it) }?.kind == CardKind.CREDIT ||
        CardStatementPdf.isStatementRow(p)
    if (!strong && !weak) return null

    return Sighting(name, mcc, userCategory, MccCategories.of(mcc) ?: match?.category, strong, correction)
  }

  private fun row(name: String, seen: List<Sighting>): DonationRow {
    val correction = seen.any { it.correction }
    val merchant =
      DonatedMerchant(
        name = name,
        mcc = mostCommon(seen.mapNotNull { it.mcc }),
        category =
          mostCommon(seen.mapNotNull { it.picked }) ?: mostCommon(seen.mapNotNull { it.derived }),
        correction = if (correction) true else null,
      )
    return DonationRow(MerchantText.normalize(name), merchant, seen.any { it.strong }, correction)
  }

  private fun <T> mostCommon(values: List<T>): T? =
    values.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

  /** The lower-case form `rules.json` names use, or null when the text isn't safely a shop name. */
  fun sanitizeName(raw: String?): String? {
    if (raw == null) return null
    val text = raw.lowercase().trim()
    if (rejects.any { it.containsMatchIn(text) }) return null
    val cleaned = text.replace(Regex("^upi[\\s/_-]+"), "")
    val words = MerchantText.tokens(cleaned).filter { word -> word.count { it.isDigit() } < 3 }
    if (words.all { it in generic }) return null
    val kept = dropCutEnd(words, cleaned.length)
    if (kept.all { it in generic }) return null
    val name = cut(kept.joinToString(" "))
    // Drop fragment rows that are mostly single-letter tokens or start with a bare list number ("1. ", "a. ").
    if (Regex("^\\d+\\.?\\s").containsMatchIn(cleaned)) return null
    if (Regex("^[a-d]\\.\\s").containsMatchIn(cleaned)) return null
    if (words.size >= 4 && words.count { it.length == 1 } * 2 >= words.size) return null
    return name.takeIf { n -> n.count { it.isLetter() } >= MIN_LETTERS }
  }

  private fun dropCutEnd(words: List<String>, rawLength: Int): List<String> {
    val whole = words.dropLastWhile { cutLegal.matches(it) }
    if (rawLength < CUT_WIDTH || whole.lastOrNull()?.length != 1) return whole.ifEmpty { words }
    return whole.dropLast(1).dropLastWhile { it in dangling }.ifEmpty { words }
  }

  private fun cut(name: String): String {
    if (name.length <= MAX_NAME) return name
    val space = name.lastIndexOf(' ', MAX_NAME)
    return name.substring(0, if (space > 0) space else MAX_NAME)
  }

  fun validMcc(raw: String?): String? =
    raw?.takeIf { fourDigits.matches(it) && it != "0000" && MccCategories.of(it) != null }
}
