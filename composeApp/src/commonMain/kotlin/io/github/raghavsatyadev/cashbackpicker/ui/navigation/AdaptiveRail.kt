package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation3.runtime.NavKey
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.history_title
import io.github.raghavsatyadev.cashbackpicker.resources.home_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.ic_home
import io.github.raghavsatyadev.cashbackpicker.resources.ic_home_outline
import io.github.raghavsatyadev.cashbackpicker.resources.ic_payments
import io.github.raghavsatyadev.cashbackpicker.resources.ic_payments_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_settings_outline
import io.github.raghavsatyadev.cashbackpicker.resources.ic_settings_rounded_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_trending_up
import io.github.raghavsatyadev.cashbackpicker.resources.insights_title
import io.github.raghavsatyadev.cashbackpicker.resources.nav_home
import io.github.raghavsatyadev.cashbackpicker.resources.rounded_history_24
import io.github.raghavsatyadev.cashbackpicker.resources.settings_title
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The five places the rail jumps between. Each sits straight on top of Home.
 * M3 Expressive nav items show an outlined [icon] and switch to the filled [selectedIcon] when active
 * (history and trending_up have no filled Material Symbol, so they keep one).
 */
enum class RailTab(
  val route: NavKey,
  val icon: DrawableResource,
  val selectedIcon: DrawableResource,
  val label: StringResource,
) {
  HOME(HomeRoute, Res.drawable.ic_home_outline, Res.drawable.ic_home, Res.string.nav_home),
  WALLET(WalletRoute, Res.drawable.ic_payments, Res.drawable.ic_payments_filled, Res.string.home_wallet),
  HISTORY(HistoryRoute, Res.drawable.rounded_history_24, Res.drawable.rounded_history_24, Res.string.history_title),
  INSIGHTS(InsightsRoute, Res.drawable.ic_trending_up, Res.drawable.ic_trending_up, Res.string.insights_title),
  SETTINGS(SettingsRoute, Res.drawable.ic_settings_outline, Res.drawable.ic_settings_rounded_filled, Res.string.settings_title);

  @Composable
  fun TabIcon(selected: Boolean) {
    Icon(painterResource(if (selected) selectedIcon else icon), contentDescription = null)
  }

  companion object {
    /** The tab a stack belongs to: the first tab root above Home (What-if → Insights, a card → Wallet). */
    fun of(stack: List<NavKey>): RailTab =
      stack.firstNotNullOfOrNull { key -> entries.firstOrNull { it != HOME && it.route == key } } ?: HOME
  }
}

/** Stateless rail; [expanded] puts labels beside the icons on very wide windows. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AdaptiveRail(selected: RailTab, expanded: Boolean, onSelect: (RailTab) -> Unit, modifier: Modifier = Modifier) {
  val state = rememberWideNavigationRailState(if (expanded) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed)
  // Animates between the label-under and label-beside layouts when the window is resized.
  LaunchedEffect(expanded) { if (expanded) state.expand() else state.collapse() }
  WideNavigationRail(modifier = modifier.fillMaxHeight(), state = state) {
    RailTab.entries.forEach { tab ->
      val isSelected = tab == selected
      val iconScale by animateFloatAsState(
        if (isSelected) 1.06f else 1f,
        AppMotion.spatial(fast = true),
        label = "rail-icon-scale",
      )
      WideNavigationRailItem(
        selected = isSelected,
        onClick = { onSelect(tab) },
        icon = {
          Box(
            Modifier.graphicsLayer {
              scaleX = iconScale
              scaleY = iconScale
            }
          ) {
            tab.TabIcon(selected = isSelected)
          }
        },
        label = {
          Text(
            stringResource(tab.label),
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
          )
        },
        railExpanded = expanded,
      )
    }
  }
}

@Preview(showBackground = true, widthDp = 120, heightDp = 560)
@Composable
private fun AdaptiveRailLightPreview() {
  PreviewHost(dark = false) { Surface { Row { AdaptiveRail(RailTab.WALLET, expanded = false, onSelect = {}) } } }
}

@Preview(showBackground = true, widthDp = 260, heightDp = 560)
@Composable
private fun AdaptiveRailDarkExpandedPreview() {
  PreviewHost(dark = true) { Surface { Row { AdaptiveRail(RailTab.INSIGHTS, expanded = true, onSelect = {}) } } }
}
