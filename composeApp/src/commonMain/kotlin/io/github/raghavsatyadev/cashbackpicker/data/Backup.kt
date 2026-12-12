package io.github.raghavsatyadev.cashbackpicker.data

import io.github.raghavsatyadev.cashbackpicker.track.PendingStore
import io.github.raghavsatyadev.cashbackpicker.track.PendingTxn
import kotlinx.serialization.Serializable

/**
 * A full copy of the user's data, saved to a file they pick (SAF). Android Auto Backup is off, so
 * this is the only way data leaves the device, and only when the user asks.
 */
@Serializable
data class Backup(
  // No default: a file without this key (such as the settings export) must fail the format check.
  val format: String = "",
  val version: Int = VERSION,
  val createdAt: Long = 0,
  val wallet: Wallet = Wallet(),
  val payments: List<LoggedPayment> = emptyList(),
  val settings: AppSettings = AppSettings(),
  val pending: List<PendingTxn> = emptyList(),
) {
  companion object {
    const val FORMAT = "cashbackpicker-backup"
    const val VERSION = 1
  }
}

/** Why a restore file was refused. */
enum class RestoreError { NOT_A_BACKUP, TOO_NEW, UNREADABLE }

class RestoreException(val error: RestoreError) : Exception(error.name)

object BackupCodec {
  /** Files bigger than this are refused before parsing (a real backup is well under 1 MB). */
  const val MAX_BYTES = 5 * 1024 * 1024

  fun encode(backup: Backup): String = prettyJson.encodeToString(Backup.serializer(), backup)

  fun decode(text: String): Result<Backup> {
    val backup =
      runCatching { appJson.decodeFromString(Backup.serializer(), text) }.getOrElse {
        return Result.failure(RestoreException(RestoreError.UNREADABLE))
      }
    return when {
      backup.format != Backup.FORMAT -> Result.failure(RestoreException(RestoreError.NOT_A_BACKUP))
      backup.version > Backup.VERSION -> Result.failure(RestoreException(RestoreError.TOO_NEW))
      else -> Result.success(backup)
    }
  }

  private val prettyJson = kotlinx.serialization.json.Json(appJson) { encodeDefaults = true; prettyPrint = true }
}

/** Builds a backup from the stores and swaps a decoded one back in. */
class BackupService(
  private val wallet: WalletStore,
  private val payments: PaymentLog,
  private val settings: SettingsStore,
  private val pending: PendingStore,
) {
  fun export(nowMs: Long): String =
    BackupCodec.encode(
      Backup(
        format = Backup.FORMAT,
        createdAt = nowMs,
        wallet = wallet.wallet.value,
        payments = payments.payments.value,
        settings = settings.settings.value,
        // Alert text stays on this phone; the file carries only the parsed fields.
        pending = pending.pending.value.map { it.copy(text = null) },
      )
    )

  /**
   * Replaces all data with the file's. Outside-spend sources come back off: their Android
   * permissions don't travel with the file, so the user turns them on again in Settings.
   */
  fun restore(text: String): Result<Backup> =
    BackupCodec.decode(text).onSuccess { b ->
      wallet.replaceAll(b.wallet)
      payments.replaceAll(b.payments)
      pending.replaceAll(b.pending)
      settings.replaceAll(b.settings.copy(onboardingDone = true, tracking = TrackingPrefs()))
    }

  fun fileName(nowMs: Long): String = "cashbackpicker-backup-${IndiaTime.dayKey(nowMs)}.json"
}
