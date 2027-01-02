package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyDockItem
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyNavRail
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.history_title
import io.github.raghavsatyadev.cashbackpicker.resources.home_scan
import io.github.raghavsatyadev.cashbackpicker.resources.home_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.ic_home
import io.github.raghavsatyadev.cashbackpicker.resources.ic_home_outline
import io.github.raghavsatyadev.cashbackpicker.resources.ic_payments
import io.github.raghavsatyadev.cashbackpicker.resources.ic_payments_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_qr_code_scanner_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_settings_outline
import io.github.raghavsatyadev.cashbackpicker.resources.ic_settings_rounded_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_trending_up
import io.github.raghavsatyadev.cashbackpicker.resources.insights_title
import io.github.raghavsatyadev.cashbackpicker.resources.nav_home
import io.github.raghavsatyadev.cashbackpicker.resources.rounded_history_24
import io.github.raghavsatyadev.cashbackpicker.resources.settings_title
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The five top-level destinations. Each tab lights the dock/rail in its own energy hue. */
enum class RailTab(
  val route: AppRoute,
  val icon: DrawableResource,
  val selectedIcon: DrawableResource,
  val label: StringResource,
  val hue: EnergyHue,
) {
  HOME(HomeRoute, Res.drawable.ic_home_outline, Res.drawable.ic_home, Res.string.nav_home, EnergyHue.Emerald),
  WALLET(WalletRoute, Res.drawable.ic_payments, Res.drawable.ic_payments_filled, Res.string.home_wallet, EnergyHue.Cobalt),
  HISTORY(HistoryRoute, Res.drawable.rounded_history_24, Res.drawable.rounded_history_24, Res.string.history_title, EnergyHue.Violet),
  INSIGHTS(InsightsRoute, Res.drawable.ic_trending_up, Res.drawable.ic_trending_up, Res.string.insights_title, EnergyHue.Gold),
  SETTINGS(SettingsRoute, Res.drawable.ic_settings_outline, Res.drawable.ic_settings_rounded_filled, Res.string.settings_title, EnergyHue.Emerald);

  @Composable
  fun TabIcon(selected: Boolean) {
    Icon(painterResource(if (selected) selectedIcon else icon), contentDescription = null)
  }

  companion object {
    /** Direct tab match for [destination], or null when on a shared sub-route (e.g. CardDetail). */
    fun directOf(destination: NavDestination?): RailTab? {
      if (destination == null) return null
      return when {
        destination.hasRoute<HomeRoute>() ||
          destination.hasRoute<LookupRoute>() ||
          destination.hasRoute<RecommendRoute>() -> HOME
        destination.hasRoute<WalletRoute>() -> WALLET
        destination.hasRoute<HistoryRoute>() -> HISTORY
        destination.hasRoute<InsightsRoute>() || destination.hasRoute<WhatIfRoute>() -> INSIGHTS
        destination.hasRoute<SettingsRoute>() || destination.hasRoute<StatementPasswordsRoute>() -> SETTINGS
        else -> null
      }
    }
  }
}

/**
 * Smoked-glass AI-era rail (`width >= 600.dp`); [expanded] puts labels beside icons on wide
 * windows (`>= 1200.dp`), and [onScan] keeps primary `"Scan QR"` accessible when [FloatingTabBar] hides.
 */
@Composable
fun AdaptiveRail(
  selected: RailTab,
  expanded: Boolean,
  onSelect: (RailTab) -> Unit,
  modifier: Modifier = Modifier,
  onScan: (() -> Unit)? = null,
) {
  val items =
    RailTab.entries.map { tab ->
      EnergyDockItem(
        label = stringResource(tab.label),
        hue = tab.hue,
        icon = { isSelected -> tab.TabIcon(isSelected) },
      )
    }
  val selectedIndex = RailTab.entries.indexOf(selected).coerceAtLeast(0)
  if (onScan == null) {
    EnergyNavRail(
      items = items,
      selectedIndex = selectedIndex,
      onSelect = { idx -> onSelect(RailTab.entries[idx]) },
      expanded = expanded,
      modifier = modifier,
    )
    return
  }

  val dark = isDarkEnergy
  val railBg = if (dark) Color(0xFF07090F) else Color(0xFFFAFAFC)
  val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
  val haptics = rememberAppHaptics()
  Column(modifier = modifier.fillMaxHeight()) {
    EnergyNavRail(
      items = items,
      selectedIndex = selectedIndex,
      onSelect = { idx -> onSelect(RailTab.entries[idx]) },
      expanded = expanded,
      modifier = Modifier.weight(1f).consumeWindowInsets(WindowInsets.navigationBars),
    )
    Box(
      modifier =
        Modifier.background(railBg)
          .drawBehind {
            val stroke = 1.dp.toPx()
            val x =
              if (layoutDirection == LayoutDirection.Rtl) stroke / 2f else size.width - stroke / 2f
            drawLine(dividerColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
          }
          .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
          .width(if (expanded) 220.dp else 80.dp)
          .navigationBarsPadding()
          .padding(horizontal = 12.dp, vertical = 12.dp),
      contentAlignment = Alignment.Center,
    ) {
      if (expanded) {
        EnergyButton(
          onClick = {
            haptics.tick()
            onScan()
          },
          hue = EnergyHue.Emerald,
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
          Icon(
            painterResource(Res.drawable.ic_qr_code_scanner_filled),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(stringResource(Res.string.home_scan))
        }
      } else {
        FloatingScanFab(onClick = onScan, size = 52.dp)
      }
    }
  }
}

@Preview(showBackground = true, widthDp = 120, heightDp = 560)
@Composable
private fun AdaptiveRailLightPreview() {
  PreviewHost(dark = false) {
    Surface { Row { AdaptiveRail(RailTab.WALLET, expanded = false, onSelect = {}, onScan = {}) } }
  }
}

@Preview(showBackground = true, widthDp = 260, heightDp = 560)
@Composable
private fun AdaptiveRailDarkExpandedPreview() {
  PreviewHost(dark = true) {
    Surface { Row { AdaptiveRail(RailTab.INSIGHTS, expanded = true, onSelect = {}, onScan = {}) } }
  }
}
