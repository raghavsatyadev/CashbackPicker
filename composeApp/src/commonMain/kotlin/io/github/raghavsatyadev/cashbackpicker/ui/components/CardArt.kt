package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.abs

/** ID-1 card proportions (85.6 × 53.98 mm), the exact 1200 × 756 of every bundled face. */
const val CARD_ASPECT = 1200f / 756f

/** Soft off-white ink on virtual card faces to avoid pure `#FFF` halation on small labels. */
private val CardInk = Color(0xFFF3F3F7)

/**
 * The four card sizes, all at [CARD_ASPECT] with a corner that scales with them. [XS] (48 dp) is
 * the Wallet dock thumbnail, [S] (84 dp) row thumbs, [M] (140 dp) grid and recommendation tiles.
 * [L] fills the width its parent gives it (cap it with `widthIn`) and shows the full issuer, name
 * and last four.
 */
enum class CardArtSize(val width: Dp, val corner: Dp) {
  XS(48.dp, 4.dp),
  S(84.dp, 8.dp),
  M(140.dp, 12.dp),
  L(240.dp, 16.dp),
}

/**
 * The one canonical card face, used on every screen. Catalogue cards with bundled art
 * ([CardImages]) show the real horizontal card; others get a drawn face: the catalogue colour (or
 * one derived from the issuer) as a rich gradient, engraved Guilloché contour arcs, a metallic EMV
 * chip and contactless wave, the issuer and name, and the network. Every face shares [cardSurface]
 * (shadow, specular rim, hairline) and never shows a full card number. [sheen] sweeps a slow
 * highlight across owned cards. [decorative] drops the face's own label when a parent node already
 * describes the card.
 */
@Composable
fun CardArt(
  name: String,
  issuer: String,
  network: String,
  artColor: String?,
  modifier: Modifier = Modifier,
  size: CardArtSize = CardArtSize.M,
  sheen: Boolean = false,
  last4: String? = null,
  cardId: String? = null,
  bordered: Boolean = true,
  shadowElevation: Dp = 0.dp,
  decorative: Boolean = false,
) {
  val sizedModifier =
    if (size != CardArtSize.L) modifier.width(size.width) else modifier.cardSlotWidth(size.width)
  val image = CardImages.forId(cardId)
  if (image != null) {
    CardImage(
      image = image,
      name = name,
      modifier = sizedModifier,
      corner = size.corner,
      sheen = sheen,
      last4 = last4.takeIf { size == CardArtSize.L },
      bordered = bordered,
      shadowElevation = shadowElevation,
      decorative = decorative,
    )
    return
  }
  DrawnCardFace(
    name = name,
    issuer = issuer,
    network = network,
    artColor = artColor,
    modifier = sizedModifier,
    size = size,
    sheen = sheen,
    last4 = last4,
    bordered = bordered,
    shadowElevation = shadowElevation,
    decorative = decorative,
  )
}

/**
 * Fills the parent's bounded max width (or falls back to [fallback] when unconstrained) without
 * `BoxWithConstraints` subcomposition, keeping scroll and `SharedTransitionLayout` lookahead
 * smooth.
 */
private fun Modifier.cardSlotWidth(fallback: Dp): Modifier = layout { measurable, constraints ->
  val targetW =
    if (constraints.hasBoundedWidth) constraints.maxWidth
    else fallback.roundToPx().coerceIn(constraints.minWidth, constraints.maxWidth)
  val placeable = measurable.measure(constraints.copy(minWidth = targetW, maxWidth = targetW))
  layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
}

/** The drawn face for cards without bundled art. [CardArtSize.XS] keeps only colour and pattern. */
@Composable
private fun DrawnCardFace(
  name: String,
  issuer: String,
  network: String,
  artColor: String?,
  modifier: Modifier,
  size: CardArtSize,
  sheen: Boolean,
  last4: String?,
  bordered: Boolean,
  shadowElevation: Dp,
  decorative: Boolean,
) {
  val compact = size != CardArtSize.L
  val tiny = size == CardArtSize.XS
  val base = remember(artColor, issuer) { Color(ArtColors.forCard(artColor, issuer).toInt()) }
  val ink = CardInk
  val patternSeed = remember(issuer, name) { abs((issuer + ":" + name).hashCode()) }

  val backgroundBrush =
    remember(base) {
      val warmHigh = base.shiftHueLuminance(hueDeltaDegrees = 14f, lightnessDelta = 0.04f)
      val deepLow = base.shiftHueLuminance(hueDeltaDegrees = -14f, lightnessDelta = -0.14f)
      Brush.linearGradient(colors = listOf(warmHigh, base.darken(0.82f), deepLow.darken(0.68f)))
    }
  val warmLobe =
    remember(base) {
      base.shiftHueLuminance(hueDeltaDegrees = 18f, lightnessDelta = 0.14f, saturationDelta = 0.08f)
    }
  val coolLobe =
    remember(base) {
      base.shiftHueLuminance(
        hueDeltaDegrees = -16f,
        lightnessDelta = 0.10f,
        saturationDelta = 0.06f,
      )
    }

  Box(
    modifier
      .aspectRatio(CARD_ASPECT)
      .then(if (decorative) Modifier else Modifier.semantics { contentDescription = name })
      .cardSurface(corner = size.corner, elevation = shadowElevation, hairline = bordered)
      .background(backgroundBrush)
      .then(if (sheen) Modifier.sheen() else Modifier)
  ) {
    // Cached translucent "1 + 1 = 3" hue-shifted geometry + engraved Guilloché security contours
    Spacer(
      Modifier.fillMaxSize().drawWithCache {
        val layer = buildCachedCardLayers(patternSeed, warmLobe, coolLobe, this.size)
        onDrawBehind {
          drawCachedLuminousLayers(layer)
          drawGuillocheContours(seed = patternSeed, compact = compact, ink = ink)
        }
      }
    )
    // A 48 dp dock thumbnail has no room for type: colour and pattern identify it.
    if (tiny) return@Box

    // An 84 dp face is ~53 dp tall: tighter padding and no bottom gap keep the chip inside it.
    val small = size == CardArtSize.S
    Column(Modifier.fillMaxSize().padding(if (small) 5.dp else if (compact) 8.dp else 14.dp)) {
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
      Spacer(Modifier.weight(1f))
      // Tactile metallic EMV chip + contactless wave mark in the card's middle band
      EmvChipAndWave(compact = compact, wave = size != CardArtSize.S, ink = ink)
      Spacer(Modifier.height(if (small) 0.dp else if (compact) 16.dp else 26.dp))
    }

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

@Preview(showBackground = true)
@Composable
private fun CardArtLightPreview() {
  PreviewHost { CardArtSizesPreview() }
}

@Preview(showBackground = true)
@Composable
private fun CardArtDarkPreview() {
  PreviewHost(dark = true) { CardArtSizesPreview() }
}

/** XS, S and M rows from the fixtures, then L with the last four, bundled art and drawn face. */
@Composable
private fun CardArtSizesPreview() {
  val cards = PreviewFixtures.cards
  val kiwi = PreviewFixtures.kiwiCard
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
      cards.forEach {
        CardArt(it.name, it.issuer, it.network, it.artColor, size = CardArtSize.XS, cardId = it.id)
      }
      CardArt("Gold Rewards", "Sample Bank", "RuPay", null, size = CardArtSize.XS)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
      cards.take(3).forEach {
        CardArt(it.name, it.issuer, it.network, it.artColor, size = CardArtSize.S, cardId = it.id)
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
      cards.take(2).forEach {
        CardArt(it.name, it.issuer, it.network, it.artColor, size = CardArtSize.M, cardId = it.id)
      }
    }
    CardArt(
      kiwi.name,
      kiwi.issuer,
      kiwi.network,
      kiwi.artColor,
      size = CardArtSize.L,
      last4 = "4821",
      cardId = kiwi.id,
    )
    CardArt("Gold Rewards", "Sample Bank", "RuPay", null, size = CardArtSize.L, last4 = "1234")
  }
}
