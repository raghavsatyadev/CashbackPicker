package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.EcosystemApps
import io.github.raghavsatyadev.appkit.components.RelatedAppsSection
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeSwitchRow
import io.github.raghavsatyadev.cashbackpicker.data.AppSettings
import io.github.raghavsatyadev.cashbackpicker.platform.LocalAppUpdates
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_chevron_right
import io.github.raghavsatyadev.cashbackpicker.resources.settings_edit_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.settings_haptics
import io.github.raghavsatyadev.cashbackpicker.resources.settings_haptics_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_look
import io.github.raghavsatyadev.cashbackpicker.resources.settings_privacy
import io.github.raghavsatyadev.cashbackpicker.resources.settings_privacy_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_redo_setup
import io.github.raghavsatyadev.cashbackpicker.resources.settings_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.settings_wallpaper
import io.github.raghavsatyadev.cashbackpicker.resources.settings_wallpaper_body
import io.github.raghavsatyadev.cashbackpicker.resources.theme_dark
import io.github.raghavsatyadev.cashbackpicker.resources.theme_dark_title
import io.github.raghavsatyadev.cashbackpicker.resources.theme_light
import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyScaffold
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energyTopBarColors
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.LocalTabBarInset
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.wallpaperColorsSupported
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * App settings. Later phases add their own sections through [extra] (tracking, reminders, backup),
 * so this file stays small.
 */
@Composable
fun SettingsScreen(
  viewModel: SettingsViewModel,
  onBack: () -> Unit,
  onEditWallet: () -> Unit,
  onRedoSetup: () -> Unit,
  extra: LazyListScope.() -> Unit = {},
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  SettingsContent(state, viewModel::onEvent, onBack, onEditWallet, onRedoSetup, extra)
}

@Composable
fun SettingsContent(
  state: AppSettings,
  onEvent: (SettingsEvent) -> Unit,
  onBack: () -> Unit,
  onEditWallet: () -> Unit,
  onRedoSetup: () -> Unit = {},
  extra: LazyListScope.() -> Unit = {},
) {
  val haptics = rememberAppHaptics()
  EnergyScaffold(
    topBar = {
      TopAppBar(
        colors = energyTopBarColors(),
        title = { Text(stringResource(Res.string.settings_title)) },
        navigationIcon = { BackArrow(onBack) },
      )
    }
  ) { padding ->
    LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding() + 6.dp, bottom = padding.calculateBottomPadding() + 32.dp + LocalTabBarInset.current)) {
      item(key = "cat-look") {
        SettingsCategoryCard(title = stringResource(Res.string.settings_look)) {
          ExpressiveThemeSwitchRow(
            mode = state.themeMode,
            onModeChange = { onEvent(SettingsEvent.Theme(it)) },
            title = stringResource(Res.string.theme_dark_title),
            lightLabel = stringResource(Res.string.theme_light),
            darkLabel = stringResource(Res.string.theme_dark),
          )
          if (wallpaperColorsSupported) {
            SwitchRow(
              stringResource(Res.string.settings_wallpaper),
              stringResource(Res.string.settings_wallpaper_body),
              state.useWallpaperColours,
            ) {
              haptics.tick()
              onEvent(SettingsEvent.Wallpaper(it))
            }
          }
          SwitchRow(
            stringResource(Res.string.settings_haptics),
            stringResource(Res.string.settings_haptics_body),
            state.hapticsOn,
          ) {
            onEvent(SettingsEvent.Haptics(it))
          }
        }
      }
      item(key = "cat-wallet") {
        SettingsCategoryCard(title = stringResource(Res.string.settings_wallet)) {
          LinkRow(stringResource(Res.string.settings_edit_wallet), onClick = onEditWallet)
          LinkRow(stringResource(Res.string.settings_redo_setup), onClick = onRedoSetup)
        }
      }
      extra()
      item(key = "cat-privacy") {
        SettingsCategoryCard(
          title = stringResource(Res.string.settings_privacy),
          subtitle = stringResource(Res.string.settings_privacy_body),
        ) {}
      }
      item(key = "cat-related-apps") {
        val showReleaseDeck = LocalAppUpdates.current.isEnabled
        RelatedAppsSection(
          apps =
            listOfNotNull(
              EcosystemApps.WardenPlus,
              EcosystemApps.ReleaseDeck.takeIf { showReleaseDeck },
            ),
        )
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun SettingsLightPreview() {
  PreviewHost(dark = false) {
    SettingsContent(
      state = PreviewFixtures.sampleSettings,
      onEvent = {},
      onBack = {},
      onEditWallet = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun SettingsDarkPreview() {
  PreviewHost(dark = true) {
    SettingsContent(
      state = PreviewFixtures.sampleSettings,
      onEvent = {},
      onBack = {},
      onEditWallet = {},
    )
  }
}

@Composable
fun SettingsCategoryCard(
  title: String,
  subtitle: String? = null,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  GlassPanel(
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
  ) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
      Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
      )
      if (subtitle != null) {
        Text(
          subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
      }
      content()
    }
  }
}

@Composable
fun Header(text: String) {
  Text(
    text,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
  )
}

@Composable
fun SwitchRow(title: String, body: String, checked: Boolean, error: Boolean = false, onChange: (Boolean) -> Unit) {
  val color = if (error) MaterialTheme.colorScheme.error else Color.Unspecified
  ListItem(
    headlineContent = { Text(title, color = color) },
    supportingContent = { Text(body, color = color) },
    // One TalkBack node for the row: the row toggles, the Switch only draws.
    trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
  )
}

@Composable
fun LinkRow(
  title: String,
  body: String? = null,
  actionLabel: String? = null,
  actionEnabled: Boolean = true,
  onClick: () -> Unit,
) {
  ListItem(
    headlineContent = { Text(title) },
    supportingContent = body?.let { { Text(it) } },
    trailingContent = {
      if (actionLabel != null) {
        FilledTonalButton(
          onClick = onClick,
          enabled = actionEnabled,
          shapes = ButtonDefaults.shapes(),
        ) {
          Text(actionLabel)
        }
      } else {
        Icon(
          painterResource(Res.drawable.ic_chevron_right),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = if (actionLabel == null) Modifier.clickable(onClick = onClick) else Modifier,
  )
}
