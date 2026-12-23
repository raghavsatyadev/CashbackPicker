package io.github.raghavsatyadev.cashbackpicker.track

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import io.github.raghavsatyadev.cashbackpicker.compose.R
import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidenceDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpoint
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpointDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.scan_notif_channel
import io.github.raghavsatyadev.cashbackpicker.resources.scan_notif_channel_body
import io.github.raghavsatyadev.cashbackpicker.resources.scan_notif_pause
import io.github.raghavsatyadev.cashbackpicker.resources.scan_notif_title_both
import io.github.raghavsatyadev.cashbackpicker.resources.scan_notif_title_gmail
import io.github.raghavsatyadev.cashbackpicker.resources.scan_notif_title_sms
import io.github.raghavsatyadev.cashbackpicker.resources.scan_status_running
import io.github.raghavsatyadev.cashbackpicker.resources.scan_status_running_unknown
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.android.ext.android.inject

/**
 * Foreground Service (`dataSync`) that scans 100k+ SMS and Gmail alert history in resumable chunks
 * on [Dispatchers.IO] with a persistent low-importance progress notification and a Pause action.
 */
class AlertScanForegroundService : Service() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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

  private val jobs = ConcurrentHashMap<ScanSource, Job>()
  private val latestProgress = ConcurrentHashMap<ScanSource, ScanCheckpoint>()

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    ensureChannelSync()
    val action = intent?.action
    if (action == ACTION_PAUSE) {
      val target = intent.getStringExtra(EXTRA_SOURCE)?.let { name -> ScanSource.entries.firstOrNull { it.name == name } }
      ScanExecutionState.requestPause(target)
      AlertScanWorker.scheduleSoon(this)
      if (jobs.isEmpty()) stopForegroundAndSelf()
      return START_NOT_STICKY
    }

    val sourceName = intent?.getStringExtra(EXTRA_SOURCE)
    val source = ScanSource.entries.firstOrNull { it.name == sourceName }
    if (source == null) {
      if (jobs.isEmpty()) stopForegroundAndSelf()
      return START_NOT_STICKY
    }
    val fullScan = intent?.getBooleanExtra(EXTRA_FULL_SCAN, true) ?: true

    val initialNotif = buildFallbackNotification(source)
    val started =
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          startForeground(NOTIF_ID, initialNotif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
          startForeground(NOTIF_ID, initialNotif)
        }
        true
      } catch (e: Exception) {
        if (
          (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) ||
            e is SecurityException
        ) {
          false
        } else {
          throw e
        }
      }
    if (!started) {
      AlertScanWorker.scheduleSoon(this)
      if (jobs.isEmpty()) stopSelf(startId)
      return START_NOT_STICKY
    }

    startSourceJob(source, fullScan)
    return START_NOT_STICKY
  }

  override fun onTimeout(startId: Int, fgsType: Int) {
    ScanExecutionState.requestPause(null)
    AlertScanWorker.scheduleSoon(this)
    stopForegroundAndSelf()
  }

  private fun startSourceJob(source: ScanSource, fullScan: Boolean) {
    val existing = jobs[source]
    if (existing != null && existing.isActive) return

    val pauseFlag = ScanExecutionState.tryAcquire(source)
    if (pauseFlag == null) {
      // AlertScanWorker is already on this source.
      if (jobs.isEmpty()) stopForegroundAndSelf()
      return
    }

    val job =
      serviceScope.launch(start = CoroutineStart.LAZY) {
        try {
          val onProgress: suspend (ScanCheckpoint) -> Unit = { cp ->
            latestProgress[source] = cp
            updateNotification()
          }
          when (source) {
            ScanSource.SMS ->
              SmsChunkScanner(applicationContext, tracker, settingsStore, checkpointDao, ScanTally(settings, source, paymentLog, pendingStore)).run(
                fullScanRequested = fullScan,
                pauseRequested = pauseFlag,
                onProgress = onProgress,
              )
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
                .run(
                  fullScanRequested = fullScan,
                  pauseRequested = pauseFlag,
                  onProgress = onProgress,
                )
          }
        } finally {
          latestProgress.remove(source)
          jobs.remove(source)
          if (jobs.isEmpty()) {
            stopForegroundAndSelf()
          } else {
            updateNotification()
          }
        }
      }
    jobs[source] = job
    // Also runs when the job is cancelled before its body starts.
    job.invokeOnCompletion { ScanExecutionState.release(source) }
    job.start()
  }

  private fun stopForegroundAndSelf() {
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  private fun ensureChannelSync() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = getSystemService(NotificationManager::class.java)
    // Android 16+ Live Updates require IMPORTANCE_DEFAULT (not LOW); silence sound/vibration instead.
    val importance =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) NotificationManager.IMPORTANCE_DEFAULT
      else NotificationManager.IMPORTANCE_LOW
    fun makeChannel(name: String, desc: String) =
      NotificationChannel(CHANNEL_ID, name, importance).apply {
        description = desc
        setSound(null, null)
        enableVibration(false)
      }
    if (nm.getNotificationChannel(CHANNEL_ID) == null) {
      nm.createNotificationChannel(
        makeChannel("Alert history scan", "Shows progress while scanning SMS or Gmail alerts on this phone.")
      )
    }
    serviceScope.launch {
      val name = getString(Res.string.scan_notif_channel)
      val desc = getString(Res.string.scan_notif_channel_body)
      nm.createNotificationChannel(makeChannel(name, desc))
    }
  }

  private suspend fun updateNotification() {
    val snapshot = latestProgress.values.toList()
    if (snapshot.isEmpty()) return
    val hasSms = snapshot.any { it.source == ScanSource.SMS }
    val hasGmail = snapshot.any { it.source == ScanSource.GMAIL }
    val title =
      when {
        hasSms && hasGmail -> getString(Res.string.scan_notif_title_both)
        hasGmail -> getString(Res.string.scan_notif_title_gmail)
        else -> getString(Res.string.scan_notif_title_sms)
      }
    val scanned = snapshot.sumOf { it.scannedCount }
    val total = snapshot.sumOf { it.estimatedTotal }
    val matched = snapshot.sumOf { it.matchedCount }
    val body =
      if (total > 0) {
        getString(Res.string.scan_status_running, scanned.toString(), total.toString(), matched.toString())
      } else {
        getString(Res.string.scan_status_running_unknown, scanned.toString(), matched.toString())
      }
    val pauseLabel = getString(Res.string.scan_notif_pause)
    val notif = buildNotification(title, body, scanned, total, pauseLabel)
    getSystemService(NotificationManager::class.java).notify(NOTIF_ID, notif)
  }

  private fun buildFallbackNotification(source: ScanSource): Notification {
    val title = if (source == ScanSource.GMAIL) "Scanning Gmail alerts" else "Scanning bank SMS"
    return buildNotification(title, "Preparing scan…", 0, 0, "Pause")
  }

  private fun buildNotification(
    title: String,
    body: String,
    scanned: Int,
    total: Int,
    pauseLabel: String,
  ): Notification {
    val openApp =
      packageManager.getLaunchIntentForPackage(packageName)?.apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
      }
    val contentPi =
      openApp?.let {
        PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
      }
    val pauseIntent = Intent(this, AlertScanForegroundService::class.java).apply { action = ACTION_PAUSE }
    val pausePi =
      PendingIntent.getService(
        this,
        1,
        pauseIntent,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
      val pct = if (total > 0) ((scanned.coerceAtMost(total) * 100L) / total).toInt().coerceIn(0, 100) else -1
      val shortText = if (pct >= 0) "$pct%" else if (scanned > 0) "$scanned" else "Scan"
      val style =
        Notification.ProgressStyle().apply {
          if (total > 0) {
            val scaled = ((scanned.coerceAtMost(total) * LIVE_MAX_PROGRESS.toLong()) / total).toInt().coerceIn(0, LIVE_MAX_PROGRESS)
            addProgressSegment(Notification.ProgressStyle.Segment(LIVE_MAX_PROGRESS).setColor(ACCENT))
            setProgress(scaled)
            setStyledByProgress(true)
          } else {
            setProgressIndeterminate(true)
          }
        }
      val liveBuilder =
        Notification.Builder(this, CHANNEL_ID)
          .setSmallIcon(R.drawable.ic_notif_reminder)
          .setColor(ACCENT)
          .setContentTitle(title)
          .setContentText(body)
          .setOngoing(true)
          .setOnlyAlertOnce(true)
          .setCategory(Notification.CATEGORY_PROGRESS)
          .setRequestPromotedOngoing(true)
          .setShortCriticalText(shortText)
          .setStyle(style)
          .addAction(Notification.Action.Builder(null, pauseLabel, pausePi).build())
      if (contentPi != null) liveBuilder.setContentIntent(contentPi)
      return liveBuilder.build()
    }

    val builder =
      NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notif_reminder)
        .setColor(ACCENT)
        .setContentTitle(title)
        .setContentText(body)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        .addAction(0, pauseLabel, pausePi)
    if (contentPi != null) builder.setContentIntent(contentPi)
    if (total > 0) {
      builder.setProgress(total, scanned.coerceAtMost(total), false)
    } else {
      builder.setProgress(0, 0, true)
    }
    return builder.build()
  }

  override fun onDestroy() {
    serviceScope.cancel()
    super.onDestroy()
  }

  companion object {
    const val ACTION_START = "io.github.raghavsatyadev.cashbackpicker.action.SCAN_START"
    const val ACTION_PAUSE = "io.github.raghavsatyadev.cashbackpicker.action.SCAN_PAUSE"
    const val EXTRA_SOURCE = "scan_source"
    const val EXTRA_FULL_SCAN = "full_scan"
    private const val CHANNEL_ID = "alert_scan_live"
    private const val NOTIF_ID = 4102
    private const val LIVE_MAX_PROGRESS = 1000
    private const val ACCENT = 0xFFE0A100.toInt()

    /** Starts a scan; throws [IllegalStateException] when a background start is not allowed (Android 12+). */
    fun start(context: Context, source: ScanSource, fullScan: Boolean) {
      val intent =
        Intent(context, AlertScanForegroundService::class.java).apply {
          action = ACTION_START
          putExtra(EXTRA_SOURCE, source.name)
          putExtra(EXTRA_FULL_SCAN, fullScan)
        }
      context.startForegroundService(intent)
    }

    fun isSourceActive(source: ScanSource): Boolean = ScanExecutionState.isActive(source)

    fun requestPause(source: ScanSource) = ScanExecutionState.requestPause(source)
  }
}
