package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled

/** Drawn parts of a card face: the EMV chip with contactless wave, the guilloche contours, and the sheen. */

@Composable
internal fun EmvChipAndWave(compact: Boolean, wave: Boolean, ink: Color) {
  val chipW = if (compact) 19.dp else 34.dp
  val chipH = if (compact) 14.dp else 25.dp
  val waveSize = if (compact) 12.dp else 18.dp
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
  ) {
    Canvas(Modifier.size(width = chipW, height = chipH)) {
      val r = size.height * 0.22f
      drawRoundRect(
        brush =
          Brush.linearGradient(
            colors = listOf(ChipGoldLight, ChipGoldMid, ChipGoldDeep, ChipGoldLight),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
          ),
        cornerRadius = CornerRadius(r, r),
      )
      val etch = ChipEtch.copy(alpha = 0.42f)
      val lineW = (size.height * 0.055f).coerceAtLeast(0.8f)
      drawRoundRect(
        color = etch,
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = lineW),
      )
      // Classic EMV contact pad grid
      val x1 = size.width * 0.34f
      val x2 = size.width * 0.66f
      val y1 = size.height * 0.34f
      val y2 = size.height * 0.66f
      drawLine(etch, Offset(x1, 0f), Offset(x1, size.height), lineW)
      drawLine(etch, Offset(x2, 0f), Offset(x2, size.height), lineW)
      drawLine(etch, Offset(0f, y1), Offset(x1, y1), lineW)
      drawLine(etch, Offset(x2, y1), Offset(size.width, y1), lineW)
      drawLine(etch, Offset(0f, y2), Offset(x1, y2), lineW)
      drawLine(etch, Offset(x2, y2), Offset(size.width, y2), lineW)
    }
    if (wave) Canvas(Modifier.size(waveSize)) {
      val strokeW = (size.width * 0.1f).coerceAtLeast(1.1f)
      val originX = -size.width * 0.18f
      for (i in 1..3) {
        val diameter = size.width * (0.34f + i * 0.26f)
        drawArc(
          color = ink.copy(alpha = 0.72f),
          startAngle = -32f,
          sweepAngle = 64f,
          useCenter = false,
          topLeft = Offset(originX - diameter / 2f, (size.height - diameter) / 2f),
          size = Size(diameter, diameter),
          style = Stroke(width = strokeW, cap = StrokeCap.Round),
        )
      }
    }
  }
}

internal fun DrawScope.drawGuillocheContours(seed: Int, compact: Boolean, ink: Color) {
  val rings = if (compact) 5 else 8
  val strokeW = if (compact) 0.9.dp.toPx() else 1.1.dp.toPx()
  val shiftX = ((seed % 17) - 8) * 0.012f
  val shiftY = (((seed / 17) % 17) - 8) * 0.012f
  val centerA = Offset(size.width * (0.92f + shiftX), size.height * (0.22f + shiftY))
  val centerB = Offset(size.width * (0.82f - shiftX), size.height * (1.08f + shiftY))
  val step = size.width * (if (compact) 0.11f else 0.085f)

  for (i in 1..rings) {
    val rA = size.width * 0.20f + i * step
    val alphaA = (0.12f - i * 0.01f).coerceIn(0.035f, 0.12f)
    drawCircle(
      color = ink.copy(alpha = alphaA),
      radius = rA,
      center = centerA,
      style = Stroke(width = strokeW),
    )
    val rB = size.width * 0.16f + i * (step * 0.92f)
    val alphaB = (0.10f - i * 0.008f).coerceIn(0.03f, 0.10f)
    drawCircle(
      color = ink.copy(alpha = alphaB),
      radius = rB,
      center = centerB,
      style = Stroke(width = strokeW),
    )
  }
}

private val ChipGoldLight = Color(0xFFF7E2A4)
private val ChipGoldMid = Color(0xFFDAB057)
private val ChipGoldDeep = Color(0xFFB88930)
private val ChipEtch = Color(0xFF593E0A)

/** "Axis Bank" -> "Axis", "Bank of Baroda (BOBCARD)" -> "BoB". */
internal fun shortIssuer(issuer: String): String {
  val words = issuer.substringBefore('(').trim().split(' ', '/').filter { it.isNotBlank() }
  val first = words.firstOrNull() ?: return issuer
  if (!first.equals("Bank", ignoreCase = true)) return first
  return words.joinToString("") { w -> if (w.equals("of", true)) "o" else w.take(1).uppercase() }
}

internal fun Color.darken(f: Float) = Color(red * f, green * f, blue * f, alpha)

/** A diagonal highlight that sweeps across the card once when it appears (one-shot, linear). */
@Composable
internal fun Modifier.sheen(): Modifier {
  if (!LocalAnimationsEnabled.current) return this
  val sweep = remember { Animatable(-1f) }
  LaunchedEffect(Unit) {
    sweep.animateTo(2.5f, tween(1400, delayMillis = 250, easing = LinearEasing))
  }
  return drawWithContent {
    drawContent()
    val t = sweep.value
    if (t >= 2.5f) return@drawWithContent
    val x = size.width * t
    drawRect(
      Brush.linearGradient(
        listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent),
        start = Offset(x - size.width * 0.3f, 0f),
        end = Offset(x + size.width * 0.3f, size.height),
      )
    )
  }
}
