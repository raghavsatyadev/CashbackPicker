package io.github.raghavsatyadev.cashbackpicker.track

import android.content.Context
import android.content.Intent
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import org.koin.android.ext.koin.androidContext
import org.koin.core.scope.Scope

actual fun Scope.createScanPlatformDriver(): ScanPlatformDriver = AndroidScanDriver(androidContext().applicationContext)

private class AndroidScanDriver(private val context: Context) : ScanPlatformDriver {
  override fun startScan(source: ScanSource, fullScan: Boolean) {
    val intent =
      Intent(context, AlertScanForegroundService::class.java).apply {
        action = AlertScanForegroundService.ACTION_START
        putExtra(AlertScanForegroundService.EXTRA_SOURCE, source.name)
        putExtra(AlertScanForegroundService.EXTRA_FULL_SCAN, fullScan)
      }
    context.startForegroundService(intent)
  }

  override fun pauseScan(source: ScanSource) {
    AlertScanForegroundService.requestPause(context, source)
  }

  override fun isActive(source: ScanSource): Boolean = AlertScanForegroundService.isSourceActive(source)
}
