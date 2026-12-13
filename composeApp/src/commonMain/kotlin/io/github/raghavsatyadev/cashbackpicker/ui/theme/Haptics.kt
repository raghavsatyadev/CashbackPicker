package io.github.raghavsatyadev.cashbackpicker.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

import kotlin.time.TimeSource

/** The Settings "Haptics" switch. */
val LocalHapticsOn = staticCompositionLocalOf { true }

/** Haptics by meaning, so every screen uses the same feel. Silent when the user turned them off. */
@Stable
class AppHaptics(private val feedback: HapticFeedback, private val on: Boolean) {
  private var lastPlayed = TimeSource.Monotonic.markNow()
  private var hasPlayed = false

  private fun play(type: HapticFeedbackType) {
    if (!on) return
    // Coalesce bursts within 60ms so rapid taps or gesture transitions never stall the vibrator IPC.
    if (hasPlayed && lastPlayed.elapsedNow().inWholeMilliseconds < 60L) return
    hasPlayed = true
    lastPlayed = TimeSource.Monotonic.markNow()
    feedback.performHapticFeedback(type)
  }

  /** Done: paid, saved, finished onboarding. */
  fun confirm() = play(HapticFeedbackType.Confirm)

  /** Undo, delete, a failed hand-off. */
  fun reject() = play(HapticFeedbackType.Reject)

  /** Added or toggled one item. */
  fun tick() = play(HapticFeedbackType.TextHandleMove)

  /** A drag or swipe passed its threshold. */
  fun threshold() = play(HapticFeedbackType.GestureThresholdActivate)
}

@Composable
fun rememberAppHaptics(): AppHaptics {
  val feedback = LocalHapticFeedback.current
  val on = LocalHapticsOn.current
  return remember(feedback, on) { AppHaptics(feedback, on) }
}
