package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction

/**
 * Keyboard shortcuts for ChromeOS, tablets with keyboards and desktop windows:
 * Ctrl+S (or Ctrl+K) scan, Ctrl+V paste a UPI link, Ctrl+1…5 the rail tabs, Ctrl+, settings, Esc back.
 *
 * Uses onKeyEvent (not preview) so a focused text field gets its keys first. The root takes
 * focus once at start, so shortcuts work before anything has been tapped; focusTarget adds no
 * semantics, so TalkBack doesn't stop on it.
 */
@Composable
fun Modifier.appShortcuts(enabled: Boolean, onEntry: (EntryAction) -> Unit, onTab: (RailTab) -> Unit, onBack: () -> Unit): Modifier {
  val focus = remember { FocusRequester() }
  LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
  return onKeyEvent { event ->
      if (!enabled || event.type != KeyEventType.KeyDown) return@onKeyEvent false
      val tab =
        if (event.isCtrlPressed) {
          when (event.key) {
            Key.One -> RailTab.HOME
            Key.Two -> RailTab.WALLET
            Key.Three -> RailTab.HISTORY
            Key.Four -> RailTab.INSIGHTS
            Key.Five, Key.Comma -> RailTab.SETTINGS
            else -> null
          }
        } else null
      when {
        tab != null -> onTab(tab).let { true }
        event.isCtrlPressed && (event.key == Key.S || event.key == Key.K) -> onEntry(EntryAction.SCAN).let { true }
        event.isCtrlPressed && event.key == Key.V -> onEntry(EntryAction.PASTE).let { true }
        event.key == Key.Escape -> onBack().let { true }
        else -> false
      }
    }
    .focusRequester(focus)
    .focusTarget()
}
