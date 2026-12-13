package io.github.raghavsatyadev.cashbackpicker.data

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
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.raghavsatyadev.cashbackpicker.compose.R
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.core.scope.Scope

actual fun Scope.createCatalogSyncTrigger(): CatalogSyncTrigger {
  val appContext = androidContext().applicationContext
  return object : CatalogSyncTrigger {
    override fun triggerSyncNow() {
      CatalogSyncService.start(appContext)
    }
  }
}

/**
 * Non-blocking `dataSync` Foreground Service that fetches, Ed25519-verifies, and atomically saves
 * the signed server catalogue into Room KMP. Surfaces progress via Android 16+ (API 36+)
 * `Notification.ProgressStyle` Live Updates with 3 segments (Fetching -> Verifying -> Saving) and a
 * standard determinate progress notification fallback on API < 36.
 */
class CatalogSyncService : Service() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val catalogSync: CatalogSync by inject()

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    ensureChannel()
    val initial = buildNotification(CatalogSyncStatus(stage = CatalogSyncStage.FETCHING))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(NOTIF_ID, initial, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    } else {
      startForeground(NOTIF_ID, initial)
    }

    if (running.compareAndSet(false, true)) {
      serviceScope.launch {
        try {
          val outcome =
            catalogSync.run { status ->
              if (status.isRunning) {
                getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(status))
              }
            }
          Log.i(TAG, "foreground catalog sync finished: $outcome")
        } finally {
          running.set(false)
          stopForeground(STOP_FOREGROUND_REMOVE)
          stopSelf()
        }
      }
    }
    return START_NOT_STICKY
  }

  private fun ensureChannel() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = getSystemService(NotificationManager::class.java)
    // Android 16+ Live Updates require IMPORTANCE_DEFAULT (not LOW); silence sound/vibration instead.
    val importance =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) NotificationManager.IMPORTANCE_DEFAULT
      else NotificationManager.IMPORTANCE_LOW
    if (nm.getNotificationChannel(CHANNEL_ID) == null) {
      val channel =
        NotificationChannel(CHANNEL_ID, "Card catalogue sync", importance).apply {
          description = "Shows progress while downloading and verifying signed card rates."
          setSound(null, null)
          enableVibration(false)
        }
      nm.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(status: CatalogSyncStatus): Notification {
    val openApp =
      packageManager.getLaunchIntentForPackage(packageName)?.apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
      }
    val contentPi =
      openApp?.let {
        PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
      }

    val (step, shortText, body) =
      when (status.stage) {
        CatalogSyncStage.FETCHING, CatalogSyncStage.IDLE -> Triple(1, "Fetch", "Fetching signed card catalogue…")
        CatalogSyncStage.VERIFYING -> Triple(2, "Verify", "Verifying Ed25519 signature…")
        CatalogSyncStage.SAVING -> Triple(3, "Save", "Saving catalogue to local database…")
        CatalogSyncStage.DONE -> Triple(3, "Done", "Catalogue updated")
        CatalogSyncStage.FAILED -> Triple(0, "Retry", "Catalogue sync paused")
      }
    val title = "Updating card catalogue"

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
      val progressValue =
        when (step) {
          1 -> 260
          2 -> 640
          3 -> 940
          else -> 0
        }
      val style =
        Notification.ProgressStyle().apply {
          addProgressSegment(Notification.ProgressStyle.Segment(SEGMENT_FETCH).setColor(COLOR_FETCH))
          addProgressSegment(Notification.ProgressStyle.Segment(SEGMENT_VERIFY).setColor(COLOR_VERIFY))
          addProgressSegment(Notification.ProgressStyle.Segment(SEGMENT_SAVE).setColor(COLOR_SAVE))
          setProgress(progressValue)
          setStyledByProgress(true)
        }
      val liveBuilder =
        Notification.Builder(this, CHANNEL_ID)
          .setSmallIcon(R.drawable.ic_notif_reminder)
          .setColor(COLOR_SAVE)
          .setContentTitle(title)
          .setContentText(body)
          .setOngoing(true)
          .setOnlyAlertOnce(true)
          .setCategory(Notification.CATEGORY_PROGRESS)
          .setRequestPromotedOngoing(true)
          .setShortCriticalText(shortText)
          .setStyle(style)
      if (contentPi != null) liveBuilder.setContentIntent(contentPi)
      return liveBuilder.build()
    }

    val builder =
      NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notif_reminder)
        .setColor(COLOR_SAVE)
        .setContentTitle(title)
        .setContentText(body)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        .setProgress(3, step.coerceIn(0, 3), step == 0)
    if (contentPi != null) builder.setContentIntent(contentPi)
    return builder.build()
  }

  override fun onDestroy() {
    running.set(false)
    serviceScope.cancel()
    super.onDestroy()
  }

  companion object {
    private const val TAG = "CatalogSyncService"
    private const val CHANNEL_ID = "catalog_sync_live"
    private const val NOTIF_ID = 4103
    private const val SEGMENT_FETCH = 340
    private const val SEGMENT_VERIFY = 330
    private const val SEGMENT_SAVE = 330
    private const val COLOR_FETCH = 0xFF5E5B7D.toInt()
    private const val COLOR_VERIFY = 0xFF8C7AA9.toInt()
    private const val COLOR_SAVE = 0xFFE0A100.toInt()

    private val running = AtomicBoolean(false)

    /**
     * Launches the foreground `dataSync` service for interactive / first-launch syncs, falling back
     * to WorkManager if Android restricts foreground service starts from the background.
     */
    fun start(context: Context) {
      val appCtx = context.applicationContext
      val intent = Intent(appCtx, CatalogSyncService::class.java)
      runCatching { ContextCompat.startForegroundService(appCtx, intent) }
        .onFailure { err ->
          Log.w(TAG, "FGS start blocked (${err.javaClass.simpleName}); falling back to WorkManager")
          CatalogSyncWorker.syncNow(appCtx)
        }
    }
  }
}
