package io.github.raghavsatyadev.cashbackpicker.data

import io.github.raghavsatyadev.appkit.crypto.BackupCrypto
import kotlin.io.encoding.Base64
import kotlinx.serialization.Serializable

/**
 * Encrypts a backup with the user's password (AES-256-GCM, PBKDF2). The result is still a small JSON
 * document with the backup's own format name and a newer version, so an app from before locked files
 * asks for an update instead of calling it damaged.
 */
object BackupLock {
  const val MIN_PASSWORD = BackupCrypto.DEFAULT_MIN_PASSWORD_LENGTH
  private const val VERSION = 3
  private const val HEAD_CHARS = 200
  private val crypto = BackupCrypto("CBPK", "CashbackPicker")

  @Serializable private data class LockedFile(val format: String, val version: Int, val locked: String)

  /** Only the start is read: `locked` comes third, and a plain backup can hold 50 MB. */
  fun isLocked(text: String): Boolean =
    text.take(HEAD_CHARS).let { "\"${Backup.FORMAT}\"" in it && Regex("\"locked\"\\s*:").containsMatchIn(it) }

  suspend fun lock(backup: String, password: String): String =
    appJson.encodeToString(
      LockedFile.serializer(),
      LockedFile(Backup.FORMAT, VERSION, Base64.encode(crypto.lock(backup.encodeToByteArray(), password))),
    )

  /** Throws `BackupPasswordException` for a wrong password, and something else for a file that isn't right. */
  suspend fun open(text: String, password: String): String =
    crypto.open(Base64.decode(appJson.decodeFromString(LockedFile.serializer(), text).locked), password).decodeToString()
}
