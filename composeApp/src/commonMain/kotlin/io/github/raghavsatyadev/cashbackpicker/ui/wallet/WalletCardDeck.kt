package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_quick_actions
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardMotif
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardImages
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.renderAboveSharedCards
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Release velocity (px/s) that commits a quick-action swipe regardless of distance. */
private const val FLING_VELOCITY = 800f

/** Reveal share past which a released swipe stays open. */
private const val OPEN_THRESHOLD = 0.4f

/** Deck height when the parent does not bound it (previews, screenshot hosts). */
private val FallbackViewport = 720.dp

/** One owned card as the wallet deck shows it. */
@Immutable
data class WalletDeckCard(
  val id: String,
  /** Nickname if the user set one, else the card name. */
  val title: String,
  val name: String,
  val issuer: String,
  val network: String,
  val artColor: String?,
  val artAccentColor: String? = null,
  val artMotif: CardMotif = CardMotif.CLASSIC,
  val portrait: Boolean = false,
  val kind: CardKind = CardKind.CREDIT,
  /**
   * A card the user added by hand; its quick action reads "Edit card" instead of "Manage wallet".
   */
  val custom: Boolean = false,
  val last4: String? = null,
)

/** The owned cards in wallet order (optionally filtered to [kind]), titled by the user's nickname where set. */
fun WalletUiState.deckCards(kind: CardKind? = null): ImmutableList<WalletDeckCard> {
  val owned = wallet.cards.associateBy { it.cardId }
  return ownedCards
    .filter { kind == null || it.kind == kind }
    .mapNotNull { card ->
      val o = owned[card.id] ?: return@mapNotNull null
      WalletDeckCard(
        id = card.id,
        title = o.nickname ?: card.name,
        name = card.name,
        issuer = card.issuer,
        network = card.displayNetwork(o),
        artColor = card.artColor,
        artAccentColor = card.artAccentColor,
        artMotif = card.artMotif,
        portrait = card.portrait,
        kind = card.kind,
        custom = card.custom,
        last4 = o.displayLast4,
      )
    }
    .toImmutableList()
}

/**
 * The owned cards as a CRED-style wallet. At rest the focused card sits full width at the top with
 * a "View details" pill, and the rest wait in a tapered stack above the dock. Tapping any stacked
 * card (the front one or a peek behind it) springs it up to the hero spot; tapping the hero opens
 * it. Scrolling down fans the stack out into a list of full-size cards; scrolling back to the top
 * re-stacks them with a spring. Swiping the hero left tilts it aside to uncover a 2x2 quick-action
 * grid; swiping right or tapping it flattens it again. The dock jumps to any card and, while the
 * deck is unfolded, rings the card nearest the top of the screen.
 *
 * Every card keeps one slot (`key(card.id)`) for life, placed in the layout phase, so focus changes
 * and the unfold animate the same nodes and scrolling never recomposes.
 */
@Composable
fun WalletCardDeck(
  cards: ImmutableList<WalletDeckCard>,
  onCard: (String) -> Unit,
  modifier: Modifier = Modifier,
  onManage: () -> Unit = {},
  /** Opens the custom-card editor for a hand-added card's "Edit card" quick action. */
  onEditCard: (String) -> Unit = {},
  onEvent: (WalletEvent) -> Unit = {},
  bottomInset: Dp = 0.dp,
) {
  if (cards.isEmpty()) return
  val haptics = rememberAppHaptics()
  val scope = rememberCoroutineScope()
  val scroll = rememberScrollState()
  val reveal = remember { Animatable(0f) }
  var focusId by rememberSaveable { mutableStateOf(cards.first().id) }
  val focus = cards.indexOfFirst { it.id == focusId }.takeIf { it >= 0 } ?: 0
  val count = cards.size
  val hero = cards[focus]
  val spatial = AppMotion.spatial<Float>()
  val settle = AppMotion.spatial<Float>(fast = true)
  val actionsShown by remember { derivedStateOf { reveal.value > 0.01f } }
  val collapsed by remember { derivedStateOf { scroll.value < 4 } }
  val quickLabel = stringResource(Res.string.wallet_quick_actions)

  val open: (String) -> Unit = { id ->
    haptics.tick()
    onCard(id)
  }
  val closeActions: () -> Unit = { scope.launch { reveal.animateTo(0f, spatial) } }
  val openActions: () -> Unit = {
    haptics.threshold()
    scope.launch { reveal.animateTo(1f, spatial) }
  }
  // Flatten the quick actions in this frame before navigating, so the card flies home untilted.
  val act: (() -> Unit) -> Unit = { block ->
    scope.launch(start = CoroutineStart.UNDISPATCHED) { reveal.snapTo(0f) }
    block()
  }

  BoxWithConstraints(modifier.fillMaxSize()) {
    val density = LocalDensity.current
    val viewportDp = if (constraints.hasBoundedHeight) maxHeight else FallbackViewport
    val dockTotal = DockBarHeight + bottomInset
    val anyPortrait = remember(cards) { cards.any { CardImages.effectivePortrait(it.id, it.portrait) } }
    val heroPortrait = CardImages.effectivePortrait(hero.id, hero.portrait)
    val geometry =
      remember(maxWidth, viewportDp, count, dockTotal, anyPortrait, heroPortrait, density) {
        with(density) {
          deckGeometry(
            maxWidth.toPx(),
            viewportDp.toPx(),
            count,
            dockTotal.toPx(),
            anyPortrait,
            heroPortrait,
          )
        }
      }
    val unfolded by
      remember(geometry) { derivedStateOf { geometry.progress(scroll.value) >= 0.5f } }
    // Rank of the unfolded card nearest the top of the viewport; changes only when it crosses a
    // card.
    val topRank by
      remember(geometry, count) {
        derivedStateOf {
          ((scroll.value - geometry.unfold) / geometry.pitch).roundToInt().coerceIn(0, count - 1)
        }
      }
    val revealPx = geometry.cardWidth * QUICK_SHIFT

    // Unfolding hides the quick-action grid, so flatten the hero rather than leave it tilted.
    LaunchedEffect(collapsed) { if (!collapsed && reveal.value > 0f) reveal.animateTo(0f, spatial) }

    // Settle a released scroll inside the unfold range to stacked or unfolded, never in between.
    LaunchedEffect(scroll, geometry) {
      val u = geometry.unfold.roundToInt()
      if (u <= 0) return@LaunchedEffect
      snapshotFlow { scroll.isScrollInProgress }
        .collect { moving ->
          val v = scroll.value
          if (!moving && v in 1 until u)
            launch { scroll.animateScrollTo(if (v < u / 2) 0 else u, settle) }
        }
    }

    val dragState = rememberDraggableState { delta ->
      scope.launch(start = CoroutineStart.UNDISPATCHED) {
        reveal.snapTo((reveal.value - delta / revealPx).coerceIn(0f, 1f))
      }
    }
    val heroModifier =
      Modifier.draggable(
          state = dragState,
          orientation = Orientation.Horizontal,
          enabled = collapsed,
          onDragStopped = { velocity ->
            val keep =
              when {
                velocity < -FLING_VELOCITY -> true
                velocity > FLING_VELOCITY -> false
                else -> reveal.value > OPEN_THRESHOLD
              }
            if (keep && reveal.value < 0.99f) haptics.threshold()
            reveal.animateTo(if (keep) 1f else 0f, spatial)
          },
        )
        .then(
          // The quick actions only exist on the folded deck, so TalkBack offers them only there.
          if (collapsed) {
            Modifier.semantics {
              customActions =
                listOf(
                  CustomAccessibilityAction(quickLabel) {
                    if (actionsShown) closeActions() else openActions()
                    true
                  }
                )
            }
          } else {
            Modifier
          }
        )

    Box(
      Modifier.fillMaxWidth().height(viewportDp).verticalScroll(scroll, enabled = !actionsShown)
    ) {
      Box(Modifier.fillMaxWidth().height(with(density) { geometry.contentHeight.toDp() })) {
        cards.forEachIndexed { index, card ->
          key(card.id) {
            val rank = (index - focus).mod(count)
            DeckSlot(
              card = card,
              rank = rank,
              count = count,
              geometry = geometry,
              scroll = { scroll.value },
              reveal = { reveal.value },
              onCardClick = {
                when {
                  rank == 0 && actionsShown -> closeActions()
                  rank == 0 || geometry.progress(scroll.value) >= 0.5f -> open(card.id)
                  else -> {
                    // A tapped stacked card rises to the hero spot, like pulling it from a wallet.
                    haptics.tick()
                    closeActions()
                    focusId = card.id
                  }
                }
              },
              onDetails = { if (rank == 0 && actionsShown) closeActions() else open(card.id) },
              cardModifier = if (rank == 0) heroModifier else Modifier,
              interactive = rank == 0 || (rank <= 3 && !actionsShown) || unfolded,
              pillShown = if (rank == 0) !actionsShown else unfolded,
            )
          }
        }
        if (actionsShown) {
          val gridWidth = with(density) { (geometry.cardWidth * 0.48f).toDp() }
          val gridHeight = with(density) { geometry.cardHeight.toDp() }
          QuickActionGrid(
            custom = hero.custom,
            progress = { reveal.value },
            onDetails = { act { onCard(hero.id) } },
            onEdit = { act { if (hero.custom) onEditCard(hero.id) else onManage() } },
            onRemove = {
              haptics.confirm()
              val next = cards.getOrNull((focus + 1).mod(count))?.takeIf { it.id != hero.id }
              if (next != null) focusId = next.id
              scope.launch { reveal.snapTo(0f) }
              onEvent(WalletEvent.ToggleCard(hero.id))
            },
            modifier =
              Modifier.zIndex(count - 0.5f)
                .offset {
                  IntOffset(
                    (geometry.left + geometry.cardWidth * 0.52f).roundToInt(),
                    geometry.topPad.roundToInt(),
                  )
                }
                .width(gridWidth)
                .heightIn(min = gridHeight),
          )
        }
      }
    }

    WalletCardDock(
      cards = cards,
      activeId = { if (unfolded) cards[(focus + topRank).mod(count)].id else hero.id },
      overview = !unfolded,
      onAll = {
        closeActions()
        scope.launch { scroll.animateScrollTo(0, spatial) }
      },
      onThumb = { id ->
        val index = cards.indexOfFirst { it.id == id }
        if (unfolded && index >= 0) {
          val rank = (index - focus).mod(count)
          scope.launch {
            scroll.animateScrollTo((geometry.unfold + rank * geometry.pitch).roundToInt(), spatial)
          }
        } else if (id != focusId) {
          haptics.tick()
          focusId = id
          closeActions()
        } else if (actionsShown) {
          closeActions()
        }
      },
      onManage = onManage,
      bottomInset = bottomInset,
      modifier = Modifier.align(Alignment.BottomCenter).renderAboveSharedCards(zIndexInOverlay = 2f),
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletCardDeckLightPreview() {
  PreviewHost(dark = false) {
    Box(Modifier.height(720.dp)) { WalletCardDeck(sampleDeckCards(), onCard = {}) }
  }
}

@Preview(showBackground = true)
@Composable
private fun WalletCardDeckDarkPreview() {
  PreviewHost(dark = true) {
    Box(Modifier.height(720.dp)) { WalletCardDeck(sampleDeckCards(), onCard = {}) }
  }
}

/** The preview wallet plus a drawn-art card, so the deck shows a hero and a two-card stack. */
fun sampleDeckCards(): ImmutableList<WalletDeckCard> =
  (sampleWalletState().deckCards() +
      WalletDeckCard(
        id = "sample-gold",
        title = "Gold Rewards",
        name = "Gold Rewards",
        issuer = "Sample Bank",
        network = "RuPay",
        artColor = null,
        custom = true,
      ))
    .toImmutableList()
