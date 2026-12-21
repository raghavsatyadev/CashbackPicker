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
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiCardFaceContent
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiCardFaceTemplate
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiOrientation
import io.github.raghavsatyadev.cashbackpicker.a2ui.A2uiValidator
import io.github.raghavsatyadev.cashbackpicker.a2ui.LocalA2uiBundle
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.badge_account_short
import io.github.raghavsatyadev.cashbackpicker.resources.badge_debit_short
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardMotif
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.abs
import org.jetbrains.compose.resources.stringResource

/** ID-1 card proportions (85.6 × 53.98 mm), the exact 1200 × 756 of every bundled horizontal face. */
const val CARD_ASPECT = 1200f / 756f

/** Vertical ID-1 card proportions (53.98 × 85.6 mm) for portrait physical cards like HSBC Live+. */
const val PORTRAIT_CARD_ASPECT = 756f / 1200f

/** Soft off-white ink on virtual card faces to avoid pure `#FFF` halation on small labels. */
private val CardInk = Color(0xFFF3F3F7)

/**
 * The four card sizes, supporting both horizontal ([CARD_ASPECT]) and vertical ([PORTRAIT_CARD_ASPECT])
 * card faces. [XS] sits in the Wallet dock, [S] in list rows, [M] in stage tiles and hero picks, and
 * [L] fills the width its parent gives it (cap portrait [L] with `widthIn`).
 */
enum class CardArtSize(
  val width: Dp,
  val portraitWidth: Dp,
  val corner: Dp,
  val portraitCorner: Dp,
) {
  XS(48.dp, 23.dp, 4.dp, 3.5.dp),
  S(84.dp, 50.dp, 8.dp, 7.dp),
  M(140.dp, 76.dp, 12.dp, 10.dp),
  L(240.dp, 188.dp, 16.dp, 14.dp);

  fun effectiveWidth(portrait: Boolean): Dp = if (portrait) portraitWidth else width

  fun effectiveCorner(portrait: Boolean): Dp = if (portrait) portraitCorner else corner
}

/**
 * The one canonical card face, used on every screen. Catalogue cards with bundled art
 * ([CardImages]) show the real horizontal card; others get a drawn face: the catalogue colour (or
 * one derived from the issuer) as a rich gradient, optional dual-tone prism rays, engraved Guilloché
 * contour arcs, a metallic EMV chip and contactless wave, the issuer and name, and a single-line
 * network badge. Supports vertical ([portrait]) cards natively.
 */
@Composable
fun CardArt(
  name: String,
  issuer: String,
  network: String,
  artColor: String?,
  modifier: Modifier = Modifier,
  artAccentColor: String? = null,
  artMotif: CardMotif = CardMotif.CLASSIC,
  portrait: Boolean = false,
  kind: CardKind = CardKind.CREDIT,
  size: CardArtSize = CardArtSize.M,
  sheen: Boolean = false,
  last4: String? = null,
  cardId: String? = null,
  bordered: Boolean = true,
  shadowElevation: Dp = 0.dp,
  decorative: Boolean = false,
  overlayLabels: Boolean = false,
  a2uiFace: A2uiCardFaceTemplate? = null,
) {
  val image = CardImages.forId(cardId)
  val a2uiBundle = LocalA2uiBundle.current
  val validatedFace =
    remember(a2uiFace, a2uiBundle, cardId) {
      val raw =
        a2uiFace
          ?: a2uiBundle?.let { bundle ->
            (cardId?.let { bundle.cardFaces[it] } ?: bundle.cardFaces[CatalogRepository.DEFAULT_TEMPLATE_KEY])
          }
      A2uiValidator.validateFace(raw)
    }
  val useBundledImage = image != null && validatedFace?.overrideBundledArt != true
  val usePortrait =
    when {
      kind == CardKind.BANK_ACCOUNT -> false
      useBundledImage -> CardImages.isPortrait(cardId)
      validatedFace != null && validatedFace.orientation == A2uiOrientation.PORTRAIT -> true
      validatedFace != null && validatedFace.orientation == A2uiOrientation.LANDSCAPE -> false
      else -> portrait
    }
  val targetWidth = size.effectiveWidth(usePortrait)
  val targetCorner = size.effectiveCorner(usePortrait)
  val sizedModifier =
    if (size != CardArtSize.L) modifier.width(targetWidth) else modifier.cardSlotWidth(targetWidth)
  if (useBundledImage) {
    CardImage(
      image = image,
      name = name,
      modifier = sizedModifier,
      corner = targetCorner,
      sheen = sheen,
      last4 = last4.takeIf { size == CardArtSize.L },
      portrait = usePortrait,
      bordered = bordered,
      shadowElevation = shadowElevation,
      decorative = decorative,
      network = network,
      overlayLabels = overlayLabels && size == CardArtSize.L,
    )
    return
  }
  if (validatedFace != null) {
    A2uiCardFaceContent(
      name = name,
      issuer = issuer,
      network = network,
      template = validatedFace,
      modifier = sizedModifier,
      kind = kind,
      portraitFallback = portrait,
      size = size,
      sheen = sheen,
      last4 = last4,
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
    artAccentColor = artAccentColor,
    artMotif = artMotif,
    portrait = usePortrait,
    kind = kind,
    modifier = sizedModifier,
    size = size,
    corner = targetCorner,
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
  artAccentColor: String?,
  artMotif: CardMotif,
  portrait: Boolean,
  kind: CardKind,
  modifier: Modifier,
  size: CardArtSize,
  corner: Dp,
  sheen: Boolean,
  last4: String?,
  bordered: Boolean,
  shadowElevation: Dp,
  decorative: Boolean,
) {
  val compact = size != CardArtSize.L
  val tiny = size == CardArtSize.XS
  val small = size == CardArtSize.S
  val base = remember(artColor, issuer) { Color(ArtColors.forCard(artColor, issuer).toInt()) }
  val accent =
    remember(artAccentColor) {
      artAccentColor?.let { Color(ArtColors.forCard(it, "").toInt()) }
    }
  val ink = CardInk
  val patternSeed = remember(issuer, name) { abs((issuer + ":" + name).hashCode()) }
  val hasChip = remember(network, kind) { kind != CardKind.BANK_ACCOUNT && networkHasEmvChip(network) }
  val netBadge = remember(network, size, portrait) { compactNetworkLabel(network, size, portrait) }
  val kindPill =
    when (kind) {
      CardKind.DEBIT -> stringResource(Res.string.badge_debit_short)
      CardKind.BANK_ACCOUNT -> stringResource(Res.string.badge_account_short)
      CardKind.CREDIT -> null
    }

  val backgroundBrush =
    remember(base, accent) {
      if (accent != null) {
        val topHigh = base.shiftHueLuminance(hueDeltaDegrees = 8f, lightnessDelta = 0.05f)
        val accentHigh = accent.shiftHueLuminance(hueDeltaDegrees = 10f, lightnessDelta = 0.04f)
        Brush.linearGradient(colors = listOf(topHigh, base.darken(0.92f), accentHigh, accent.darken(0.84f)))
      } else {
        val warmHigh = base.shiftHueLuminance(hueDeltaDegrees = 14f, lightnessDelta = 0.04f)
        val deepLow = base.shiftHueLuminance(hueDeltaDegrees = -14f, lightnessDelta = -0.14f)
        Brush.linearGradient(colors = listOf(warmHigh, base.darken(0.82f), deepLow.darken(0.68f)))
      }
    }
  val warmLobe =
    remember(base) {
      base.shiftHueLuminance(hueDeltaDegrees = 18f, lightnessDelta = 0.14f, saturationDelta = 0.08f)
    }
  val coolLobe =
    remember(base, accent) {
      (accent ?: base).shiftHueLuminance(
        hueDeltaDegrees = -16f,
        lightnessDelta = 0.10f,
        saturationDelta = 0.06f,
      )
    }

  Box(
    modifier
      .aspectRatio(if (portrait) PORTRAIT_CARD_ASPECT else CARD_ASPECT)
      .then(if (decorative) Modifier else Modifier.semantics { contentDescription = name })
      .cardSurface(corner = corner, elevation = shadowElevation, hairline = bordered)
      .background(backgroundBrush)
      .then(if (sheen) Modifier.sheen() else Modifier)
  ) {
    Spacer(
      Modifier.fillMaxSize().drawWithCache {
        val layer = buildCachedCardLayers(patternSeed, warmLobe, coolLobe, this.size)
        onDrawBehind {
          drawCachedLuminousLayers(layer)
          val effectiveMotif =
            if (artMotif == CardMotif.CLASSIC && accent != null && portrait) CardMotif.PRISM
            else artMotif
          when (effectiveMotif) {
            CardMotif.PRISM -> {
              drawPrismFacetRays(ink = ink)
              drawGuillocheContours(seed = patternSeed, compact = compact, ink = ink)
            }
            CardMotif.METAL -> drawBrushedMetalFinish(ink = ink, accent = accent, compact = compact)
            CardMotif.SPLIT -> {
              drawDiagonalSplitBlock(splitPath = layer.splitPath, accent = accent ?: coolLobe, ink = ink)
              drawGuillocheContours(seed = patternSeed, compact = compact, ink = ink)
            }
            CardMotif.CLASSIC -> drawGuillocheContours(seed = patternSeed, compact = compact, ink = ink)
          }
          if (kind == CardKind.BANK_ACCOUNT && !tiny) {
            drawBankVaultColumns(ink = ink, compact = compact)
          }
        }
      }
    )
    if (tiny) return@Box

    val pad = if (small) 5.dp else if (compact) 8.dp else 14.dp
    if (kindPill != null && (!portrait || !small)) {
      Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = Color.Black.copy(alpha = 0.34f),
        contentColor = ink,
        modifier = Modifier.align(Alignment.TopEnd).padding(if (compact) 4.dp else 12.dp),
      ) {
        Text(
          kindPill,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compact) 7.5.sp else 9.5.sp, letterSpacing = 0.6.sp),
          fontWeight = FontWeight.ExtraBold,
          maxLines = 1,
          softWrap = false,
          modifier = Modifier.padding(horizontal = if (small) 3.5.dp else 5.dp, vertical = 1.5.dp),
        )
      }
    }
    if (portrait) {
      Column(Modifier.fillMaxSize().padding(pad)) {
        Text(
          shortIssuer(issuer),
          color = ink.copy(alpha = 0.96f),
          style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(if (small) 4.dp else if (compact) 8.dp else 16.dp))
        if (hasChip) {
          Box(Modifier.align(Alignment.CenterHorizontally)) {
            EmvChipAndWave(compact = compact, wave = !small, ink = ink, vertical = true)
          }
        }
        Spacer(Modifier.weight(1f))
        if (!small) {
          Text(
            shortCardTitle(name, issuer),
            color = ink,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = if (compact) 1 else 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.End),
          )
          Spacer(Modifier.height(if (compact) 18.dp else 28.dp))
        }
      }
    } else {
      Column(Modifier.fillMaxSize().padding(pad)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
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
        if (hasChip) {
          EmvChipAndWave(compact = compact, wave = !small, ink = ink, vertical = false)
        }
        Spacer(Modifier.height(if (small) 0.dp else if (compact) 16.dp else 26.dp))
      }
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
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
      )
    }
    Surface(
      shape = MaterialTheme.shapes.extraSmall,
      color = ink.copy(alpha = 0.18f),
      contentColor = ink,
      modifier = Modifier.align(Alignment.BottomEnd).padding(if (compact) 4.dp else 12.dp),
    ) {
      Text(
        netBadge,
        style =
          if (compact) MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp)
          else MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = if (small) 4.dp else 6.dp, vertical = 2.dp),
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
    CardArt("Gold Rewards", "Sample Bank", "Visa / Mastercard / RuPay", null, size = CardArtSize.L, last4 = "1234")
    CardArt(
      "HSBC Live+ credit card",
      "HSBC",
      "Visa",
      "#C41E48",
      artAccentColor = "#1B3A6B",
      portrait = true,
      size = CardArtSize.M,
    )
  }
}
