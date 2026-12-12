package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_chevron_right
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_deck_position
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_view_details
import io.github.raghavsatyadev.cashbackpicker.ui.components.CARD_ASPECT
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardImages
import io.github.raghavsatyadev.cashbackpicker.ui.components.PORTRAIT_CARD_ASPECT
import io.github.raghavsatyadev.cashbackpicker.ui.components.cardPress
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import io.github.raghavsatyadev.cashbackpicker.ui.theme.controlBorder

/** Share of the card width the hero slides left to uncover its quick actions. */
internal const val QUICK_SHIFT = 0.46f

/**
 * Hero tilt (rotationY, degrees) at full quick-action reveal. Flip the sign to tilt the other way.
 */
internal const val QUICK_TILT = 28f

/** Width taper per stacked layer behind the front stacked card. */
internal const val DECK_TAPER = 0.045f

/** Depth dim per stacked layer. */
private const val DECK_DIM = 0.14f

/** Share of the front stacked card that shows above the dock. */
private const val STACK_FRONT_SHOWN = 0.42f

/** Full-size deck card corner. */
internal val DeckCardCorner = 16.dp

/** Space reserved under every card for its "View details" pill (48dp touch target). */
private val DeckPillBlock = 8.dp + 48.dp

/**
 * Pixel layout of the wallet deck. Ranks count from the focused card (0, the hero) through the
 * stacked cards (1 is the front of the stack, deeper ranks peek above it). [unfold] is the scroll
 * distance that fans the stack out into a full-size list. The list starts at `unfold + topPad` in
 * content space, so the hero stays pinned at [topPad] on screen while the stack fans out under it.
 */
@Immutable
internal class DeckGeometry(
  val left: Float,
  val cardWidth: Float,
  val portraitWidth: Float,
  val cardHeight: Float,
  val topPad: Float,
  val pitch: Float,
  val peek: Float,
  val stackTop: Float,
  val unfold: Float,
  val viewport: Float,
  val contentHeight: Float,
) {
  /** 0 = stacked, 1 = unfolded list. */
  fun progress(scroll: Int): Float = if (unfold <= 0f) 0f else (scroll / unfold).coerceIn(0f, 1f)

  /** Stacked layer behind the front stacked card, capped at two visible back layers. */
  private fun layer(rank: Float): Float = (rank.coerceAtMost(3f) - 1f).coerceAtLeast(0f)

  /** Content-space y of a card at (possibly fractional) [rank]. */
  fun y(rank: Float, scroll: Int, p: Float): Float {
    if (rank < 1f) return lerp(topPad + p * unfold, y(1f, scroll, p), rank.coerceAtLeast(0f))
    val stacked = stackTop - layer(rank) * peek + scroll
    return lerp(stacked, unfold + topPad + rank * pitch, p)
  }

  fun scale(rank: Float, p: Float): Float = lerp(1f - layer(rank) * DECK_TAPER, 1f, p)

  fun alpha(rank: Float, p: Float): Float =
    if (rank <= 3f) 1f else lerp((4f - rank).coerceIn(0f, 1f), 1f, p)

  fun dim(rank: Float, p: Float): Float = (1f - p) * layer(rank) * DECK_DIM

  /** How far stacked cards glide down out of view while the hero's quick actions are open. */
  fun glide(rank: Float, reveal: Float): Float =
    rank.coerceIn(0f, 1f) * reveal * (viewport - stackTop + peek * 3).coerceAtLeast(0f)
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** Lays out a deck of [count] cards in a [maxWidth] x [viewport] px window above [dockTotal] px. */
internal fun Density.deckGeometry(
  maxWidth: Float,
  viewport: Float,
  count: Int,
  dockTotal: Float,
  hasPortrait: Boolean = false,
): DeckGeometry {
  val cardWidth = min(maxWidth - 32.dp.toPx(), 420.dp.toPx()).coerceAtLeast(1f)
  val landscapeHeight = cardWidth / CARD_ASPECT
  val portraitWidth = min(cardWidth * 0.48f, 176.dp.toPx()).coerceAtLeast(1f)
  val portraitHeight = portraitWidth / PORTRAIT_CARD_ASPECT
  val cardHeight = if (hasPortrait) max(landscapeHeight, portraitHeight) else landscapeHeight
  val topPad = 12.dp.toPx()
  val pill = DeckPillBlock.toPx()
  val pitch = cardHeight + pill + 16.dp.toPx()
  val peek = 16.dp.toPx()
  val stackTop =
    max(
      viewport - dockTotal - STACK_FRONT_SHOWN * landscapeHeight,
      topPad + cardHeight + pill + 24.dp.toPx() + 2 * peek,
    )
  val unfold = if (count > 1) 0.75f * pitch else 0f
  val list = unfold + topPad + count * pitch + dockTotal + 16.dp.toPx()
  return DeckGeometry(
    left = (maxWidth - cardWidth) / 2f,
    cardWidth = cardWidth,
    portraitWidth = portraitWidth,
    cardHeight = cardHeight,
    topPad = topPad,
    pitch = pitch,
    peek = peek,
    stackTop = stackTop,
    unfold = unfold,
    viewport = viewport,
    contentHeight = if (count > 1) max(list, viewport + unfold) else max(list, viewport),
  )
}

/**
 * One card's stable slot in the deck. Its rank springs when focus changes, and its position, taper,
 * depth dim and fade follow the scroll-driven unfold [scroll] and the quick-action [reveal] in the
 * layout and draw phases only, so scrolling never recomposes. [cardModifier] carries the hero's
 * swipe and accessibility actions.
 *
 * [interactive] is false for slots that cannot take a tap: stacked cards past the two visible peeks,
 * and the stack while the hero's quick actions are open. [pillShown] is false
 * while the "View details" pill is invisible, so it takes no taps and is not read out.
 */
@Composable
internal fun DeckSlot(
  card: WalletDeckCard,
  rank: Int,
  count: Int,
  geometry: DeckGeometry,
  scroll: () -> Int,
  reveal: () -> Float,
  onCardClick: () -> Unit,
  onDetails: () -> Unit,
  modifier: Modifier = Modifier,
  cardModifier: Modifier = Modifier,
  interactive: Boolean = true,
  pillShown: Boolean = true,
) {
  val spec = AppMotion.spatial<Float>()
  val rankAnim = remember { Animatable(rank.toFloat()) }
  LaunchedEffect(rank) { rankAnim.animateTo(rank.toFloat(), spec) }
  val localDensity = LocalDensity.current
  val isPortraitSlot = card.portrait && CardImages.forId(card.id) == null
  val widthDp = with(localDensity) { geometry.cardWidth.toDp() }
  val slotCardWidthDp =
    with(localDensity) { (if (isPortraitSlot) geometry.portraitWidth else geometry.cardWidth).toDp() }
  val position = stringResource(Res.string.wallet_deck_position, rank + 1, count)
  val interaction = remember { MutableInteractionSource() }
  Column(
    modifier
      .zIndex((count - rank).toFloat())
      .offset {
        val s = scroll()
        IntOffset(
          geometry.left.roundToInt(),
          geometry.y(rankAnim.value, s, geometry.progress(s)).roundToInt(),
        )
      }
      .width(widthDp)
      .graphicsLayer {
        val f = rankAnim.value
        val p = geometry.progress(scroll())
        val r = reveal()
        val h = (1f - f).coerceIn(0f, 1f) * r
        val s = geometry.scale(f, p)
        scaleX = s
        scaleY = s
        transformOrigin = TransformOrigin(0.5f, 0f)
        alpha = geometry.alpha(f, p)
        translationX = -h * geometry.cardWidth * QUICK_SHIFT
        translationY = geometry.glide(f, r)
        rotationY = QUICK_TILT * h
        cameraDistance = 12f * density
      },
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      cardModifier
        .width(slotCardWidthDp)
        .sharedContainer(cardContainerKey(card.id), corner = DeckCardCorner)
        .then(
          if (interactive) {
            Modifier.cardPress(interaction)
              .clickable(interactionSource = interaction, indication = null, onClick = onCardClick)
              .semantics {
                contentDescription = "${card.title}. $position"
                role = Role.Button
              }
          } else {
            Modifier.clearAndSetSemantics {}
          }
        )
        .drawWithContent {
          drawContent()
          val d = geometry.dim(rankAnim.value, geometry.progress(scroll()))
          if (d > 0.001f) {
            drawRoundRect(
              Color.Black.copy(alpha = d),
              cornerRadius = CornerRadius(DeckCardCorner.toPx()),
            )
          }
        }
    ) {
      CardArt(
        name = card.name,
        issuer = card.issuer,
        network = card.network,
        artColor = card.artColor,
        artAccentColor = card.artAccentColor,
        artMotif = card.artMotif,
        portrait = card.portrait,
        kind = card.kind,
        modifier = Modifier.fillMaxWidth().sharedCardArt(card.id, corner = DeckCardCorner),
        size = CardArtSize.L,
        sheen = rank == 0,
        cardId = card.id,
        shadowElevation = if (rank == 0) 16.dp else 10.dp,
        // The slot already reads the card's name and position.
        decorative = true,
      )
    }
    Spacer(Modifier.height(8.dp))
    ViewDetailsPill(
      onClick = onDetails,
      enabled = pillShown,
      modifier =
        Modifier.graphicsLayer {
          val f = rankAnim.value
          val shown = max(1f - f, geometry.progress(scroll())).coerceIn(0f, 1f)
          alpha = shown * (1f - (1f - f).coerceIn(0f, 1f) * reveal())
        },
    )
  }
}

/**
 * The centred "View details >" pill under every full-size wallet card; hidden from TalkBack unless
 * [enabled].
 */
@Composable
internal fun ViewDetailsPill(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  Surface(
    onClick = onClick,
    enabled = enabled,
    modifier = if (enabled) modifier else modifier.clearAndSetSemantics {},
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = MaterialTheme.colorScheme.onSurface,
    border = controlBorder(),
  ) {
    Row(
      Modifier.padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        stringResource(Res.string.wallet_view_details),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
      Spacer(Modifier.width(2.dp))
      Icon(
        painterResource(Res.drawable.ic_chevron_right),
        contentDescription = null,
        Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun DeckSlotPreviewBody() {
  val density = LocalDensity.current
  val geometry =
    remember(density) {
      density.deckGeometry(with(density) { 360.dp.toPx() }, with(density) { 420.dp.toPx() }, 1, 0f)
    }
  Box(Modifier.width(360.dp).height(320.dp)) {
    DeckSlot(
      card = sampleDeckCards().first(),
      rank = 0,
      count = 1,
      geometry = geometry,
      scroll = { 0 },
      reveal = { 0f },
      onCardClick = {},
      onDetails = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun DeckSlotLightPreview() {
  PreviewHost(dark = false) { DeckSlotPreviewBody() }
}

@Preview(showBackground = true)
@Composable
private fun DeckSlotDarkPreview() {
  PreviewHost(dark = true) { DeckSlotPreviewBody() }
}

@Preview(showBackground = true)
@Composable
private fun ViewDetailsPillLightPreview() {
  PreviewHost(dark = false) { Box(Modifier.padding(16.dp)) { ViewDetailsPill(onClick = {}) } }
}

@Preview(showBackground = true)
@Composable
private fun ViewDetailsPillDarkPreview() {
  PreviewHost(dark = true) { Box(Modifier.padding(16.dp)) { ViewDetailsPill(onClick = {}) } }
}
