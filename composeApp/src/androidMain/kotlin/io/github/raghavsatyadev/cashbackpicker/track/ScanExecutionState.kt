package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-wide record of which sources are being scanned, shared by [AlertScanForegroundService]
 * and [AlertScanWorker] so they never scan the same source at once and either can be paused.
 */
internal object ScanExecutionState {
  private val active = ConcurrentHashMap.newKeySet<ScanSource>()
  private val pauseFlags = ScanSource.entries.associateWith { AtomicBoolean(false) }

  /** The source's cleared pause flag, or null when another runner already holds the source. */
  @Synchronized
  fun tryAcquire(source: ScanSource): AtomicBoolean? =
    if (active.add(source)) pauseFlag(source).apply { set(false) } else null

  fun release(source: ScanSource) {
    active.remove(source)
  }

  fun isActive(source: ScanSource): Boolean = source in active

  /** Asks whoever is scanning [source] (every source when null) to save PAUSED and stop. */
  @Synchronized
  fun requestPause(source: ScanSource? = null) {
    if (source != null) pauseFlag(source).set(true) else pauseFlags.values.forEach { it.set(true) }
  }

  private fun pauseFlag(source: ScanSource): AtomicBoolean = pauseFlags.getValue(source)
}
