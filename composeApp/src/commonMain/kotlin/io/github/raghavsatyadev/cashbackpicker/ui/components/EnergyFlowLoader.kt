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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bold kinetic energy-ribbon loader (no Material spinner, no skeleton boxes):
 * multi-pass glowing sinusoidal plasma ribbons with a white-hot core filament, traveling light
 * nodes, and a bottom-edge ambient aurora wash in the theme's primary + tertiary seed hues.
 */
@Composable
fun EnergyFlowLoader(modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  val animate = LocalAnimationsEnabled.current
  val progress =
    if (animate) {
      val transition = rememberInfiniteTransition(label = "energy-ribbon")
      val t by
        transition.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec = infiniteRepeatable(tween(1_600, easing = LinearEasing), RepeatMode.Restart),
          label = "energy-t",
        )
      t
    } else {
      0.35f
    }
  val phase = (progress * 2.0 * PI).toFloat()

  Box(modifier.fillMaxSize()) {
    Canvas(Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      if (w <= 0f || h <= 0f) return@Canvas
      val cy = h * 0.46f

      // 1. Deep bottom-edge ambient aurora wash.
      val auroraX = w * (0.5f + 0.18f * cos(phase))
      drawCircle(
        brush =
          Brush.radialGradient(
            colorStops =
              arrayOf(
                0.00f to colors.primary.copy(alpha = 0.30f),
                0.42f to colors.tertiary.copy(alpha = 0.16f),
                1.00f to Color.Transparent,
              ),
            center = Offset(auroraX, h * 1.02f),
            radius = size.maxDimension * 0.62f,
          ),
        radius = size.maxDimension * 0.62f,
        center = Offset(auroraX, h * 1.02f),
      )

      // Helper to build a smooth horizontal wave path across the viewport.
      fun wavePath(
        amp: Float,
        freq: Float,
        phaseShift: Float,
        yOffset: Float = 0f,
      ): Path {
        val steps = 56
        val path = Path()
        for (i in 0..steps) {
          val u = i.toFloat() / steps
          val x = u * w
          // Taper slightly at extreme left/right edges so the energy swells in the center.
          val envelope = sin(u * PI).toFloat().coerceAtLeast(0.18f)
          val y =
            cy +
              yOffset +
              sin(u * freq * 2f * PI.toFloat() - phase + phaseShift) * amp * envelope
          if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        return path
      }

      // Sliding luminous gradient across the ribbons.
      val shift = w * progress
      val ribbonBrush =
        Brush.horizontalGradient(
          colorStops =
            arrayOf(
              0.00f to colors.primary.copy(alpha = 0.15f),
              0.22f to colors.primary,
              0.50f to colors.tertiary,
              0.78f to colors.primary,
              1.00f to colors.tertiary.copy(alpha = 0.15f),
            ),
          startX = -w * 0.3f + shift * 0.6f,
          endX = w * 1.3f + shift * 0.6f,
        )
      val secondaryBrush =
        Brush.horizontalGradient(
          colorStops =
            arrayOf(
              0.00f to colors.tertiary.copy(alpha = 0.10f),
              0.35f to colors.tertiary,
              0.68f to colors.primary,
              1.00f to colors.primary.copy(alpha = 0.10f),
            ),
          startX = w * 0.2f - shift * 0.4f,
          endX = w * 1.4f - shift * 0.4f,
        )

      val primaryWave = wavePath(amp = 34.dp.toPx(), freq = 1.4f, phaseShift = 0f)
      val counterWave = wavePath(amp = 26.dp.toPx(), freq = 1.8f, phaseShift = 2.1f, yOffset = 8.dp.toPx())

      // 2. Wide volumetric outer plasma glow.
      drawPath(
        path = primaryWave,
        brush = ribbonBrush,
        alpha = 0.26f,
        style = Stroke(width = 38.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
      drawPath(
        path = counterWave,
        brush = secondaryBrush,
        alpha = 0.22f,
        style = Stroke(width = 28.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )

      // 3. Vivid mid-beam chromatic ribbons.
      drawPath(
        path = counterWave,
        brush = secondaryBrush,
        alpha = 0.72f,
        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
      drawPath(
        path = primaryWave,
        brush = ribbonBrush,
        alpha = 0.92f,
        style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )

      // 4. White-hot kinetic core filament along the main ribbon.
      drawPath(
        path = primaryWave,
        brush =
          Brush.horizontalGradient(
            colorStops =
              arrayOf(
                0.00f to Color.Transparent,
                0.20f to Color.White.copy(alpha = 0.85f),
                0.50f to Color.White,
                0.80f to Color.White.copy(alpha = 0.85f),
                1.00f to Color.Transparent,
              ),
          ),
        alpha = 0.92f,
        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )

      // 5. Two traveling energy flares surfing the primary wave.
      for (sparkIdx in 0..1) {
        val u = ((progress + sparkIdx * 0.5f) % 1f)
        val sx = u * w
        val env = sin(u * PI).toFloat().coerceAtLeast(0.18f)
        val sy = cy + sin(u * 1.4f * 2f * PI.toFloat() - phase) * 34.dp.toPx() * env
        val flareColor = if (sparkIdx == 0) colors.tertiary else colors.primary
        val flareAlpha = sin(u * PI).toFloat().coerceIn(0f, 1f)
        drawCircle(
          brush =
            Brush.radialGradient(
              colorStops =
                arrayOf(
                  0.00f to Color.White.copy(alpha = 0.95f * flareAlpha),
                  0.28f to flareColor.copy(alpha = 0.70f * flareAlpha),
                  1.00f to Color.Transparent,
                ),
              center = Offset(sx, sy),
              radius = 34.dp.toPx(),
            ),
          radius = 34.dp.toPx(),
          center = Offset(sx, sy),
        )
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
