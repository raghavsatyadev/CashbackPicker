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
  val proposedCardId: String? = null,
)

data class NewImportedTxn(
  val txn: ImportedTxn,
  val dedupeKey: String,
)

data class ReconcileResult(
  val matches: List<ReconcileMatch>,
  val unmatched: List<NewImportedTxn>,
  /** Every payment a dated row belongs to, also when the row had nothing to add to it. */
  val matchedPaymentIds: Set<String> = emptySet(),
)

/**
 * On-device parser, batch deduplicator, and matcher for bank/card statements (PDF text, CSV, or
 * screenshot OCR text). Never touches the network or leaves the device.
 */
object StatementReconciler {
  private const val AMOUNT_TOLERANCE = 0.01

  fun parse(rawText: String, pointValueRupees: Double? = null): List<ImportedTxn> =
    StatementTextParser.parse(rawText, pointValueRupees = pointValueRupees)

  /**
   * Deduplicates overlapping screenshots/files within one import batch.
   * Identical rows within the SAME file are preserved (e.g. two ₹50 coffees on one screen), while
   * overlapping rows across DIFFERENT files collapse to the max multiplicity seen in any single
   * file, keeping the richest copy (and filling cropped-out date/merchant/cashback from overlaps).
   */
  fun deduplicateBatches(batches: List<List<ImportedTxn>>): List<ImportedTxn> {
    if (batches.isEmpty()) return emptyList()
    if (batches.size == 1) return batches.first()

    val accepted = mutableListOf<ImportedTxn>()
    for (batch in batches) {
      if (batch.isEmpty()) continue
      val usedSlots = HashSet<Int>()
      val remainder = mutableListOf<ImportedTxn>()

      // Pass 1: strong matches where both items have dayKey + normalized merchant and match exactly.
      for (item in batch) {
        val slotIdx =
          accepted.indices.firstOrNull { s ->
            s !in usedSlots && isStrongOverlapMatch(accepted[s], item)
          }
        if (slotIdx != null) {
          usedSlots.add(slotIdx)
          accepted[slotIdx] = mergeRich(accepted[slotIdx], item)
        } else {
          remainder.add(item)
        }
      }

      // Pass 2: partial matches where one overlapping copy had date, merchant, or cashback cropped.
      val toAppend = mutableListOf<ImportedTxn>()
      for (item in remainder) {
        val slotIdx =
          accepted.indices
            .filter { s -> s !in usedSlots && isCompatibleOverlap(accepted[s], item) }
            .maxByOrNull { s -> overlapScore(accepted[s], item) }
        if (slotIdx != null) {
          usedSlots.add(slotIdx)
          accepted[slotIdx] = mergeRich(accepted[slotIdx], item)
        } else {
          toAppend.add(item)
        }
      }
      accepted.addAll(toAppend)
    }
    return accepted
  }

  fun reconcile(existing: List<LoggedPayment>, imported: List<ImportedTxn>): List<ReconcileMatch> =
    reconcileBatch(existing, imported, selectedCardId = null).matches

  fun reconcileBatch(
    existing: List<LoggedPayment>,
    imported: List<ImportedTxn>,
    selectedCardId: String?,
    relatedCardIds: Set<String> = emptySet(),
    fromMail: Boolean = false,
    statementDigits: Set<String> = emptySet(),
  ): ReconcileResult {
    if (imported.isEmpty()) return ReconcileResult(emptyList(), emptyList())

    val keyed = assignDedupeKeys(imported, selectedCardId)
    val existingByDedupeKey = existing.mapNotNull { p -> p.dedupeKey?.let { it to p } }.toMap()
    val allowedCardIds =
      if (selectedCardId != null) relatedCardIds + selectedCardId else relatedCardIds
    val eligible =
      if (allowedCardIds.isEmpty()) existing
      else existing.filter { it.cardId == null || it.cardId in allowedCardIds }

    val usedPaymentIds = HashSet<String>()
    val matchedIndices = HashSet<Int>()
    val matches = mutableListOf<ReconcileMatch>()

    // Pass 0: exact dedupeKey match first (e.g. re-uploading the same PDF/CSV).
    // Pairs the row with its exact existing DB record so it enriches cashback/payee if improved
    // and never steals a slot from another same-day same-amount transaction.
    for ((idx, item) in keyed.withIndex()) {
      val exact = existingByDedupeKey[item.dedupeKey] ?: continue
      if (exact.id in usedPaymentIds) continue
      usedPaymentIds.add(exact.id)
      matchedIndices.add(idx)
      buildMatch(exact, item.txn, selectedCardId)?.let(matches::add)
    }

    val remaining = imported.withIndex().filter { it.index !in matchedIndices }
    val dated = remaining.filter { it.value.dateEpochMs != null }
    val dateless = remaining.filter { it.value.dateEpochMs == null }

    for ((idx, txn) in dated) {
      val txnDay = StatementTextParser.istDay(txn.dateEpochMs!!)
      val candidates =
        eligible.filter { p ->
          p.id !in usedPaymentIds &&
            abs(p.amount - txn.amount) <= AMOUNT_TOLERANCE &&
            abs(StatementTextParser.istDay(p.atEpochMs) - txnDay) <= 2L &&
            (!fromMail || mayBeSamePurchase(p, txn, txnDay, statementDigits))
        }
      val best =
        candidates.minWithOrNull(
          compareBy<LoggedPayment> { abs(StatementTextParser.istDay(it.atEpochMs) - txnDay) }
            .thenByDescending { improvementScore(it, txn, selectedCardId, allowedCardIds) }
            .thenByDescending { it.atEpochMs }
        ) ?: continue
      usedPaymentIds.add(best.id)
      matchedIndices.add(idx)
      buildMatch(best, txn, selectedCardId)?.let(matches::add)
    }

    // An undated row matches on its amount alone, too weak to say the payment was seen.
    val matchedPaymentIds = usedPaymentIds.toSet()
    for ((idx, txn) in dateless) {
      val candidates =
        eligible.filter { p ->
          p.id !in usedPaymentIds && abs(p.amount - txn.amount) <= AMOUNT_TOLERANCE
        }
      val best =
        candidates.maxWithOrNull(
          compareBy<LoggedPayment> { improvementScore(it, txn, selectedCardId, allowedCardIds) }
            .thenBy { it.atEpochMs }
        ) ?: continue
      usedPaymentIds.add(best.id)
      matchedIndices.add(idx)
      buildMatch(best, txn, selectedCardId)?.let(matches::add)
    }

    val existingKeys = existingByDedupeKey.keys
    val unmatched =
      keyed.filterIndexed { idx, item ->
        idx !in matchedIndices && item.dedupeKey !in existingKeys
      }
    return ReconcileResult(matches = matches, unmatched = unmatched, matchedPaymentIds = matchedPaymentIds)
  }

  private fun assignDedupeKeys(imported: List<ImportedTxn>, cardId: String?): List<NewImportedTxn> {
    val seenCounts = HashMap<String, Int>()
    return imported.map { txn ->
      val base = "${paise(txn)}|${dayKey(txn) ?: "-"}|${normMerchant(txn) ?: "-"}|${cardId ?: "-"}"
      val occ = seenCounts[base] ?: 0
      seenCounts[base] = occ + 1
      NewImportedTxn(txn = txn, dedupeKey = "stmt|$base|$occ")
    }
  }

  private fun buildMatch(
    payment: LoggedPayment,
    imported: ImportedTxn,
    selectedCardId: String?,
  ): ReconcileMatch? {
    val cleanImportedName = imported.merchant?.trim()?.takeIf(::isCleanPdfMerchant)
    val currentName = payment.payeeName?.trim()?.takeIf { it.isNotBlank() }
    val proposedPayee =
      if (cleanImportedName != null && !namesEquivalent(currentName, cleanImportedName)) {
        cleanImportedName
      } else {
        null
      }
    val cashback = netCashback(payment, imported)
    val proposedEarned =
      if (cashback != null && cashback >= 0.0 && abs(cashback - payment.earned) > AMOUNT_TOLERANCE) {
        StatementTextParser.roundPaise(cashback)
      } else {
        null
      }
    val proposedCardId = selectedCardId?.takeIf { payment.cardId == null }
    if (proposedPayee == null && proposedEarned == null && proposedCardId == null) return null
    return ReconcileMatch(
      payment = payment,
      imported = imported,
      proposedPayee = proposedPayee,
      proposedEarned = proposedEarned,
      proposedCardId = proposedCardId,
    )
  }

  private val PDF_NOISE_WORDS =
    setOf("total", "subtotal", "grandtotal", "amount", "amountdue", "premium", "hospitalization", "ambulancecover")
  private val SPACED_LETTERS_RX = Regex("""(?:^|\s)(?:[A-Za-z]\s){3,}[A-Za-z](?:\s|$)""")
  private val PDF_GARBAGE_RX =
    Regex(
      """paytmqr|amznlpa|okaxis|okicici|okhdfc|oksbi|^\s*ach\s+d\b|\b\d{2}\s+\d{2}\s+\d{2}\b|\d,\d{2,3}|\d\.\d{2}\b|\b(?:salary|deductible|insured|policy|ex-showroom|depreciation|liability|prepayment|cgst|sgst|igst|stamp\s+duty|vaccination|maternity|platform\s+fee|delivery\s+charge|roadside|hospitalization|ambulance\s+cover)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val LEADING_LIST_RX = Regex("""^(?:\d+|[a-d])\.\s""")

  /**
   * An alert can be a day or two off its statement row and name the shop differently. Two mailed statement rows can't:
   * the same amount on another day or at another shop is a second purchase, often on another card.
   * An alert for a card whose last four digits aren't among [statementDigits] is another card's purchase too.
   */
  private fun mayBeSamePurchase(p: LoggedPayment, txn: ImportedTxn, txnDay: Long, statementDigits: Set<String>): Boolean {
    if (CardStatementPdf.ROW_MARK !in p.id) {
      val last4 = p.dedupeKey?.let(Tracking::last4InKey)
      return last4 == null || statementDigits.isEmpty() || last4 in statementDigits
    }
    if (StatementTextParser.istDay(p.atEpochMs) != txnDay) return false
    val known = shopKey(p.payeeName)
    val read = shopKey(txn.merchant)
    return known.isEmpty() || read.isEmpty() || known == read
  }

  private fun shopKey(name: String?) = name.orEmpty().lowercase().filter { it.isLetterOrDigit() }.take(6)

  /** Clauses of an insurance policy or a fee table: "maximum Up to Lakhs (Over and above base Sum". No shop is called that. */
  private val POLICY_TEXT_RX =
    Regex(
      """\b(?:over and above|up ?to (?:(?:rs\.?|inr|₹)? ?[\d.,]+ ?)?(?:lakhs?|crores?)|(?:base|basic) sum\b|sum (?:insured|assured))\b""",
      RegexOption.IGNORE_CASE,
    )

  fun isPolicyText(name: String): Boolean = POLICY_TEXT_RX.containsMatchIn(name)

  /** Rejects PDF kerning artifacts ("T o t a l", "A m b u l a n c e"), bank-statement balance leaks, and policy/salary/invoice noise rows. */
  fun isCleanPdfMerchant(raw: String): Boolean {
    val s = raw.trim()
    if (s.length < 2) return false
    if (SPACED_LETTERS_RX.containsMatchIn(s)) return false
    if (PDF_GARBAGE_RX.containsMatchIn(s) || isPolicyText(s)) return false
    if (LEADING_LIST_RX.containsMatchIn(s.lowercase())) return false
    val collapsed = s.lowercase().filter { it.isLetter() }
    if (collapsed in PDF_NOISE_WORDS) return false
    if ("owndamagepremium" in collapsed || "ambulancecover" in collapsed || "hospitalization" in collapsed) return false
    return true
  }

  /** A statement lists the purchase's full cashback; the part on a refunded amount is taken back. */
  private fun netCashback(payment: LoggedPayment, imported: ImportedTxn): Double? {
    val full = imported.cashback ?: return null
    return if (payment.refunded > 0.0 && payment.amount > 0.0) full * (payment.netAmount / payment.amount) else full
  }

  private fun improvementScore(
    payment: LoggedPayment,
    imported: ImportedTxn,
    selectedCardId: String?,
    allowedCardIds: Set<String> = emptySet(),
  ): Int {
    var score = 0
    if (selectedCardId != null && payment.cardId == selectedCardId) score += 3
    else if (payment.cardId != null && payment.cardId in allowedCardIds) score += 2
    val merchant = imported.merchant?.trim()
    val current = payment.payeeName?.trim()
    if (!merchant.isNullOrBlank()) {
      if (current.isNullOrBlank()) score += 4
      else if (namesEquivalent(current, merchant)) score += 3
      else if (merchant.contains(current, ignoreCase = true) || current.contains(merchant, ignoreCase = true)) score += 2
    }
    val cashback = netCashback(payment, imported)
    if (cashback != null && abs(cashback - payment.earned) > AMOUNT_TOLERANCE) {
      score += if (payment.earned == 0.0) 3 else 1
    }
    return score
  }

  private fun isStrongOverlapMatch(a: ImportedTxn, b: ImportedTxn): Boolean {
    if (paise(a) != paise(b)) return false
    val da = dayKey(a) ?: return false
    val db = dayKey(b) ?: return false
    if (da != db) return false
    val ma = normMerchant(a) ?: return false
    val mb = normMerchant(b) ?: return false
    return ma == mb
  }

  private fun isCompatibleOverlap(a: ImportedTxn, b: ImportedTxn): Boolean {
    if (paise(a) != paise(b)) return false
    val da = dayKey(a)
    val db = dayKey(b)
    if (da != null && db != null && da != db) return false
    val ma = normMerchant(a)
    val mb = normMerchant(b)
    if (ma != null && mb != null && !merchantsOverlap(ma, mb)) return false
    val sharedMerchant = ma != null && mb != null && merchantsOverlap(ma, mb)
    val sharedDay = da != null && da == db
    val bothBare = da == null && db == null && ma == null && mb == null
    return sharedMerchant || sharedDay || bothBare
  }

  private fun merchantsOverlap(a: String, b: String): Boolean {
    if (a == b) return true
    if (a.length >= 4 && b.length >= 4 && (a.contains(b) || b.contains(a))) return true
    val firstA = a.substringBefore(' ')
    val firstB = b.substringBefore(' ')
    return firstA.length >= 4 && firstA == firstB
  }

  private fun overlapScore(a: ImportedTxn, b: ImportedTxn): Int {
    var score = 0
    val ma = normMerchant(a)
    val mb = normMerchant(b)
    if (ma != null && mb != null) {
      if (ma == mb) score += 5 else if (merchantsOverlap(ma, mb)) score += 3
    }
    val da = dayKey(a)
    val db = dayKey(b)
    if (da != null && da == db) score += 4
    if (a.cashback != null && b.cashback != null && abs(a.cashback - b.cashback) <= AMOUNT_TOLERANCE) score += 1
    return score
  }

  private fun mergeRich(a: ImportedTxn, b: ImportedTxn): ImportedTxn {
    val (primary, secondary) = if (richness(b) > richness(a)) b to a else a to b
    return ImportedTxn(
      amount = primary.amount,
      dateEpochMs = primary.dateEpochMs ?: secondary.dateEpochMs,
      merchant = primary.merchant?.takeIf { it.isNotBlank() } ?: secondary.merchant,
      cashback = primary.cashback ?: secondary.cashback,
    )
  }

  private fun richness(t: ImportedTxn): Int =
    (if (t.dateEpochMs != null) 100 else 0) +
      (if (!t.merchant.isNullOrBlank()) 100 + minOf(t.merchant.length, 40) else 0) +
      (if (t.cashback != null) 100 else 0)

  private fun paise(t: ImportedTxn): Long = (t.amount * 100.0).roundToLong()

  private fun dayKey(t: ImportedTxn): String? = t.dateEpochMs?.let(IndiaTime::dayKey)

  private fun normMerchant(t: ImportedTxn): String? =
    t.merchant
      ?.trim()
      ?.lowercase()
      ?.replace(Regex("""[^a-z0-9\s]"""), " ")
      ?.replace(Regex("""\s+"""), " ")
      ?.trim()
      ?.takeIf { it.isNotEmpty() }

  private fun namesEquivalent(a: String?, b: String): Boolean {
    if (a == null) return false
    val normA = a.lowercase().replace(Regex("""\s+"""), " ").trim()
    val normB = b.lowercase().replace(Regex("""\s+"""), " ").trim()
    return normA == normB
  }
}
