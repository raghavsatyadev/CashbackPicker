package io.github.raghavsatyadev.cashbackpicker.track

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.StateFlow
import org.koin.core.scope.Scope

/** Public metadata for a saved statement password; plaintext is never exposed to UI state. */
@Immutable
data class SavedStatementPassword(
  val id: String,
  val label: String,
  val addedAtEpochMs: Long,
  val cardId: String? = null,
  /** Cards whose statements it has opened. */
  val opens: List<OpenedCard> = emptyList(),
)

/**
 * Hardware/Keystore-encrypted on-device vault for bank & card PDF statement passwords.
 * Plaintext passwords are never stored in SharedPreferences, AppSettings JSON, or logs.
 */
interface StatementPasswordStore {
  val entries: StateFlow<List<SavedStatementPassword>>

  /**
   * Returns all saved candidate passwords for local PDF unlocking. When [preferredCardId] is set,
   * any password saved for that card is ordered first. Never log the result.
   */
  fun candidatePasswords(preferredCardId: String? = null): List<String>

  /**
   * Encrypts and persists [password] under a user-friendly [label] (e.g. "HDFC", "SBI", "General"),
   * optionally bound to a specific [cardId]. Returns false if persisting to the vault failed.
   */
  fun save(label: String, password: String, cardId: String? = null): Boolean

  /** Remembers that the saved [password] opened statements of [cards]. Does nothing for a password that is not saved. */
  fun noteOpened(password: String, cards: Collection<OpenedCard>)

  /** Removes a saved password entry by [id]. Returns false if persisting to the vault failed. */
  fun remove(id: String): Boolean

  /** Clears all saved statement passwords. */
  fun clear()
}

expect fun Scope.createStatementPasswordStore(): StatementPasswordStore
