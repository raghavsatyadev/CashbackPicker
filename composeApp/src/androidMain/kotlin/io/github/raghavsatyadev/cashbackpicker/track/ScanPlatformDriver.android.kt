package io.github.raghavsatyadev.cashbackpicker.track

import android.content.Context
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import org.koin.android.ext.koin.androidContext
import org.koin.core.scope.Scope

actual fun Scope.createScanPlatformDriver(): ScanPlatformDriver = AndroidScanDriver(androidContext().applicationContext)

private class AndroidScanDriver(private val context: Context) : ScanPlatformDriver {
  override fun startScan(source: ScanSource, fullScan: Boolean) {
    AlertScanForegroundService.start(context, source, fullScan)
  }

  override fun pauseScan(source: ScanSource) {
    AlertScanForegroundService.requestPause(source)
  }

  override fun scheduleAutoScan() {
    AlertScanWorker.scheduleSoon(context)
  }

  override fun isActive(source: ScanSource): Boolean = AlertScanForegroundService.isSourceActive(source)
}
