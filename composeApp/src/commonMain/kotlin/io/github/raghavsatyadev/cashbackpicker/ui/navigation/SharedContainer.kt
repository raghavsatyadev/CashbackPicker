package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import io.github.raghavsatyadev.appkit.nav3.rememberSeekableSharedContentState
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigationevent.NavigationEventTransitionState.InProgress
import androidx.navigationevent.compose.NavigationEventState
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled

/** The [SharedTransitionScope] around the nav host, or null outside it (previews, two-pane). */
// The wallet card and the detail screen sit several layers below the nav host; a parameter would
// have to pass through every screen in between.
@Suppress("CompositionLocalAllowlist")
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The visibility scope of the nav entry this content is in, or null outside the nav host. */
@Suppress("CompositionLocalAllowlist")
val LocalEntryVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Live predictive-back progress (`0f..1f`) for the active top entry; `0f` everywhere else. */
@Suppress("CompositionLocalAllowlist")
val LocalPredictiveBackProgress = staticCompositionLocalOf<() -> Float> { { 0f } }

/**
 * Remembers the screen on the other side of the current move, so tab roots share cards only with the
 * screens their cards open: the same card sits on several screens, and matching it anywhere else
 * would tear it out of its panel.
 */
@Stable
class TabCardSharing {
  private var top by mutableStateOf<NavKey?>(null)
  private var previous by mutableStateOf<NavKey?>(null)
  private var backInProgress = false
  private var backProgress: () -> Float = { 0f }

  /**
   * [inProgress] is true while a back gesture is under the finger. From then on, even if it is
   * cancelled and settles back, the other screen is the one below the top, not the last one shown.
   */
  fun update(stack: List<NavKey>, inProgress: Boolean, progress: () -> Float = { 0f }) {
    backProgress = progress
    val key = stack.lastOrNull()
    if (key != top) {
      previous = top
      top = key
    } else if (inProgress && !backInProgress) {
      previous = stack.getOrNull(stack.lastIndex - 1)
    }
    backInProgress = inProgress
  }

  /** Live predictive-back progress (`0f..1f`) when [route] is the active top entry, else `0f`. */
  fun progressFor(route: NavKey): () -> Float = { if (top == route) backProgress() else 0f }

  /**
   * [LocalNavAnimatedContentScope] for the payment screen [route], or null unless it stays put or
   * moves to or from a card's details: coming from Home or going to Manage wallet, the same card
   * must not fly across.
   */
  @Composable
  fun scopeForPick(route: NavKey): AnimatedVisibilityScope? {
    val scope = LocalNavAnimatedContentScope.current
    val other = if (top == route) previous else top
    val settled = top == route && !scope.transition.isRunning
    return scope.takeIf { settled || other is CardDetailRoute }
  }

  /**
   * [LocalNavAnimatedContentScope] for tab [root], or null unless it stays put or moves to or from a
   * card's details or What-if.
   */
  @Composable
  fun scopeFor(root: NavKey): AnimatedVisibilityScope? {
    val scope = LocalNavAnimatedContentScope.current
    val other = if (top == root) previous else top
    val settled = top == root && !scope.transition.isRunning
    return scope.takeIf { settled || other is CardDetailRoute || other is WhatIfRoute }
  }
}

/** Keeps [sharing] up to date. Call before the nav host, so its entries read this move. */
@Composable
fun TrackCardSharing(
  sharing: TabCardSharing,
  stack: List<NavKey>,
  backState: NavigationEventState<*>,
) {
  val inProgress by remember(backState) { derivedStateOf { backState.transitionState is InProgress } }
  val progress =
    remember(backState) {
      {
        val ts = backState.transitionState
        if (ts is InProgress) ts.latestEvent.progress.coerceIn(0f, 1f) else 0f
      }
    }
  sharing.update(stack, inProgress, progress)
}

private const val GROWS = "cashback.containerTransform"
private const val CARD_HOST = "cashback.cardHost"
private const val GROWS_WHAT_IF = "cashback.whatIfTransform"
private const val WHAT_IF_HOST = "cashback.whatIfHost"

/** Entry metadata: a screen that grows out of the card that opened it. */
val growsFromCard: Map<String, Any> = mapOf(GROWS to true)

/** Entry metadata: a screen whose items can open [growsFromCard] via shared card bounds. */
val cardHost: Map<String, Any> = mapOf(CARD_HOST to true)

/**
 * True for a single-pane scene whose screen grows out of a card. In the two-pane layout the list
 * and the detail are on screen together, so the scene holds two entries and nothing grows.
 */
fun Scene<*>.grows(): Boolean = entries.size == 1 && entries.single().metadata[GROWS] == true

/** True when this scene contains cards wired with [cardContainerKey] shared bounds. */
fun Scene<*>.hostsCard(): Boolean = entries.any { it.metadata[CARD_HOST] == true }

/** Entry metadata: the What-if screen, which grows out of the Insights What-if card. */
val growsFromWhatIf: Map<String, Any> = mapOf(GROWS_WHAT_IF to true)

/** Entry metadata: a screen holding the What-if card wired with [WHAT_IF_CONTAINER_KEY]. */
val whatIfHost: Map<String, Any> = mapOf(WHAT_IF_HOST to true)

/** True for a single-pane scene whose screen grows out of the What-if card (see [grows]). */
fun Scene<*>.growsWhatIf(): Boolean =
  entries.size == 1 && entries.single().metadata[GROWS_WHAT_IF] == true

/** True when this scene contains the What-if card wired with [WHAT_IF_CONTAINER_KEY]. */
fun Scene<*>.hostsWhatIf(): Boolean = entries.any { it.metadata[WHAT_IF_HOST] == true }

/** The outer container shared by the Insights What-if card and the What-if screen. */
const val WHAT_IF_CONTAINER_KEY = "what-if-entry"

/** The outer container of card [cardId]: its card tile and its full detail screen. */
fun cardContainerKey(cardId: String): String = "card-$cardId"

/** The card artwork shared between a card item and the Card Details hero. */
fun cardArtKey(cardId: String): String = "card-$cardId-art"

/** The reward-rate badge shared between a card item and the Card Details hero. */
fun cardBadgeKey(cardId: String): String = "card-$cardId-badge"

internal const val CONTAINER_DURATION_MS = 260
internal const val HOLD_DELAY_MS = 180
internal const val HOLD_FADE_MS = 80

/**
 * Fixed-length fade for non-shared content. A spring has no duration, so a predictive back gesture
 * (which seeks the transition by duration) could not scrub it under the finger.
 */
private const val CONTENT_FADE_MS = 90

private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val CardCorner: Dp = 24.dp

/**
 * Corner of the Insights What-if card (`MaterialTheme.shapes.extraLarge`) and its screen's start.
 */
val WHAT_IF_CORNER: Dp = 32.dp

private val ContainerBoundsTransform = BoundsTransform { _, _ ->
  tween(CONTAINER_DURATION_MS, easing = Emphasized)
}
private val FullScreenEnter = fadeIn(tween(120))
// The screen hands over to the card while it is still shrinking; a later start leaves an empty tile.
private val FullScreenExit = fadeOut(tween(90, delayMillis = 60))
private val CardEnter = fadeIn(tween(90, delayMillis = 60))
private val CardExit = fadeOut(tween(80))
// Keep one opaque copy of card art throughout the shared bounds flight so dark surfaces never bleed through.
private val CardArtEnter = fadeIn(tween(CONTAINER_DURATION_MS / 2, easing = Emphasized))
private val CardArtExit = fadeOut(tween(1, delayMillis = CONTAINER_DURATION_MS - 1))

/**
 * Reads live predictive-back progress while [visibility] is still targeting [EnterExitState.Visible],
 * and freezes the peak progress once the exit commits so releasing a back swipe never flashes
 * content or square corners back in for a frame while `visibility.transition` takes over.
 */
@Composable
private fun rememberLatchedBackProgress(visibility: AnimatedVisibilityScope): () -> Float {
  val backProgress = LocalPredictiveBackProgress.current
  val latched = remember(visibility) { FloatArray(1) }
  return remember(visibility, backProgress) {
    {
      if (visibility.transition.targetState == EnterExitState.Visible) {
        val live = backProgress().coerceIn(0f, 1f)
        latched[0] = live
        live
      } else {
        latched[0]
      }
    }
  }
}

/**
 * A container transform: the wallet card and the detail screen mark their containers with the same
 * [key], and the screen grows out of the card. Back plays the same motion in reverse, for the back
 * arrow, the Back key and the edge swipe alike (NavDisplay seeks it under the finger).
 *
 * Each side keeps its own final layout, clipped by the moving bounds, so text never reflows
 * mid-flight. The [fullScreen] side rounds its corners from [corner] to square as it opens. Under
 * Nav3 1.3 `DeferredAnimatedContent`, `visibility.transition` stays at `Visible` during a live
 * predictive-back drag while `SeekToTarget` shrinks `bounds`, so the overlay clip also reads live
 * back progress and shrink ratio in the draw phase to keep all four corners rounded throughout.
 */
@Composable
fun Modifier.sharedContainer(
  key: String,
  fullScreen: Boolean = false,
  corner: Dp = CardCorner,
): Modifier {
  val transition = LocalSharedTransitionScope.current ?: return this
  val visibility = LocalEntryVisibilityScope.current ?: return this
  if (!LocalAnimationsEnabled.current) return this
  val animatedCornerState =
    visibility.transition.animateDp(
      transitionSpec = { tween(CONTAINER_DURATION_MS, easing = Emphasized) },
      label = "container-corner",
    ) {
      if (fullScreen && it == EnterExitState.Visible) 0.dp else corner
    }
  val latchedBack = rememberLatchedBackProgress(visibility)
  val fullWidthPx = remember(key) { FloatArray(1) }
  val overlayClip =
    remember(transition, key, fullScreen, corner, animatedCornerState, latchedBack) {
      if (!fullScreen) transition.OverlayClip(RoundedCornerShape(corner))
      else
        DynamicCornerClip { bounds, density ->
          val animPx = with(density) { animatedCornerState.value.toPx() }
          val targetPx = with(density) { corner.toPx() }
          val backRamp = (latchedBack() / 0.14f).coerceIn(0f, 1f)
          val fullW = fullWidthPx[0]
          val shrinkRamp =
            if (fullW > 1f) ((1f - bounds.width / fullW) / 0.08f).coerceIn(0f, 1f) else 0f
          maxOf(animPx, targetPx * maxOf(backRamp, shrinkRamp))
        }
    }
  val backdrop = MaterialTheme.colorScheme.background
  return with(transition) {
    val sharedState = rememberSeekableSharedContentState(key = key)
    this@sharedContainer
      .then(if (fullScreen) Modifier.onSizeChanged { if (it.width > fullWidthPx[0]) fullWidthPx[0] = it.width.toFloat() } else Modifier)
      .sharedBounds(
        sharedContentState = sharedState,
        animatedVisibilityScope = visibility,
        enter = if (fullScreen) FullScreenEnter else CardEnter,
        exit = if (fullScreen) FullScreenExit else CardExit,
        boundsTransform = ContainerBoundsTransform,
        resizeMode =
          SharedTransitionScope.ResizeMode.scaleToBounds(
            ContentScale.FillWidth,
            Alignment.TopCenter,
          ),
        clipInOverlayDuringTransition = overlayClip,
      )
      .skipToLookaheadSize()
      .then(
        if (fullScreen) {
          Modifier.graphicsLayer {
              val backCorner = corner * (latchedBack() / 0.14f).coerceIn(0f, 1f)
              val effectiveCorner = maxOf(animatedCornerState.value, backCorner)
              if (sharedState.isMatchFound && effectiveCorner > 0.dp) {
                shape = RoundedCornerShape(effectiveCorner)
                clip = true
              }
            }
            .drawBehind {
              val p = latchedBack()
              val backdropAlpha = (1f - ((p - 0.35f) / 0.45f).coerceIn(0f, 1f))
              if (backdropAlpha > 0.01f) drawRect(backdrop.copy(alpha = backdrop.alpha * backdropAlpha))
            }
        } else {
          Modifier
        }
      )
  }
}

/**
 * Fades non-shared content (back arrow, title, rows, captions, fee lines) out fast while its entry
 * leaves, including during a live predictive back gesture, so only the shared card art and badge
 * fly home. Fades back in on enter or cancel. Does nothing outside the nav host or with animations off.
 */
@Composable
fun Modifier.entryContentFade(): Modifier {
  val visibility = LocalEntryVisibilityScope.current ?: return this
  if (LocalSharedTransitionScope.current == null) return this
  if (!LocalAnimationsEnabled.current) return this
  val spec = tween<Float>(CONTENT_FADE_MS)
  val alphaState =
    visibility.transition.animateFloat(transitionSpec = { spec }, label = "entry-content-fade") {
      if (it == EnterExitState.Visible) 1f else 0f
    }
  val latchedBack = rememberLatchedBackProgress(visibility)
  return graphicsLayer {
    val gestureAlpha = (1f - latchedBack() / 0.22f).coerceIn(0f, 1f)
    this.alpha = minOf(alphaState.value, gestureAlpha)
  }
}

/**
 * [visible] while this entry is on screen, easing to [leaving] as it enters or leaves (including a
 * predictive back gesture) on the same fast curve as [entryContentFade]. Lets a tinted backdrop
 * blend into the surface behind it so no coloured band is left around a shrinking card. Read the
 * returned lambda in the draw phase (`drawBehind`), so the fade never recomposes the screen. Gives
 * [visible] outside the nav host or with animations off.
 */
@Composable
fun entryFadeColor(visible: Color, leaving: Color): () -> Color {
  val visibility = LocalEntryVisibilityScope.current ?: return { visible }
  if (LocalSharedTransitionScope.current == null) return { visible }
  if (!LocalAnimationsEnabled.current) return { visible }
  val spec = tween<Color>(CONTENT_FADE_MS)
  val color =
    visibility.transition.animateColor(transitionSpec = { spec }, label = "entry-color-fade") {
      if (it == EnterExitState.Visible) visible else leaving
    }
  val latchedBack = rememberLatchedBackProgress(visibility)
  return {
    val p = (latchedBack() / 0.22f).coerceIn(0f, 1f)
    if (p <= 0.001f) color.value else lerp(color.value, leaving, p)
  }
}

/**
 * Shared card artwork flying on top of [sharedContainer] between a card item and Card Details.
 * Scales smoothly with `ContentScale.Fit` so small tiles and the hero card morph without
 * distortion.
 */
@Composable
fun Modifier.sharedCardArt(cardId: String, corner: Dp = 12.dp): Modifier {
  val transition = LocalSharedTransitionScope.current ?: return this
  val visibility = LocalEntryVisibilityScope.current ?: return this
  if (!LocalAnimationsEnabled.current) return this
  return with(transition) {
    this@sharedCardArt.sharedBounds(
      sharedContentState = rememberSeekableSharedContentState(key = cardArtKey(cardId)),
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

/**
 * Keeps persistent chrome (such as the Wallet bottom dock) above flying [sharedCardArt] elements
 * while this entry is the transition target, so a stacked card slides behind the dock instead of
 * drawing over it and snapping behind when the transition settles.
 */
@Composable
fun Modifier.renderAboveSharedCards(zIndexInOverlay: Float = 2f): Modifier {
  val transition = LocalSharedTransitionScope.current ?: return this
  val visibility = LocalEntryVisibilityScope.current ?: return this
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

/**
 * Shared reward-rate pill flying as a single [sharedElement] on top of [sharedContainer] between a
 * Wallet card and the Card Details hero. With [fadeWhenAlone] it fades like the other content when
 * the other screen has no matching pill (the Home card), instead of staying behind on its own.
 */
@Composable
fun Modifier.sharedCardBadge(cardId: String, fadeWhenAlone: Boolean = false): Modifier {
  val transition = LocalSharedTransitionScope.current ?: return this
  val visibility = LocalEntryVisibilityScope.current ?: return this
  if (!LocalAnimationsEnabled.current) return this
  val state = with(transition) { rememberSeekableSharedContentState(key = cardBadgeKey(cardId)) }
  val alone =
    visibility.transition.animateFloat(
      transitionSpec = { tween(CONTENT_FADE_MS) },
      label = "badge-alone-fade",
    ) {
      if (it == EnterExitState.Visible) 1f else 0f
    }
  return with(transition) {
    this@sharedCardBadge.sharedElement(
        sharedContentState = state,
        animatedVisibilityScope = visibility,
        boundsTransform = ContainerBoundsTransform,
        zIndexInOverlay = 1f,
        clipInOverlayDuringTransition = NoClip,
      )
      .skipToLookaheadSize()
      .graphicsLayer { alpha = if (fadeWhenAlone && !state.isMatchFound) alone.value else 1f }
  }
}

/** Zero-allocation draw-phase rounded overlay clip driven by live bounds and predictive-back progress. */
private class DynamicCornerClip(
  private val radiusPx: (bounds: Rect, density: Density) -> Float,
) : SharedTransitionScope.OverlayClip {
  private val path = Path()

  override fun getClipPath(
    sharedContentState: SharedTransitionScope.SharedContentState,
    bounds: Rect,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Path? {
    val r = radiusPx(bounds, density)
    if (r <= 0.5f) return null
    path.rewind()
    path.addRoundRect(RoundRect(bounds, CornerRadius(r, r)))
    return path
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
