package io.github.raghavsatyadev.cashbackpicker.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** The Settings "Haptics" switch. */
val LocalHapticsOn = staticCompositionLocalOf { true }

/** Haptics by meaning, so every screen uses the same feel. Silent when the user turned them off. */
@Stable
class AppHaptics(private val feedback: HapticFeedback, private val on: Boolean) {
  private fun play(type: HapticFeedbackType) {
    if (on) feedback.performHapticFeedback(type)
  }

  /** Done: paid, saved, finished onboarding. */
  fun confirm() = play(HapticFeedbackType.Confirm)

  /** Undo, delete, a failed hand-off. */
  fun reject() = play(HapticFeedbackType.Reject)

  /** Added or toggled one item. */
  fun tick() = play(HapticFeedbackType.SegmentTick)

  /** A drag or swipe passed its threshold. */
  fun threshold() = play(HapticFeedbackType.GestureThresholdActivate)
}

@Composable
fun rememberAppHaptics(): AppHaptics {
  val feedback = LocalHapticFeedback.current
  val on = LocalHapticsOn.current
  return remember(feedback, on) { AppHaptics(feedback, on) }
}
