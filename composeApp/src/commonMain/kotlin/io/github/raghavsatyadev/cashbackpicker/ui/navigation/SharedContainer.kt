@file:OptIn(ExperimentalSharedTransitionApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import io.github.raghavsatyadev.appkit.nav.DefaultCardCorner
import io.github.raghavsatyadev.appkit.nav.LocalNavAnimatedVisibilityScope
import io.github.raghavsatyadev.appkit.nav.LocalSharedTransitionScope
import io.github.raghavsatyadev.appkit.nav.sharedContainer as appKitSharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled

/** The outer container shared by the Insights What-if card and the What-if screen. */
const val WHAT_IF_CONTAINER_KEY = "what-if-entry"

/** The outer container of card [cardId]: its card tile and its full detail screen. */
fun cardContainerKey(cardId: String): String = "card-$cardId"

/** The card artwork shared between a card item and the Card Details hero. */
fun cardArtKey(cardId: String): String = "card-$cardId-art"

/** The reward-rate badge shared between a card item and the Card Details hero. */
fun cardBadgeKey(cardId: String): String = "card-$cardId-badge"

internal const val CONTAINER_DURATION_MS = 260
private const val CONTENT_FADE_MS = 90

private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Corner of the Insights What-if card (`MaterialTheme.shapes.extraLarge`) and its screen's start. */
val WHAT_IF_CORNER: Dp = 32.dp

private val ContainerBoundsTransform = BoundsTransform { _, _ ->
  tween(CONTAINER_DURATION_MS, easing = Emphasized)
}
private val CardArtEnter = fadeIn(tween(CONTAINER_DURATION_MS / 2, easing = Emphasized))
private val CardArtExit = fadeOut(tween(1, delayMillis = CONTAINER_DURATION_MS - 1))

/**
 * Provides [scope] to card-host screens when idle or transitioning directly with [CardDetailRoute]
 * (or [WhatIfRoute] when [allowWhatIf] is true), preventing cards owned across multiple tabs from
 * flying across the screen during peer tab switches.
 */
@Composable
internal fun ProvideCardHostVisibility(
  navController: NavHostController,
  scope: AnimatedVisibilityScope,
  allowWhatIf: Boolean = false,
  content: @Composable () -> Unit,
) {
  val visible by navController.visibleEntries.collectAsState()
  val shareActive =
    visible.size <= 1 ||
      visible.any { entry ->
        entry.destination.hasRoute<CardDetailRoute>() ||
          (allowWhatIf && entry.destination.hasRoute<WhatIfRoute>())
      }
  CompositionLocalProvider(
    LocalNavAnimatedVisibilityScope provides scope.takeIf { shareActive },
    content = content,
  )
}

/**
 * Pure Compose container transform paired with `NavHost`'s `SeekableTransitionState`.
 * `NavHost` scrubs the `Transition` clock directly under the finger during predictive back.
 */
@Composable
fun Modifier.sharedContainer(
  key: String,
  fullScreen: Boolean = false,
  corner: Dp = DefaultCardCorner,
): Modifier {
  if (!LocalAnimationsEnabled.current) return this
  return appKitSharedContainer(
    key = key,
    fullScreen = fullScreen,
    cardCorner = corner,
    backdrop = if (fullScreen) MaterialTheme.colorScheme.background else Color.Unspecified,
    durationMillis = CONTAINER_DURATION_MS,
  )
}

/**
 * Fades non-shared content out quickly while its entry enters or leaves (including live predictive
 * back scrubbing via `SeekableTransitionState`).
 */
@Composable
fun Modifier.entryContentFade(): Modifier {
  val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
  if (LocalSharedTransitionScope.current == null || !LocalAnimationsEnabled.current) return this
  val alpha by
    visibility.transition.animateFloat(
      transitionSpec = { tween(CONTENT_FADE_MS) },
      label = "entry-content-fade",
    ) { state ->
      if (state == EnterExitState.Visible) 1f else 0f
    }
  return graphicsLayer { this.alpha = alpha }
}

/**
 * [visible] while this entry is settled on screen, easing to [leaving] as it enters or leaves
 * (scrubbed directly by `SeekableTransitionState` during predictive back).
 */
@Composable
fun entryFadeColor(visible: Color, leaving: Color): () -> Color {
  val visibility = LocalNavAnimatedVisibilityScope.current ?: return { visible }
  if (LocalSharedTransitionScope.current == null || !LocalAnimationsEnabled.current) return { visible }
  val color =
    visibility.transition.animateColor(
      transitionSpec = { tween(CONTENT_FADE_MS) },
      label = "entry-color-fade",
    ) { state ->
      if (state == EnterExitState.Visible) visible else leaving
    }
  return { color.value }
}

/** Shared card artwork flying on top of [sharedContainer] between a card item and Card Details. */
@Composable
fun Modifier.sharedCardArt(cardId: String, corner: Dp = 12.dp): Modifier {
  val transition = LocalSharedTransitionScope.current ?: return this
  val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
  if (!LocalAnimationsEnabled.current) return this
  return with(transition) {
    this@sharedCardArt.sharedBounds(
      sharedContentState = rememberSharedContentState(key = cardArtKey(cardId)),
      animatedVisibilityScope = visibility,
      enter = CardArtEnter,
      exit = CardArtExit,
      boundsTransform = ContainerBoundsTransform,
      resizeMode =
        SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Fit, Alignment.Center),
      zIndexInOverlay = 1f,
      clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(corner)),
    )
  }
}

/** Keeps persistent chrome (such as the Wallet bottom dock) above flying [sharedCardArt] elements. */
@Composable
fun Modifier.renderAboveSharedCards(zIndexInOverlay: Float = 2f): Modifier {
  val transition = LocalSharedTransitionScope.current ?: return this
  val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
  if (!LocalAnimationsEnabled.current) return this
  return with(transition) {
    this@renderAboveSharedCards.renderInSharedTransitionScopeOverlay(
      renderInOverlay = {
        isTransitionActive && visibility.transition.targetState == EnterExitState.Visible
      },
      zIndexInOverlay = zIndexInOverlay,
    )
  }
}

/** Shared reward-rate pill flying as a [sharedElement] on top of [sharedContainer]. */
@Composable
fun Modifier.sharedCardBadge(cardId: String, fadeWhenAlone: Boolean = false): Modifier {
  val transition = LocalSharedTransitionScope.current ?: return this
  val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
  if (!LocalAnimationsEnabled.current) return this
  val state = with(transition) { rememberSharedContentState(key = cardBadgeKey(cardId)) }
  val alone by
    visibility.transition.animateFloat(
      transitionSpec = { tween(CONTENT_FADE_MS) },
      label = "badge-alone-fade",
    ) { target ->
      if (target == EnterExitState.Visible) 1f else 0f
    }
  return with(transition) {
    this@sharedCardBadge
      .sharedElement(
        sharedContentState = state,
        animatedVisibilityScope = visibility,
        boundsTransform = ContainerBoundsTransform,
        zIndexInOverlay = 1f,
        clipInOverlayDuringTransition = NoClip,
      )
      .skipToLookaheadSize()
      .graphicsLayer { alpha = if (fadeWhenAlone && !state.isMatchFound) alone else 1f }
  }
}

/** No clip in the overlay so the flying badge never loses its edges mid-flight. */
private object NoClip : SharedTransitionScope.OverlayClip {
  override fun getClipPath(
    sharedContentState: SharedTransitionScope.SharedContentState,
    bounds: Rect,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Path? = null
}
