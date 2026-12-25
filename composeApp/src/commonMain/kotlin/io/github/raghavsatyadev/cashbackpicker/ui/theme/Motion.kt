package io.github.raghavsatyadev.cashbackpicker.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Mirrors the system "remove animations" setting. Every motion helper here checks it. */
val LocalAnimationsEnabled = staticCompositionLocalOf { true }

object AppMotion {
  /**
   * Spatial spring from the expressive motion scheme (bouncy), or a snap when animations are off.
   */
  @Composable
  fun <T> spatial(fast: Boolean = false): FiniteAnimationSpec<T> {
    if (!LocalAnimationsEnabled.current) return snap()
    val scheme = MaterialTheme.motionScheme
    return if (fast) scheme.fastSpatialSpec() else scheme.defaultSpatialSpec()
  }

  /** Effects spring (no overshoot) for colour and alpha. */
  @Composable
  fun <T> effects(fast: Boolean = false): FiniteAnimationSpec<T> {
    if (!LocalAnimationsEnabled.current) return snap()
    val scheme = MaterialTheme.motionScheme
    return if (fast) scheme.fastEffectsSpec() else scheme.defaultEffectsSpec()
  }

  /** Delay between items in a staggered list, in ms. */
  const val STAGGER_MS = 35L

  /** Only the first few above-the-fold items stagger in; deeper list items appear immediately on scroll. */
  const val MAX_STAGGER_ITEMS = 6
}

/** Count-up spring stiffness: settles visually in about half a second for any figure size. */
const val COUNT_UP_STIFFNESS = 120f

/**
 * Counts smoothly from 0 up to [target] on first mount, and rolls smoothly from the current
 * displayed figure whenever [target] changes (never resetting back to 0 when a LazyColumn item
 * scrolls off-screen and returns). With animations off it shows the final value straight away.
 */
@Composable
fun animateCountUp(
  target: Double,
  start: Boolean = true,
  stiffness: Float = COUNT_UP_STIFFNESS,
): State<Float> {
  val enabled = LocalAnimationsEnabled.current
  var hasAnimated by rememberSaveable { mutableStateOf(false) }
  val anim = remember { Animatable(if (!enabled || hasAnimated) target.toFloat() else 0f) }
  LaunchedEffect(target, start, enabled) {
    if (!start) return@LaunchedEffect
    hasAnimated = true
    if (!enabled) anim.snapTo(target.toFloat())
    // Critically damped: no overshoot past the real figure, and a retarget mid-roll keeps its
    // velocity.
    else {
      anim.animateTo(
        target.toFloat(),
        spring(
          dampingRatio = Spring.DampingRatioNoBouncy,
          stiffness = stiffness,
          visibilityThreshold = 0.5f,
        ),
      )
      anim.snapTo(target.toFloat())
    }
  }
  return anim.asState()
}

/**
 * Rises and fades an above-the-fold item in once, [index] steps after the first. Items beyond the
 * first screenful or returning into a LazyColumn viewport appear immediately with no blank delay.
 */
@Composable
fun Modifier.staggerIn(index: Int): Modifier {
  val enabled = LocalAnimationsEnabled.current
  var entered by rememberSaveable { mutableStateOf(false) }
  val skip = remember(enabled, index) { !enabled || entered || index >= AppMotion.MAX_STAGGER_ITEMS }
  if (skip) return this
  val alpha = remember { Animatable(0f) }
  val offset = remember { Animatable(1f) }
  val spatial = AppMotion.spatial<Float>()
  val effects = AppMotion.effects<Float>()
  LaunchedEffect(Unit) {
    entered = true
    delay(index.coerceAtLeast(0) * AppMotion.STAGGER_MS)
    launch { alpha.animateTo(1f, effects) }
    offset.animateTo(0f, spatial)
  }
  return graphicsLayer {
    this.alpha = alpha.value.coerceIn(0f, 1f)
    translationY = offset.value * 24f * density
    val s = (0.97f + 0.03f * (1f - offset.value)).coerceIn(0.94f, 1.01f)
    scaleX = s
    scaleY = s
  }
}
