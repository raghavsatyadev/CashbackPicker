package io.github.raghavsatyadev.cashbackpicker.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.raghavsatyadev.cashbackpicker.compose.R
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryIntents

/** Quick Settings "Scan & pay": opens the app straight into the QR scanner. */
class ScanTileService : TileService() {
  override fun onStartListening() {
    val tile = qsTile ?: return
    tile.state = Tile.STATE_INACTIVE
    tile.label = getString(R.string.tile_label)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = getString(R.string.tile_subtitle)
    tile.updateTile()
  }

  override fun onClick() {
    // The scanner needs the camera and shows payee details, so unlock first.
    if (isLocked) unlockAndRun(::openScanner) else openScanner()
  }

  @SuppressLint("StartActivityAndCollapseDeprecated")
  private fun openScanner() {
    val intent = EntryIntents.intent(this, EntryAction.SCAN)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      val pending =
        PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
      startActivityAndCollapse(pending)
    } else {
      @Suppress("DEPRECATION") startActivityAndCollapse(intent)
    }
  }
}
