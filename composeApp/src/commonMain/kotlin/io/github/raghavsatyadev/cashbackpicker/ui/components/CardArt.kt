package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost

/** ID-1 card proportions (85.6 × 53.98 mm). */
const val CARD_ASPECT = 1.586f

/**
 * A card face. Catalogue cards with bundled art ([CardImages]) show the real card, upright; others
 * get a drawn face: the catalogue colour (or one derived from the issuer) as a gradient, the issuer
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
  // White text is checked against the base in ArtColorsTest; the gradient only darkens from there.
  val ink = Color.White
  val compact = width < 140.dp
  Box(
    modifier
      .width(width)
      .then(if (peekHeight != null) Modifier.height(peekHeight) else Modifier.aspectRatio(CARD_ASPECT))
      .clip(MaterialTheme.shapes.medium)
      .background(Brush.linearGradient(listOf(base, base.darken(0.55f))))
      .then(if (sheen) Modifier.sheen() else Modifier)
  ) {
    Column(Modifier.fillMaxSize().padding(if (compact) 8.dp else 14.dp)) {
      // Compact art sits beside the full name, so it shows only the issuer's short name.
      Text(
        if (compact) shortIssuer(issuer) else issuer,
        color = ink.copy(alpha = if (compact) 1f else 0.8f),
        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelMedium,
        fontWeight = if (compact) FontWeight.Bold else null,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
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
    }
    // A peek strip shows only the top of the card: issuer and name.
    if (peekHeight != null) return@Box
    if (last4 != null && !compact) {
      Text(
        "•••• $last4",
        color = ink.copy(alpha = 0.85f),
        style = MaterialTheme.typography.labelMedium,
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
        style = if (compact) MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp) else MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
      )
    }
  }
}


@Preview(showBackground = true)
@Composable
private fun CardArtLightPreview() {
  PreviewHost {
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      PreviewFixtures.cards.forEach { CardArt(it.name, it.issuer, it.network, it.artColor, cardId = it.id) }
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
      CardArt(kiwi.name, kiwi.issuer, kiwi.network, kiwi.artColor, width = 240.dp, last4 = "4821", cardId = kiwi.id)
      CardArt("Power+", "IDFC FIRST Bank", "RuPay", null, width = 240.dp, last4 = "1234", cardId = "idfc_power_plus_rupay")
    }
  }
}

/** "Axis Bank" → "Axis", "Bank of Baroda (BOBCARD)" → "BoB". */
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
  LaunchedEffect(Unit) { sweep.animateTo(2.5f, tween(1400, delayMillis = 250, easing = LinearEasing)) }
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
