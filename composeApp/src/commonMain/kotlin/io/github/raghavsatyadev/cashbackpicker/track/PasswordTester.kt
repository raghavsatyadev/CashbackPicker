package io.github.raghavsatyadev.cashbackpicker.track

import kotlin.coroutines.cancellation.CancellationException

/** What opening one statement with one password came to, see [GmailPdfAttachmentProcessor.probe]. */
sealed interface PdfProbe {
  /** The password is right; [cards] are those the statement is for. */
  data class Opened(val cards: List<OpenedCard>) : PdfProbe

  data object Locked : PdfProbe

  data object Unreachable : PdfProbe

  /** The file is gone, or opens without a password. */
  data object NoProof : PdfProbe
}

/** Tests a password on statements that were read before, so nothing is imported again. */
class PasswordTester(
  private val mailClient: MailClient,
  private val processor: GmailPdfAttachmentProcessor,
  private val samples: StatementSamples,
) {
  private class Tally(var opened: LockedStatement? = null, val failed: MutableList<LockedStatement> = mutableListOf(), var error: PasswordCheck? = null)

  /**
   * Tries [password] on the newest statement of each card number that [isFor] accepts. Without one it looks in Gmail,
   * among mails with the word [bank]. [onOpened] runs for each statement it opens.
   */
  suspend fun test(password: String, bank: String, isFor: (LockedStatement) -> Boolean, onOpened: (List<OpenedCard>) -> Unit): PasswordResult {
    val tally = Tally()
    recent(samples.items.filter(isFor)).forEach { probe(it, password, isFor, tally, onOpened) }
    if (tally.opened == null && tally.failed.isEmpty() && tally.error == null) {
      try {
        find(bank, isFor).forEach { probe(it, password, isFor, tally, onOpened) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        tally.error = errorOf(e)
      }
    }
    val opened = tally.opened
    return when {
      opened != null -> PasswordResult(PasswordCheck.WORKS, testedAtMs = opened.atEpochMs, failedCards = tally.failed.mapNotNull { it.cardEnding }.distinct())
      tally.failed.isNotEmpty() -> PasswordResult(PasswordCheck.WRONG)
      else -> PasswordResult(tally.error ?: PasswordCheck.UNTESTED)
    }
  }

  private suspend fun probe(item: LockedStatement, password: String, isFor: (LockedStatement) -> Boolean, tally: Tally, onOpened: (List<OpenedCard>) -> Unit) {
    val result =
      try {
        mailClient.get(item.messageId)?.let { processor.probe(item, it, password) } ?: PdfProbe.NoProof
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (e.message == MailClient.NOT_FOUND) PdfProbe.NoProof
        else {
          tally.error = errorOf(e)
          return
        }
      }
    when (result) {
      is PdfProbe.Opened -> {
        // The mail may not have said whose statement it is; the statement does.
        val mine = isFor(item) || result.cards.any { isFor(item.copy(mailCardEnding = it.ending)) }
        if (!mine) return
        if (tally.opened == null) tally.opened = item
        onOpened(result.cards)
      }
      // Proves the password wrong only when this surely is a statement of the card.
      PdfProbe.Locked -> if (isFor(item)) tally.failed += item
      PdfProbe.Unreachable -> tally.error = PasswordCheck.OFFLINE
      PdfProbe.NoProof -> samples.forget(item)
    }
  }

  private fun errorOf(e: Exception) = if (e.message == MailClient.NOT_SIGNED_IN) PasswordCheck.SIGNED_OUT else PasswordCheck.OFFLINE

  /** Newest first, one per card number, with those that name no card last: they may be for this one. */
  private suspend fun find(bank: String, isFor: (LockedStatement) -> Boolean): List<LockedStatement> {
    val codes = BankCodes.all(bank)
    val word = bank.trim().substringBefore(' ')
    val found = mutableListOf<LockedStatement>()
    for (id in mailClient.search("has:attachment filename:pdf statement \"$word\"", MAX_MAILS)) {
      val mail = mailClient.get(id) ?: continue
      if (found.any(isFor) && mail.atEpochMs < found.first(isFor).atEpochMs - ONE_CYCLE_MS) break
      if (BankCodes.of(LockedStatements.bankKey(mail.from)) !in codes) continue
      mail.attachments
        .filter { CardStatementPdf.looksLikeCardStatement(mail.from, mail.subject, it.filename) }
        .map { LockedStatements.describe(id, mail, it.filename) }
        .filterTo(found) { isFor(it) || it.cardEnding == null }
    }
    val (sure, unsure) = found.partition(isFor)
    return recent(sure) + unsure.take(MAX_UNSURE)
  }

  /** An older one may be from before the bank changed the password or the card number. */
  private fun recent(items: List<LockedStatement>): List<LockedStatement> {
    val newest = items.maxOfOrNull { it.atEpochMs } ?: return emptyList()
    return items.filter { it.atEpochMs >= newest - ONE_CYCLE_MS }.sortedByDescending { it.atEpochMs }.distinctBy { it.cardEnding }
  }

  private companion object {
    const val MAX_MAILS = 30
    const val MAX_UNSURE = 4
    const val ONE_CYCLE_MS = 40L * 86_400_000
  }
}
