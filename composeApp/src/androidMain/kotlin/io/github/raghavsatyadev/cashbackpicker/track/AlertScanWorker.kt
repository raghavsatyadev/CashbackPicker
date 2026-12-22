package io.github.raghavsatyadev.cashbackpicker.track

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidenceDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpointDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanStatus
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Starts or resumes SMS and Gmail history scans while the phone is idle, on Wi-Fi and not low on
 * battery. Hands over to [AlertScanForegroundService] when Android allows it, else scans here.
 * Everything is parsed on this phone.
 */
class AlertScanWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
  private val tracker: Tracker by inject()
  private val settingsStore: SettingsStore by inject()
  private val checkpointDao: ScanCheckpointDao by inject()
  private val evidenceDao: AlertEvidenceDao by inject()
  private val mailConfig: MailConfig by inject()
  private val mailClient: MailClient by inject()
  private val paymentLog: PaymentLog by inject()
  private val pendingStore: PendingStore by inject()
  private val settings: Settings by inject()
  private val pdfProcessor: GmailPdfAttachmentProcessor by inject()

  override suspend fun doWork(): Result {
    // Its start-up clean-up may ask for a full Gmail rescan.
    paymentLog.awaitReady()
    val prefs = settingsStore.settings.value.tracking
    val smsGranted =
      applicationContext.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
    val eligible =
      listOfNotNull(
        ScanSource.SMS.takeIf { prefs.sms && smsGranted },
        ScanSource.GMAIL.takeIf { prefs.gmail && mailConfig.enabled },
      )
    coroutineScope { eligible.forEach { source -> launch(Dispatchers.IO) { scanIfDue(source) } } }
    return Result.success()
  }

  private suspend fun scanIfDue(source: ScanSource) {
    if (ScanExecutionState.isActive(source)) return
    val fullScan = dueScan(source) ?: return
    try {
      AlertScanForegroundService.start(applicationContext, source, fullScan)
    } catch (e: IllegalStateException) {
      // ForegroundServiceStartNotAllowedException: the usual case for a background run on Android 12+.
      Log.i(TAG, "$source: foreground service not allowed, scanning in the worker")
      scanHere(source, fullScan)
    }
  }

  /** Null when nothing is due, else whether to run a full (or resumed) scan rather than a catch-up. */
  private suspend fun dueScan(source: ScanSource): Boolean? {
    val checkpoint = checkpointDao.get(source.name) ?: return true
    if (checkpoint.status == ScanStatus.RUNNING.name) {
      // Nothing holds this source, so the process died mid-scan; scanners only resume PAUSED or FAILED.
      checkpointDao.upsert(checkpoint.copy(status = ScanStatus.PAUSED.name))
      return true
    }
    if (checkpoint.status != ScanStatus.COMPLETED.name) return true
    return if (System.currentTimeMillis() - checkpoint.updatedAtMs >= CATCHUP_AFTER_MS) false else null
  }

  private suspend fun scanHere(source: ScanSource, fullScan: Boolean) {
    val pauseFlag = ScanExecutionState.tryAcquire(source) ?: return
    try {
      pauseOnStop(pauseFlag) {
        when (source) {
          ScanSource.SMS ->
            SmsChunkScanner(applicationContext, tracker, settingsStore, checkpointDao, ScanTally(settings, source, paymentLog, pendingStore)).run(fullScan, pauseFlag) {}
          ScanSource.GMAIL ->
            GmailChunkScanner(
                mailConfig,
                mailClient,
                tracker,
                settingsStore,
                checkpointDao,
                evidenceDao,
                ScanTally(settings, source, paymentLog, pendingStore),
                pdfProcessor,
                applicationContext,
              )
              .run(fullScan, pauseFlag) {}
        }
      }
    } finally {
      ScanExecutionState.release(source)
    }
  }

  /**
   * When WorkManager stops this run (time limit, or the phone wakes), only raises [pauseFlag]: the
   * scan itself is not cancelled, so it can still write its PAUSED checkpoint.
   */
  private suspend fun pauseOnStop(pauseFlag: AtomicBoolean, scan: suspend () -> Unit) = coroutineScope {
    val watcher =
      launch(start = CoroutineStart.UNDISPATCHED) {
        try {
          awaitCancellation()
        } finally {
          pauseFlag.set(true)
        }
      }
    withContext(NonCancellable) { scan() }
    watcher.cancel()
  }

  companion object {
    private const val TAG = "AlertScan"
    private const val PERIODIC = "alert-scan-auto"
    private const val ONCE = "alert-scan-auto-once"
    private const val CATCHUP_AFTER_MS = 6 * 3_600_000L

    // No backoff criteria on these requests: WorkManager throws for backoff on an idle-constrained job.
    private val constraints =
      Constraints.Builder()
        .setRequiresBatteryNotLow(true)
        .setRequiredNetworkType(NetworkType.UNMETERED)
        .setRequiresDeviceIdle(true)
        .build()

    /** Keeps one 12-hourly job. */
    fun schedule(context: Context) {
      WorkManager.getInstance(context)
        .enqueueUniquePeriodicWork(
          PERIODIC,
          ExistingPeriodicWorkPolicy.KEEP,
          PeriodicWorkRequestBuilder<AlertScanWorker>(12, TimeUnit.HOURS).setConstraints(constraints).build(),
        )
    }

    /** One run at the next idle window, so a paused or newly enabled scan does not wait 12 hours. */
    fun scheduleSoon(context: Context) {
      WorkManager.getInstance(context)
        .enqueueUniqueWork(
          ONCE,
          ExistingWorkPolicy.KEEP,
          OneTimeWorkRequestBuilder<AlertScanWorker>().setConstraints(constraints).build(),
        )
    }
  }
}
