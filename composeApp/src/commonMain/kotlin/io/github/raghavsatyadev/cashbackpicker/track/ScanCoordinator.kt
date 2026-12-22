package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpoint
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpointDao
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanStatus
import io.github.raghavsatyadev.cashbackpicker.data.db.toDomain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.scope.Scope

/** Platform driver that runs chunked background alert scans (Foreground Service on Android). */
interface ScanPlatformDriver {
  fun startScan(source: ScanSource, fullScan: Boolean)

  fun pauseScan(source: ScanSource)

  fun isActive(source: ScanSource): Boolean

  /** Queues a scan for the next good moment (Android: idle, Wi-Fi, battery not low). */
  fun scheduleAutoScan() {}
}

expect fun Scope.createScanPlatformDriver(): ScanPlatformDriver

/** Observes Room scan checkpoints and dispatches Start / Resume / Pause commands. */
class ScanCoordinator(
  private val checkpointDao: ScanCheckpointDao,
  private val driver: ScanPlatformDriver,
  private val payments: PaymentLog,
) {
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  val checkpoints: StateFlow<Map<ScanSource, ScanCheckpoint>> =
    checkpointDao
      .observeAll()
      .map { rows ->
        rows.mapNotNull { it.toDomain() }.associateBy { it.source }
      }
      .stateIn(ioScope, SharingStarted.Eagerly, emptyMap())

  init {
    ioScope.launch {
      // Its start-up clean-up may restart the Gmail checkpoint; an earlier copy must not overwrite that.
      payments.awaitReady()
      // Any scan left in RUNNING after a process death or reboot transitions cleanly to PAUSED.
      ScanSource.entries.forEach { source ->
        val current = checkpointDao.get(source.name)
        if (current?.status == ScanStatus.RUNNING.name && !driver.isActive(source)) {
          checkpointDao.upsert(current.copy(status = ScanStatus.PAUSED.name))
        }
      }
    }
  }

  fun startOrResume(source: ScanSource, fullScan: Boolean = true) {
    driver.startScan(source, fullScan)
  }

  fun pause(source: ScanSource) {
    driver.pauseScan(source)
    scheduleAutoScan()
  }

  fun scheduleAutoScan() {
    driver.scheduleAutoScan()
  }
}
