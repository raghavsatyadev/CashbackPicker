package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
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
  val linearSlide = tween<IntOffset>(DURATION, easing = LinearEasing)
  return NavMotion(
    push = {
      slideInHorizontally(slide) { it } togetherWith slideOutHorizontally(slide) { -it / 4 }
    },
    pop = {
      slideInHorizontally(slide) { -it / 4 } togetherWith slideOutHorizontally(slide) { it }
    },
    predictivePop = {
      slideInHorizontally(linearSlide) { -it / 4 } togetherWith
        slideOutHorizontally(linearSlide) { it }
    },
  )
}
