package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.platform.LocalSurfaceAccess
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.settings_action_add
import io.github.raghavsatyadev.cashbackpicker.resources.settings_quick_access
import io.github.raghavsatyadev.cashbackpicker.resources.settings_quick_access_body
import io.github.raghavsatyadev.cashbackpicker.resources.surface_add_tile
import io.github.raghavsatyadev.cashbackpicker.resources.surface_add_tile_body
import io.github.raghavsatyadev.cashbackpicker.resources.surface_add_tile_old
import io.github.raghavsatyadev.cashbackpicker.resources.surface_add_tile_old_body
import io.github.raghavsatyadev.cashbackpicker.resources.surface_add_widget
import io.github.raghavsatyadev.cashbackpicker.resources.surface_add_widget_body
import io.github.raghavsatyadev.cashbackpicker.resources.surface_add_widget_old
import io.github.raghavsatyadev.cashbackpicker.resources.surface_add_widget_old_body
import io.github.raghavsatyadev.cashbackpicker.resources.surface_shortcuts_hint
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Hands [content] the "Quick access" rows: add the tile, pin the widget, and a shortcuts tip. */
@Composable
fun SurfaceSettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  val access = LocalSurfaceAccess.current
  val store = koinInject<SettingsStore>()
  val haptics = rememberAppHaptics()
  val tile = access.canRequestTile()
  val widget = access.canPinWidget()
  val tileTitle = stringResource(if (tile) Res.string.surface_add_tile else Res.string.surface_add_tile_old)
  val tileBody = stringResource(if (tile) Res.string.surface_add_tile_body else Res.string.surface_add_tile_old_body)
  val widgetTitle = stringResource(if (widget) Res.string.surface_add_widget else Res.string.surface_add_widget_old)
  val widgetBody = stringResource(if (widget) Res.string.surface_add_widget_body else Res.string.surface_add_widget_old_body)
  val header = stringResource(Res.string.settings_quick_access)
  val body = stringResource(Res.string.settings_quick_access_body)
  val hint = stringResource(Res.string.surface_shortcuts_hint)
  val addLabel = stringResource(Res.string.settings_action_add)
  content {
    item(key = "cat-quick-access") {
      SettingsCategoryCard(title = header, subtitle = body) {
        LinkRow(
          title = tileTitle,
          body = tileBody,
          actionLabel = if (tile) addLabel else null,
          actionEnabled = tile,
        ) {
          if (tile) {
            haptics.tick()
            // Asking from Settings counts as the one-time prompt too.
            store.update { it.copy(tilePrompted = true) }
            access.requestAddTile {}
          }
        }
        LinkRow(
          title = widgetTitle,
          body = widgetBody,
          actionLabel = if (widget) addLabel else null,
          actionEnabled = widget,
        ) {
          if (widget) {
            haptics.tick()
            access.pinWidget()
          }
        }
        Text(
          hint,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }
  }
}
