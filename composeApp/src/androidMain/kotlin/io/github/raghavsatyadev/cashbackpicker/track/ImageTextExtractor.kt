package io.github.raghavsatyadev.cashbackpicker.track

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState.STATE_CANCELED
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState.STATE_FAILED
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.Closeable
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * On-device image OCR backed by unbundled Google Play Services ML Kit Text Recognition.
 * Checks and downloads the Play Services OCR module on demand; never bundles ML models in the APK.
 */
internal class AndroidImageOcr(context: Context) : ImageOcr, Closeable {
  private val appContext = context.applicationContext
  private val recognizerLazy = lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
  private val recognizer: TextRecognizer
    get() = recognizerLazy.value

  override suspend fun ensureReady(onDownloadProgress: (Int?) -> Unit): OcrModelStatus {
    val installClient = ModuleInstall.getClient(appContext)
    val available =
      runCatching { installClient.areModulesAvailable(recognizer).awaitResult().areModulesAvailable() }
        .getOrElse { return OcrModelStatus.UNAVAILABLE }
    if (available) return OcrModelStatus.READY

    onDownloadProgress(null)
    val installed =
      withTimeoutOrNull(MODEL_DOWNLOAD_TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
          var sessionId: Int? = null
          lateinit var listener: InstallStatusListener
          listener = InstallStatusListener { update ->
            if (sessionId != null && update.sessionId != sessionId) return@InstallStatusListener
            when (update.installState) {
              STATE_COMPLETED -> {
                installClient.unregisterListener(listener)
                if (cont.isActive) cont.resume(OcrModelStatus.READY)
              }
              STATE_FAILED,
              STATE_CANCELED -> {
                installClient.unregisterListener(listener)
                if (cont.isActive) cont.resume(OcrModelStatus.UNAVAILABLE)
              }
              else -> {
                val info = update.progressInfo
                val pct =
                  if (info != null && info.totalBytesToDownload > 0L) {
                    ((info.bytesDownloaded * 100L) / info.totalBytesToDownload).toInt().coerceIn(0, 100)
                  } else {
                    null
                  }
                onDownloadProgress(pct)
              }
            }
          }
          val request =
            ModuleInstallRequest.newBuilder()
              .addApi(recognizer)
              .setListener(listener)
              .build()
          installClient
            .installModules(request)
            .addOnSuccessListener { response ->
              sessionId = response.sessionId
              if (response.areModulesAlreadyInstalled()) {
                installClient.unregisterListener(listener)
                if (cont.isActive) cont.resume(OcrModelStatus.READY)
              }
            }
            .addOnFailureListener {
              installClient.unregisterListener(listener)
              if (cont.isActive) cont.resume(OcrModelStatus.UNAVAILABLE)
            }
          cont.invokeOnCancellation { installClient.unregisterListener(listener) }
        }
      }
    return installed ?: OcrModelStatus.UNAVAILABLE
  }

  override suspend fun extractText(uriString: String): String? =
    withContext(Dispatchers.IO) {
      val uri = Uri.parse(uriString)
      val prepared = buildInputImage(appContext, uri) ?: return@withContext null
      val (image, decodedBitmap) = prepared
      try {
        val visionText = recognizer.process(image).awaitResult()
        reconstructRows(visionText).takeIf { it.isNotBlank() }
      } catch (_: Throwable) {
        null
      } finally {
        decodedBitmap?.recycle()
      }
    }

  override fun close() {
    if (recognizerLazy.isInitialized()) {
      runCatching { recognizer.close() }
    }
  }

  private fun buildInputImage(context: Context, uri: Uri): Pair<InputImage, Bitmap?>? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching {
      context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    }
    val w = bounds.outWidth
    val h = bounds.outHeight
    if (w <= 0 || h <= 0) {
      return runCatching { InputImage.fromFilePath(context, uri) to null }.getOrNull()
    }
    val shortSide = minOf(w, h)
    if (shortSide <= MAX_IMAGE_SHORT_SIDE) {
      return runCatching { InputImage.fromFilePath(context, uri) to null }.getOrNull()
    }
    var sample = 1
    while (shortSide / (sample * 2) >= MIN_DOWNSAMPLED_SHORT_SIDE) {
      sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val bitmap =
      runCatching {
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
      }.getOrNull() ?: return null
    val rotation = exifRotationDegrees(context, uri)
    return InputImage.fromBitmap(bitmap, rotation) to bitmap
  }

  private fun exifRotationDegrees(context: Context, uri: Uri): Int {
    val orientation =
      runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
          ExifInterface(input).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
          )
        }
      }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
    return when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> 90
      ExifInterface.ORIENTATION_ROTATE_180 -> 180
      ExifInterface.ORIENTATION_ROTATE_270 -> 270
      else -> 0
    }
  }

  companion object {
    private const val MAX_IMAGE_SHORT_SIDE = 2200
    private const val MIN_DOWNSAMPLED_SHORT_SIDE = 1200
    private const val MODEL_DOWNLOAD_TIMEOUT_MS = 90_000L

    /**
     * Sorts ML Kit lines vertically and merges lines sharing the same horizontal band so
     * left-column merchant names and right-column amounts stay on the same output line.
     */
    internal fun reconstructRows(visionText: Text): String {
      val boxed =
        visionText.textBlocks
          .flatMap { it.lines }
          .mapNotNull { line ->
            val clean = line.text.trim()
            val box = line.boundingBox
            if (clean.isEmpty() || box == null) null else clean to box
          }
      if (boxed.isEmpty()) return visionText.text.trim()

      val sorted =
        boxed.sortedWith(
          compareBy<Pair<String, Rect>> { (it.second.top + it.second.bottom) / 2 }.thenBy { it.second.left }
        )

      val rows = mutableListOf<MutableList<Pair<String, Rect>>>()
      for (item in sorted) {
        val box = item.second
        val cy = (box.top + box.bottom) / 2f
        val h = box.height().coerceAtLeast(1).toFloat()

        val matchRow =
          rows
            .takeLast(2)
            .mapNotNull { row ->
              val avgTop = row.map { it.second.top }.average().toFloat()
              val avgBottom = row.map { it.second.bottom }.average().toFloat()
              val avgCy = (avgTop + avgBottom) / 2f
              val avgH = row.map { it.second.height().coerceAtLeast(1) }.average().toFloat()
              val overlapY = minOf(avgBottom, box.bottom.toFloat()) - maxOf(avgTop, box.top.toFloat())
              val minH = minOf(avgH, h)
              val sameBand = overlapY >= minH * 0.35f || abs(cy - avgCy) <= minH * 0.45f
              if (sameBand) row to overlapY else null
            }
            .maxByOrNull { it.second }
            ?.first

        if (matchRow != null) {
          matchRow.add(item)
        } else {
          rows.add(mutableListOf(item))
        }
      }

      return rows.joinToString("\n") { row ->
        row.sortedBy { it.second.left }.joinToString("  ") { it.first }
      }
    }
  }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
  addOnSuccessListener { if (cont.isActive) cont.resume(it) }
  addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
  addOnCanceledListener { cont.cancel() }
}
