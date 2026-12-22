package io.github.raghavsatyadev.cashbackpicker.track

import androidx.compose.runtime.Immutable
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

/** Opens the statements in [LockedStatements] with a new password and logs their payments. Outlives the screen that asked. */
class StatementUnlocker(
  private val mailClient: MailClient,
  private val processor: GmailPdfAttachmentProcessor,
  private val locked: LockedStatements,
  private val passwordStore: StatementPasswordStore,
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
      val result = openAll(bank.key, listOf(clean)) { savePassword(bank.name, clean) }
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

  /** Tries all saved passwords again, after one was added elsewhere. */
  fun retrySaved() {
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
    locked.summary.value.banks.sortedByDescending { PasswordHints.format(it.hint) == formatFirst }.forEach { openAll(it.key, saved) }
  }

  private class Result(var opened: Int = 0, var locked: Int = 0, var unreachable: Int = 0, var signedOut: Boolean = false)

  /** Newest first. Leaves a card after [GIVE_UP_AFTER] of its statements in a row fail, as the rest then most likely fail too. */
  private suspend fun openAll(groupKey: String, passwords: List<String>, onFirstOpened: () -> Unit = {}): Result {
    val result = Result()
    val failsInARow = mutableMapOf<String?, Int>()
    for (item in locked.summary.value.items.filter { it.groupKey == groupKey }) {
      // Some passwords contain the card number, so each card gets its own tries.
      val fails = failsInARow[item.cardEnding] ?: 0
      if (fails >= GIVE_UP_AFTER) continue
      val outcome =
        try {
          mailClient.get(item.messageId)?.let { processor.open(item.messageId, it, passwords, onlyFile = item.filename) }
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
        if (result.opened == 0) onFirstOpened()
        failsInARow[item.cardEnding] = 0
        _state.update { it.copy(opened = it.opened + outcome.opened, payments = it.payments + outcome.payments) }
      } else {
        failsInARow[item.cardEnding] = fails + 1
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
