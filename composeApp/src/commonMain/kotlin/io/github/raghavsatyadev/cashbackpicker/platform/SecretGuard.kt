package io.github.raghavsatyadev.cashbackpicker.platform

import androidx.compose.runtime.Composable

/** What showing card details needs from the phone. */
interface SecretGuard {
  /** False without a screen lock: card details can't be protected then. */
  fun hasScreenLock(): Boolean

  /** Asks for the fingerprint, face or screen lock. False when it was cancelled or failed. */
  suspend fun confirmOwner(title: String): Boolean

  /** While on, the screen can't be captured and is blank in the recent apps list. */
  fun hideFromScreenshots(on: Boolean)

  /** Copies [text] so the system doesn't show it in its clipboard preview. */
  fun copySecret(label: String, text: String)
}

@Composable expect fun rememberSecretGuard(): SecretGuard
