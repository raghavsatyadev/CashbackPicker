package io.github.raghavsatyadev.cashbackpicker.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Mirrors the system "remove animations" setting. Every motion helper here checks it. */
val LocalAnimationsEnabled = staticCompositionLocalOf { true }

object AppMotion {
  /** Spatial spring from the expressive motion scheme (bouncy), or a snap when animations are off. */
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
  const val STAGGER_MS = 55L
}

/**
 * Counts smoothly from 0 up to [target] on mount, and rolls smoothly from the current displayed
 * figure whenever [target] changes (never resetting back to 0 mid-session). With animations off it
 * shows the final value straight away.
 */
@Composable
fun animateCountUp(target: Double, start: Boolean = true, durationMs: Int = 900): State<Float> {
  val enabled = LocalAnimationsEnabled.current
  val anim = remember { Animatable(if (enabled) 0f else target.toFloat()) }
  LaunchedEffect(target, start, enabled) {
    if (!start) return@LaunchedEffect
    if (!enabled) anim.snapTo(target.toFloat())
    else anim.animateTo(target.toFloat(), tween(durationMs, easing = LinearOutSlowInEasing))
  }
  return anim.asState()
}

/**
 * Rises and fades the element in, [index] steps after the first. Used for the ranked options so
 * the best pick lands first.
 */
@Composable
fun Modifier.staggerIn(index: Int): Modifier {
  val enabled = LocalAnimationsEnabled.current
  val alpha = remember { Animatable(if (enabled) 0f else 1f) }
  val offset = remember { Animatable(if (enabled) 1f else 0f) }
  val spatial = AppMotion.spatial<Float>()
  val effects = AppMotion.effects<Float>()
  LaunchedEffect(Unit) {
    if (!enabled) return@LaunchedEffect
    delay(index.coerceAtMost(8) * AppMotion.STAGGER_MS)
    launch { alpha.animateTo(1f, effects) }
    offset.animateTo(0f, spatial)
  }
  return graphicsLayer {
    this.alpha = alpha.value.coerceIn(0f, 1f)
    translationY = offset.value * 32f * density
    val s = (0.96f + 0.04f * (1f - offset.value)).coerceIn(0.92f, 1.02f)
    scaleX = s
    scaleY = s
  }
}
