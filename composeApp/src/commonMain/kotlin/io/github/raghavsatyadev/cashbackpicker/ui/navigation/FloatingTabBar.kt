package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.appkit.energy.EnergyDockItem
import io.github.raghavsatyadev.appkit.energy.EnergyFloatingDock
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyVolumetricOrb
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.home_scan
import io.github.raghavsatyadev.cashbackpicker.resources.ic_qr_code_scanner_filled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Floating smoked-glass Spectral Dock for phone widths (< 600.dp), paired with [AdaptiveRail].
 * Uses AppKit's [EnergyFloatingDock] with a stretch-and-settle glowing pill and circular Scan QR orb.
 */
@Composable
fun FloatingTabBar(
  selected: RailTab,
  onSelect: (RailTab) -> Unit,
  modifier: Modifier = Modifier,
  onScan: () -> Unit = {},
) {
  val items =
    BarTabs.map { tab ->
      EnergyDockItem(
        label = stringResource(tab.label),
        hue = tab.hue,
        icon = { isSelected -> tab.TabIcon(isSelected) },
      )
    }
  val selectedIndex = BarTabs.indexOf(selected).coerceAtLeast(0)
  Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    EnergyFloatingDock(
      items = items,
      selectedIndex = selectedIndex,
      onSelect = { idx -> onSelect(BarTabs[idx]) },
      trailingOrb = { FloatingScanFab(onScan) },
    )
  }
}

private val BarTabs = listOf(RailTab.HOME, RailTab.WALLET, RailTab.HISTORY, RailTab.INSIGHTS)

/** The scan button beside the spectral dock or compact navigation rail: a living volumetric energy orb. */
@Composable
internal fun FloatingScanFab(onClick: () -> Unit, size: Dp = 58.dp) {
  val label = stringResource(Res.string.home_scan)
  val haptics = rememberAppHaptics()
  EnergyVolumetricOrb(
    onClick = {
      haptics.tick()
      onClick()
    },
    active = true,
    hue = EnergyHue.Emerald,
    size = size,
    modifier = Modifier.semantics { contentDescription = label },
  ) {
    Icon(
      painterResource(Res.drawable.ic_qr_code_scanner_filled),
      contentDescription = null,
      modifier = Modifier.size(24.dp),
    )
  }
}

/** Space the floating spectral dock covers above the navigation bar. */
val TabBarInset: Dp = 84.dp

/** Extra bottom list padding for screens under the floating bar; 0 where no bar is shown. */
val LocalTabBarInset = staticCompositionLocalOf { 0.dp }

@Preview(showBackground = true, widthDp = 412)
@Composable
private fun FloatingTabBarLightPreview() {
  PreviewHost(dark = false) { FloatingTabBar(RailTab.HOME, onSelect = {}) }
}

@Preview(showBackground = true, widthDp = 412)
@Composable
private fun FloatingTabBarDarkPreview() {
  PreviewHost(dark = true) { FloatingTabBar(RailTab.HISTORY, onSelect = {}) }
}
