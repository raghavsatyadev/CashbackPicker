package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarScrollBehavior
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.home_scan
import io.github.raghavsatyadev.cashbackpicker.resources.ic_qr_code_scanner_filled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import io.github.raghavsatyadev.appkit.theme.ui.mutedOn
import io.github.raghavsatyadev.appkit.theme.ui.UiContrast

/**
 * M3 Expressive floating tab bar for phone widths (< 600.dp), paired with [AdaptiveRail].
 * A vibrant [HorizontalFloatingToolbar] pill: the active tab grows into a labelled pill,
 * the rest stay icon-only, all springing with the theme's expressive motion scheme.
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
      colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
      scrollBehavior = scrollBehavior,
      expandedShadowElevation = 6.dp,
      modifier = Modifier.navigationBarsPadding().padding(bottom = TabBarBottomGap).selectableGroup(),
    ) {
      FloatingTab(RailTab.HOME, selected == RailTab.HOME, onClick = { onSelect(RailTab.HOME) })
      FloatingTab(RailTab.WALLET, selected == RailTab.WALLET, onClick = { onSelect(RailTab.WALLET) })
      FloatingScanButton(onScan)
      FloatingTab(RailTab.HISTORY, selected == RailTab.HISTORY, onClick = { onSelect(RailTab.HISTORY) })
      FloatingTab(RailTab.INSIGHTS, selected == RailTab.INSIGHTS, onClick = { onSelect(RailTab.INSIGHTS) })
    }
  }
}

/** Center QR scanner action in the floating bottom bar, styled as a prominent squircle. */
@Composable
private fun FloatingScanButton(onClick: () -> Unit) {
  val label = stringResource(Res.string.home_scan)
  val colors = MaterialTheme.colorScheme
  val haptics = rememberAppHaptics()
  val shape = RoundedCornerShape(16.dp)
  Box(
    Modifier.padding(horizontal = 4.dp)
      .size(48.dp)
      .clip(shape)
      .background(colors.tertiary)
      .clickable(
        onClickLabel = label,
        role = Role.Button,
        indication = ripple(),
        interactionSource = null,
      ) {
        haptics.tick()
        onClick()
      }
      .semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painterResource(Res.drawable.ic_qr_code_scanner_filled),
      contentDescription = null,
      tint = colors.onTertiary,
      modifier = Modifier.size(24.dp),
    )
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
  val container by animateColorAsState(if (selected) colors.primary else Color.Transparent, fastEffects, label = "tab-bg")
  val content by animateColorAsState(
    if (selected) colors.onPrimary else colors.onPrimaryContainer.mutedOn(colors.primaryContainer, 0.78f, UiContrast),
    fastEffects,
    label = "tab-fg",
  )
  val iconScale by animateFloatAsState(
    if (selected) 1.08f else 1f,
    AppMotion.spatial(fast = true),
    label = "tab-icon-scale",
  )
  CompositionLocalProvider(LocalContentColor provides content) {
    Row(
      Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .clip(CircleShape)
        .background(container)
        .selectable(selected = selected, onClick = onClick, role = Role.Tab, indication = ripple(), interactionSource = null)
        .semantics { contentDescription = label }
        .padding(horizontal = 12.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Box(
        Modifier.graphicsLayer {
          scaleX = iconScale
          scaleY = iconScale
        }
      ) {
        tab.TabIcon(selected)
      }
      AnimatedVisibility(
        visible = selected,
        enter = expandHorizontally(AppMotion.spatial<IntSize>()) + fadeIn(AppMotion.effects<Float>()),
        exit = shrinkHorizontally(AppMotion.spatial<IntSize>()) + fadeOut(AppMotion.effects<Float>(fast = true)),
      ) {
        Text(
          label,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(start = 8.dp, end = 4.dp),
        )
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
