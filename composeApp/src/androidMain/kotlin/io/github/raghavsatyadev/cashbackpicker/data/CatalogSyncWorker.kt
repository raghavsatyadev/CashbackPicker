package io.github.raghavsatyadev.cashbackpicker.data

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Weekly catalogue refresh. A failed run retries with backoff; the bundled file stays the fallback. */
class CatalogSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
  private val sync: CatalogSync by inject()

  override suspend fun doWork(): Result {
    val outcome = sync.run()
    Log.i(TAG, "catalogue sync: $outcome")
    return if (outcome == SyncOutcome.FAILED && runAttemptCount < 3) Result.retry() else Result.success()
  }

  companion object {
    private const val TAG = "CatalogSync"
    private const val WEEKLY = "catalog-sync-weekly"
    private const val NOW = "catalog-sync-now"

    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Keeps one weekly job and runs one sync now (on first launch, or when asked). */
    fun schedule(context: Context) {
      val wm = WorkManager.getInstance(context)
      wm.enqueueUniquePeriodicWork(
        WEEKLY,
        ExistingPeriodicWorkPolicy.UPDATE,
        PeriodicWorkRequestBuilder<CatalogSyncWorker>(1, TimeUnit.DAYS)
          .setConstraints(online)
          .setInitialDelay(1, TimeUnit.DAYS)
          .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.HOURS)
          .build(),
      )
      syncNow(context, ExistingWorkPolicy.KEEP)
    }

    fun syncNow(context: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
      WorkManager.getInstance(context)
        .enqueueUniqueWork(
          NOW,
          policy,
          OneTimeWorkRequestBuilder<CatalogSyncWorker>()
            .setConstraints(online)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build(),
        )
    }
  }
}
