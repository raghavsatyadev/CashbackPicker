package io.github.raghavsatyadev.cashbackpicker.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import io.github.raghavsatyadev.cashbackpicker.upi.ParseResult
import io.github.raghavsatyadev.cashbackpicker.upi.UpiQrParser
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

internal sealed interface PhotoQrResult {
  data class Found(val text: String) : PhotoQrResult

  data object NotFound : PhotoQrResult

  data object NotReady : PhotoQrResult
}

/**
 * Decodes a QR code from a user-picked or shared photo.
 *
 * ML Kit downscales large full-frame images internally, which makes small or dense BharatQR stands
 * unreadable on a single pass. We try the full upright bitmap first, then overlapping native-res
 * crops (center + quadrants), and finally high-contrast grayscale passes for glare/low-contrast
 * photos.
 */
internal object PhotoQrDecoder {
  private const val MAX_DECODE_SIDE = 2560
  private const val MIN_CROP_LONG_SIDE = 960

  // (left, top, right, bottom) as fractions of the full upright image.
  private val CROP_REGIONS =
    listOf(
      CropRegion(0.20f, 0.20f, 0.80f, 0.80f), // center 60% (most QR stand photos)
      CropRegion(0.25f, 0.30f, 0.75f, 0.80f), // lower-center 50% (tall stand held in frame)
      CropRegion(0.00f, 0.00f, 0.60f, 0.60f), // top-left
      CropRegion(0.40f, 0.00f, 1.00f, 0.60f), // top-right
      CropRegion(0.00f, 0.40f, 0.60f, 1.00f), // bottom-left
      CropRegion(0.40f, 0.40f, 1.00f, 1.00f), // bottom-right
    )

  private val CONTRAST_REGIONS =
    listOf(
      CropRegion(0.20f, 0.20f, 0.80f, 0.80f),
      CropRegion(0.25f, 0.30f, 0.75f, 0.80f),
      CropRegion(0.00f, 0.00f, 1.00f, 1.00f),
    )

  suspend fun decode(context: Context, uri: Uri): PhotoQrResult =
    withContext(Dispatchers.IO) {
      val options = BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
      val scanner = BarcodeScanning.getClient(options)
      val bitmap = decodeUprightBitmap(context, uri)
      try {
        if (bitmap == null) {
          val fallback =
            runCatching { InputImage.fromFilePath(context, uri) }.getOrNull()
              ?: return@withContext PhotoQrResult.NotFound
          return@withContext scanImage(scanner, fallback)?.let(PhotoQrResult::Found)
            ?: PhotoQrResult.NotFound
        }

        // Pass 1: full image (fast path for screenshots and close-up QR photos).
        scanBitmap(scanner, bitmap)?.let { return@withContext PhotoQrResult.Found(it) }

        // Pass 2: native-resolution crops so ML Kit doesn't downscale dense QR modules away.
        for (region in CROP_REGIONS) {
          val crop = cropBitmap(bitmap, region) ?: continue
          try {
            scanBitmap(scanner, crop)?.let { return@withContext PhotoQrResult.Found(it) }
          } finally {
            crop.recycle()
          }
        }

        // Pass 3: high-contrast grayscale for glossy glare, tinted lighting, or washed-out prints.
        for (region in CONTRAST_REGIONS) {
          val crop =
            if (region.isFull) bitmap else cropBitmap(bitmap, region) ?: continue
          val enhanced = highContrastGrayscale(crop)
          try {
            scanBitmap(scanner, enhanced)?.let { return@withContext PhotoQrResult.Found(it) }
          } finally {
            enhanced.recycle()
            if (crop !== bitmap) crop.recycle()
          }
        }

        PhotoQrResult.NotFound
      } catch (e: MlKitException) {
        if (e.errorCode == MlKitException.UNAVAILABLE) PhotoQrResult.NotReady
        else PhotoQrResult.NotFound
      } catch (_: Throwable) {
        PhotoQrResult.NotFound
      } finally {
        bitmap?.recycle()
        runCatching { scanner.close() }
      }
    }

  private suspend fun scanBitmap(scanner: BarcodeScanner, bitmap: Bitmap): String? =
    scanImage(scanner, InputImage.fromBitmap(bitmap, 0))

  private suspend fun scanImage(scanner: BarcodeScanner, image: InputImage): String? {
    val codes =
      suspendCancellableCoroutine<List<Barcode>> { cont ->
        scanner
          .process(image)
          .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
          .addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
      }
    val values = codes.mapNotNull { it.rawValue?.takeIf(String::isNotBlank) }
    return values.firstOrNull { UpiQrParser.parse(it) is ParseResult.Ok } ?: values.firstOrNull()
  }

  private fun decodeUprightBitmap(context: Context, uri: Uri): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching {
      context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    }
    val w = bounds.outWidth
    val h = bounds.outHeight
    if (w <= 0 || h <= 0) return null

    var sample = 1
    val longSide = max(w, h)
    while (longSide / (sample * 2) >= MAX_DECODE_SIDE) {
      sample *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
    val raw =
      runCatching {
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
      }.getOrNull() ?: return null

    val rotation = exifRotationDegrees(context, uri)
    if (rotation == 0) return raw
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    return runCatching {
      val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
      if (rotated !== raw) raw.recycle()
      rotated
    }.getOrElse { raw }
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

  private fun cropBitmap(source: Bitmap, region: CropRegion): Bitmap? {
    val left = (source.width * region.left).roundToInt().coerceIn(0, source.width - 1)
    val top = (source.height * region.top).roundToInt().coerceIn(0, source.height - 1)
    val right = (source.width * region.right).roundToInt().coerceIn(left + 1, source.width)
    val bottom = (source.height * region.bottom).roundToInt().coerceIn(top + 1, source.height)
    val width = right - left
    val height = bottom - top
    if (width < 64 || height < 64) return null

    val cropped = Bitmap.createBitmap(source, left, top, width, height)
    val longSide = max(width, height)
    if (longSide >= MIN_CROP_LONG_SIDE) return cropped

    val scale = MIN_CROP_LONG_SIDE.toFloat() / longSide
    val scaled =
      Bitmap.createScaledBitmap(
        cropped,
        (width * scale).roundToInt(),
        (height * scale).roundToInt(),
        true,
      )
    if (scaled !== cropped) cropped.recycle()
    return scaled
  }

  private fun highContrastGrayscale(source: Bitmap): Bitmap {
    val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val gray = ColorMatrix().apply { setSaturation(0f) }
    val contrast = 1.65f
    val translate = (-0.5f * contrast + 0.5f) * 255f
    val boost =
      ColorMatrix(
        floatArrayOf(
          contrast, 0f, 0f, 0f, translate,
          0f, contrast, 0f, 0f, translate,
          0f, 0f, contrast, 0f, translate,
          0f, 0f, 0f, 1f, 0f,
        )
      )
    gray.postConcat(boost)
    val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(gray) }
    canvas.drawBitmap(source, 0f, 0f, paint)
    return out
  }

  private data class CropRegion(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val isFull: Boolean get() = left == 0f && top == 0f && right == 1f && bottom == 1f
  }
}
