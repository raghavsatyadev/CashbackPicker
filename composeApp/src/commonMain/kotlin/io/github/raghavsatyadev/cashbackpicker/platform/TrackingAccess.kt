package io.github.raghavsatyadev.cashbackpicker.platform

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

@Immutable
data class TrackingStatus(val smsGranted: Boolean = false, val listenerOn: Boolean = false)

/** Phone access the auto-tracking sources need. Reading and parsing stay on the device. */
interface TrackingAccess {
  /** False in Google Play (`Prod`) builds where `READ_SMS` / `RECEIVE_SMS` are stripped. */
  val smsSupported: Boolean
    get() = true

  fun status(): TrackingStatus

  /** Asks for SMS access; [onResult] gets false when denied or blocked by restricted settings. */
  fun requestSms(onResult: (granted: Boolean) -> Unit)

  fun openListenerSettings()

  /** App info, where "Allow restricted settings" lives for sideloaded apps. */
  fun openAppInfo()

  /** True when Android probably blocks the listener/SMS until "Allow restricted settings" ([RestrictedSettings]). */
  fun restrictedLikely(): Boolean = false

  /** Reads inbox SMS newer than [sinceMs] through the tracker. Returns how many were alerts. */
  suspend fun backfillSms(sinceMs: Long): Int
}

/** For previews and platforms without these sources. */
object NoTrackingAccess : TrackingAccess {
  override fun status() = TrackingStatus()

  override fun requestSms(onResult: (Boolean) -> Unit) = onResult(false)

  override fun openListenerSettings() = Unit

  override fun openAppInfo() = Unit

  override suspend fun backfillSms(sinceMs: Long) = 0
}

val LocalTrackingAccess = staticCompositionLocalOf<TrackingAccess> { NoTrackingAccess }
