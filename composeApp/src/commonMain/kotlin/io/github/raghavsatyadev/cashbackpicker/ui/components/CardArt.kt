package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.abs

/** ID-1 card proportions (85.6 × 53.98 mm). */
const val CARD_ASPECT = 1.586f

/**
 * A card face. Catalogue cards with bundled art ([CardImages]) show the real card, upright; others
 * get a drawn face: the catalogue colour (or one derived from the issuer) as a rich gradient,
 * engraved Guilloché contour arcs, a tactile metallic EMV chip + contactless wave mark, the issuer
 * and card name, and the network. Never shows a full card number. [sheen] sweeps a slow highlight
 * across owned cards; it stops when animations are off.
 */
@Composable
fun CardArt(
  name: String,
  issuer: String,
  network: String,
  artColor: String?,
  modifier: Modifier = Modifier,
  width: Dp = 112.dp,
  sheen: Boolean = false,
  last4: String? = null,
  peekHeight: Dp? = null,
  cardId: String? = null,
) {
  val image = CardImages.forId(cardId)
  if (image != null) {
    CardImage(image, name, modifier, width, sheen, last4, peekHeight)
    return
  }
  val base = remember(artColor, issuer) { Color(ArtColors.forCard(artColor, issuer).toInt()) }
  // White text is checked against `base` (>= 4.5:1) in ArtColorsTest; gradient only darkens.
  val ink = Color.White
  val compact = width < 140.dp
  val shape = MaterialTheme.shapes.medium
  val patternSeed = remember(issuer, name) { abs((issuer + ":" + name).hashCode()) }

  Box(
    modifier
      .width(width)
      .then(
        if (peekHeight != null) Modifier.height(peekHeight) else Modifier.aspectRatio(CARD_ASPECT)
      )
      .clip(shape)
      .background(
        Brush.linearGradient(colors = listOf(base, base.darken(0.76f), base.darken(0.50f)))
      )
      .border(width = 1.dp, color = ink.copy(alpha = 0.14f), shape = shape)
      .then(if (sheen) Modifier.sheen() else Modifier)
  ) {
    // Engraved Guilloché security contour arcs across the card face
    Canvas(Modifier.fillMaxSize()) {
      drawGuillocheContours(seed = patternSeed, compact = compact, ink = ink)
    }

    Column(Modifier.fillMaxSize().padding(if (compact) 8.dp else 14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        // Compact art sits beside the full name, so it shows only the issuer's short name.
        Text(
          if (compact) shortIssuer(issuer) else issuer,
          color = ink.copy(alpha = if (compact) 0.96f else 0.84f),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = if (compact) FontWeight.Bold else FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
      }
      if (!compact) {
        Text(
          name,
          color = ink,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (peekHeight == null) {
        Spacer(Modifier.weight(1f))
        // Tactile metallic EMV chip + contactless wave mark in the card's middle band
        EmvChipAndWave(compact = compact, ink = ink)
        Spacer(Modifier.height(if (compact) 16.dp else 26.dp))
      }
    }

    // A peek strip shows only the top of the card: issuer and name.
    if (peekHeight != null) return@Box

    if (last4 != null && !compact) {
      Text(
        "•••• $last4",
        color = ink.copy(alpha = 0.9f),
        style =
          MaterialTheme.typography.labelMedium.copy(
            fontFeatureSettings = "tnum",
            letterSpacing = 1.2.sp,
          ),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
      )
    }
    Surface(
      shape = MaterialTheme.shapes.extraSmall,
      color = ink.copy(alpha = 0.18f),
      contentColor = ink,
      modifier = Modifier.align(Alignment.BottomEnd).padding(if (compact) 5.dp else 12.dp),
    ) {
      Text(
        network,
        style =
          if (compact) MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
          else MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
      )
    }
  }
}

@Composable
private fun EmvChipAndWave(compact: Boolean, ink: Color) {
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
    Canvas(Modifier.size(waveSize)) {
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

private fun DrawScope.drawGuillocheContours(seed: Int, compact: Boolean, ink: Color) {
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

@Preview(showBackground = true)
@Composable
private fun CardArtLightPreview() {
  PreviewHost {
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      PreviewFixtures.cards.forEach {
        CardArt(it.name, it.issuer, it.network, it.artColor, cardId = it.id)
      }
      // Bundled art in both orientations.
      CardArt("SUPERMONEY", "Axis Bank", "RuPay", null, cardId = "axis_supermoney_rupay")
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun CardArtDarkLargePreview() {
  PreviewHost(dark = true) {
    val kiwi = PreviewFixtures.kiwiCard
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      CardArt(
        kiwi.name,
        kiwi.issuer,
        kiwi.network,
        kiwi.artColor,
        width = 240.dp,
        last4 = "4821",
        cardId = kiwi.id,
      )
      CardArt(
        "Power+",
        "IDFC FIRST Bank",
        "RuPay",
        null,
        width = 240.dp,
        last4 = "1234",
        cardId = "idfc_power_plus_rupay",
      )
    }
  }
}

/** "Axis Bank" -> "Axis", "Bank of Baroda (BOBCARD)" -> "BoB". */
internal fun shortIssuer(issuer: String): String {
  val words = issuer.substringBefore('(').trim().split(' ', '/').filter { it.isNotBlank() }
  val first = words.firstOrNull() ?: return issuer
  if (!first.equals("Bank", ignoreCase = true)) return first
  return words.joinToString("") { w -> if (w.equals("of", true)) "o" else w.take(1).uppercase() }
}

private fun Color.darken(f: Float) = Color(red * f, green * f, blue * f, alpha)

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
