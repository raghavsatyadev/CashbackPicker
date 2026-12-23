package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.IntOffset
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled

typealias NavSpec = AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform

typealias PredictiveNavSpec =
  AnimatedContentTransitionScope<Scene<NavKey>>.(Int) -> ContentTransform

/**
 * Screen-to-screen motion. Forward: the new screen slides in over the old one, which drifts left
 * behind it. Back and predictive back play the exact reverse: the top screen slides off to the
 * right, uncovering the one below as it drifts back into place.
 *
 * Screens are opaque, so nothing fades during a slide: fading the outgoing screen made it vanish in
 * a frame or two and turned back into a cut. Slides use a fixed-length emphasized tween rather than
 * the expressive spring: a bouncy spring overshoots a full-width slide (a gap at the edge), and
 * NavDisplay seeks predictive back linearly by duration. With animations off every change is a
 * plain cut.
 *
 * Predictive back (edge swipe, and from Android 16 the Back key too) uses exactly [pop]. NavDisplay
 * seeks this spec during the gesture and AnimatedContent keeps it for the committed pop, so any
 * other curve (a linear one, say) makes a system back look different from the in-app back arrow.
 *
 * Switching tabs (Home or a tab root to another tab root) is not a push: it plays the M3
 * fade-through instead, so the bar and rail feel like peers rather than a stack. Tapping Home pops
 * the other tab, so [rememberNavMotion] asks `isTabTap` to tell that apart from a back, which keeps
 * the slide and still matches the back arrow.
 */
class NavMotion(
  val push: NavSpec,
  val pop: NavSpec,
  val predictivePop: PredictiveNavSpec,
)

private const val DURATION = 360
private const val TAB_ROOT = "cashback.tabRoot"

/** Entry metadata: Home and the bar/rail tab roots, which fade through to each other. */
val tabRoot: Map<String, Any> = mapOf(TAB_ROOT to true)

private fun Scene<NavKey>.isTabRoot(): Boolean =
  entries.lastOrNull()?.metadata?.get(TAB_ROOT) == true

/** M3 fade-through: the old tab fades out fast, then the new one fades in from 92% scale. */
private fun fadeThrough(): ContentTransform =
  (fadeIn(tween(210, delayMillis = 90)) +
    scaleIn(tween(210, delayMillis = 90), initialScale = 0.92f)) togetherWith fadeOut(tween(90))

/**
 * Container-transform scene hold: keeps the entering transition running for the full shared-bounds
 * duration (with `initialAlpha = 0.99f` rather than `EnterTransition.None`, which would snap bounds
 * at the end) while the underlying list stays visible behind the expanding or collapsing card.
 */
private fun hold(): ContentTransform =
  fadeIn(tween(CONTAINER_DURATION_MS), initialAlpha = 0.99f) togetherWith
    fadeOut(tween(HOLD_FADE_MS, delayMillis = HOLD_DELAY_MS))

/**
 * True when this single-pane scene is a container transform out of an item on [host]: Card Details
 * from a wallet or What-if card row, or the What-if screen from the Insights What-if card. Push
 * checks `target.shrinksInto(initial)`; pop and predictive pop check `initial.shrinksInto(target)`.
 */
private fun Scene<NavKey>.shrinksInto(host: Scene<NavKey>): Boolean =
  (grows() && host.hostsCard()) || (growsWhatIf() && host.hostsWhatIf())

private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * [containerTransforms] is false when no shared scope is installed (the two-pane layout): a hold
 * without shared bounds would play as a cut, so those changes slide like any other push or pop.
 */
@Composable
fun rememberNavMotion(
  containerTransforms: Boolean = true,
  isTabTap: () -> Boolean = { false },
): NavMotion {
  val animationsEnabled = LocalAnimationsEnabled.current
  val tabTap = rememberUpdatedState(isTabTap)
  return remember(animationsEnabled, containerTransforms) {
    if (animationsEnabled) slideMotion(containerTransforms) { tabTap.value() } else noMotion()
  }
}

private fun noMotion(): NavMotion {
  val none: NavSpec = { ContentTransform(EnterTransition.None, ExitTransition.None) }
  return NavMotion(none, none) { ContentTransform(EnterTransition.None, ExitTransition.None) }
}

private fun slideMotion(containerTransforms: Boolean, isTabTap: () -> Boolean): NavMotion {
  val slide = tween<IntOffset>(DURATION, easing = Emphasized)
  // Top screen slides off to the right, the one below drifts back from -1/4.
  fun reverse(spec: FiniteAnimationSpec<IntOffset>): ContentTransform =
    slideInHorizontally(spec) { -it / 4 } togetherWith slideOutHorizontally(spec) { it }
  val popTransform: NavSpec = {
    if (containerTransforms && initialState.shrinksInto(targetState)) hold() else reverse(slide)
  }
  return NavMotion(
    push = {
      when {
        containerTransforms && targetState.shrinksInto(initialState) -> hold()
        initialState.isTabRoot() && targetState.isTabRoot() -> fadeThrough()
        else ->
          slideInHorizontally(slide) { it } togetherWith slideOutHorizontally(slide) { -it / 4 }
      }
    },
    pop = {
      if (isTabTap() && initialState.isTabRoot() && targetState.isTabRoot()) fadeThrough()
      else popTransform()
    },
    predictivePop = { popTransform() },
  )
}
