package io.github.raghavsatyadev.cashbackpicker.track

import androidx.compose.runtime.Immutable
import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.JsonSlot
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** Summary of encrypted Gmail statement PDFs that could not be unlocked with saved passwords. */
@Immutable
@Serializable
data class GmailLockedPdfSummary(
  val lockedCount: Int = 0,
  val senders: List<String> = emptyList(),
  val seenKeys: List<String> = emptyList(),
)

/**
 * Fetches PDF statement attachments from Gmail messages on-device, unlocks them using saved
 * passwords from [StatementPasswordStore], parses transactions with [StatementTextParser], and
 * reconciles/deduplicates them into [PaymentLog] via [StatementReconciler].
 * Never throws out of [process] for bad or encrypted PDFs so Gmail sync stays resilient.
 */
class GmailPdfAttachmentProcessor(
  private val mailClient: MailClient,
  private val passwordStore: StatementPasswordStore,
  private val paymentLog: PaymentLog,
  settings: Settings,
) {
  private val lockedSlot =
    JsonSlot(settings, "gmail.locked_pdfs.v1", GmailLockedPdfSummary.serializer(), GmailLockedPdfSummary())

  val lockedSummary: StateFlow<GmailLockedPdfSummary> = lockedSlot.flow

  fun clearLockedSummary() {
    lockedSlot.update { GmailLockedPdfSummary() }
  }

  /** Processes all PDF attachments on [mail]; returns count of updated + added transactions. */
  suspend fun process(messageId: String, mail: MailItem): Int {
    if (mail.attachments.isEmpty()) return 0
    val savedPasswords = passwordStore.candidatePasswords()
    val parsedBatches = mutableListOf<List<ImportedTxn>>()
    for (att in mail.attachments) {
      if (att.sizeBytes > MAX_PDF_BYTES) continue
      val bytes =
        try {
          mailClient.getAttachment(messageId, att.attachmentId)
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          null
        } ?: continue

      val extracted =
        try {
          extractPdfText(bytes, savedPasswords)
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          PdfExtractResult.Empty
        }

      when (extracted) {
        PdfExtractResult.Encrypted -> {
          recordLocked(messageId, att.attachmentId, mail.from)
        }
        PdfExtractResult.Empty -> Unit
        is PdfExtractResult.Text -> {
          if (isNonStatementPdf(extracted.text)) continue
          val txns = StatementTextParser.parse(extracted.text)
          if (txns.isNotEmpty()) {
            parsedBatches.add(txns)
          }
        }
      }
    }
    if (parsedBatches.isEmpty()) return 0
    val deduped = StatementReconciler.deduplicateBatches(parsedBatches)
    return if (deduped.isEmpty()) 0 else reconcileAndPersist(deduped)
  }

  private suspend fun reconcileAndPersist(txns: List<ImportedTxn>): Int {
    val existing = paymentLog.getAllFromDb()
    val reconciled = StatementReconciler.reconcileBatch(existing, txns, selectedCardId = null)

    var updated = 0
    if (reconciled.matches.isNotEmpty()) {
      val updates =
        reconciled.matches.associate { m ->
          m.payment.id to { p: LoggedPayment ->
            val nextPayee =
              if (p.payeeName.isNullOrBlank()) m.proposedPayee?.takeIf(StatementReconciler::isCleanPdfMerchant)
              else p.payeeName
            p.copy(
              payeeName = nextPayee,
              earned = m.proposedEarned ?: p.earned,
            )
          }
        }
      updated = paymentLog.updateAllSuspend(updates)
    }

    var added = 0
    // A row without a date can't be placed in a month; adding it as today's would inflate this month.
    val dated = reconciled.unmatched.filter { it.txn.dateEpochMs != null }
    if (dated.isNotEmpty()) {
      val entries =
        dated.mapIndexed { idx, item ->
          val atMs = item.txn.dateEpochMs!!
          LoggedPayment(
            id = "$atMs-${Random.nextInt(1_000_000)}-gpdf-$idx",
            atEpochMs = atMs,
            month = IndiaTime.monthKey(atMs),
            payeeName = item.txn.merchant?.trim()?.takeIf(StatementReconciler::isCleanPdfMerchant),
            amount = item.txn.amount,
            earned = item.txn.cashback?.takeIf { it >= 0.0 } ?: 0.0,
            funding = Funding.RUPAY_CREDIT,
            cardId = null,
            source = PaymentSource.EMAIL,
            dedupeKey = item.dedupeKey,
          )
        }
      added = paymentLog.addAllSuspend(entries)
    }
    return updated + added
  }

  private fun recordLocked(messageId: String, attachmentId: String, rawFrom: String) {
    val dedupeKey = "$messageId:$attachmentId"
    val senderLabel = cleanSender(rawFrom)
    lockedSlot.update { cur ->
      if (dedupeKey in cur.seenKeys) return@update cur
      val nextSenders =
        if (senderLabel != null && senderLabel !in cur.senders) {
          (cur.senders + senderLabel).take(MAX_SENDERS)
        } else {
          cur.senders
        }
      val nextKeys = (cur.seenKeys + dedupeKey).takeLast(MAX_LOCKED_KEYS)
      cur.copy(lockedCount = cur.lockedCount + 1, senders = nextSenders, seenKeys = nextKeys)
    }
  }

  private fun cleanSender(from: String): String? {
    val trimmed = from.trim()
    if (trimmed.isEmpty()) return null
    val display = trimmed.substringBefore('<').trim().trim('"')
    if (display.isNotEmpty()) return display.take(40)
    val email = trimmed.substringAfter('<', trimmed).substringBefore('>').trim()
    return email.takeIf { it.isNotEmpty() }?.take(40)
  }

  /** Rejects non-statement PDFs (insurance policies, salary slips, loan letters) before parsing. */
  internal fun isNonStatementPdf(rawText: String): Boolean {
    val sample = rawText.take(6_000).lowercase()
    // Collapse spaced-out kerning (e.g. "S u m  I n s u r e d") before checking document markers.
    val compact = sample.replace(Regex("""\s+"""), " ")
    return NON_STATEMENT_DOC_RX.containsMatchIn(compact)
  }

  private companion object {
    const val MAX_PDF_BYTES = 15L * 1024 * 1024
    const val MAX_SENDERS = 5
    const val MAX_LOCKED_KEYS = 200
    val NON_STATEMENT_DOC_RX =
      Regex(
        """\b(?:sum\s+insured|policy\s+number|policy\s+year|own\s+damage\s+premium|third[- ]party\s+property\s+damage|compulsory\s+deductible|ambulance\s+cover|basic\s+salary|professional\s+tax|pay\s*slip|salary\s+slip|prepayment\s+of\s+your\s+loan|hospitalization\s+cover|maternity\s+cover|vaccination\s+cover)\b"""
      )
  }
}
