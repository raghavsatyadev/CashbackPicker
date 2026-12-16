package io.github.raghavsatyadev.cashbackpicker.reminders

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import java.util.concurrent.TimeUnit
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Daily reminder check, run on the device from the wallet and payment log. Posts each opted-in
 * reminder once (keys in [ReminderLog]); nothing is sent anywhere.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
  private val settings: SettingsStore by inject()
  private val wallet: WalletStore by inject()
  private val payments: PaymentLog by inject()
  private val catalogs: CatalogRepository by inject()
  private val log: ReminderLog by inject()

  override suspend fun doWork(): Result {
    val prefs = settings.settings.value.reminders
    if (!prefs.scheduledOn) return Result.success()
    // Nothing is marked sent while notifications are blocked, so they arrive once allowed.
    if (!ReminderNotifier.canPost(applicationContext)) return Result.success()
    val now = System.currentTimeMillis()
    val due = Reminders.due(now, prefs, wallet.wallet.value, catalogs.catalog(), payments.getAllFromDb())
    val post = if (inputData.getBoolean(KEY_FORCE, false)) due else Reminders.fresh(due, log.sent)
    post.forEach { ReminderNotifier.post(applicationContext, it) }
    log.markSent(post.map { it.key }, now)
    Log.i(TAG, "reminders: ${due.size} due, ${post.size} posted")
    return Result.success()
  }

  companion object {
    private const val TAG = "Reminders"
    private const val DAILY = "reminders-daily"
    private const val NOW = "reminders-now"
    const val KEY_FORCE = "force"
    /** Daily run at about 9:00 India time. */
    private const val RUN_HOUR_IST = 9

    /** Keeps one daily job; it does nothing while every reminder is off. */
    fun schedule(context: Context) {
      WorkManager.getInstance(context)
        .enqueueUniquePeriodicWork(
          DAILY,
          ExistingPeriodicWorkPolicy.KEEP,
          PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayToNextRun(System.currentTimeMillis()), TimeUnit.MILLISECONDS)
            .build(),
        )
    }

    /** One run now; [force] re-posts reminders already sent (debug "Run reminders now"). */
    fun runNow(context: Context, force: Boolean) {
      WorkManager.getInstance(context)
        .enqueueUniqueWork(
          NOW,
          ExistingWorkPolicy.REPLACE,
          OneTimeWorkRequestBuilder<ReminderWorker>().setInputData(workDataOf(KEY_FORCE to force)).build(),
        )
    }

    internal fun delayToNextRun(nowMs: Long): Long {
      val (y, m, d) = IndiaTime.date(nowMs)
      val today = IndiaTime.startOfDay(y, m, d) + RUN_HOUR_IST * 3_600_000L
      return (if (nowMs < today) today else today + 86_400_000L) - nowMs
    }
  }
}
