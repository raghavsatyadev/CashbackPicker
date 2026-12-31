package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.ShelfPager
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_deck_position
import io.github.raghavsatyadev.cashbackpicker.ui.components.ArtColors
import io.github.raghavsatyadev.cashbackpicker.ui.components.CARD_ASPECT
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardImages
import io.github.raghavsatyadev.cashbackpicker.ui.components.PORTRAIT_CARD_ASPECT
import io.github.raghavsatyadev.cashbackpicker.ui.components.cardPress
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyHue
import io.github.raghavsatyadev.cashbackpicker.ui.energy.StageLight
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.energy.lerp
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Widest the shelf details grow on large windows. */
private val ShelfMaxWidth = 480.dp
private val ShelfCardMaxWidth = 400.dp
private val ShelfSidePadding = 40.dp

/** Portrait art's share of the page width. */
private const val PORTRAIT_FRACTION = 0.48f

/**
 * The owned cards standing on a shelf, the neighbours of the centred card tilted away. The centred
 * card opens its details; a peeking neighbour scrolls into the centre. Below, the limit, rewards and
 * recent payments follow the centred card. The pager position is saved, so the card is still in place
 * for the way back from its details.
 */
@Composable
fun WalletCardShelf(
  state: WalletUiState,
  cards: ImmutableList<WalletDeckCard>,
  onCard: (String) -> Unit,
  modifier: Modifier = Modifier,
  onManage: () -> Unit = {},
  onEditCard: (String) -> Unit = {},
  bottomInset: Dp = 0.dp,
) {
  if (cards.isEmpty()) return
  val pagerState = rememberPagerState { cards.size }
  val focused by
    remember(cards) {
      derivedStateOf { cards[pagerState.currentPage.coerceIn(0, cards.lastIndex)] }
    }
  val motion = LocalAnimationsEnabled.current
  val hues = remember(cards) { cards.map { EnergyHue.from(Color(ArtColors.forCard(it.artColor, it.issuer).toInt())) } }
  // Between two cards the light is a mix of both, so a swipe carries it across.
  StageLight({
    val at = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, cards.lastIndex.toFloat())
    val from = at.toInt()
    lerp(hues[from], hues[minOf(from + 1, hues.lastIndex)], at - from)
  })
  LazyColumn(
    modifier.fillMaxSize(),
    contentPadding = PaddingValues(bottom = bottomInset + 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item(key = "shelf") {
      CardShelf(cards, pagerState, onCard, Modifier.fillMaxWidth())
    }
    item(key = "details") {
      AnimatedContent(
        targetState = focused.id,
        transitionSpec = {
          if (motion) {
            (fadeIn() + slideInVertically { it / 12 }) togetherWith fadeOut()
          } else {
            (EnterTransition.None togetherWith ExitTransition.None) using
              SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() }
          }
        },
        modifier = Modifier.widthIn(max = ShelfMaxWidth).fillMaxWidth(),
        label = "shelf-details",
      ) { id ->
        val card = cards.firstOrNull { it.id == id }
        if (card != null) {
          ShelfCardDetails(
            state = state,
            card = card,
            onCard = onCard,
            onEditCard = onEditCard,
            onManage = onManage,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun CardShelf(
  cards: ImmutableList<WalletDeckCard>,
  pagerState: PagerState,
  onCard: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberAppHaptics()
  val scope = rememberCoroutineScope()
  val motion = LocalAnimationsEnabled.current
  val anyPortrait = remember(cards) { cards.any { CardImages.effectivePortrait(it.id, it.portrait) } }
  // Every page is as tall as the tallest face, so the details below never jump between cards.
  val pageAspect =
    if (anyPortrait) minOf(CARD_ASPECT, PORTRAIT_CARD_ASPECT / PORTRAIT_FRACTION) else CARD_ASPECT
  val pageLabels =
    List(cards.size) { i -> stringResource(Res.string.wallet_deck_position, i + 1, cards.size) }
  BoxWithConstraints(modifier) {
    val sidePadding = maxOf(ShelfSidePadding, (maxWidth - ShelfCardMaxWidth) / 2)
    ShelfPager(
      items = cards,
      modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
      pagerState = pagerState,
      key = { _, card -> card.id },
      contentPadding = PaddingValues(horizontal = sidePadding),
      pageSpacing = 14.dp,
      maxTiltDegrees = 5f,
      neighborDrop = 10.dp,
      neighborScale = 0.94f,
      pageDescription = { page, count -> pageLabels.getOrElse(page) { "${page + 1} / $count" } },
    ) { index, card, isCentered ->
      ShelfCard(
        card = card,
        isCentered = isCentered,
        description = "${card.title}. ${pageLabels[index]}",
        pageAspect = pageAspect,
        pageOffset = {
          ((index - pagerState.currentPage) - pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
        },
        onClick = {
          if (isCentered) {
            haptics.tick()
            onCard(card.id)
          } else {
            scope.launch {
              if (motion) pagerState.animateScrollToPage(index) else pagerState.scrollToPage(index)
            }
          }
        },
      )
    }
  }
}

@Composable
private fun ShelfCard(
  card: WalletDeckCard,
  isCentered: Boolean,
  description: String,
  pageAspect: Float,
  /** Where this page sits from the centre, in pages. */
  pageOffset: () -> Float,
  onClick: () -> Unit,
) {
  val interaction = remember { MutableInteractionSource() }
  val portrait = CardImages.effectivePortrait(card.id, card.portrait)
  val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
  // The vertical room leaves space for the tilt, the drop and the shadow inside the pager.
  Box(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
      // A minimum height only: card art with a number captioned under it is taller than the face.
      Spacer(Modifier.fillMaxWidth().aspectRatio(pageAspect))
      Box(
        Modifier.fillMaxWidth(if (portrait) PORTRAIT_FRACTION else 1f)
          .then(if (portrait) Modifier.leanToCentre(direction, pageOffset) else Modifier)
          .sharedContainer(cardContainerKey(card.id), corner = DeckCardCorner)
          .cardPress(interaction)
          .clickable(interactionSource = interaction, indication = null, onClick = onClick)
          .semantics {
            contentDescription = description
            role = Role.Button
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
          sheen = isCentered,
          last4 = card.last4,
          cardId = card.id,
          shadowElevation = if (isCentered) 14.dp else 6.dp,
          // The slot already reads the card's name and position.
          decorative = true,
        )
      }
    }
  }
}

/**
 * Slides a narrow face toward the middle of the shelf as its page moves aside, so a portrait
 * neighbour still peeks in from the edge. Moved in the draw layer, so a swipe lays nothing out.
 * [direction] is -1 in right-to-left layouts.
 */
private fun Modifier.leanToCentre(direction: Float, pageOffset: () -> Float): Modifier =
  graphicsLayer {
    val spare = size.width * (1f - PORTRAIT_FRACTION) / (2f * PORTRAIT_FRACTION)
    translationX = -pageOffset() * spare * direction
  }

@Composable
private fun ShelfPreviewBody() {
  val state = sampleWalletState()
  Box(Modifier.height(760.dp)) {
    WalletCardShelf(state = state, cards = sampleDeckCards(), onCard = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletCardShelfLightPreview() {
  PreviewHost(dark = false) { ShelfPreviewBody() }
}

@Preview(showBackground = true)
@Composable
private fun WalletCardShelfDarkPreview() {
  PreviewHost(dark = true) { ShelfPreviewBody() }
}
