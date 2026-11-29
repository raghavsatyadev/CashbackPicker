package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigationevent.NavigationEvent
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled

typealias NavSpec = AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform

typealias PredictiveNavSpec =
  AnimatedContentTransitionScope<Scene<NavKey>>.(Int) -> ContentTransform

/**
 * Screen-to-screen motion. Forward: the new screen slides in over the old one, which drifts left
 * behind it. Back: the top screen slides off to the right, uncovering the one below as it drifts
 * back into place. A predictive back swipe shrinks the top screen and moves it toward the edge the
 * finger left; it only fades in the last stretch, so it stays solid while the user is dragging.
 *
 * Screens are opaque, so nothing fades during a slide: fading the outgoing screen made it vanish in
 * a frame or two and turned back into a cut. Slides use a fixed-length emphasized tween rather than
 * the expressive spring: a bouncy spring overshoots a full-width slide (a gap at the edge), and
 * NavDisplay seeks predictive back by duration. With animations off every change is a plain cut.
 */
class NavMotion(
  val push: NavSpec,
  val pop: NavSpec,
  val predictivePop: PredictiveNavSpec,
)

private const val DURATION = 400
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

@Composable
fun rememberNavMotion(): NavMotion {
  if (!LocalAnimationsEnabled.current) {
    val none: NavSpec = { ContentTransform(EnterTransition.None, ExitTransition.None) }
    return NavMotion(none, none) { ContentTransform(EnterTransition.None, ExitTransition.None) }
  }
  val slide = tween<IntOffset>(DURATION, easing = Emphasized)
  return NavMotion(
    push = {
      slideInHorizontally(slide) { it } togetherWith slideOutHorizontally(slide) { -it / 4 }
    },
    pop = {
      slideInHorizontally(slide) { -it / 4 } togetherWith slideOutHorizontally(slide) { it }
    },
    predictivePop = { edge ->
      // Swiping from the left edge moves right, right edge moves left, 3-button back scales
      // centered.
      val toward =
        when (edge) {
          NavigationEvent.EDGE_LEFT -> 1
          NavigationEvent.EDGE_RIGHT -> -1
          else -> 0
        }
      val pivotX =
        when (edge) {
          NavigationEvent.EDGE_LEFT -> 0.75f
          NavigationEvent.EDGE_RIGHT -> 0.25f
          else -> 0.5f
        }
      val linearOffset = tween<IntOffset>(DURATION, easing = LinearEasing)
      val linearFloat = tween<Float>(DURATION, easing = LinearEasing)
      (scaleIn(linearFloat, initialScale = 0.94f) +
        slideInHorizontally(linearOffset) { -toward * (it / 12) } +
        fadeIn(linearFloat, initialAlpha = 0.85f)) togetherWith
        (scaleOut(
          linearFloat,
          targetScale = 0.88f,
          transformOrigin = TransformOrigin(pivotX, 0.5f),
        ) +
          slideOutHorizontally(linearOffset) { toward * (it / 8) } +
          fadeOut(tween(DURATION / 3, delayMillis = DURATION * 2 / 3, easing = LinearEasing)))
    },
  )
}
