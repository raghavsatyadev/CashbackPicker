package io.github.raghavsatyadev.cashbackpicker.track

import androidx.compose.runtime.Immutable
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class UnlockError { WRONG_PASSWORD, OFFLINE, SIGNED_OUT }

/** Progress of opening locked statements; [opened] and [payments] add up until [StatementUnlocker.reset]. */
@Immutable
data class UnlockState(
  val busy: Boolean = false,
  val opened: Int = 0,
  val payments: Int = 0,
  val error: UnlockError? = null,
)

/** What a password typed for one card or bank turned out to be. */
enum class PasswordCheck {
  /** It opened a statement and is saved. */
  WORKS,
  /** It opened none of the statements it was tried on, so it is not saved. */
  WRONG,
  /** Saved, with no statement to test it on. */
  UNTESTED,
  /** Saved, but Gmail could not be read to test it. */
  OFFLINE,
  SIGNED_OUT,
  /** Could not persist the password to the on-device vault. */
  SAVE_FAILED,
}

/** [left] statements of the same card or bank are still locked. */
@Immutable
data class PasswordResult(
  val check: PasswordCheck,
  val opened: Int = 0,
  val payments: Int = 0,
  val left: Int = 0,
  /** Mail time of the already read statement it was tested on, when none was locked. */
  val testedAtMs: Long? = null,
  /** Last digits of the cards whose statement it did not open in that test. */
  val failedCards: List<String> = emptyList(),
)

/** Opens the statements in [LockedStatements] with a new password and logs their payments. Outlives the screen that asked. */
class StatementUnlocker(
  private val mailClient: MailClient,
  private val processor: GmailPdfAttachmentProcessor,
  private val locked: LockedStatements,
  private val passwordStore: StatementPasswordStore,
  private val cards: StatementCards,
  private val tester: PasswordTester,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val mutex = Mutex()
  private val _state = MutableStateFlow(UnlockState())
  val state: StateFlow<UnlockState> = _state.asStateFlow()

  /** Forgets the last result, for a new round of asking. */
  fun reset() = _state.update { UnlockState(busy = it.busy) }

  fun clearError() = _state.update { it.copy(error = null) }

  /** Tries [password] on the statements of [bank]. It is saved only once it opens one, then tried on all others too, same format first. */
  fun unlock(bank: LockedBank, password: String) {
    val clean = password.trim()
    if (clean.isEmpty()) return
    run {
      val result = openAll({ it.groupKey == bank.key }, listOf(clean)) { savePassword(bank.name, clean) }
      if (result.opened > 0) {
        openSaved(PasswordHints.format(bank.hint))
      } else if (result.locked > 0 || result.unreachable > 0) {
        val error =
          when {
            result.locked > 0 -> UnlockError.WRONG_PASSWORD
            result.signedOut -> UnlockError.SIGNED_OUT
            else -> UnlockError.OFFLINE
          }
        _state.update { it.copy(error = error) }
      }
    }
  }

  /** Tests [password] on the waiting statements of [row]'s card and saves it unless it is wrong. Goes on when the caller is cancelled. */
  suspend fun saveForCard(row: CardPasswordRow, password: String): PasswordResult {
    val wallet = cards.loaded()
    return check(password.trim(), row.card.bank, { row.card in CardPasswords.cardsOf(it, wallet) }) { passwordStore.saveFor(row, it) }
  }

  /** The same for a bank without a card in the wallet; [row] is its old entry or its waiting statements. */
  suspend fun saveForBank(bank: String, row: OtherPasswordRow?, password: String): PasswordResult {
    val codes = BankCodes.all(bank)
    val group = row?.locked?.key
    val isFor = { item: LockedStatement -> if (group != null) item.groupKey == group else BankCodes.of(item.bankKey) in codes }
    // Statements of wallet cards have their own passwords, so they say nothing about this one.
    val wallet = cards.loaded()
    val isSample = { item: LockedStatement -> isFor(item) && CardPasswords.cardsOf(item, wallet).isEmpty() }
    return check(password.trim(), bank, isFor, isSample) {
      val saved = passwordStore.save(label = bank, password = it)
      if (saved && row?.entryId != null) passwordStore.remove(row.entryId)
      saved
    }
  }

  /** Tries the locked statements that [isFor] accepts; when there are none, those of [isSample] that were read before. */
  private suspend fun check(
    password: String,
    bank: String,
    isFor: (LockedStatement) -> Boolean,
    isSample: (LockedStatement) -> Boolean = isFor,
    save: (String) -> Boolean,
  ): PasswordResult =
    scope
      .async {
        val result =
          mutex.withLock {
            _state.update { it.copy(busy = true, error = null) }
            try {
              var saveOk = true
              val persist: (String) -> Unit = { pw -> if (!save(pw)) saveOk = false }
              val payments = _state.value.payments
              val tried = openAll(isFor, listOf(password)) { persist(password) }
              if (tried.opened + tried.locked + tried.unreachable == 0) {
                var saved = false
                val tested =
                  tester.test(password, bank, isSample) { opened ->
                    if (!saved) persist(password)
                    saved = true
                    if (saveOk) passwordStore.noteOpened(password, opened)
                  }
                if (!saved && tested.check != PasswordCheck.WRONG) persist(password)
                return@withLock if (!saveOk) PasswordResult(PasswordCheck.SAVE_FAILED) else tested
              }
              val check =
                when {
                  tried.opened > 0 -> PasswordCheck.WORKS
                  tried.locked > 0 -> PasswordCheck.WRONG
                  tried.signedOut -> PasswordCheck.SIGNED_OUT
                  tried.unreachable > 0 -> PasswordCheck.OFFLINE
                  else -> PasswordCheck.UNTESTED
                }
              if (check != PasswordCheck.WORKS && check != PasswordCheck.WRONG) persist(password)
              if (!saveOk) {
                PasswordResult(PasswordCheck.SAVE_FAILED)
              } else {
                PasswordResult(check, tried.opened, _state.value.payments - payments, locked.summary.value.items.count(isFor))
              }
            } finally {
              _state.update { it.copy(busy = false) }
            }
          }
        // It may open other cards too; the user need not wait for that.
        if (result.check == PasswordCheck.WORKS) retrySaved()
        result
      }
      .await()

  /** Tries all saved passwords again, after one was added elsewhere. */
  private fun retrySaved() {
    if (locked.summary.value.items.isNotEmpty()) run { openSaved() }
  }

  private fun run(block: suspend () -> Unit) {
    scope.launch {
      mutex.withLock {
        _state.update { it.copy(busy = true, error = null) }
        try {
          block()
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          _state.update { it.copy(error = UnlockError.OFFLINE) }
        } finally {
          _state.update { it.copy(busy = false) }
        }
      }
    }
  }

  private suspend fun openSaved(formatFirst: String = "") {
    val saved = passwordStore.candidatePasswords()
    if (saved.isEmpty()) return
    locked.summary.value.banks.sortedByDescending { PasswordHints.format(it.hint) == formatFirst }.forEach { bank -> openAll({ it.groupKey == bank.key }, saved) }
  }

  private class Result(var opened: Int = 0, var locked: Int = 0, var unreachable: Int = 0, var signedOut: Boolean = false)

  /** Newest first. Leaves a card after [GIVE_UP_AFTER] of its statements in a row fail, as the rest then most likely fail too. */
  private suspend fun openAll(isFor: (LockedStatement) -> Boolean, passwords: List<String>, onFirstOpened: () -> Unit = {}): Result {
    val result = Result()
    val failsInARow = mutableMapOf<Pair<String, String?>, Int>()
    for (item in locked.summary.value.items.filter(isFor)) {
      // Some passwords contain the card number, so each card gets its own tries.
      val card = item.groupKey to item.cardEnding
      val fails = failsInARow[card] ?: 0
      if (fails >= GIVE_UP_AFTER) continue
      val outcome =
        try {
          mailClient.get(item.messageId)?.let { processor.open(item.messageId, it, passwords, onlyFile = item.filename) { if (result.opened == 0) onFirstOpened() } }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          if (e.message == MailClient.NOT_SIGNED_IN) result.signedOut = true
          PdfOutcome(unreachable = 1)
        }
      if (outcome == null || outcome == PdfOutcome()) {
        // The mail no longer has this file.
        locked.remove(item.messageId, item.filename)
        continue
      }
      if (outcome.opened > 0) {
        failsInARow[card] = 0
        _state.update { it.copy(opened = it.opened + outcome.opened, payments = it.payments + outcome.payments) }
      } else {
        failsInARow[card] = fails + 1
      }
      result.opened += outcome.opened
      result.locked += outcome.locked
      result.unreachable += outcome.unreachable
    }
    return result
  }

  /** The store keeps one password per label, and two cards of a bank can have different ones. */
  private fun savePassword(bankName: String, password: String) {
    val taken = passwordStore.entries.value.map { it.label.lowercase() }.toSet()
    val label = generateSequence(1) { it + 1 }.map { if (it == 1) bankName else "$bankName $it" }.first { it.lowercase() !in taken }
    passwordStore.save(label = label, password = password)
  }

  private companion object {
    const val GIVE_UP_AFTER = 3
  }
}
