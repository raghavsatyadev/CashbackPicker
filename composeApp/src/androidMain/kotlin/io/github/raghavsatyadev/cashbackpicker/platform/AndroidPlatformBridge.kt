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
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import io.github.raghavsatyadev.cashbackpicker.scan.PhotoQrDecoder
import io.github.raghavsatyadev.cashbackpicker.scan.PhotoQrResult
import io.github.raghavsatyadev.cashbackpicker.scan.ScanActivity
import io.github.raghavsatyadev.cashbackpicker.scan.ScanOutcome
import io.github.raghavsatyadev.cashbackpicker.scan.requestQrModel
import io.github.raghavsatyadev.cashbackpicker.upi.PaymentResult
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withContext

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
  val scope = rememberCoroutineScope()
  var pendingSavePath by rememberSaveable { mutableStateOf<String?>(null) }
  var fileOwner by rememberSaveable { mutableStateOf(FileOwner.BACKUP) }
  val bridge = remember(context) { AndroidPlatformBridge(context) }
  bridge.getFileOwner = { fileOwner }
  bridge.setFileOwner = { fileOwner = it }
  bridge.getPendingSavePath = { pendingSavePath }
  bridge.setPendingSavePath = { pendingSavePath = it }
  LaunchedEffect(bridge) { bridge.sweepAbandonedSaves(System.currentTimeMillis()) }
  LaunchedEffect(context) { requestQrModel(context) }
  LaunchedEffect(bridge, sharedText) {
    sharedText.collect { text ->
      // The root collector may not be listening yet on a cold start; a SharedFlow would drop it.
      bridge.subscribers.first { it > 0 }
      bridge.emit(BridgeEvent.QrText(text, QrOrigin.LINK))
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

  var getPendingSavePath: () -> String? = { null }
  var setPendingSavePath: (String?) -> Unit = {}
  var getFileOwner: () -> FileOwner = { FileOwner.BACKUP }
  var setFileOwner: (FileOwner) -> Unit = {}
  private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _events = MutableSharedFlow<BridgeEvent>(extraBufferCapacity = 8)
  override val events: Flow<BridgeEvent> = _events
  override fun fileResults(owner: FileOwner): Flow<BridgeEvent> = FileResultBus.channel(owner).receiveAsFlow()
  override val paymentResults: Flow<PaymentResult> = PaymentResultBus.channel.receiveAsFlow()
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
      is ScanOutcome.Text -> _events.tryEmit(BridgeEvent.QrText(outcome.text, QrOrigin.CAMERA))
      ScanOutcome.PickPhoto -> pickQrImage()
      ScanOutcome.CameraFailed -> scanWithGoogle()
      ScanOutcome.Cancelled -> Unit
    }
  }

  fun scanWithGoogle() {
    // Auto zoom: bank BharatQR stands pack ~200 characters into a small code, too fine to read unzoomed.
    val options =
      GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
    val scanner = GmsBarcodeScanning.getClient(context, options)
    val startedAt = SystemClock.elapsedRealtime()
    scanner
      .startScan()
      .addOnSuccessListener { code ->
        code.rawValue?.let { _events.tryEmit(BridgeEvent.QrText(it, QrOrigin.CAMERA)) }
          ?: _events.tryEmit(BridgeEvent.QrNotFound)
      }
      .addOnFailureListener { e ->
        val code = (e as? MlKitException)?.errorCode
        // Pressing Back / closing an open scanner can arrive as CODE_SCANNER_CANCELLED,
        // CODE_SCANNER_TASK_IN_PROGRESS, or a delayed INTERNAL after the UI opened. If startScan()
        // fails immediately (< 600 ms) with INTERNAL (e.g. Play Store / barcode_ui absent), open
        // ScannerUnavailableSheet so "From photo" and "Paste link" remain reachable without CAMERA.
        if (
          code == MlKitException.CODE_SCANNER_CANCELLED ||
            code == MlKitException.CODE_SCANNER_TASK_IN_PROGRESS ||
            (code == MlKitException.INTERNAL && SystemClock.elapsedRealtime() - startedAt >= 600L)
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
    io.launch {
      val result = PhotoQrDecoder.decode(context, uri)
      withContext(Dispatchers.Main) {
        when (result) {
          is PhotoQrResult.Found -> _events.tryEmit(BridgeEvent.QrText(result.text, QrOrigin.PHOTO))
          PhotoQrResult.NotFound -> _events.tryEmit(BridgeEvent.QrNotFound)
          PhotoQrResult.NotReady -> {
            requestQrModel(context)
            _events.tryEmit(BridgeEvent.ScannerNotReady)
          }
        }
      }
    }
  }

  override fun pay(uri: String, packageName: String?) {
    // Discard any unconsumed result from an earlier abandoned payment.
    PaymentResultBus.channel.tryReceive()
    val view = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
    // A chooser with nothing to choose never throws; it only shows "No apps can perform this action".
    if (packageName == null && context.packageManager.resolveActivity(view, 0) == null) {
      PaymentResultBus.channel.trySend(PaymentResult.CouldNotOpen)
      return
    }
    val intent =
      if (packageName != null) view.setPackage(packageName) else Intent.createChooser(view, null)
    try {
      payLauncher.launch(intent)
    } catch (_: ActivityNotFoundException) {
      PaymentResultBus.channel.trySend(PaymentResult.CouldNotOpen)
    }
  }

  /** UPI apps return `response=txnId=…&Status=SUCCESS…`; some return nothing at all. */
  fun onPaymentResult(result: ActivityResult) {
    val response = result.data?.getStringExtra("response")
    PaymentResultBus.channel.trySend(PaymentResult.parse(response))
  }

  override fun openApp(
    packageName: String,
    scannerDeepLinks: List<String>,
    scannerActivities: List<String>,
    viaWardenPlus: Boolean,
  ): Boolean =
    UpiAppLauncher.openScannerOrApp(context, packageName, scannerDeepLinks, scannerActivities, viaWardenPlus)

  override val wardenPlusInstalled: Boolean
    get() = UpiAppLauncher.wardenPlusPackage(context) != null

  override fun openWardenPlusSetup(packages: List<String>): Boolean =
    UpiAppLauncher.openWardenPlusSetup(context, packages)

  override fun resolveScannerDeepLinks(packageName: String, serverLinks: List<String>): List<String> =
    UpiAppLauncher.effectiveDeepLinks(packageName, serverLinks)

  override fun testLaunchViaWardenPlus(
    packageName: String,
    scannerDeepLinks: List<String>,
    scannerActivities: List<String>,
  ): Boolean = UpiAppLauncher.openViaWardenPlusOnly(context, packageName, scannerDeepLinks, scannerActivities)

  override fun testLaunchDeepLink(packageName: String, uri: String): Boolean =
    UpiAppLauncher.openDeepLink(context, packageName, uri)

  override fun testLaunchLauncher(packageName: String): Boolean =
    UpiAppLauncher.openLauncher(context, packageName)

  override fun writeDebugReport(fileName: String, text: String): String? =
    runCatching {
      val dir = context.getExternalFilesDir(null) ?: return null
      val out = File(dir, fileName)
      out.writeText(text, Charsets.UTF_8)
      out.absolutePath
    }.getOrNull()

  override fun openUrl(url: String) {
    runCatching {
      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
  }

  override fun saveText(owner: FileOwner, fileName: String, mimeType: String, text: String) {
    setFileOwner(owner)
    val results = FileResultBus.channel(owner)
    val previous = getPendingSavePath()
    setPendingSavePath(null)
    io.launch {
      if (previous != null) runCatching { File(previous).delete() }
      val tempFile =
        runCatching {
            File.createTempFile(SAVE_PREFIX, ".tmp", context.cacheDir).apply {
              writeText(text, Charsets.UTF_8)
            }
          }
          .getOrNull()
      withContext(Dispatchers.Main) {
        if (tempFile == null) {
          results.trySend(BridgeEvent.TextSaved(false))
          return@withContext
        }
        setPendingSavePath(tempFile.absolutePath)
        runCatching { saveLauncher.launch(fileName to mimeType) }.onFailure {
          setPendingSavePath(null)
          io.launch { runCatching { tempFile.delete() } }
          results.trySend(BridgeEvent.TextSaved(false))
        }
      }
    }
  }

  fun onSaveTarget(uri: Uri?) {
    val results = FileResultBus.channel(getFileOwner())
    val path = getPendingSavePath()
    // The start-up sweep may run right after this callback; it must not take the file being copied.
    if (path != null) copyingSaves += path
    setPendingSavePath(null)
    if (uri == null) {
      if (path != null) io.launch { runCatching { File(path).delete() } }
      results.trySend(BridgeEvent.TextSaveCancelled)
      return
    }
    io.launch {
      // The picker also lets the user replace an existing file, and that one is never ours to delete.
      val createdNow = documentSize(uri) == 0L
      val file = path?.let(::File)
      if (file == null || !file.isFile) {
        if (createdNow) runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
        results.trySend(BridgeEvent.TextSaved(false))
        return@launch
      }
      val ok =
        try {
          runCatching {
              context.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
              }
            }
            .isSuccess
        } finally {
          runCatching { file.delete() }
          copyingSaves -= file.absolutePath
        }
      if (!ok && createdNow) runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
      results.trySend(BridgeEvent.TextSaved(ok))
    }
  }

  override fun openText(owner: FileOwner, mimeTypes: List<String>) {
    setFileOwner(owner)
    val results = FileResultBus.channel(owner)
    runCatching { openLauncher.launch(mimeTypes.toTypedArray()) }.onFailure {
      results.trySend(BridgeEvent.TextOpened(null))
    }
  }

  fun onOpenTarget(uri: Uri?) {
    val results = FileResultBus.channel(getFileOwner())
    if (uri == null) {
      results.trySend(BridgeEvent.TextOpenCancelled)
      return
    }
    FileResultBus.opened[getFileOwner()] = uri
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
      results.trySend(BridgeEvent.TextOpened(text))
    }
  }

  override suspend fun deleteOpenedFile(owner: FileOwner): Boolean =
    withContext(Dispatchers.IO) {
      val uri = FileResultBus.opened.remove(owner) ?: return@withContext false
      runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)
    }

  /** Size of the picked document, or null when the provider does not say. */
  private fun documentSize(uri: Uri): Long? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
          if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
      }
      .getOrNull()

  /** Exports abandoned when the app was killed inside the file picker; they hold the full backup. */
  suspend fun sweepAbandonedSaves(startedAtMs: Long) =
    withContext(Dispatchers.IO) {
      val keep = getPendingSavePath()
      context.cacheDir
        .listFiles { f -> f.name.startsWith(SAVE_PREFIX) && f.lastModified() < startedAtMs }
        ?.filter { it.absolutePath != keep && it.absolutePath !in copyingSaves }
        ?.forEach { runCatching { it.delete() } }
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

/** Process-scoped payment result queue so Activity recreation inside a UPI app never drops a result. */
private object PaymentResultBus {
  val channel = Channel<PaymentResult>(Channel.CONFLATED)
}

/** Process-scoped file picker results: they wait here while the activity is being recreated. */
private object FileResultBus {
  private val channels = FileOwner.entries.associateWith { Channel<BridgeEvent>(Channel.BUFFERED) }

  /** The last file read for each screen, in case the user wants it gone. */
  val opened = ConcurrentHashMap<FileOwner, Uri>()

  fun channel(owner: FileOwner): Channel<BridgeEvent> = channels.getValue(owner)
}

/** Temp files being copied to the place the user picked. */
private val copyingSaves: MutableSet<String> = ConcurrentHashMap.newKeySet()

/** A double tap on Scan opens one scanner. */
private const val SCAN_TAP_GAP_MS = 800L
/** Temp file names of exports waiting for the user to pick a place. */
private const val SAVE_PREFIX = "pending_save_"
/** A 50 MB backup, a third bigger once encrypted. */
private const val MAX_OPEN_BYTES = 70 * 1024 * 1024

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
    "com.google.android.apps.nbu.paisa.user", "com.phonepe.app", "net.one97.paytm",
    "in.org.npci.upiapp", "com.dreamplug.androidapp", "in.amazon.mShop.android.shopping",
    "com.mobikwik_new", "com.tatadigital.tcp", "in.gokiwi.kiwitpap",
    "money.super.payments", "com.popclub.android",
  )
