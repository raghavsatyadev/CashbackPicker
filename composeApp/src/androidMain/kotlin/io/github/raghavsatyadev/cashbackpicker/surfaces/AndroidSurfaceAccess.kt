package io.github.raghavsatyadev.cashbackpicker.surfaces

import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.raghavsatyadev.cashbackpicker.compose.R
import io.github.raghavsatyadev.cashbackpicker.platform.SurfaceAccess
import io.github.raghavsatyadev.cashbackpicker.tile.ScanTileService
import io.github.raghavsatyadev.cashbackpicker.widget.CashbackWidgetReceiver

@Composable
fun rememberAndroidSurfaceAccess(): SurfaceAccess {
  val context = LocalContext.current
  return remember(context) { AndroidSurfaceAccess(context) }
}

private class AndroidSurfaceAccess(private val context: Context) : SurfaceAccess {
  override fun canRequestTile() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

  override fun requestAddTile(onResult: (Boolean) -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return onResult(false)
    val bar = context.getSystemService(StatusBarManager::class.java) ?: return onResult(false)
    runCatching {
        bar.requestAddTileService(
          ComponentName(context, ScanTileService::class.java),
          context.getString(R.string.tile_label),
          Icon.createWithResource(context, R.drawable.ic_surface_scan),
          context.mainExecutor,
        ) { result ->
          onResult(
            result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
              result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
          )
        }
      }
      .onFailure { onResult(false) }
  }

  override fun canPinWidget() = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

  override fun pinWidget() {
    AppWidgetManager.getInstance(context)
      .requestPinAppWidget(ComponentName(context, CashbackWidgetReceiver::class.java), null, null)
  }
}
