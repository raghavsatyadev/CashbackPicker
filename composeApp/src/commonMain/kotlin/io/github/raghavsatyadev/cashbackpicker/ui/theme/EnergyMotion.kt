package io.github.raghavsatyadev.cashbackpicker.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme

/**
 * Smooth springs with at most a hint of overshoot. Movement leads, light follows: the slow effects
 * spec is for glows and colour.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal object EnergyMotion : MotionScheme {
  override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = spring(0.84f, 400f)

  override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = spring(0.88f, 900f)

  override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = spring(0.90f, 210f)

  override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = spring(1f, 900f)

  override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = spring(1f, 3000f)

  override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = spring(1f, 200f)
}
