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
  /** Called on low-light transition so auto-flashlight can turn on in dim scenes. */
  private val onLowLight: () -> Unit = {},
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
  private var darkStreak = 0
  private var lowLightFired = false

  @OptIn(ExperimentalGetImage::class)
  override fun analyze(image: ImageProxy) {
    val frame = image.image
    if (done || frame == null) {
      image.close()
      return
    }
    if (!lowLightFired) checkLuma(image)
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

  private fun checkLuma(image: ImageProxy) {
    val plane = image.planes.firstOrNull() ?: return
    val buffer = plane.buffer
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val w = image.width
    val h = image.height
    if (w <= 0 || h <= 0) return
    // Sample a sparse grid in the centre 50% (where the QR sits).
    var sum = 0L
    var count = 0
    val stepX = (w / 12).coerceAtLeast(1)
    val stepY = (h / 12).coerceAtLeast(1)
    val xStart = w / 4
    val xEnd = (w * 3) / 4
    val yStart = h / 4
    val yEnd = (h * 3) / 4
    val limit = buffer.limit()
    var y = yStart
    while (y < yEnd) {
      val rowOffset = y * rowStride
      var x = xStart
      while (x < xEnd) {
        val idx = rowOffset + x * pixelStride
        if (idx in 0 until limit) {
          sum += buffer.get(idx).toInt() and 0xFF
          count++
        }
        x += stepX
      }
      y += stepY
    }
    if (count == 0) return
    val avgLuma = sum / count
    if (avgLuma < LOW_LIGHT_LUMA) {
      darkStreak++
      if (darkStreak >= LOW_LIGHT_FRAMES) {
        lowLightFired = true
        onLowLight()
      }
    } else {
      darkStreak = 0
    }
  }

  private companion object {
    const val OTHER_CODE_WAIT_MS = 1_000L
    const val LOW_LIGHT_LUMA = 48L
    const val LOW_LIGHT_FRAMES = 6
  }
}
