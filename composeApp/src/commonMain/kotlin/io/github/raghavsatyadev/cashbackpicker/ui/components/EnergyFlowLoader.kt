package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Google AI-era "Energy" loading surface: stripped-back translucent card containers with a
 * luminous flowing gradient edge, orbiting ambient glow, and central M3 Expressive morphing
 * [LoadingIndicator]. Designed to look sharp even in short (<500 ms) loads and crossfade into
 * real cards with zero layout jump.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EnergyFlowLoader(modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  val animate = LocalAnimationsEnabled.current
  val spinDegrees =
    if (animate) {
      val transition = rememberInfiniteTransition(label = "energy-flow")
      val deg by
        transition.animateFloat(
          initialValue = 0f,
          targetValue = 360f,
          animationSpec = infiniteRepeatable(tween(1_800, easing = LinearEasing), RepeatMode.Restart),
          label = "energy-spin",
        )
      deg
    } else {
      40f
    }
  val phase = (spinDegrees * PI / 180.0).toFloat()
  val heroShape = RoundedCornerShape(28.dp)

  Column(
    modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Primary luminous energy hero surface (mirrors card/summary proportions).
    Box(
      Modifier.fillMaxWidth().height(216.dp).clip(heroShape),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(Modifier.fillMaxSize()) {
        val strokePx = 3.dp.toPx()
        val outerCorner = 28.dp.toPx()
        val innerCorner = CornerRadius((outerCorner - strokePx).coerceAtLeast(0f))

        // Rotating sweep gradient fills the clipped rounded rect; the inner surface punches the 3dp luminous edge.
        rotate(degrees = spinDegrees, pivot = center) {
          drawCircle(
            brush =
              Brush.sweepGradient(
                colorStops =
                  arrayOf(
                    0.00f to colors.tertiary,
                    0.28f to colors.primary,
                    0.55f to colors.primary.copy(alpha = 0.18f),
                    0.82f to colors.tertiary.copy(alpha = 0.85f),
                    1.00f to colors.tertiary,
                  ),
                center = center,
              ),
            radius = size.maxDimension,
            center = center,
          )
        }

        // Stripped-back inner surface container.
        drawRoundRect(
          color = colors.surfaceContainerLow,
          topLeft = Offset(strokePx, strokePx),
          size = Size(size.width - strokePx * 2f, size.height - strokePx * 2f),
          cornerRadius = innerCorner,
        )

        // Two opposing luminous energy orbs gliding smoothly inside the surface.
        val r = size.maxDimension * 0.58f
        val orb1 = Offset(size.width * (0.5f + 0.34f * cos(phase)), size.height * (0.5f + 0.28f * sin(phase)))
        val orb2 = Offset(size.width * (0.5f - 0.34f * cos(phase)), size.height * (0.5f - 0.28f * sin(phase)))
        drawCircle(
          brush = Brush.radialGradient(listOf(colors.primary.copy(alpha = 0.28f), Color.Transparent), orb1, r),
          radius = r,
          center = orb1,
        )
        drawCircle(
          brush = Brush.radialGradient(listOf(colors.tertiary.copy(alpha = 0.30f), Color.Transparent), orb2, r * 0.88f),
          radius = r * 0.88f,
          center = orb2,
        )
      }
      LoadingIndicator(
        modifier = Modifier.size(60.dp),
        color = colors.primary,
      )
    }

    // Quiet secondary energy cards below so the viewport feels anchored with zero jump.
    repeat(2) { index ->
      val offsetPhase = phase + (index + 1) * 1.1f
      Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(22.dp))) {
        Canvas(Modifier.fillMaxSize()) {
          val corner = CornerRadius(22.dp.toPx(), 22.dp.toPx())
          drawRoundRect(color = colors.surfaceContainerLow, cornerRadius = corner)
          val waveX = size.width * (0.5f + 0.42f * cos(offsetPhase))
          val r = size.width * 0.55f
          drawCircle(
            brush =
              Brush.radialGradient(
                listOf(
                  (if (index == 0) colors.primary else colors.tertiary).copy(alpha = 0.16f),
                  Color.Transparent,
                ),
                Offset(waveX, size.height * 0.5f),
                r,
              ),
            radius = r,
            center = Offset(waveX, size.height * 0.5f),
          )
          val strokePx = 1.5.dp.toPx()
          drawRoundRect(
            color = colors.outlineVariant.copy(alpha = 0.35f),
            topLeft = Offset(strokePx / 2f, strokePx / 2f),
            size = Size(size.width - strokePx, size.height - strokePx),
            cornerRadius = corner,
            style = Stroke(width = strokePx),
          )
        }
      }
    }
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
