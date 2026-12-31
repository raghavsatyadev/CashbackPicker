package io.github.raghavsatyadev.cashbackpicker.data

import io.github.raghavsatyadev.appkit.crypto.BackupPasswordException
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
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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

/**
 * Runs a restore outside the screen that asked for it: rotating or leaving Settings half-way would
 * otherwise replace the payments but not the wallet and settings. The result waits in [finished]
 * until a screen shows it.
 */
class RestoreRunner(private val service: BackupService) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val _running = MutableStateFlow(false)
  private val _finished = MutableStateFlow<Result<Backup>?>(null)
  private val _locked = MutableStateFlow<LockedAsk?>(null)
  private var lockedText: String? = null
  val locked: StateFlow<LockedAsk?> = _locked.asStateFlow()

  /** Whether the last file needed a password. */
  var wasLocked = false
    private set

  val running: StateFlow<Boolean> = _running.asStateFlow()
  val finished: StateFlow<Result<Backup>?> = _finished.asStateFlow()

  /** Restores [text], or keeps it here and asks for its password through [locked]. */
  fun start(text: String) {
    if (BackupLock.isLocked(text)) {
      lockedText = text
      wasLocked = true
      _locked.value = LockedAsk()
      return
    }
    wasLocked = false
    run { service.restore(text) }
  }

  /** Opens the waiting file with [password]; a wrong one asks again. */
  fun unlock(password: String) {
    val text = lockedText ?: return
    run {
      val plain =
        try {
          BackupLock.open(text, password)
        } catch (e: CancellationException) {
          throw e
        } catch (_: BackupPasswordException) {
          _locked.value = LockedAsk(wrong = true)
          return@run null
        } catch (_: Throwable) {
          forgetLocked()
          return@run Result.failure(RestoreException(RestoreError.UNREADABLE))
        }
      forgetLocked()
      service.restore(plain)
    }
  }

  fun forgetLocked() {
    lockedText = null
    _locked.value = null
  }

  private fun run(work: suspend () -> Result<Backup>?) {
    if (!_running.compareAndSet(expect = false, update = true)) return
    scope.launch {
      try {
        work()?.let { _finished.value = it }
      } finally {
        _running.value = false
      }
    }
  }

  fun consume() {
    _finished.value = null
  }
}

/** A picked file waits for its password; [wrong] after one that didn't open it. */
data class LockedAsk(val wrong: Boolean = false)

/** A finished backup payload waiting for Settings to hand it to the platform save picker. */
data class PreparedExport(val fileName: String, val payload: String)

/**
 * Builds a backup outside the screen that asked for it, so rotating Settings while a large
 * history is being serialized still opens the save picker once it is ready.
 */
class ExportRunner(private val service: BackupService) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val _running = MutableStateFlow(false)
  private val _finished = MutableStateFlow<Result<PreparedExport>?>(null)
  val running: StateFlow<Boolean> = _running.asStateFlow()
  val finished: StateFlow<Result<PreparedExport>?> = _finished.asStateFlow()

  /** The payload is encrypted before it leaves here, so no plain copy ever reaches a file. */
  fun start(nowMs: Long, password: String) {
    if (!_running.compareAndSet(expect = false, update = true)) return
    scope.launch {
      try {
        _finished.value = Result.success(PreparedExport(service.fileName(nowMs), BackupLock.lock(service.export(nowMs), password)))
      } catch (e: CancellationException) {
        throw e
      } catch (e: Throwable) {
        _finished.value = Result.failure(e)
      } finally {
        _running.value = false
      }
    }
  }

  fun consume() {
    _finished.value = null
  }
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
      val decoded = BackupCodec.decode(text)
      val b = decoded.getOrElse { return@withContext Result.failure(it) }
      try {
        // Prepare all rows before touching the database or settings.
        // Files from older versions carry rows read from the wrong PDFs; drop them and scan Gmail afresh.
        // One that an alert confirmed is real and stays, as in `PaymentDao.deleteOldPdfRows`.
        val confirmed = b.alertEvidence.mapNotNullTo(HashSet()) { it.matchedPaymentId }
        val (oldPdfRows, kept) = b.payments.partition { CardStatementPdf.isOldRow(it) && it.id !in confirmed }
        val evidenceEntities = b.alertEvidence.map { it.toEntity() }
        val normalizedCheckpoints =
          b.scanCheckpoints.map { cp ->
            when {
              cp.source == ScanSource.GMAIL && oldPdfRows.isNotEmpty() ->
                ScanCheckpoint(ScanSource.GMAIL, ScanStatus.PAUSED, updatedAtMs = cp.updatedAtMs)
              cp.status == ScanStatus.RUNNING -> cp.copy(status = ScanStatus.PAUSED)
              else -> cp
            }.toEntity()
          }
        val tracking = TrackingPrefs(nonCardLast4s = b.settings.tracking.nonCardLast4s)
        val restoredSettings = b.settings.copy(onboardingDone = true, tracking = tracking)

        // Replace payments, evidence and checkpoints in a single Room transaction.
        payments.replaceBackupDataSuspend(kept, evidenceEntities, normalizedCheckpoints)

        // Update settings-backed stores only after the DB transaction commits.
        wallet.replaceAll(b.wallet)
        pending.replaceAll(b.pending)
        settings.replaceAll(restoredSettings)
        b.alertRules?.let(feedback::replaceRules)
        Result.success(b)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Throwable) {
        Result.failure(e)
      }
    }

  fun fileName(nowMs: Long): String = "cashbackpicker-backup-${IndiaTime.dayKey(nowMs)}.json"

  private companion object {
    const val BATCH_SIZE = 500
  }
}
