package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarScrollBehavior
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.home_scan
import io.github.raghavsatyadev.cashbackpicker.resources.ic_qr_code_scanner_filled
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyHue
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyKey
import io.github.raghavsatyadev.cashbackpicker.ui.energy.OnEnergy
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energy
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Floating tab bar for phone widths (< 600.dp), paired with [AdaptiveRail]. One energy pill
 * sits under the active tab and slides to the next one.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingTabBar(
  selected: RailTab,
  onSelect: (RailTab) -> Unit,
  modifier: Modifier = Modifier,
  onScan: () -> Unit = {},
  scrollBehavior: FloatingToolbarScrollBehavior? = null,
) {
  // Floats over the page (no backdrop); tab screens pad their lists by [TabBarInset] so the last item clears it.
  // The insets sit on the toolbar, not the Box: the scroll behavior hides it by the distance to its
  // parent's bottom, so padding on the Box would leave the bar peeking above the navigation bar.
  Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    HorizontalFloatingToolbar(
      expanded = true,
      colors =
        FloatingToolbarDefaults.standardFloatingToolbarColors(
          toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
      scrollBehavior = scrollBehavior,
      expandedShadowElevation = 6.dp,
      floatingActionButton = { FloatingScanFab(onScan) },
      modifier = Modifier.navigationBarsPadding().padding(bottom = TabBarBottomGap).selectableGroup(),
    ) {
      val at = BarTabs.indexOf(selected).coerceAtLeast(0).toFloat()
      val lead = animateFloatAsState(at, AppMotion.spatial(fast = true), label = "tab-lead")
      val follow = animateFloatAsState(at, AppMotion.spatial(), label = "tab-follow")
      val fill = EnergyHue.Emerald.fill()
      Row(Modifier.drawBehind { tabPill(lead.value, follow.value, fill) }) {
        BarTabs.forEach { tab -> FloatingTab(tab, selected == tab, onClick = { onSelect(tab) }) }
      }
    }
  }
}

private val BarTabs = listOf(RailTab.HOME, RailTab.WALLET, RailTab.HISTORY, RailTab.INSIGHTS)

/** One pill under the active tab. One edge leads and the other catches up, so it stretches as it moves. */
private fun DrawScope.tabPill(lead: Float, follow: Float, fill: List<Color>) {
  val step = size.width / BarTabs.size
  val rtl = layoutDirection == LayoutDirection.Rtl
  fun x(at: Float) = (if (rtl) BarTabs.size - 1 - at else at) * step
  val left = minOf(x(lead), x(follow))
  val right = maxOf(x(lead), x(follow)) + step
  drawRoundRect(
    Brush.linearGradient(fill, Offset(left, 0f), Offset(right, size.height)),
    Offset(left, 0f),
    Size(right - left, size.height),
    CornerRadius(size.height / 2f),
  )
}

/** The scan button beside the tab pill: a round body of energy. */
@Composable
private fun FloatingScanFab(onClick: () -> Unit) {
  val label = stringResource(Res.string.home_scan)
  val haptics = rememberAppHaptics()
  EnergyKey(
    onClick = {
      haptics.tick()
      onClick()
    },
    on = true,
    modifier = Modifier.size(56.dp).semantics { contentDescription = label },
  ) {
    Icon(painterResource(Res.drawable.ic_qr_code_scanner_filled), contentDescription = null, modifier = Modifier.size(24.dp))
  }
}

private val TabBarBottomGap = 12.dp

/** Space the floating bar covers above the navigation bar: toolbar height, its gap, and breathing room. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val TabBarInset: Dp = FloatingToolbarDefaults.ContainerSize + TabBarBottomGap + 8.dp

/** Extra bottom list padding for screens under the floating bar; 0 where no bar is shown. */
val LocalTabBarInset = staticCompositionLocalOf { 0.dp }

@Composable
private fun FloatingTab(tab: RailTab, selected: Boolean, onClick: () -> Unit) {
  val label = stringResource(tab.label)
  val colors = MaterialTheme.colorScheme
  val fastEffects = AppMotion.effects<Color>(fast = true)
  val content by animateColorAsState(
    if (selected) OnEnergy else colors.onSurfaceVariant,
    fastEffects,
    label = "tab-fg",
  )
  val iconScale by animateFloatAsState(
    if (selected) 1.08f else 1f,
    AppMotion.spatial(fast = true),
    label = "tab-icon-scale",
  )
  CompositionLocalProvider(LocalContentColor provides content) {
    IconTooltip(label) {
      Box(
        Modifier.defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
          .clip(CircleShape)
          .selectable(selected = selected, onClick = onClick, role = Role.Tab, indication = ripple(), interactionSource = null)
          .semantics { contentDescription = label }
          .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          Modifier.graphicsLayer {
            scaleX = iconScale
            scaleY = iconScale
          }
        ) {
          tab.TabIcon(selected)
        }
      }
    }
  }
}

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
