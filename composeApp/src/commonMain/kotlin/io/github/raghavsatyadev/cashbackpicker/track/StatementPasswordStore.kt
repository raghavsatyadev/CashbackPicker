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
)

/**
 * Hardware/Keystore-encrypted on-device vault for bank & card PDF statement passwords.
 * Plaintext passwords are never stored in SharedPreferences, AppSettings JSON, or logs.
 */
interface StatementPasswordStore {
  val entries: StateFlow<List<SavedStatementPassword>>

  /** Returns all saved candidate passwords for local PDF unlocking. Never log the result. */
  fun candidatePasswords(): List<String>

  /** Encrypts and persists [password] under a user-friendly [label] (e.g. "HDFC", "SBI", "General"). */
  fun save(label: String, password: String)

  /** Removes a saved password entry by [id]. */
  fun remove(id: String)

  /** Clears all saved statement passwords. */
  fun clear()
}

expect fun Scope.createStatementPasswordStore(): StatementPasswordStore
