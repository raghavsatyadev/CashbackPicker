package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Google AI-era "Energy" loader (inspired by design.google/library/google-ai-era-visual-identity):
 * a large 104 dp M3 Expressive morphing [LoadingIndicator] emitting a multi-layer volumetric bloom
 * (primary + tertiary hue-shift) over a calm bottom-edge ambient aurora wash.
 * Looks sharp even in short (<500 ms) loads and crossfades into real content with zero layout jump.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EnergyFlowLoader(modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  val animate = LocalAnimationsEnabled.current
  val phase =
    if (animate) {
      val transition = rememberInfiniteTransition(label = "energy-flow")
      val t by
        transition.animateFloat(
          initialValue = 0f,
          targetValue = (2.0 * PI).toFloat(),
          animationSpec = infiniteRepeatable(tween(2_400, easing = LinearEasing), RepeatMode.Restart),
          label = "energy-phase",
        )
      t
    } else {
      0.7f
    }
  val pulse = 0.92f + 0.08f * sin(phase)

  Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    // Full-viewport ambient aurora wash + volumetric bloom behind the morphing shape.
    Canvas(Modifier.fillMaxSize()) {
      // Calm bottom-edge aurora glow (Google AI-era ambient presence).
      val auroraCenter = Offset(size.width * (0.5f + 0.12f * cos(phase)), size.height * 1.04f)
      val auroraRadius = size.maxDimension * 0.56f
      drawCircle(
        brush =
          Brush.radialGradient(
            colorStops =
              arrayOf(
                0.00f to colors.primary.copy(alpha = 0.24f),
                0.45f to colors.tertiary.copy(alpha = 0.12f),
                1.00f to Color.Transparent,
              ),
            center = auroraCenter,
            radius = auroraRadius,
          ),
        radius = auroraRadius,
        center = auroraCenter,
      )

      // Multi-layer volumetric bloom radiating from the morphing energy core.
      val orbit = 20.dp.toPx()
      val core1 = Offset(center.x + cos(phase) * orbit, center.y + sin(phase) * orbit)
      val core2 = Offset(center.x - cos(phase) * orbit, center.y - sin(phase) * orbit)
      val outerR = 128.dp.toPx() * pulse
      val innerR = 76.dp.toPx() * pulse

      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(colors.primary.copy(alpha = 0.42f), Color.Transparent),
            center = core1,
            radius = outerR,
          ),
        radius = outerR,
        center = core1,
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(colors.tertiary.copy(alpha = 0.36f), Color.Transparent),
            center = core2,
            radius = outerR * 0.88f,
          ),
        radius = outerR * 0.88f,
        center = core2,
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(colors.primaryContainer.copy(alpha = 0.55f), Color.Transparent),
            center = center,
            radius = innerR,
          ),
        radius = innerR,
        center = center,
      )
    }

    // Hero 104 dp M3 Expressive morphing polygon (squircle -> clover -> burst).
    LoadingIndicator(
      modifier = Modifier.size(104.dp),
      color = colors.primary,
    )
  }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 640)
@Composable
private fun EnergyFlowLoaderLightPreview() {
  PreviewHost(dark = false) { EnergyFlowLoader() }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 640)
@Composable
private fun EnergyFlowLoaderDarkPreview() {
  PreviewHost(dark = true) { EnergyFlowLoader() }
}
