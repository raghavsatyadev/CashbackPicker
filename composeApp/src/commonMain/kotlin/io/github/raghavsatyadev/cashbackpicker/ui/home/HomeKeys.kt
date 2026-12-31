package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.ui.components.iconRes
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyIcon
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energy
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.energy.pressScale
import io.github.raghavsatyadev.cashbackpicker.ui.energy.rememberGlidingHue
import io.github.raghavsatyadev.cashbackpicker.ui.energy.rememberPress
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Frequent everyday spend categories surfaced directly on Home for 1-tap best-card checks. */
internal val HOME_QUICK_CATEGORIES =
  listOf(
    Category.DINING,
    Category.GROCERY,
    Category.SHOPPING,
    Category.FUEL,
    Category.TRAVEL,
    Category.UTILITIES,
  )

private val DiscSize = 54.dp

/**
 * The kinds of spend: one row of round keys with their names underneath. A single body of light sits
 * on the chosen one and slides to the next, turning into its hue on the way, like the tab bar's pill.
 */
@Composable
internal fun HomeCategoryKeys(
  selected: Category,
  onSelect: (Category) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberAppHaptics()
  val scheme = MaterialTheme.colorScheme
  val at = HOME_QUICK_CATEGORIES.indexOf(selected)
  val target = at.coerceAtLeast(0).toFloat()
  val lead = animateFloatAsState(target, AppMotion.spatial(fast = true), label = "category-lead")
  val follow = animateFloatAsState(target, AppMotion.spatial(), label = "category-follow")
  val hue = rememberGlidingHue(selected.energy())
  Row(
    modifier
      .fillMaxWidth()
      .widthIn(max = 560.dp)
      .drawBehind {
        discs(scheme.surfaceContainerLow, scheme.outlineVariant.copy(alpha = 0.55f))
        if (at >= 0) discLight(lead.value, follow.value, hue().fill())
      }
      .selectableGroup()
  ) {
    HOME_QUICK_CATEGORIES.forEach { category ->
      CategoryKey(
        category,
        on = category == selected,
        onClick = {
          haptics.tick()
          onSelect(category)
        },
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun CategoryKey(category: Category, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val scheme = MaterialTheme.colorScheme
  val press = remember { MutableInteractionSource() }
  val ink by
    animateColorAsState(if (on) scheme.onSurface else scheme.onSurfaceVariant, AppMotion.effects(fast = true), label = "category-ink")
  Column(
    modifier.selectable(on, interactionSource = press, indication = null, role = Role.Tab, onClick = onClick),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(Modifier.size(DiscSize).pressScale(rememberPress(press), 0.1f), contentAlignment = Alignment.Center) {
      EnergyIcon(painterResource(category.iconRes()), category.energy(), on, pool = false)
    }
    val style = MaterialTheme.typography.labelMedium
    BasicText(
      stringResource(category.label()).replaceFirstChar { it.uppercase() },
      style =
        style.copy(
          color = ink,
          fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
          textAlign = TextAlign.Center,
          letterSpacing = 0.sp,
        ),
      maxLines = 1,
      softWrap = false,
      // Long names and large text shrink to their column instead of being cut.
      autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
      modifier = Modifier.padding(horizontal = 1.dp),
    )
  }
}

/** The middle of key [at], which may lie between two keys. */
private fun DrawScope.discCenter(at: Float): Float {
  val n = HOME_QUICK_CATEGORIES.size
  val x = (at + 0.5f) * size.width / n
  return if (layoutDirection == LayoutDirection.Rtl) size.width - x else x
}

private fun DrawScope.discs(glass: Color, edge: Color) {
  val r = DiscSize.toPx() / 2f
  val line = 1.dp.toPx()
  repeat(HOME_QUICK_CATEGORIES.size) { i ->
    val c = Offset(discCenter(i.toFloat()), r)
    drawCircle(glass, r, c)
    drawCircle(edge, r - line / 2f, c, style = Stroke(line))
  }
}

/** One edge leads and the other catches up, so the light stretches as it moves. */
private fun DrawScope.discLight(lead: Float, follow: Float, fill: List<Color>) {
  val d = DiscSize.toPx()
  val left = minOf(discCenter(lead), discCenter(follow)) - d / 2f
  val right = maxOf(discCenter(lead), discCenter(follow)) + d / 2f
  drawRoundRect(
    Brush.linearGradient(fill, Offset(left, 0f), Offset(right, d)),
    Offset(left, 0f),
    Size(right - left, d),
    CornerRadius(d / 2f),
  )
}

@Composable
private fun HomeKeysSamples() {
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
    HomeCategoryKeys(Category.DINING, {})
    HomeCategoryKeys(Category.GROCERY, {})
  }
}

@Preview
@Composable
private fun HomeKeysLightPreview() {
  PreviewHost(dark = false) { HomeKeysSamples() }
}

@Preview
@Composable
private fun HomeKeysDarkPreview() {
  PreviewHost(dark = true) { HomeKeysSamples() }
}
