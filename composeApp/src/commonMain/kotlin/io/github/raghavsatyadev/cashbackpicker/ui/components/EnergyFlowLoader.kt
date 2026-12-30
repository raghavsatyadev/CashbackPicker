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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Screen-matched empty container layouts so Crossfade into real content has zero layout jump. */
enum class EnergyFlowVariant { WALLET, HISTORY, INSIGHTS }

/**
 * Re-imagined shimmer inspired by Google's AI-era "Energy" visual identity:
 * real-proportion empty containers energized by a unified, seamless luminous gradient field and
 * glowing chromatic edges (primary + tertiary) instead of flat grey shimmer bars.
 */
@Composable
fun EnergyFlowLoader(
  modifier: Modifier = Modifier,
  variant: EnergyFlowVariant = EnergyFlowVariant.WALLET,
) {
  val animate = LocalAnimationsEnabled.current
  val progress =
    if (animate) {
      val transition = rememberInfiniteTransition(label = "energy-surface")
      val t by
        transition.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec = infiniteRepeatable(tween(2_200, easing = LinearEasing), RepeatMode.Restart),
          label = "energy-progress",
        )
      t
    } else {
      0.3f
    }

  Box(modifier.fillMaxSize()) {
    // Subtle full-screen ambient aurora grounding the energized containers.
    AmbientEnergyBackdrop(progress)
    when (variant) {
      EnergyFlowVariant.WALLET -> WalletEnergyLayout(progress)
      EnergyFlowVariant.HISTORY -> HistoryEnergyLayout(progress)
      EnergyFlowVariant.INSIGHTS -> InsightsEnergyLayout(progress)
    }
  }
}

@Composable
private fun WalletEnergyLayout(progress: Float) {
  Column(
    Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Segmented Credit / Debit pill row.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      EnergyContainer(progress, corner = 22.dp, phaseOffset = 0.0f, modifier = Modifier.weight(1f).height(42.dp))
      EnergyContainer(progress, corner = 22.dp, phaseOffset = 0.12f, modifier = Modifier.weight(1f).height(42.dp))
    }
    // Credit card hero silhouette (1.586:1 aspect ratio) with bold luminous rim.
    EnergyContainer(
      progress = progress,
      corner = 24.dp,
      phaseOffset = 0.22f,
      highlight = true,
      modifier = Modifier.fillMaxWidth(0.84f).aspectRatio(1.586f),
    )
    // Earned / cap details card below the shelf.
    EnergyContainer(
      progress = progress,
      corner = 24.dp,
      phaseOffset = 0.42f,
      modifier = Modifier.fillMaxWidth().height(176.dp),
    )
    // Secondary rules card peeking at bottom.
    EnergyContainer(
      progress = progress,
      corner = 24.dp,
      phaseOffset = 0.62f,
      modifier = Modifier.fillMaxWidth().height(112.dp),
    )
  }
}

@Composable
private fun HistoryEnergyLayout(progress: Float) {
  Column(
    Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Search bar pill.
    EnergyContainer(progress, corner = 28.dp, phaseOffset = 0.0f, modifier = Modifier.fillMaxWidth().height(54.dp))
    // Filter chips row.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      EnergyContainer(progress, corner = 16.dp, phaseOffset = 0.08f, modifier = Modifier.width(108.dp).height(36.dp))
      EnergyContainer(progress, corner = 16.dp, phaseOffset = 0.16f, modifier = Modifier.width(82.dp).height(36.dp))
      EnergyContainer(progress, corner = 16.dp, phaseOffset = 0.24f, modifier = Modifier.width(82.dp).height(36.dp))
    }
    // Summary hero banner.
    EnergyContainer(
      progress = progress,
      corner = 24.dp,
      phaseOffset = 0.32f,
      highlight = true,
      modifier = Modifier.fillMaxWidth().height(92.dp),
    )
    // Payment row containers.
    repeat(3) { i ->
      EnergyContainer(
        progress = progress,
        corner = 20.dp,
        phaseOffset = 0.48f + i * 0.14f,
        modifier = Modifier.fillMaxWidth().height(86.dp),
      )
    }
  }
}

@Composable
private fun InsightsEnergyLayout(progress: Float) {
  Column(
    Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Month switcher bar.
    EnergyContainer(progress, corner = 24.dp, phaseOffset = 0.0f, modifier = Modifier.fillMaxWidth().height(48.dp))
    // Monthly summary hero card.
    EnergyContainer(
      progress = progress,
      corner = 28.dp,
      phaseOffset = 0.18f,
      highlight = true,
      modifier = Modifier.fillMaxWidth().height(196.dp),
    )
    // Category / streak card.
    EnergyContainer(
      progress = progress,
      corner = 24.dp,
      phaseOffset = 0.42f,
      modifier = Modifier.fillMaxWidth().height(132.dp),
    )
    // Card analytics rows.
    repeat(2) { i ->
      EnergyContainer(
        progress = progress,
        corner = 20.dp,
        phaseOffset = 0.62f + i * 0.14f,
        modifier = Modifier.fillMaxWidth().height(84.dp),
      )
    }
  }
}

/**
 * Single energized empty container: dark/light translucent surface infused with a seamless
 * periodic luminous wave + glowing chromatic gradient edge (no dull grey shimmer).
 */
@Composable
fun EnergyContainer(
  progress: Float,
  corner: Dp,
  phaseOffset: Float,
  modifier: Modifier = Modifier,
  highlight: Boolean = false,
) {
  val colors = MaterialTheme.colorScheme
  val p = (progress + phaseOffset) % 1f
  val phase = (p * 2.0 * PI).toFloat()
  val shape = RoundedCornerShape(corner)

  Box(modifier.clip(shape)) {
    Canvas(Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      if (w <= 0f || h <= 0f) return@Canvas
      val rPx = corner.toPx()
      val strokePx = (if (highlight) 2.2.dp else 1.3.dp).toPx()
      val shift = w * p

      // 1. Seamless periodic luminous border (TileMode.Repeated, stop 0 == stop 1).
      val edgeBrush =
        Brush.horizontalGradient(
          colorStops =
            arrayOf(
              0.00f to colors.primary.copy(alpha = if (highlight) 0.92f else 0.45f),
              0.35f to colors.tertiary.copy(alpha = if (highlight) 0.96f else 0.52f),
              0.68f to colors.outlineVariant.copy(alpha = 0.22f),
              1.00f to colors.primary.copy(alpha = if (highlight) 0.92f else 0.45f),
            ),
          startX = shift,
          endX = shift + w,
          tileMode = TileMode.Repeated,
        )

      // 2. Frosted translucent container fill.
      drawRoundRect(
        color = colors.surfaceContainerLow,
        cornerRadius = CornerRadius(rPx, rPx),
      )

      // 3. Flowing internal aurora field (two periodic soft energy orbs gliding smoothly inside).
      val orbRadius = size.maxDimension * (if (highlight) 0.68f else 0.56f)
      val orb1 = Offset(w * (0.5f + 0.36f * cos(phase)), h * (0.5f + 0.26f * sin(phase)))
      val orb2 = Offset(w * (0.5f - 0.36f * cos(phase)), h * (0.5f - 0.26f * sin(phase)))
      drawCircle(
        brush =
          Brush.radialGradient(
            listOf(colors.primary.copy(alpha = if (highlight) 0.28f else 0.14f), Color.Transparent),
            center = orb1,
            radius = orbRadius,
          ),
        radius = orbRadius,
        center = orb1,
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            listOf(colors.tertiary.copy(alpha = if (highlight) 0.26f else 0.13f), Color.Transparent),
            center = orb2,
            radius = orbRadius * 0.9f,
          ),
        radius = orbRadius * 0.9f,
        center = orb2,
      )

      // 4. Crisp glowing chromatic rim along the container's edge.
      drawRoundRect(
        brush = edgeBrush,
        topLeft = Offset(strokePx / 2f, strokePx / 2f),
        size = Size(w - strokePx, h - strokePx),
        cornerRadius = CornerRadius(rPx, rPx),
        style = Stroke(width = strokePx),
      )
    }
  }
}

@Composable
private fun AmbientEnergyBackdrop(progress: Float) {
  val colors = MaterialTheme.colorScheme
  val phase = (progress * 2.0 * PI).toFloat()
  Canvas(Modifier.fillMaxSize()) {
    val auroraX = size.width * (0.5f + 0.16f * cos(phase))
    val r = size.maxDimension * 0.58f
    drawCircle(
      brush =
        Brush.radialGradient(
          colorStops =
            arrayOf(
              0.00f to colors.primary.copy(alpha = 0.20f),
              0.45f to colors.tertiary.copy(alpha = 0.10f),
              1.00f to Color.Transparent,
            ),
          center = Offset(auroraX, size.height * 1.02f),
          radius = r,
        ),
      radius = r,
      center = Offset(auroraX, size.height * 1.02f),
    )
  }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 760)
@Composable
private fun EnergyWalletPreview() {
  PreviewHost(dark = true) { EnergyFlowLoader(variant = EnergyFlowVariant.WALLET) }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 760)
@Composable
private fun EnergyHistoryPreview() {
  PreviewHost(dark = true) { EnergyFlowLoader(variant = EnergyFlowVariant.HISTORY) }
}
