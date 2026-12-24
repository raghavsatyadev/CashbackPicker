package io.github.raghavsatyadev.cashbackpicker.scan

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.ZoomSuggestionOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import io.github.raghavsatyadev.cashbackpicker.upi.ParseResult
import io.github.raghavsatyadev.cashbackpicker.upi.UpiQrParser
import kotlin.math.hypot

/**
 * Reads QR codes from camera frames with ML Kit (model from Google Play services) and calls [onText] once, on the
 * main thread. With several codes in view a payable one wins, then the one nearest the middle.
 */
internal class QrAnalyzer(
  maxZoom: Float,
  /** ML Kit sees a code too small to read and asks for this zoom. Returns whether it was applied. */
  onZoom: (Float) -> Boolean,
  private val onText: (String) -> Unit,
) : ImageAnalysis.Analyzer, AutoCloseable {
  private val scanner =
    BarcodeScanning.getClient(
      BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .setZoomSuggestionOptions(
          ZoomSuggestionOptions.Builder(onZoom).setMaxSupportedZoomRatio(maxZoom).build()
        )
        .build()
    )
  @Volatile private var done = false
  private var otherSeenAt = 0L

  @OptIn(ExperimentalGetImage::class)
  override fun analyze(image: ImageProxy) {
    val frame = image.image
    if (done || frame == null) {
      image.close()
      return
    }
    val rotation = image.imageInfo.rotationDegrees
    val sideways = rotation % 180 != 0
    val width = if (sideways) image.height else image.width
    val height = if (sideways) image.width else image.height
    // close() may run on the main thread while a frame is on its way; a closed scanner throws.
    runCatching { scanner.process(InputImage.fromMediaImage(frame, rotation)) }
      .onSuccess { task ->
        task
          .addOnSuccessListener { codes -> pick(codes, width / 2f, height / 2f) }
          .addOnCompleteListener { image.close() }
      }
      .onFailure { image.close() }
  }

  private fun pick(codes: List<Barcode>, centreX: Float, centreY: Float) {
    if (done) return
    val nearest =
      codes
        .filter { !it.rawValue.isNullOrBlank() }
        .sortedBy { code ->
          code.boundingBox?.let { hypot(it.exactCenterX() - centreX, it.exactCenterY() - centreY) } ?: Float.MAX_VALUE
        }
        .mapNotNull { it.rawValue }
    val payable = nearest.firstOrNull { UpiQrParser.parse(it) is ParseResult.Ok }
    if (payable != null) return finish(payable)
    val other = nearest.firstOrNull() ?: return
    // A Wi-Fi or website code beside the payment QR: give the payment QR a moment to be read first.
    val now = SystemClock.elapsedRealtime()
    if (otherSeenAt == 0L) otherSeenAt = now
    if (now - otherSeenAt >= OTHER_CODE_WAIT_MS) finish(other)
  }

  private fun finish(text: String) {
    done = true
    onText(text)
  }

  override fun close() {
    done = true
    scanner.close()
  }

  private companion object {
    const val OTHER_CODE_WAIT_MS = 1_000L
  }
}
