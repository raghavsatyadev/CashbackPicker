package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.scene.Scene
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled

/** The [SharedTransitionScope] around the nav host, or null outside it (previews, two-pane). */
// The wallet card and the detail screen sit several layers below the nav host; a parameter would
// have to pass through every screen in between.
@Suppress("CompositionLocalAllowlist")
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The visibility scope of the nav entry this content is in, or null outside the nav host. */
@Suppress("CompositionLocalAllowlist")
val LocalEntryVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

private const val GROWS = "cashback.containerTransform"

/** Entry metadata: a screen that grows out of the card that opened it. */
val growsFromCard: Map<String, Any> = mapOf(GROWS to true)

/**
 * True for a single-pane scene whose screen grows out of a card. In the two-pane layout the list
 * and the detail are on screen together, so the scene holds two entries and nothing grows.
 */
fun Scene<*>.grows(): Boolean = entries.size == 1 && entries.single().metadata[GROWS] == true

/** The container of card [cardId]: its row in the wallet and its detail screen. */
fun cardContainerKey(cardId: String): String = "card-$cardId"

private const val DURATION = 400
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val CardCorner: Dp = 24.dp

/**
 * A container transform: the wallet card and the detail screen mark their containers with the same
 * [key], and the screen grows out of the card. Back plays the same motion in reverse, for the back
 * arrow, the Back key and the edge swipe alike (NavDisplay seeks it under the finger).
 *
 * Each side keeps its own final layout, clipped by the moving bounds, so text never reflows
 * mid-flight. The [fullScreen] side rounds its corners from the card's to square as it opens.
 * Does nothing outside the nav host, in the two-pane layout, or with animations off.
 */
@Composable
fun Modifier.sharedContainer(key: String, fullScreen: Boolean = false): Modifier {
  val transition = LocalSharedTransitionScope.current ?: return this
  val visibility = LocalEntryVisibilityScope.current ?: return this
  if (!LocalAnimationsEnabled.current) return this
  // The screen stays opaque while it shrinks and fades only at the end, where the card fades
  // back in; on open the card fades out fast and the screen fades in.
  val enter = if (fullScreen) fadeIn(tween(150)) else fadeIn(tween(90, delayMillis = 240))
  val exit = if (fullScreen) fadeOut(tween(90, delayMillis = 240)) else fadeOut(tween(90))
  val corner by
    visibility.transition.animateDp(
      transitionSpec = { tween(DURATION, easing = Emphasized) },
      label = "container corner",
    ) {
      if (fullScreen && it == EnterExitState.Visible) 0.dp else CardCorner
    }
  return with(transition) {
    this@sharedContainer.sharedBounds(
        sharedContentState = rememberSharedContentState(key = key),
        animatedVisibilityScope = visibility,
        enter = enter,
        exit = exit,
        boundsTransform = BoundsTransform { _, _ -> tween(DURATION, easing = Emphasized) },
        resizeMode =
          SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
        clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(corner)),
      )
      .skipToLookaheadSize()
  }
}
