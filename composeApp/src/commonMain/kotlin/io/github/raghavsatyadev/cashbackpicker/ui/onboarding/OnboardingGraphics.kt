package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated QR viewfinder + credit card reward glow for the CashbackPicker goal-selection hero.
 * Uses only theme tokens (Charcoal Dust primary/secondary + reward gold tertiary) and respects
 * [LocalAnimationsEnabled].
 */
@Composable
fun CheckoutScannerGraphic(modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  val motionOn = LocalAnimationsEnabled.current
  val scanProgress =
    if (motionOn) {
      val transition = rememberInfiniteTransition(label = "qr_scan")
      val v by
        transition.animateFloat(
          initialValue = 0.15f,
          targetValue = 0.85f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(1800, easing = FastOutSlowInEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "scan_line",
        )
      v
    } else {
      0.48f
    }

  Canvas(modifier = modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val cardW = (w * 0.56f).coerceAtMost(h * 1.15f)
    val cardH = cardW * 0.62f
    val cardLeft = (w - cardW) * 0.5f
    val cardTop = (h - cardH) * 0.52f

    // Soft reward-gold halo behind the card
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(colors.tertiary.copy(alpha = 0.28f), colors.tertiary.copy(alpha = 0f)),
          center = Offset(w * 0.5f, h * 0.5f),
          radius = (minOf(w, h) * 0.48f).coerceAtLeast(1f),
        ),
      radius = (minOf(w, h) * 0.48f).coerceAtLeast(1f),
      center = Offset(w * 0.5f, h * 0.5f),
    )

    // Back stacked card silhouette
    drawRoundRect(
      color = colors.secondaryContainer.copy(alpha = 0.72f),
      topLeft = Offset(cardLeft + cardW * 0.08f, cardTop - cardH * 0.14f),
      size = Size(cardW * 0.92f, cardH * 0.92f),
      cornerRadius = CornerRadius(18.dp.toPx()),
    )

    // Hero foreground card
    drawRoundRect(
      brush =
        Brush.linearGradient(
          colors = listOf(colors.primaryContainer, colors.surfaceContainerHighest),
          start = Offset(cardLeft, cardTop),
          end = Offset(cardLeft + cardW, cardTop + cardH),
        ),
      topLeft = Offset(cardLeft, cardTop),
      size = Size(cardW, cardH),
      cornerRadius = CornerRadius(18.dp.toPx()),
    )
    drawRoundRect(
      color = colors.primary.copy(alpha = 0.45f),
      topLeft = Offset(cardLeft, cardTop),
      size = Size(cardW, cardH),
      cornerRadius = CornerRadius(18.dp.toPx()),
      style = Stroke(width = 1.5.dp.toPx()),
    )

    // Gold EMV chip + reward stripe
    drawRoundRect(
      color = colors.tertiary,
      topLeft = Offset(cardLeft + cardW * 0.1f, cardTop + cardH * 0.24f),
      size = Size(cardW * 0.18f, cardH * 0.24f),
      cornerRadius = CornerRadius(5.dp.toPx()),
    )
    drawRoundRect(
      color = colors.onPrimaryContainer.copy(alpha = 0.22f),
      topLeft = Offset(cardLeft + cardW * 0.1f, cardTop + cardH * 0.66f),
      size = Size(cardW * 0.46f, cardH * 0.1f),
      cornerRadius = CornerRadius(4.dp.toPx()),
    )

    // Corner QR viewfinder brackets around the card
    val pad = 10.dp.toPx()
    val cornerLen = 16.dp.toPx()
    val stroke = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
    val left = cardLeft - pad
    val right = cardLeft + cardW + pad
    val top = cardTop - pad
    val bottom = cardTop + cardH + pad

    fun drawBracket(x: Float, y: Float, dx: Float, dy: Float) {
      val path =
        Path().apply {
          moveTo(x + dx, y)
          lineTo(x, y)
          lineTo(x, y + dy)
        }
      drawPath(path, color = colors.tertiary, style = stroke)
    }
    drawBracket(left, top, cornerLen, cornerLen)
    drawBracket(right, top, -cornerLen, cornerLen)
    drawBracket(left, bottom, cornerLen, -cornerLen)
    drawBracket(right, bottom, -cornerLen, -cornerLen)

    // Animated horizontal scan laser across the viewfinder
    val scanY = top + (bottom - top) * scanProgress
    drawLine(
      brush =
        Brush.horizontalGradient(
          colors = listOf(colors.tertiary.copy(alpha = 0f), colors.tertiary, colors.tertiary.copy(alpha = 0f)),
          startX = left,
          endX = right,
        ),
      start = Offset(left + 4.dp.toPx(), scanY),
      end = Offset(right - 4.dp.toPx(), scanY),
      strokeWidth = 2.5.dp.toPx(),
      cap = StrokeCap.Round,
    )

    // Gold #1 reward badge pulse at top-right of the card
    val badgeCenter = Offset(cardLeft + cardW - 14.dp.toPx(), cardTop + 14.dp.toPx())
    drawCircle(color = colors.tertiary.copy(alpha = 0.25f), radius = 16.dp.toPx(), center = badgeCenter)
    drawCircle(color = colors.tertiary, radius = 9.dp.toPx(), center = badgeCenter)
  }
}

/**
 * Animated storyboard graphic illustrating "Merchant / QR -> Ranked Wallet -> #1 Best Card + % Return".
 * Used inside [io.github.raghavsatyadev.appkit.onboarding.OnboardingMedia.Video] as the animated
 * storyboard & poster fallback.
 */
@Composable
fun CheckoutFlowStoryboardGraphic(modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  val motionOn = LocalAnimationsEnabled.current
  val phase =
    if (motionOn) {
      val transition = rememberInfiniteTransition(label = "checkout_flow")
      val v by
        transition.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing)),
          label = "flow_phase",
        )
      v
    } else {
      0.55f
    }

  Canvas(modifier = modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val cy = h * 0.44f

    // Left node: QR / Merchant square
    val boxSize = minOf(w * 0.22f, h * 0.42f)
    val leftX = w * 0.12f
    val leftTop = cy - boxSize / 2f
    drawRoundRect(
      color = colors.surfaceContainerHighest,
      topLeft = Offset(leftX, leftTop),
      size = Size(boxSize, boxSize),
      cornerRadius = CornerRadius(14.dp.toPx()),
    )
    drawRoundRect(
      color = colors.primary.copy(alpha = 0.5f),
      topLeft = Offset(leftX, leftTop),
      size = Size(boxSize, boxSize),
      cornerRadius = CornerRadius(14.dp.toPx()),
      style = Stroke(width = 1.5.dp.toPx()),
    )
    // Stylized 2x2 QR modules inside left node
    val mod = boxSize * 0.24f
    val gap = boxSize * 0.14f
    drawRoundRect(colors.onSurfaceVariant, Offset(leftX + gap, leftTop + gap), Size(mod, mod), CornerRadius(3.dp.toPx()))
    drawRoundRect(colors.onSurfaceVariant, Offset(leftX + boxSize - gap - mod, leftTop + gap), Size(mod, mod), CornerRadius(3.dp.toPx()))
    drawRoundRect(colors.onSurfaceVariant, Offset(leftX + gap, leftTop + boxSize - gap - mod), Size(mod, mod), CornerRadius(3.dp.toPx()))
    drawRoundRect(colors.tertiary, Offset(leftX + boxSize - gap - mod, leftTop + boxSize - gap - mod), Size(mod, mod), CornerRadius(3.dp.toPx()))

    // Right node: #1 Winning Card with animated gold reward bar
    val cardW = w * 0.42f
    val cardH = boxSize * 1.12f
    val rightX = w - w * 0.1f - cardW
    val rightTop = cy - cardH / 2f
    drawRoundRect(
      color = colors.primaryContainer,
      topLeft = Offset(rightX, rightTop),
      size = Size(cardW, cardH),
      cornerRadius = CornerRadius(16.dp.toPx()),
    )
    drawRoundRect(
      color = colors.tertiary.copy(alpha = 0.6f),
      topLeft = Offset(rightX, rightTop),
      size = Size(cardW, cardH),
      cornerRadius = CornerRadius(16.dp.toPx()),
      style = Stroke(width = 1.8.dp.toPx()),
    )
    // Top gold reward bar (animated fill)
    val barW = (cardW - 24.dp.toPx()) * (0.45f + 0.55f * ((sin(phase * 2 * PI).toFloat() + 1f) * 0.5f))
    drawRoundRect(
      color = colors.tertiary,
      topLeft = Offset(rightX + 12.dp.toPx(), rightTop + cardH * 0.25f),
      size = Size(barW.coerceAtLeast(16.dp.toPx()), 8.dp.toPx()),
      cornerRadius = CornerRadius(4.dp.toPx()),
    )
    drawRoundRect(
      color = colors.onPrimaryContainer.copy(alpha = 0.26f),
      topLeft = Offset(rightX + 12.dp.toPx(), rightTop + cardH * 0.52f),
      size = Size(cardW * 0.55f, 6.dp.toPx()),
      cornerRadius = CornerRadius(3.dp.toPx()),
    )
    drawRoundRect(
      color = colors.onPrimaryContainer.copy(alpha = 0.16f),
      topLeft = Offset(rightX + 12.dp.toPx(), rightTop + cardH * 0.72f),
      size = Size(cardW * 0.35f, 6.dp.toPx()),
      cornerRadius = CornerRadius(3.dp.toPx()),
    )

    // Connecting beam + traveling gold pulse dot
    val lineStartX = leftX + boxSize + 8.dp.toPx()
    val lineEndX = rightX - 8.dp.toPx()
    drawLine(
      color = colors.outlineVariant,
      start = Offset(lineStartX, cy),
      end = Offset(lineEndX, cy),
      strokeWidth = 2.dp.toPx(),
      cap = StrokeCap.Round,
    )
    val dotX = lineStartX + (lineEndX - lineStartX) * phase
    drawCircle(color = colors.tertiary.copy(alpha = 0.3f), radius = 10.dp.toPx(), center = Offset(dotX, cy))
    drawCircle(color = colors.tertiary, radius = 5.dp.toPx(), center = Offset(dotX, cy))
  }
}

/** Animated monthly cashback cap gauge with milestone tick and alert pulse. */
@Composable
fun CapMilestoneGraphic(modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  val motionOn = LocalAnimationsEnabled.current
  val sweep =
    if (motionOn) {
      val transition = rememberInfiniteTransition(label = "cap_gauge")
      val v by
        transition.animateFloat(
          initialValue = 120f,
          targetValue = 235f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(2200, easing = FastOutSlowInEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "cap_sweep",
        )
      v
    } else {
      205f
    }

  Canvas(modifier = modifier.fillMaxSize()) {
    val diameter = minOf(size.width, size.height) * 0.68f
    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
    val strokeW = 14.dp.toPx()
    val arcSize = Size(diameter, diameter)

    // Track arc (270 deg)
    drawArc(
      color = colors.surfaceContainerHighest,
      startAngle = 135f,
      sweepAngle = 270f,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )

    // Active progress arc in reward gold -> primary
    drawArc(
      brush = Brush.sweepGradient(listOf(colors.primary, colors.tertiary, colors.tertiary)),
      startAngle = 135f,
      sweepAngle = sweep,
      useCenter = false,
      topLeft = topLeft,
      size = arcSize,
      style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )

    // Tip pulse dot
    val angleRad = ((135f + sweep) * PI / 180.0)
    val r = diameter / 2f
    val cx = size.width / 2f + (r * cos(angleRad)).toFloat()
    val cy = size.height / 2f + (r * sin(angleRad)).toFloat()
    drawCircle(color = colors.tertiary.copy(alpha = 0.28f), radius = 14.dp.toPx(), center = Offset(cx, cy))
    drawCircle(color = colors.tertiary, radius = 7.dp.toPx(), center = Offset(cx, cy))
  }
}

/** Animated on-device sync graphic: Gmail / SMS / Alerts flowing into a local shielded wallet. */
@Composable
fun OnDeviceSyncGraphic(modifier: Modifier = Modifier) {
  val colors = MaterialTheme.colorScheme
  val motionOn = LocalAnimationsEnabled.current
  val phase =
    if (motionOn) {
      val transition = rememberInfiniteTransition(label = "sync_local")
      val v by
        transition.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
          label = "sync_phase",
        )
      v
    } else {
      0.5f
    }

  Canvas(modifier = modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val center = Offset(w * 0.64f, h * 0.5f)
    val sources = listOf(Offset(w * 0.2f, h * 0.24f), Offset(w * 0.16f, h * 0.5f), Offset(w * 0.2f, h * 0.76f))

    sources.forEachIndexed { idx, src ->
      drawLine(
        color = colors.outlineVariant,
        start = src,
        end = center,
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
      )
      val p = (phase + idx * 0.33f) % 1f
      val px = src.x + (center.x - src.x) * p
      val py = src.y + (center.y - src.y) * p
      drawCircle(color = colors.tertiary, radius = 4.5.dp.toPx(), center = Offset(px, py))
      drawCircle(color = colors.secondaryContainer, radius = 14.dp.toPx(), center = src)
      drawCircle(color = colors.onSecondaryContainer, radius = 4.dp.toPx(), center = src)
    }

    // Local shielded device hub
    drawCircle(color = colors.primaryContainer, radius = 34.dp.toPx(), center = center)
    drawCircle(
      color = colors.tertiary,
      radius = 34.dp.toPx(),
      center = center,
      style = Stroke(width = 2.5.dp.toPx()),
    )
    drawCircle(color = colors.primary, radius = 14.dp.toPx(), center = center)
  }
}

@Preview(name = "Onboarding graphics light", showBackground = true)
@Composable
private fun OnboardingGraphicsLightPreview() {
  PreviewHost(dark = false) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      CheckoutScannerGraphic(Modifier.size(width = 300.dp, height = 140.dp))
      CheckoutFlowStoryboardGraphic(Modifier.size(width = 300.dp, height = 140.dp))
    }
  }
}

@Preview(name = "Onboarding graphics dark", showBackground = true)
@Composable
private fun OnboardingGraphicsDarkPreview() {
  PreviewHost(dark = true) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      CapMilestoneGraphic(Modifier.size(width = 300.dp, height = 140.dp))
      OnDeviceSyncGraphic(Modifier.size(width = 300.dp, height = 140.dp))
    }
  }
}
