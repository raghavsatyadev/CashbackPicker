package io.github.raghavsatyadev.cashbackpicker.platform

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.raghavsatyadev.cashbackpicker.upi.PaymentResult
import kotlinx.coroutines.flow.Flow

@Immutable
data class InstalledApp(val packageName: String, val label: String)

sealed interface BridgeEvent {
  /** A QR was read (camera, image or shared link). */
  data class QrText(val text: String, /** Read from a saved photo, not the camera. */ val fromImage: Boolean = false) : BridgeEvent

  /** The picked image has no QR in it. */
  data object QrNotFound : BridgeEvent

  /** The scanner module can't run (no Play services, download pending...). */
  data object ScannerUnavailable : BridgeEvent

  data class PaymentReturned(val result: PaymentResult) : BridgeEvent

  /** A [PlatformBridge.saveText] finished; false when the write failed. Cancelling sends nothing. */
  data class TextSaved(val ok: Boolean) : BridgeEvent

  /** A [PlatformBridge.openText] finished; null when the file couldn't be read or is over 50 MB. Cancelling sends nothing. */
  data class TextOpened(val text: String?) : BridgeEvent

  /** A reminder notification was tapped: open this card's detail. */
  data class OpenCard(val cardId: String) : BridgeEvent

  /** A reminder notification without a card (the monthly nudge) was tapped. */
  data object OpenWallet : BridgeEvent

  /** A detected-transaction notification was tapped: open the Home review sheet. */
  data object OpenReview : BridgeEvent

  /** A shortcut, the Quick Settings tile or the widget asked to scan, paste or pick a photo. */
  data class Entry(val action: io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction) : BridgeEvent
}

/** What the shared UI needs from the phone. */
interface PlatformBridge {
  val isDebug: Boolean

  /** False when the user turned animations off in system settings. */
  fun animationsEnabled(): Boolean

  /** Apps that can open a `upi://pay` link. */
  fun installedUpiApps(): List<InstalledApp>

  val events: Flow<BridgeEvent>

  fun scanWithCamera()

  fun pickQrImage()

  /** Opens [uri] in [packageName], or in the system chooser when null. */
  fun pay(uri: String, packageName: String?)

  /** Launches an app so the user can scan inside it. Returns false when it can't. */
  fun openApp(packageName: String): Boolean

  fun openUrl(url: String)

  /** Asks the user where to save [text] (no storage permission), then writes it there. */
  fun saveText(fileName: String, mimeType: String, text: String)

  /** Asks the user to pick a file of one of [mimeTypes] (no storage permission), then reads it as text. */
  fun openText(mimeTypes: List<String>)

  /** Puts [text] on the clipboard; [label] describes it to the system. */
  fun copyText(label: String, text: String)

  /** Text on the clipboard, for "Paste UPI link". */
  fun clipboardText(): String?
}

val LocalPlatformBridge =
  staticCompositionLocalOf<PlatformBridge> { error("PlatformBridge not provided") }
