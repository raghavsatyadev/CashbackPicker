package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation3.runtime.NavKey
import io.github.raghavsatyadev.appkit.energy.EnergyDockItem
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyNavRail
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
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The five top-level destinations. Each tab lights the dock/rail in its own energy hue. */
enum class RailTab(
  val route: NavKey,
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
    /** The tab a stack belongs to: the first tab root above Home (What-if -> Insights, a card -> Wallet). */
    fun of(stack: List<NavKey>): RailTab =
      stack.firstNotNullOfOrNull { key -> entries.firstOrNull { it != HOME && it.route == key } } ?: HOME
  }
}

/** Smoked-glass AI-era rail; [expanded] puts labels beside the icons on wide windows. */
@Composable
fun AdaptiveRail(
  selected: RailTab,
  expanded: Boolean,
  onSelect: (RailTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val items =
    RailTab.entries.map { tab ->
      EnergyDockItem(
        label = stringResource(tab.label),
        hue = tab.hue,
        icon = { isSelected -> tab.TabIcon(isSelected) },
      )
    }
  EnergyNavRail(
    items = items,
    selectedIndex = RailTab.entries.indexOf(selected).coerceAtLeast(0),
    onSelect = { idx -> onSelect(RailTab.entries[idx]) },
    expanded = expanded,
    modifier = modifier,
  )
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
