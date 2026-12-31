package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Drawn parts of a card face: the EMV chip with contactless wave, the guilloche contours, and the sheen. */

@Composable
internal fun EmvChipAndWave(compact: Boolean, wave: Boolean, ink: Color, vertical: Boolean = false) {
  val chipW = if (vertical) (if (compact) 13.dp else 23.dp) else (if (compact) 19.dp else 34.dp)
  val chipH = if (vertical) (if (compact) 18.dp else 32.dp) else (if (compact) 14.dp else 25.dp)
  val waveSize = if (compact) 11.dp else 17.dp
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
  ) {
    Spacer(
      Modifier.size(width = chipW, height = chipH).drawWithCache {
        val r = min(size.width, size.height) * 0.22f
        val cornerRadius = CornerRadius(r, r)
        // Flat gold tones, no gradient shader: a per-card chip gradient across a long list of drawn
        // faces crashes the emulator's SwiftShader renderer (baseline-profile CI, Manage wallet fling).
        val highlight = Size(size.width, size.height * 0.42f)
        val shade = Size(size.width, size.height * 0.30f)
        val shadeTop = Offset(0f, size.height - shade.height)
        val etch = ChipEtch.copy(alpha = 0.42f)
        val lineW = (min(size.width, size.height) * 0.055f).coerceAtLeast(0.8f)
        val stroke = Stroke(width = lineW)
        val x1 = size.width * 0.34f
        val x2 = size.width * 0.66f
        val y1 = size.height * 0.34f
        val y2 = size.height * 0.66f
        onDrawBehind {
          drawRoundRect(color = ChipGoldMid, cornerRadius = cornerRadius)
          drawRoundRect(color = ChipGoldLight.copy(alpha = 0.7f), size = highlight, cornerRadius = cornerRadius)
          drawRoundRect(color = ChipGoldDeep.copy(alpha = 0.6f), topLeft = shadeTop, size = shade, cornerRadius = cornerRadius)
          drawRoundRect(color = etch, cornerRadius = cornerRadius, style = stroke)
          if (vertical) {
            // Rotated EMV pad grid for vertical (portrait) cards
            drawLine(etch, Offset(0f, y1), Offset(size.width, y1), lineW)
            drawLine(etch, Offset(0f, y2), Offset(size.width, y2), lineW)
            drawLine(etch, Offset(x1, 0f), Offset(x1, y1), lineW)
            drawLine(etch, Offset(x1, y2), Offset(x1, size.height), lineW)
            drawLine(etch, Offset(x2, 0f), Offset(x2, y1), lineW)
            drawLine(etch, Offset(x2, y2), Offset(x2, size.height), lineW)
          } else {
            // Classic horizontal EMV contact pad grid
            drawLine(etch, Offset(x1, 0f), Offset(x1, size.height), lineW)
            drawLine(etch, Offset(x2, 0f), Offset(x2, size.height), lineW)
            drawLine(etch, Offset(0f, y1), Offset(x1, y1), lineW)
            drawLine(etch, Offset(x2, y1), Offset(size.width, y1), lineW)
            drawLine(etch, Offset(0f, y2), Offset(x1, y2), lineW)
            drawLine(etch, Offset(x2, y2), Offset(size.width, y2), lineW)
          }
        }
      }
    )
    if (wave) {
      Spacer(
        Modifier.size(waveSize).drawWithCache {
          val strokeW = (size.width * 0.1f).coerceAtLeast(1.1f)
          val arcStroke = Stroke(width = strokeW, cap = StrokeCap.Round)
          val arcColor = ink.copy(alpha = 0.72f)
          val originX = -size.width * 0.18f
          onDrawBehind {
            for (i in 1..3) {
              val diameter = size.width * (0.34f + i * 0.26f)
              drawArc(
                color = arcColor,
                startAngle = -32f,
                sweepAngle = 64f,
                useCenter = false,
                topLeft = Offset(originX - diameter / 2f, (size.height - diameter) / 2f),
                size = Size(diameter, diameter),
                style = arcStroke,
              )
            }
          }
        }
      )
    }
  }
}

internal fun DrawScope.drawGuillocheContours(seed: Int, compact: Boolean, ink: Color) {
  val rings = if (compact) 5 else 8
  val strokeW = if (compact) 0.9.dp.toPx() else 1.1.dp.toPx()
  val stroke = Stroke(width = strokeW)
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
      style = stroke,
    )
    val rB = size.width * 0.16f + i * (step * 0.92f)
    val alphaB = (0.10f - i * 0.008f).coerceIn(0.03f, 0.10f)
    drawCircle(
      color = ink.copy(alpha = alphaB),
      radius = rB,
      center = centerB,
      style = stroke,
    )
  }
}

private val ChipGoldLight = Color(0xFFF7E2A4)
private val ChipGoldMid = Color(0xFFDAB057)
private val ChipGoldDeep = Color(0xFFB88930)
private val ChipEtch = Color(0xFF593E0A)
private val SheenColors = listOf(Color.Transparent, Color(0xFFF3F3F7).copy(alpha = 0.22f), Color.Transparent)

/** Diagonal intersecting luminous prism beams on dual-tone vertical cards (e.g. HSBC Live+). */
internal fun DrawScope.drawPrismFacetRays(ink: Color) {
  val beamAStart = Offset(0f, size.height * 0.36f)
  val beamAEnd = Offset(size.width * 0.46f, size.height)
  val beamBStart = Offset(0f, size.height * 0.72f)
  val beamBEnd = Offset(size.width, size.height * 0.50f)
  val glowW = (size.width * 0.09f).coerceAtLeast(4f)
  val coreW = (size.width * 0.022f).coerceAtLeast(1.2f)
  drawLine(ink.copy(alpha = 0.16f), beamAStart, beamAEnd, strokeWidth = glowW, cap = StrokeCap.Round)
  drawLine(ink.copy(alpha = 0.48f), beamAStart, beamAEnd, strokeWidth = coreW, cap = StrokeCap.Round)
  drawLine(ink.copy(alpha = 0.14f), beamBStart, beamBEnd, strokeWidth = glowW, cap = StrokeCap.Round)
  drawLine(ink.copy(alpha = 0.42f), beamBStart, beamBEnd, strokeWidth = coreW, cap = StrokeCap.Round)
}

/** Brushed anodized metal micro-grain hairlines and subtle metallic sheen band for metal flagships. */
internal fun DrawScope.drawBrushedMetalFinish(ink: Color, accent: Color?, compact: Boolean) {
  val lines = if (compact) 12 else 22
  val step = size.height / (lines + 1)
  val grainColor = (accent ?: ink).copy(alpha = 0.055f)
  for (i in 1..lines) {
    val y = i * step
    val w = if (i % 3 == 0) 1.3f else 0.8f
    drawLine(grainColor, Offset(0f, y), Offset(size.width, y), strokeWidth = w)
  }
  val baseGlint = accent ?: ink
  val bandStart = Offset(0f, size.height * 0.82f)
  val bandEnd = Offset(size.width, size.height * 0.18f)
  drawLine(baseGlint.copy(alpha = 0.06f), bandStart, bandEnd, strokeWidth = size.minDimension * 0.18f)
  drawLine(baseGlint.copy(alpha = 0.13f), bandStart, bandEnd, strokeWidth = 1.6f)
}

/** Bold diagonal colour-block polygon with a crisp specular seam for co-branded split card designs. */
internal fun DrawScope.drawDiagonalSplitBlock(splitPath: Path, accent: Color, ink: Color) {
  drawPath(path = splitPath, color = accent.darken(0.82f).copy(alpha = 0.56f))
  drawLine(
    color = ink.copy(alpha = 0.26f),
    start = Offset(size.width * 0.54f, 0f),
    end = Offset(size.width * 0.28f, size.height),
    strokeWidth = 1.4f,
  )
}

/** Subtle architectural pediment & columns drawn on [CardKind.BANK_ACCOUNT] passbook faces. */
internal fun DrawScope.drawBankVaultColumns(ink: Color, compact: Boolean) {
  val alpha = if (compact) 0.18f else 0.22f
  val colColor = ink.copy(alpha = alpha)
  val left = size.width * 0.10f
  val width = if (compact) 22.dp.toPx() else 36.dp.toPx()
  val top = size.height * (if (compact) 0.48f else 0.50f)
  val bottom = size.height * 0.82f
  val roofApexY = top - (bottom - top) * 0.40f
  val stroke = Stroke(width = (if (compact) 1.2.dp else 1.8.dp).toPx(), cap = StrokeCap.Round)
  // Pediment triangle
  drawLine(colColor, Offset(left, top), Offset(left + width / 2f, roofApexY), stroke.width)
  drawLine(colColor, Offset(left + width / 2f, roofApexY), Offset(left + width, top), stroke.width)
  drawLine(colColor, Offset(left, top), Offset(left + width, top), stroke.width)
  // Three pillars + base plinth
  for (i in 0..2) {
    val x = left + width * (0.2f + i * 0.3f)
    drawLine(colColor, Offset(x, top + stroke.width), Offset(x, bottom - stroke.width), stroke.width)
  }
  drawLine(colColor, Offset(left - stroke.width * 0.5f, bottom), Offset(left + width + stroke.width * 0.5f, bottom), stroke.width)
}

/** True for credit/debit card networks that carry a physical EMV contact chip; false for bank accounts. */
internal fun networkHasEmvChip(network: String): Boolean =
  listOf("rupay", "visa", "mastercard", "amex", "american express", "diners").any {
    network.contains(it, ignoreCase = true)
  }

/** Formats multi-network strings ("Visa / Mastercard / RuPay") onto one crisp badge that never wraps. */
internal fun compactNetworkLabel(network: String, size: CardArtSize, portrait: Boolean): String {
  val parts =
    network
      .split('/', ',', '+')
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .map { raw ->
        when {
          raw.equals("Mastercard", ignoreCase = true) -> if (size == CardArtSize.L && !portrait) "Mastercard" else "MC"
          raw.startsWith("Diners", ignoreCase = true) -> "Diners"
          raw.equals("American Express", ignoreCase = true) -> "Amex"
          else -> raw
        }
      }
  if (parts.isEmpty()) return network
  if (parts.size == 1) return parts[0]
  return when {
    size == CardArtSize.S || (portrait && size != CardArtSize.L) -> "${parts[0]} +${parts.size - 1}"
    size == CardArtSize.M && parts.size == 2 -> "${parts[0]} · ${parts[1]}"
    size == CardArtSize.M -> "${parts[0]} +${parts.size - 1}"
    parts.size <= 3 -> parts.joinToString(" · ")
    else -> "${parts[0]} · ${parts[1]} +${parts.size - 2}"
  }
}

/** Strips issuer prefix and "credit/debit card" suffix so mid-card labels ("Live+", "Atlas") read cleanly. */
internal fun shortCardTitle(name: String, issuer: String): String {
  val shortBank = shortIssuer(issuer)
  var cleaned =
    name
      .replace(Regex("(?i)\\b(credit|debit)\\s+card\\b"), "")
      .replace(Regex("(?i)\\bbank\\b"), "")
      .trim()
  if (cleaned.startsWith(issuer, ignoreCase = true)) {
    cleaned = cleaned.drop(issuer.length).trim()
  } else if (cleaned.startsWith(shortBank, ignoreCase = true)) {
    cleaned = cleaned.drop(shortBank.length).trim()
  }
  return cleaned.trim('-', '·', ' ').ifEmpty { shortBank }
}

/** "Axis Bank" -> "Axis", "Bank of Baroda (BOBCARD)" -> "BoB". */
internal fun shortIssuer(issuer: String): String {
  val words = issuer.substringBefore('(').trim().split(' ', '/').filter { it.isNotBlank() }
  val first = words.firstOrNull() ?: return issuer
  if (!first.equals("Bank", ignoreCase = true)) return first
  return words.joinToString("") { w -> if (w.equals("of", true)) "o" else w.take(1).uppercase() }
}

internal fun Color.darken(f: Float) = Color(red * f, green * f, blue * f, alpha)

/**
 * Shifts [this] colour's hue by [hueDeltaDegrees] (±10–20° toward warmer/brighter neighbours) and
 * nudges lightness so card gradients and translucent layers never look like flat chalky ramps.
 */
internal fun Color.shiftHueLuminance(
  hueDeltaDegrees: Float,
  lightnessDelta: Float = 0f,
  saturationDelta: Float = 0f,
): Color {
  val maxC = max(red, max(green, blue))
  val minC = min(red, min(green, blue))
  val delta = maxC - minC
  var h =
    when {
      delta == 0f -> 0f
      maxC == red -> 60f * (((green - blue) / delta) % 6f)
      maxC == green -> 60f * (((blue - red) / delta) + 2f)
      else -> 60f * (((red - green) / delta) + 4f)
    }
  if (h < 0f) h += 360f
  val lBase = (maxC + minC) / 2f
  val l = (lBase + lightnessDelta).coerceIn(0.06f, 0.94f)
  val sBase = if (delta == 0f) 0f else delta / (1f - abs(2f * lBase - 1f))
  val s = (sBase + saturationDelta).coerceIn(0f, 1f)
  val hNew = ((h + hueDeltaDegrees) % 360f + 360f) % 360f
  val c = (1f - abs(2f * l - 1f)) * s
  val x = c * (1f - abs((hNew / 60f) % 2f - 1f))
  val m = l - c / 2f
  val (r1, g1, b1) =
    when {
      hNew < 60f -> Triple(c, x, 0f)
      hNew < 120f -> Triple(x, c, 0f)
      hNew < 180f -> Triple(0f, c, x)
      hNew < 240f -> Triple(0f, x, c)
      hNew < 300f -> Triple(x, 0f, c)
      else -> Triple(c, 0f, x)
    }
  return Color(
    red = (r1 + m).coerceIn(0f, 1f),
    green = (g1 + m).coerceIn(0f, 1f),
    blue = (b1 + m).coerceIn(0f, 1f),
    alpha = alpha,
  )
}

internal class CachedCardLayers(
  val warmBrush: Brush,
  val warmCenter: Offset,
  val warmRadius: Float,
  val coolBrush: Brush,
  val coolCenter: Offset,
  val coolRadius: Float,
  val splitPath: Path,
)

/** Precomputes the translucent radial gradient lobes and split geometry once per draw-cache size. */
internal fun buildCachedCardLayers(
  seed: Int,
  warmLobe: Color,
  coolLobe: Color,
  size: Size,
): CachedCardLayers {
  val driftX = ((seed % 11) - 5) * 0.015f
  val driftY = (((seed / 11) % 11) - 5) * 0.015f
  val warmCenter = Offset(size.width * (0.24f + driftX), size.height * (0.18f + driftY))
  val warmRadius = (size.maxDimension * 0.62f).coerceAtLeast(1f)
  val coolCenter = Offset(size.width * (0.78f - driftX), size.height * (0.82f - driftY))
  val coolRadius = (size.maxDimension * 0.58f).coerceAtLeast(1f)
  val splitPath =
    Path().apply {
      moveTo(size.width * 0.54f, 0f)
      lineTo(size.width, 0f)
      lineTo(size.width, size.height)
      lineTo(size.width * 0.28f, size.height)
      close()
    }
  return CachedCardLayers(
    warmBrush =
      Brush.radialGradient(
        colors = listOf(warmLobe.copy(alpha = 0.34f), warmLobe.copy(alpha = 0.08f), Color.Transparent),
        center = warmCenter,
        radius = warmRadius,
      ),
    warmCenter = warmCenter,
    warmRadius = warmRadius,
    coolBrush =
      Brush.radialGradient(
        colors = listOf(coolLobe.copy(alpha = 0.30f), coolLobe.copy(alpha = 0.07f), Color.Transparent),
        center = coolCenter,
        radius = coolRadius,
      ),
    coolCenter = coolCenter,
    coolRadius = coolRadius,
    splitPath = splitPath,
  )
}

internal fun DrawScope.drawCachedLuminousLayers(layers: CachedCardLayers) {
  drawCircle(brush = layers.warmBrush, radius = layers.warmRadius, center = layers.warmCenter)
  drawCircle(brush = layers.coolBrush, radius = layers.coolRadius, center = layers.coolCenter)
}

/**
 * A diagonal metallic highlight that sweeps completely from off the top-left corner to off the
 * bottom-right corner once when the card appears. Uses unit-vector projection along a 30° axis so
 * both landscape and portrait cards start and finish at 0 alpha with no abrupt cutoff.
 */
@Composable
internal fun Modifier.sheen(): Modifier {
  if (!LocalAnimationsEnabled.current) return this
  val sweep = remember { Animatable(0f) }
  LaunchedEffect(Unit) {
    sweep.animateTo(1f, tween(1050, delayMillis = 180, easing = FastOutSlowInEasing))
  }
  return drawWithContent {
    drawContent()
    val progress = sweep.value
    if (progress <= 0f || progress >= 1f) return@drawWithContent
    // Unit vector along 30° diagonal: band runs perpendicular so it sweeps corner-to-corner.
    val ux = 0.8660254f
    val uy = 0.5f
    val maxProj = ux * size.width + uy * size.height
    val halfBand = size.minDimension * 0.36f
    val center = -halfBand + (maxProj + 2f * halfBand) * progress
    val startDist = center - halfBand
    val endDist = center + halfBand
    drawRect(
      Brush.linearGradient(
        SheenColors,
        start = Offset(ux * startDist, uy * startDist),
        end = Offset(ux * endDist, uy * endDist),
      )
    )
  }
}
