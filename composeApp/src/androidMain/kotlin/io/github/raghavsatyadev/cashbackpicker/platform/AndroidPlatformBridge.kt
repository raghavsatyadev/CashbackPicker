package io.github.raghavsatyadev.cashbackpicker.platform

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.common.InputImage
import io.github.raghavsatyadev.cashbackpicker.scan.ScanActivity
import io.github.raghavsatyadev.cashbackpicker.scan.ScanOutcome
import io.github.raghavsatyadev.cashbackpicker.upi.PaymentResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first

/**
 * The Android side of [PlatformBridge]. A SharedFlow (not a Channel) so Home, Recommend and the
 * root all see every event. [sharedText] is text other apps shared to us (a UPI link).
 */
@Composable
fun rememberAndroidPlatformBridge(
  sharedText: Flow<String> = emptyFlow(),
  openEvents: Flow<BridgeEvent> = emptyFlow(),
  /** Gallery images shared to us (content:// only, checked by the activity), decoded for a QR. */
  sharedImages: Flow<Uri> = emptyFlow(),
): PlatformBridge {
  val context = LocalContext.current
  val bridge = remember(context) { AndroidPlatformBridge(context) }
  LaunchedEffect(bridge, sharedText) {
    sharedText.collect { text ->
      // The root collector may not be listening yet on a cold start; a SharedFlow would drop it.
      bridge.subscribers.first { it > 0 }
      bridge.emit(BridgeEvent.QrText(text))
    }
  }
  LaunchedEffect(bridge, openEvents) {
    openEvents.collect { event ->
      bridge.subscribers.first { it > 0 }
      bridge.emit(event)
    }
  }
  LaunchedEffect(bridge, sharedImages) {
    sharedImages.collect { uri ->
      bridge.subscribers.first { it > 0 }
      bridge.decodeImage(uri)
    }
  }
  bridge.payLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      bridge.onPaymentResult(it)
    }
  bridge.imageLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      uri?.let(bridge::decodeImage)
    }
  bridge.saveLauncher = rememberLauncherForActivityResult(CreateTypedDocument()) { uri -> bridge.onSaveTarget(uri) }
  bridge.openLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> bridge.onOpenTarget(uri) }
  val scope = rememberCoroutineScope()
  bridge.scanLauncher =
    rememberLauncherForActivityResult(ScanActivity.Contract()) { outcome ->
      scope.launch {
        // The scanner may have been rotated: the recreated screen has to be listening first.
        bridge.subscribers.first { it > 0 }
        bridge.onScanOutcome(outcome)
      }
    }
  bridge.cameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) bridge.openScanner() else bridge.scanWithGoogle()
    }
  return bridge
}

internal class AndroidPlatformBridge(private val context: Context) : PlatformBridge {
  lateinit var payLauncher: ManagedActivityResultLauncher<Intent, ActivityResult>
  lateinit var imageLauncher: ManagedActivityResultLauncher<PickVisualMediaRequest, Uri?>
  lateinit var saveLauncher: ManagedActivityResultLauncher<Pair<String, String>, Uri?>
  lateinit var openLauncher: ManagedActivityResultLauncher<Array<String>, Uri?>

  lateinit var scanLauncher: ManagedActivityResultLauncher<Unit, ScanOutcome>
  lateinit var cameraLauncher: ManagedActivityResultLauncher<String, Boolean>
  private var lastScanTap = -SCAN_TAP_GAP_MS

  /** Text waiting for the user to pick where it goes. */
  @Volatile private var pendingText: String? = null
  private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _events = MutableSharedFlow<BridgeEvent>(extraBufferCapacity = 8)
  override val events: Flow<BridgeEvent> = _events
  val subscribers = _events.subscriptionCount

  fun emit(event: BridgeEvent) = _events.tryEmit(event)

  override val isDebug: Boolean =
    context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

  override fun animationsEnabled(): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

  /**
   * UPI apps on this phone. Some apps (CRED, Kiwi) register their upi:// activity without
   * CATEGORY_DEFAULT or only for a full link, so this probes several ways and also checks the
   * catalogue's packages directly (declared in the manifest's <queries>).
   */
  override fun installedUpiApps(): List<InstalledApp> {
    val pm = context.packageManager
    val probes = listOf("upi://pay", "upi://pay?pa=probe@upi&pn=Probe&cu=INR")
    val byIntent =
      probes.flatMap { uri ->
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY) + pm.queryIntentActivities(intent, 0)
      }
        .map { it.activityInfo.applicationInfo }
    val byPackage = KNOWN_UPI_PACKAGES.mapNotNull { pkg -> runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() }
    return (byIntent + byPackage)
      .filter { it.packageName != context.packageName && it.enabled }
      .distinctBy { it.packageName }
      .map { InstalledApp(it.packageName, it.loadLabel(pm).toString()) }
  }

  /** Our own scanner; Google's opens instead without a camera permission or a working camera. */
  override fun scanWithCamera() {
    val now = SystemClock.elapsedRealtime()
    if (now - lastScanTap < SCAN_TAP_GAP_MS) return
    lastScanTap = now
    val camera = Manifest.permission.CAMERA
    when {
      !context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) -> scanWithGoogle()
      context.checkSelfPermission(camera) == PackageManager.PERMISSION_GRANTED -> openScanner()
      else -> cameraLauncher.launch(camera)
    }
  }

  fun openScanner() = scanLauncher.launch(Unit)

  fun onScanOutcome(outcome: ScanOutcome) {
    when (outcome) {
      is ScanOutcome.Text -> _events.tryEmit(BridgeEvent.QrText(outcome.text))
      ScanOutcome.PickPhoto -> pickQrImage()
      ScanOutcome.CameraFailed -> scanWithGoogle()
      ScanOutcome.Cancelled -> Unit
    }
  }

  fun scanWithGoogle() {
    // Auto zoom: bank BharatQR stands pack ~200 characters into a small code, too fine to read unzoomed.
    val options =
      GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
    GmsBarcodeScanning.getClient(context, options)
      .startScan()
      .addOnSuccessListener { code ->
        code.rawValue?.let { _events.tryEmit(BridgeEvent.QrText(it)) }
          ?: _events.tryEmit(BridgeEvent.QrNotFound)
      }
      .addOnFailureListener { e ->
        val code = (e as? com.google.mlkit.common.MlKitException)?.errorCode
        // Pressing Back / closing the scanner can arrive via onFailure with CODE_SCANNER_CANCELLED,
        // CODE_SCANNER_TASK_IN_PROGRESS, or INTERNAL ("Failed to scan code.") on some Play Services
        // builds (seen on Samsung S25 Ultra GitRelease). Only report unavailable when the scanner
        // module itself cannot run.
        if (
          code == com.google.mlkit.common.MlKitException.CODE_SCANNER_CANCELLED ||
            code == com.google.mlkit.common.MlKitException.CODE_SCANNER_TASK_IN_PROGRESS ||
            code == com.google.mlkit.common.MlKitException.INTERNAL
        ) {
          return@addOnFailureListener
        }
        _events.tryEmit(BridgeEvent.ScannerUnavailable)
      }
    // A cancelled scan reports neither; nothing to do.
  }

  override fun pickQrImage() {
    imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
  }

  fun decodeImage(uri: Uri) {
    val image =
      // A shared stream may be unreadable or revoked (SecurityException); treat it as "no QR".
      runCatching { InputImage.fromFilePath(context, uri) }
        .getOrElse {
          _events.tryEmit(BridgeEvent.QrNotFound)
          return
        }
    val options = BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
    BarcodeScanning.getClient(options)
      .process(image)
      .addOnSuccessListener { codes ->
        val text = codes.firstNotNullOfOrNull { it.rawValue }
        _events.tryEmit(if (text != null) BridgeEvent.QrText(text, fromImage = true) else BridgeEvent.QrNotFound)
      }
      .addOnFailureListener { _events.tryEmit(BridgeEvent.QrNotFound) }
  }

  override fun pay(uri: String, packageName: String?) {
    val view = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
    // A chooser with nothing to choose never throws; it only shows "No apps can perform this action".
    if (packageName == null && context.packageManager.resolveActivity(view, 0) == null) {
      _events.tryEmit(BridgeEvent.PaymentReturned(PaymentResult.CouldNotOpen))
      return
    }
    val intent =
      if (packageName != null) view.setPackage(packageName) else Intent.createChooser(view, null)
    try {
      payLauncher.launch(intent)
    } catch (_: ActivityNotFoundException) {
      _events.tryEmit(BridgeEvent.PaymentReturned(PaymentResult.CouldNotOpen))
    }
  }

  /** UPI apps return `response=txnId=…&Status=SUCCESS…`; some return nothing at all. */
  fun onPaymentResult(result: ActivityResult) {
    val response = result.data?.getStringExtra("response")
    _events.tryEmit(BridgeEvent.PaymentReturned(PaymentResult.parse(response)))
  }

  override fun openApp(packageName: String): Boolean {
    val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    return runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
  }

  override fun openUrl(url: String) {
    runCatching {
      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
  }

  override fun saveText(fileName: String, mimeType: String, text: String) {
    pendingText = text
    runCatching { saveLauncher.launch(fileName to mimeType) }.onFailure {
      pendingText = null
      _events.tryEmit(BridgeEvent.TextSaved(false))
    }
  }

  fun onSaveTarget(uri: Uri?) {
    val text = pendingText ?: return
    pendingText = null
    if (uri == null) return
    io.launch {
      val ok =
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter(Charsets.UTF_8).use {
              it.write(text)
            }
          }
          .isSuccess
      _events.tryEmit(BridgeEvent.TextSaved(ok))
    }
  }

  override fun openText(mimeTypes: List<String>) {
    runCatching { openLauncher.launch(mimeTypes.toTypedArray()) }.onFailure { _events.tryEmit(BridgeEvent.TextOpened(null)) }
  }

  fun onOpenTarget(uri: Uri?) {
    if (uri == null) return
    io.launch {
      val text =
        runCatching {
            context.contentResolver.openInputStream(uri)!!.use { input ->
              // Read one byte past the cap so an oversized file is refused, not truncated.
              val out = java.io.ByteArrayOutputStream()
              val buf = ByteArray(64 * 1024)
              while (out.size() <= MAX_OPEN_BYTES) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
              }
              if (out.size() > MAX_OPEN_BYTES) null else out.toString(Charsets.UTF_8.name())
            }
          }
          .getOrNull()
      _events.tryEmit(BridgeEvent.TextOpened(text))
    }
  }

  override fun copyText(label: String, text: String) {
    runCatching {
      context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, text))
    }
  }

  override fun clipboardText(): String? {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return null
    return cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
  }
}

/** A double tap on Scan opens one scanner. */
private const val SCAN_TAP_GAP_MS = 800L
private const val MAX_OPEN_BYTES = 50 * 1024 * 1024

/** CreateDocument whose MIME type comes with each launch: input is (suggested file name, MIME type). */
private class CreateTypedDocument : ActivityResultContract<Pair<String, String>, Uri?>() {
  override fun createIntent(context: Context, input: Pair<String, String>): Intent =
    Intent(Intent.ACTION_CREATE_DOCUMENT)
      .addCategory(Intent.CATEGORY_OPENABLE)
      .setType(input.second)
      .putExtra(Intent.EXTRA_TITLE, input.first)

  override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
    intent.takeIf { resultCode == android.app.Activity.RESULT_OK }?.data
}

/** Catalogue app packages (rules.json `packages`); keep in step with the manifest's <queries>. */
internal val KNOWN_UPI_PACKAGES =
  listOf(
    "com.google.android.apps.nbu.paisa.user",
    "com.phonepe.app",
    "net.one97.paytm",
    "in.org.npci.upiapp",
    "com.dreamplug.androidapp",
    "in.amazon.mShop.android.shopping",
    "com.mobikwik_new",
    "com.tatadigital.tcp",
    "in.gokiwi.kiwitpap",
    "money.super.payments",
    "com.popclub.android",
  )
