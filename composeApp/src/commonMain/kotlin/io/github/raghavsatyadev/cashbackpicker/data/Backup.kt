package io.github.raghavsatyadev.cashbackpicker.data

import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidence
import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidenceDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpoint
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpointDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanStatus
import io.github.raghavsatyadev.cashbackpicker.data.db.toBackup
import io.github.raghavsatyadev.cashbackpicker.data.db.toDomain
import io.github.raghavsatyadev.cashbackpicker.data.db.toEntity
import io.github.raghavsatyadev.cashbackpicker.track.AlertFeedbackStore
import io.github.raghavsatyadev.cashbackpicker.track.AlertSuppressionRule
import io.github.raghavsatyadev.cashbackpicker.track.CardStatementPdf
import io.github.raghavsatyadev.cashbackpicker.track.PendingStore
import io.github.raghavsatyadev.cashbackpicker.track.PendingTxn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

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
  /** Parsed-only alert evidence from Room (never raw SMS/email body text). */
  val alertEvidence: List<AlertEvidence> = emptyList(),
  val scanCheckpoints: List<ScanCheckpoint> = emptyList(),
  /**
   * What the app learned from rejected alerts: message templates with amounts, dates and numbers
   * masked. Null in files from before this was saved.
   */
  val alertRules: List<AlertSuppressionRule>? = null,
) {
  companion object {
    const val FORMAT = "cashbackpicker-backup"
    const val VERSION = 2
  }
}

/** Why a restore file was refused. */
enum class RestoreError { NOT_A_BACKUP, TOO_NEW, UNREADABLE }

class RestoreException(val error: RestoreError) : Exception(error.name)

object BackupCodec {
  /** Files bigger than this are refused before parsing (supports 100k+ payment histories). */
  const val MAX_BYTES = 50 * 1024 * 1024
  private const val COMPACT_THRESHOLD = 500

  fun encode(backup: Backup): String =
    if (backup.payments.size > COMPACT_THRESHOLD) {
      compactJson.encodeToString(Backup.serializer(), backup)
    } else {
      prettyJson.encodeToString(Backup.serializer(), backup)
    }

  fun decode(text: String): Result<Backup> {
    if (text.length > MAX_BYTES) return Result.failure(RestoreException(RestoreError.UNREADABLE))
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

  private val prettyJson = Json(appJson) { encodeDefaults = true; prettyPrint = true }
  private val compactJson = Json(appJson) { encodeDefaults = true; prettyPrint = false }
}

/** Builds a backup from Room + stores and swaps a decoded one back in on [Dispatchers.IO]. */
class BackupService(
  private val wallet: WalletStore,
  private val payments: PaymentLog,
  private val settings: SettingsStore,
  private val pending: PendingStore,
  private val evidenceDao: AlertEvidenceDao,
  private val checkpointDao: ScanCheckpointDao,
  private val feedback: AlertFeedbackStore,
) {
  suspend fun export(nowMs: Long): String =
    withContext(Dispatchers.IO) {
      val allPayments = payments.getAllFromDb()
      val evidence = evidenceDao.getAll().map { it.toBackup() }
      val checkpoints = checkpointDao.getAll().mapNotNull { it.toDomain() }
      BackupCodec.encode(
        Backup(
          format = Backup.FORMAT,
          version = Backup.VERSION,
          createdAt = nowMs,
          wallet = wallet.wallet.value,
          payments = allPayments,
          settings = settings.settings.value,
          // Alert text stays on this phone; the file carries only the parsed fields.
          pending = pending.pending.value.map { it.copy(text = null) },
          alertEvidence = evidence,
          scanCheckpoints = checkpoints,
          alertRules = feedback.exportRules(),
        )
      )
    }

  /**
   * Replaces all data with the file's (supporting v1 and v2). Outside-spend sources come back off:
   * their Android permissions don't travel with the file, so the user turns them on again in Settings.
   */
  suspend fun restore(text: String): Result<Backup> =
    withContext(Dispatchers.IO) {
      BackupCodec.decode(text).onSuccess { b ->
        wallet.replaceAll(b.wallet)
        // Files from older versions carry rows read from the wrong PDFs; drop them and scan Gmail afresh.
        // One that an alert confirmed is real and stays, as in `PaymentDao.deleteOldPdfRows`.
        val confirmed = b.alertEvidence.mapNotNullTo(HashSet()) { it.matchedPaymentId }
        val (oldPdfRows, kept) = b.payments.partition { CardStatementPdf.isOldRow(it) && it.id !in confirmed }
        payments.replaceAllSuspend(kept)
        pending.replaceAll(b.pending)
        val tracking = TrackingPrefs(nonCardLast4s = b.settings.tracking.nonCardLast4s)
        settings.replaceAll(b.settings.copy(onboardingDone = true, tracking = tracking))
        b.alertRules?.let(feedback::replaceRules)
        evidenceDao.deleteAll()
        b.alertEvidence.map { it.toEntity() }.chunked(BATCH_SIZE).forEach { evidenceDao.upsertAll(it) }
        checkpointDao.deleteAll()
        val normalizedCheckpoints =
          b.scanCheckpoints.map { cp ->
            when {
              cp.source == ScanSource.GMAIL && oldPdfRows.isNotEmpty() ->
                ScanCheckpoint(ScanSource.GMAIL, ScanStatus.PAUSED, updatedAtMs = cp.updatedAtMs)
              cp.status == ScanStatus.RUNNING -> cp.copy(status = ScanStatus.PAUSED)
              else -> cp
            }.toEntity()
          }
        normalizedCheckpoints.chunked(BATCH_SIZE).forEach { checkpointDao.upsertAll(it) }
      }
    }

  fun fileName(nowMs: Long): String = "cashbackpicker-backup-${IndiaTime.dayKey(nowMs)}.json"

  private companion object {
    const val BATCH_SIZE = 500
  }
}
