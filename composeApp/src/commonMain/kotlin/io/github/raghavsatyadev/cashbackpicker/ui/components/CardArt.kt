package io.github.raghavsatyadev.cashbackpicker.ui.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.abs

/** ID-1 card proportions (85.6 × 53.98 mm). */
const val CARD_ASPECT = 1.586f

/** Soft off-white ink on virtual card faces to avoid pure `#FFF` halation on small labels. */
private val CardInk = Color(0xFFF3F3F7)

/**
 * The three card sizes. [S] (72 dp) and [M] (104 dp) are for rows, chips and pickers, and show the
 * short issuer and the network. [L] fills the width its parent gives it (cap it with `widthIn`) and
 * shows the full issuer, name and last four.
 */
enum class CardArtSize(val width: Dp) {
  S(72.dp),
  M(104.dp),
  L(240.dp),
}

/**
 * A card face in one of three [CardArtSize]s. Catalogue cards with bundled art ([CardImages]) show
 * the real card, upright; others get a drawn face: the catalogue colour (or one derived from the
 * issuer) as a rich gradient, engraved Guilloché contour arcs, a tactile metallic EMV chip and
 * contactless wave, the issuer and name, and the network. Never shows a full card number. [sheen]
 * sweeps a slow highlight across owned cards and stops when animations are off. [peekHeight] crops
 * the card to its top strip, used by stacked cards.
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
  peekHeight: Dp? = null,
  cardId: String? = null,
  bordered: Boolean = true,
  shadowElevation: Dp = 0.dp,
) {
  val sizedModifier =
    if (size != CardArtSize.L) modifier.width(size.width)
    else modifier.cardSlotWidth(size.width)
  CardFace(
    name = name,
    issuer = issuer,
    network = network,
    artColor = artColor,
    modifier = sizedModifier,
    compact = size != CardArtSize.L,
    wave = size != CardArtSize.S,
    sheen = sheen,
    last4 = last4,
    peekHeight = peekHeight,
    cardId = cardId,
    bordered = bordered,
    shadowElevation = shadowElevation,
  )
}

/**
 * Fills the parent's bounded max width (or falls back to [fallback] when unconstrained) without
 * `BoxWithConstraints` subcomposition, keeping scroll and `SharedTransitionLayout` lookahead smooth.
 */
private fun Modifier.cardSlotWidth(fallback: Dp): Modifier = layout { measurable, constraints ->
  val targetW =
    if (constraints.hasBoundedWidth) constraints.maxWidth
    else fallback.roundToPx().coerceIn(constraints.minWidth, constraints.maxWidth)
  val placeable = measurable.measure(constraints.copy(minWidth = targetW, maxWidth = targetW))
  layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
}

@Composable
private fun CardFace(
  name: String,
  issuer: String,
  network: String,
  artColor: String?,
  modifier: Modifier,
  compact: Boolean,
  wave: Boolean,
  sheen: Boolean,
  last4: String?,
  peekHeight: Dp?,
  cardId: String?,
  bordered: Boolean,
  shadowElevation: Dp,
) {
  val image = CardImages.forId(cardId)
  if (image != null) {
    CardImage(
      image = image,
      name = name,
      modifier = modifier,
      sheen = sheen,
      last4 = last4.takeUnless { compact },
      peekHeight = peekHeight,
      cardId = cardId,
      bordered = bordered,
      shadowElevation = shadowElevation,
    )
    return
  }
  val base = remember(artColor, issuer) { Color(ArtColors.forCard(artColor, issuer).toInt()) }
  val ink = CardInk
  val shape = MaterialTheme.shapes.medium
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
      base.shiftHueLuminance(hueDeltaDegrees = -16f, lightnessDelta = 0.10f, saturationDelta = 0.06f)
    }

  val shadowMod =
    if (shadowElevation > 0.dp) {
      Modifier.graphicsLayer {
        this.shadowElevation = shadowElevation.toPx()
        this.shape = shape
        clip = false
        ambientShadowColor = Color.Black
        spotShadowColor = Color.Black
      }
    } else {
      Modifier
    }

  Box(
    modifier
      .then(
        if (peekHeight != null) Modifier.height(peekHeight) else Modifier.aspectRatio(CARD_ASPECT)
      )
      .then(shadowMod)
      .clip(shape)
      .background(backgroundBrush)
      .then(if (bordered) Modifier.border(width = 1.dp, color = ink.copy(alpha = 0.16f), shape = shape) else Modifier)
      .then(if (sheen) Modifier.sheen() else Modifier)
  ) {
    // Cached translucent "1 + 1 = 3" hue-shifted geometry + engraved Guilloché security contours
    Spacer(
      Modifier.fillMaxSize().drawWithCache {
        val layer = buildCachedCardLayers(patternSeed, warmLobe, coolLobe, size)
        onDrawBehind {
          drawCachedLuminousLayers(layer)
          drawGuillocheContours(seed = patternSeed, compact = compact, ink = ink)
        }
      }
    )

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
        EmvChipAndWave(compact = compact, wave = wave, ink = ink)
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

/** S and M rows from the fixtures, then L with the last four, bundled art and drawn face. */
@Composable
private fun CardArtSizesPreview() {
  val cards = PreviewFixtures.cards
  val kiwi = PreviewFixtures.kiwiCard
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
      cards.take(3).forEach { CardArt(it.name, it.issuer, it.network, it.artColor, size = CardArtSize.S, cardId = it.id) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
      cards.take(2).forEach { CardArt(it.name, it.issuer, it.network, it.artColor, size = CardArtSize.M, cardId = it.id) }
    }
    CardArt(kiwi.name, kiwi.issuer, kiwi.network, kiwi.artColor, size = CardArtSize.L, last4 = "4821", cardId = kiwi.id)
    CardArt("Gold Rewards", "Sample Bank", "RuPay", null, size = CardArtSize.L, last4 = "1234")
  }
}
