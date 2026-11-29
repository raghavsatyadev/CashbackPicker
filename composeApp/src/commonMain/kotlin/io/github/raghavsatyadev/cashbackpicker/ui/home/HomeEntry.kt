package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalWindowInfo
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.platform.LocalSurfaceAccess
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction
import io.github.raghavsatyadev.cashbackpicker.surfaces.TilePrompt
import kotlinx.coroutines.flow.first
import org.koin.compose.koinInject

/**
 * Runs what a shortcut, the tile or the widget asked for once Home is showing. Paste waits for
 * window focus: Android 10+ hides the clipboard from an app that isn't focused yet.
 */
@Composable
fun HomeEntryEffect(
  entry: EntryAction?,
  onScan: () -> Unit,
  onPaste: () -> Unit,
  onPhoto: () -> Unit,
  onHandled: () -> Unit,
) {
  val windowInfo = LocalWindowInfo.current
  val scan by rememberUpdatedState(onScan)
  val paste by rememberUpdatedState(onPaste)
  val photo by rememberUpdatedState(onPhoto)
  val handled by rememberUpdatedState(onHandled)
  LaunchedEffect(entry) {
    val action = entry ?: return@LaunchedEffect
    when (action) {
      EntryAction.SCAN -> scan()
      EntryAction.PHOTO -> photo()
      EntryAction.PASTE -> {
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        paste()
      }
    }
    // Cleared last: clearing first would restart this effect and cancel a paste still waiting.
    handled()
  }
}

/** After the third successful scan, asks once (system dialog) to add the Quick Settings tile. */
@Composable
fun TilePromptEffect() {
  val access = LocalSurfaceAccess.current
  val store = koinInject<SettingsStore>()
  LaunchedEffect(access) {
    if (!TilePrompt.shouldAsk(store.settings.value, access.canRequestTile())) return@LaunchedEffect
    store.update { it.copy(tilePrompted = true) }
    access.requestAddTile {}
  }
}
