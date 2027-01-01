package io.github.raghavsatyadev.cashbackpicker.platform

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.raghavsatyadev.cashbackpicker.upi.PaymentResult
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import kotlinx.coroutines.flow.Flow

@Immutable
data class InstalledApp(val packageName: String, val label: String)

sealed interface BridgeEvent {
  /** A QR was read (camera, image or shared link). */
  data class QrText(val text: String, val origin: QrOrigin) : BridgeEvent

  /** The picked image has no QR in it. */
  data object QrNotFound : BridgeEvent

  /** The scanner module can't run (no Play services, download pending...). */
  data object ScannerUnavailable : BridgeEvent

  /** A photo could not be read yet: the scanner module is still downloading. */
  data object ScannerNotReady : BridgeEvent

  data class PaymentReturned(val result: PaymentResult) : BridgeEvent

  /** A [PlatformBridge.saveText] finished; false when the write failed. */
  data class TextSaved(val ok: Boolean) : BridgeEvent

  /** The user cancelled the save-file picker. */
  data object TextSaveCancelled : BridgeEvent

  /** A [PlatformBridge.openText] finished; null when the file couldn't be read or is over 50 MB. */
  data class TextOpened(val text: String?) : BridgeEvent

  /** The user cancelled the open-file picker. */
  data object TextOpenCancelled : BridgeEvent

  /** A reminder notification was tapped: open this card's detail. */
  data class OpenCard(val cardId: String) : BridgeEvent

  /** A reminder notification without a card (the monthly nudge) was tapped. */
  data object OpenWallet : BridgeEvent

  /** A detected-transaction notification was tapped: open the Home review sheet. */
  data object OpenReview : BridgeEvent

  /** A shortcut, the Quick Settings tile or the widget asked to scan, paste or pick a photo. */
  data class Entry(val action: io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction) : BridgeEvent
}

/** The screen that asked for a file, so a late result goes back to it and not to another screen. */
enum class FileOwner {
  BACKUP,
  INSIGHTS,
}

/** What the shared UI needs from the phone. */
interface PlatformBridge {
  val isDebug: Boolean

  /** False when the user turned animations off in system settings. */
  fun animationsEnabled(): Boolean

  /** Apps that can open a `upi://pay` link. */
  fun installedUpiApps(): List<InstalledApp>

  val events: Flow<BridgeEvent>

  /** Buffered payment results delivered to RecommendScreen even across Activity recreation. */
  val paymentResults: Flow<PaymentResult>

  /** Results of [saveText] and [openText] for [owner]. Each is delivered once and waits for a collector. */
  fun fileResults(owner: FileOwner): Flow<BridgeEvent>

  fun scanWithCamera()

  fun pickQrImage()

  /** Opens [uri] in [packageName], or in the system chooser when null. */
  fun pay(uri: String, packageName: String?)

  /** Launches an app so the user can scan inside it (optional WardenPlus -> deep link -> scanner activity -> launcher). Returns false when it can't. */
  fun openApp(
    packageName: String,
    scannerDeepLinks: List<String> = emptyList(),
    scannerActivities: List<String> = emptyList(),
    viaWardenPlus: Boolean = false,
  ): Boolean

  val wardenPlusInstalled: Boolean get() = false

  /** Opens WardenPlus to add [packages] to its protected watch list. */
  fun openWardenPlusSetup(packages: List<String>): Boolean = false

  /** Debug helper: returns the effective scanner deep links (server + built-in fallback) for [packageName]. */
  fun resolveScannerDeepLinks(packageName: String, serverLinks: List<String>): List<String> = serverLinks

  /** Debug helper: launches strictly via WardenPlus (no silent fallback to direct launch). */
  fun testLaunchViaWardenPlus(
    packageName: String,
    scannerDeepLinks: List<String> = emptyList(),
    scannerActivities: List<String> = emptyList(),
  ): Boolean = false

  /** Debug helper: launches a single deep link URI targeting [packageName]. */
  fun testLaunchDeepLink(packageName: String, uri: String): Boolean = false

  /** Debug helper: launches [packageName] via its normal launcher intent. */
  fun testLaunchLauncher(packageName: String): Boolean = false

  /** Debug helper: writes a UTF-8 report file to app external files dir for agent pickup. */
  fun writeDebugReport(fileName: String, text: String): String? = null

  fun openUrl(url: String)

  /** Asks the user where to save [text] (no storage permission), then writes it there. */
  fun saveText(owner: FileOwner, fileName: String, mimeType: String, text: String)

  /** Asks the user to pick a file of one of [mimeTypes] (no storage permission), then reads it as text. */
  fun openText(owner: FileOwner, mimeTypes: List<String>)

  /** Deletes the file [openText] last read for [owner], for good. False when the place it is in doesn't allow that. */
  suspend fun deleteOpenedFile(owner: FileOwner): Boolean = false

  /** Puts [text] on the clipboard; [label] describes it to the system. */
  fun copyText(label: String, text: String)

  /** Text on the clipboard, for "Paste UPI link". */
  fun clipboardText(): String?
}

val LocalPlatformBridge =
  staticCompositionLocalOf<PlatformBridge> { error("PlatformBridge not provided") }
