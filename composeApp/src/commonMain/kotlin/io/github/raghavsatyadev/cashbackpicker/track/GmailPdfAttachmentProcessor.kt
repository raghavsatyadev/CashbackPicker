package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What came of the PDFs on one mail: how many opened, stayed locked or could not be downloaded, and the payments logged. */
data class PdfOutcome(
  val payments: Int = 0,
  val opened: Int = 0,
  val locked: Int = 0,
  val unreachable: Int = 0,
  val addedIds: Set<String> = emptySet(),
  val matchedIds: Set<String> = emptySet(),
)

/**
 * Fetches credit card statement PDFs from Gmail messages on-device, unlocks them using saved
 * passwords from [StatementPasswordStore] (the rest wait in [LockedStatements]), reads the purchases with [CardStatementRows], and
 * reconciles/deduplicates them into [PaymentLog] via [StatementReconciler].
 * Never throws out of [process] for bad or encrypted PDFs so Gmail sync stays resilient.
 */
class GmailPdfAttachmentProcessor(
  private val mailClient: MailClient,
  private val passwordStore: StatementPasswordStore,
  private val paymentLog: PaymentLog,
  val lockedStatements: LockedStatements,
  private val cards: StatementCards,
  val samples: StatementSamples,
) {
  /** Processes all PDF attachments on [mail]. */
  suspend fun process(messageId: String, mail: MailItem): PdfOutcome =
    if (mail.attachments.isEmpty()) PdfOutcome() else open(messageId, mail, passwordStore.candidatePasswords())

  /** [process] with these [passwords] and their variants, for just [onlyFile] when given. */
  suspend fun open(
    messageId: String,
    mail: MailItem,
    passwords: List<String>,
    onlyFile: String? = null,
    onOpened: () -> Unit = {},
  ): PdfOutcome {
    val wallet = cards.loaded()
    val bank = BankCodes.of(LockedStatements.bankKey(mail.from))
    val variants = { typed: List<String> -> variants(typed, mail, wallet, bank) }
    val candidates = variants(passwords)
    var opened = 0
    var locked = 0
    var unreachable = 0
    val parsedBatches = mutableListOf<List<ImportedTxn>>()
    val digits = mutableListOf<Set<String>>()
    val openedFiles = mutableListOf<String>()
    val lumpSumCredits = mutableListOf<Pair<StatementCard, List<StatementLumpSumCashback>>>()
    for (att in mail.attachments) {
      if (att.sizeBytes > MAX_PDF_BYTES || (onlyFile != null && att.filename != onlyFile)) continue
      val bytes =
        try {
          mailClient.getAttachment(messageId, att.attachmentId)
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          null
        }
      if (bytes == null) {
        unreachable++
        continue
      }

      val extracted =
        try {
          extractPdfText(bytes, candidates)
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          PdfExtractResult.Empty
        }

      if (extracted == PdfExtractResult.Encrypted) {
        locked++
        // Its text can't be checked yet, so the mail has to say what it is before the user is asked for a password.
        if (CardStatementPdf.looksLikeCardStatement(mail.from, mail.subject, att.filename)) {
          lockedStatements.add(messageId, mail, att.filename)
        }
        continue
      }
      opened++
      openedFiles += att.filename
      onOpened()
      if (extracted is PdfExtractResult.Text && extracted.password != null) {
        val used = extracted.password
        val saved = used.takeIf { it in passwords } ?: passwords.firstOrNull { used in variants(listOf(it)) }
        val openedCards = openedCards(wallet, bank, att.filename, extracted.text)
        if (saved != null) passwordStore.noteOpened(saved, openedCards)
        rememberSample(LockedStatements.describe(messageId, mail, att.filename), mail, openedCards, extracted.text)
      }
      if (extracted is PdfExtractResult.Text && CardStatementPdf.isCardStatement(extracted.text)) {
        val pdfEndings = endings(att.filename, extracted.text)
        cards.fillDays(bank, pdfEndings, extracted.text)
        val matchedCard = StatementCards.find(wallet, bank, pdfEndings).singleOrNull()
        val parsed = CardStatementRows.parse(extracted.text, pointValueRupees = matchedCard?.pointValueRupees)
        if (parsed.isNotEmpty()) {
          parsedBatches += parsed
          digits += CardStatementPdf.digitGroups(extracted.text)
        }
        if (matchedCard != null) {
          val credits =
            StatementCycleCashback.extract(
              rawText = extracted.text,
              pointValueRupees = matchedCard.pointValueRupees,
              hasPerRowCashback = parsed.any { it.cashback != null },
            )
          if (credits.isNotEmpty()) lumpSumCredits += matchedCard to credits
        }
      }
    }
    val deduped = if (parsedBatches.isEmpty()) emptyList() else StatementReconciler.deduplicateBatches(parsedBatches)
    // One statement without a readable card number leaves the mail's cards unknown.
    val knownDigits = if (digits.any { it.isEmpty() }) emptySet() else digits.flatten().toSet()
    val persisted = if (deduped.isEmpty()) PdfOutcome() else reconcileAndPersist(deduped, knownDigits)
    val cycleAdjusted = if (lumpSumCredits.isEmpty()) 0 else reconcileCycleCashback(lumpSumCredits)
    openedFiles.forEach { lockedStatements.remove(messageId, it) }
    return persisted.copy(
      payments = persisted.payments + cycleAdjusted,
      opened = opened,
      locked = locked,
      unreachable = unreachable,
    )
  }

  /** Tries only [password] on the statement [item] in [mail]. Imports nothing and leaves the locked statements as they are. */
  suspend fun probe(item: LockedStatement, mail: MailItem, password: String): PdfProbe {
    val att = mail.attachments.firstOrNull { it.filename == item.filename && it.sizeBytes <= MAX_PDF_BYTES } ?: return PdfProbe.NoProof
    val bytes = mailClient.getAttachment(item.messageId, att.attachmentId) ?: return PdfProbe.Unreachable
    val wallet = cards.loaded()
    val bank = BankCodes.of(item.bankKey)
    val extracted =
      try {
        extractPdfText(bytes, variants(listOf(password), mail, wallet, bank))
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        PdfExtractResult.Empty
      }
    if (extracted == PdfExtractResult.Encrypted) return PdfProbe.Locked
    if (extracted !is PdfExtractResult.Text || extracted.password == null) return PdfProbe.NoProof
    val opened = openedCards(wallet, bank, att.filename, extracted.text)
    rememberSample(item, mail, opened, extracted.text)
    if (CardStatementPdf.isCardStatement(extracted.text)) cards.fillDays(bank, endings(att.filename, extracted.text), extracted.text)
    return PdfProbe.Opened(opened)
  }

  private fun variants(typed: List<String>, mail: MailItem, wallet: List<StatementCard>, bank: String): List<String> =
    PasswordHints.withVariants(
      typed,
      PasswordHints.cardName(mail),
      allCards = wallet.flatMap { it.last4s },
      theseCards = wallet.filter { bank in it.bankCodes }.flatMap { it.last4s },
    )

  /** Loan letters pass [CardStatementPdf.isCardStatement] too, so the mail must also call it a statement. */
  private fun rememberSample(item: LockedStatement, mail: MailItem, opened: List<OpenedCard>, text: String) {
    if (!CardStatementPdf.isCardStatement(text) || !CardStatementPdf.looksLikeCardStatement(mail.from, mail.subject, item.filename)) return
    samples.remember(item.copy(mailCardEnding = opened.firstNotNullOfOrNull { it.ending } ?: item.mailCardEnding))
  }

  /** Whose statement this is: by the card number in the file's name, else by those on the statement. */
  private fun openedCards(wallet: List<StatementCard>, bank: String, filename: String, text: String): List<OpenedCard> {
    val endings = endings(filename, text)
    val mine = StatementCards.find(wallet, bank, endings).flatMap { it.last4s }.filter { d -> endings.any { d.endsWith(it) } }
    return mine.ifEmpty { endings.take(1) }.map { OpenedCard(bank, it) }.ifEmpty { listOf(OpenedCard(bank)) }
  }

  private fun endings(filename: String, text: String): Collection<String> {
    val printed = CardStatementPdf.cardEndings(text)
    val named = LockedStatement.endingIn(filename) ?: return printed
    return printed.filter { it.endsWith(named) }.ifEmpty { listOf(named) }
  }

  /** A scan and an unlock can run at the same time; each must see the rows the other added. */
  private val persistMutex = Mutex()

  private suspend fun reconcileAndPersist(txns: List<ImportedTxn>, digits: Set<String>): PdfOutcome = persistMutex.withLock {
    val existing = paymentLog.getAllFromDb()
    val reconciled =
      StatementReconciler.reconcileBatch(existing, txns, selectedCardId = null, fromMail = true, statementDigits = digits)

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

    var addedIds = emptySet<String>()
    var added = 0
    // A row without a date can't be placed in a month; adding it as today's would inflate this month.
    // Every card purchase names its shop, so a nameless row is a summary or fee-table line.
    val dated =
      reconciled.unmatched.filter {
        it.txn.dateEpochMs != null && it.txn.merchant?.let(StatementReconciler::isCleanPdfMerchant) == true
      }
    if (dated.isNotEmpty()) {
      val entries =
        dated.mapIndexed { idx, item ->
          val atMs = item.txn.dateEpochMs!!
          LoggedPayment(
            id = "$atMs-${Random.nextInt(1_000_000)}${CardStatementPdf.ROW_MARK}$idx",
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
      addedIds =
        if (added == entries.size) entries.mapTo(HashSet()) { it.id }
        else entries.map { it.id }.filterTo(HashSet()) { paymentLog.getById(it) != null }
    }
    PdfOutcome(payments = updated + added, addedIds = addedIds, matchedIds = reconciled.matchedPaymentIds)
  }

  private suspend fun reconcileCycleCashback(
    items: List<Pair<StatementCard, List<StatementLumpSumCashback>>>,
  ): Int = persistMutex.withLock {
    var existing = paymentLog.getAllFromDb()
    var totalUpdated = 0
    for ((card, credits) in items) {
      for (credit in credits) {
        val plan =
          StatementCycleCashback.reconcile(
            credit = credit,
            cardId = card.cardId,
            formerIds = card.formerIds.toSet(),
            statementDay = card.statementDay,
            payments = existing,
          ) ?: continue
        val updates = plan.updates.mapValues { (_, nextEarned) -> { p: LoggedPayment -> p.copy(earned = nextEarned) } }
        val changed = paymentLog.updateAllSuspend(updates)
        if (changed > 0) {
          totalUpdated += changed
          existing = paymentLog.getAllFromDb()
        }
      }
    }
    totalUpdated
  }

  private companion object {
    const val MAX_PDF_BYTES = 15L * 1024 * 1024
  }
}
