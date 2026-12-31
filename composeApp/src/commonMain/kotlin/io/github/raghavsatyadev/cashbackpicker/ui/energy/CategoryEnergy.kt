package io.github.raghavsatyadev.cashbackpicker.ui.energy

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyMotionSpecs
import io.github.raghavsatyadev.appkit.energy.OnEnergy
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.cashbackpicker.merchant.Category

/** The same hue for the same kind of spend everywhere: keys, best card, charts. */
fun Category.energy(): EnergyHue =
  when (this) {
    Category.DINING -> EnergyHue.Coral
    Category.GROCERY -> EnergyHue.Emerald
    Category.SHOPPING -> EnergyHue.Violet
    Category.FUEL -> EnergyHue.Amber
    Category.TRAVEL -> EnergyHue.Cobalt
    Category.UTILITIES -> EnergyHue.Aqua
    else -> categoryFallbackHues[ordinal % categoryFallbackHues.size]
  }

private val categoryFallbackHues =
  listOf(EnergyHue.Violet, EnergyHue.Cobalt, EnergyHue.Aqua, EnergyHue.Amber, EnergyHue.Coral)

/**
 * Compact variant of AppKit's [io.github.raghavsatyadev.appkit.energy.EnergyIcon] that optionally
 * omits the radial light pool (used inside small round category keys).
 */
@Composable
fun EnergyIcon(
  painter: Painter,
  hue: EnergyHue,
  onKey: Boolean,
  modifier: Modifier = Modifier,
  size: Dp = 24.dp,
  pool: Boolean = true,
) {
  if (pool) {
    io.github.raghavsatyadev.appkit.energy.EnergyIcon(painter, hue, onKey, modifier, size)
    return
  }
  val dark = isDarkEnergy
  val level = animateFloatAsState(if (onKey) 0f else 1f, EnergyMotionSpecs.effects(), label = "icon-level")
  val colors = if (dark) listOf(hue.core, hue.high) else listOf(hue.core, hue.ink)
  Box(
    modifier
      .size(size)
      .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
      .drawWithContent {
        drawContent()
        drawRect(OnEnergy, blendMode = BlendMode.SrcIn)
        drawRect(Brush.linearGradient(colors), alpha = level.value, blendMode = BlendMode.SrcAtop)
      }
  ) {
    Icon(painter, null, Modifier.size(size))
  }
}
