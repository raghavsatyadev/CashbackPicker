package io.github.raghavsatyadev.cashbackpicker.track

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_STATEMENT_BYTES = 15 * 1024 * 1024

@Composable
actual fun rememberStatementPicker(
  imageOcr: ImageOcr?,
  onProgress: (StatementReadProgress) -> Unit,
  onReading: (Boolean) -> Unit,
  onResult: (StatementReadResult) -> Unit,
): StatementPicker {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val defaultOcr = remember(context) { AndroidImageOcr(context) }
  DisposableEffect(defaultOcr) { onDispose { defaultOcr.close() } }
  val activeOcr = imageOcr ?: defaultOcr

  val currentOcr by rememberUpdatedState(activeOcr)
  val currentProgress by rememberUpdatedState(onProgress)
  val currentReading by rememberUpdatedState(onReading)
  val currentResult by rememberUpdatedState(onResult)

  var lastUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

  fun readSelected(uris: List<Uri>) {
    if (uris.isEmpty()) return
    lastUris = uris
    currentReading(true)
    scope.launch {
      try {
        val result = StatementReader.readUris(context, uris, currentOcr, currentProgress)
        if (result is StatementReadResult.Batch) {
          lastUris = emptyList()
        }
        currentResult(result)
      } finally {
        currentReading(false)
      }
    }
  }

  val launcher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      readSelected(uris)
    }

  return StatementPicker(
    launch = {
      launcher.launch(
        arrayOf(
          "application/pdf",
          "text/*",
          "text/csv",
          "text/comma-separated-values",
          "application/csv",
          "image/*",
        )
      )
    },
    retry = { readSelected(lastUris) },
    canRetry = lastUris.isNotEmpty(),
  )
}

internal object StatementReader {
  private data class UriMeta(
    val displayName: String?,
    val mime: String,
    val isImage: Boolean,
    val declaredSizeBytes: Long?,
  )

  private sealed interface SingleRead {
    data class Ok(val text: String) : SingleRead
    data class Fail(val reason: StatementReadFailure) : SingleRead
  }

  suspend fun readUris(
    context: Context,
    uris: List<Uri>,
    imageOcr: ImageOcr? = null,
    onProgress: (StatementReadProgress) -> Unit = {},
  ): StatementReadResult =
    withContext(Dispatchers.IO) {
      if (uris.isEmpty()) {
        return@withContext StatementReadResult.Unavailable(StatementReadFailure.UNREADABLE)
      }
      val metaList = uris.map { it to inspectUri(context, it) }
      val hasImages = metaList.any { it.second.isImage }
      var ocrReady = !hasImages
      if (hasImages && imageOcr != null) {
        val status =
          imageOcr.ensureReady { pct ->
            onProgress(StatementReadProgress.DownloadingOcrModel(pct))
          }
        ocrReady = status == OcrModelStatus.READY
        if (!ocrReady && metaList.all { it.second.isImage }) {
          return@withContext StatementReadResult.Unavailable(StatementReadFailure.OCR_MODEL_UNAVAILABLE)
        }
      } else if (hasImages && imageOcr == null && metaList.all { it.second.isImage }) {
        return@withContext StatementReadResult.Unavailable(StatementReadFailure.IMAGE_OCR_UNAVAILABLE)
      }

      val items = mutableListOf<StatementReadItem>()
      val failures = mutableListOf<Pair<String?, StatementReadFailure>>()

      metaList.forEachIndexed { index, (uri, meta) ->
        onProgress(StatementReadProgress.Reading(completed = index, total = metaList.size, currentName = meta.displayName))
        if (meta.isImage && !ocrReady) {
          val reason =
            if (imageOcr == null) StatementReadFailure.IMAGE_OCR_UNAVAILABLE
            else StatementReadFailure.OCR_MODEL_UNAVAILABLE
          failures.add(meta.displayName to reason)
        } else {
          when (val single = readSingle(context, uri, meta, imageOcr)) {
            is SingleRead.Ok -> items.add(StatementReadItem(single.text, meta.displayName))
            is SingleRead.Fail -> failures.add(meta.displayName to single.reason)
          }
        }
        onProgress(StatementReadProgress.Reading(completed = index + 1, total = metaList.size, currentName = meta.displayName))
      }

      if (items.isEmpty()) {
        val firstFailure = failures.firstOrNull()?.second ?: StatementReadFailure.UNREADABLE
        StatementReadResult.Unavailable(firstFailure)
      } else {
        StatementReadResult.Batch(items = items, failures = failures)
      }
    }

  private fun inspectUri(context: Context, uri: Uri): UriMeta {
    val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
    val (name, size) = queryDisplayMeta(context, uri)
    val lowerName = name?.lowercase().orEmpty()
    val isImage =
      mime.startsWith("image/") ||
        lowerName.endsWith(".png") ||
        lowerName.endsWith(".jpg") ||
        lowerName.endsWith(".jpeg") ||
        lowerName.endsWith(".webp")
    return UriMeta(displayName = name, mime = mime, isImage = isImage, declaredSizeBytes = size)
  }

  private suspend fun readSingle(
    context: Context,
    uri: Uri,
    meta: UriMeta,
    imageOcr: ImageOcr?,
  ): SingleRead {
    val sizeBytes = meta.declaredSizeBytes ?: probeSizeBytes(context, uri)
    if (sizeBytes != null && sizeBytes > MAX_STATEMENT_BYTES) {
      return SingleRead.Fail(StatementReadFailure.TOO_LARGE)
    }

    if (meta.isImage) {
      if (imageOcr == null) return SingleRead.Fail(StatementReadFailure.IMAGE_OCR_UNAVAILABLE)
      if (!withinByteCap(context, uri)) return SingleRead.Fail(StatementReadFailure.TOO_LARGE)
      val ocrText = runCatching { imageOcr.extractText(uri.toString()) }.getOrNull()?.trim()
      return if (!ocrText.isNullOrEmpty()) {
        SingleRead.Ok(ocrText)
      } else {
        SingleRead.Fail(StatementReadFailure.UNREADABLE)
      }
    }

    val bytes = readBoundedBytes(context, uri) ?: return SingleRead.Fail(StatementReadFailure.UNREADABLE)
    if (bytes.size > MAX_STATEMENT_BYTES) return SingleRead.Fail(StatementReadFailure.TOO_LARGE)

    val lowerName = meta.displayName?.lowercase().orEmpty()
    val isPdf =
      meta.mime == "application/pdf" ||
        lowerName.endsWith(".pdf") ||
        (bytes.size >= 5 && String(bytes, 0, 5, Charsets.US_ASCII) == "%PDF-")

    if (isPdf) {
      return when (val extracted = PdfTextExtractor.extract(bytes)) {
        is PdfExtractResult.Text -> SingleRead.Ok(extracted.text)
        PdfExtractResult.Encrypted -> SingleRead.Fail(StatementReadFailure.ENCRYPTED_PDF)
        PdfExtractResult.Empty -> SingleRead.Fail(StatementReadFailure.SCANNED_OR_EMPTY_PDF)
      }
    }

    val isTextLike =
      meta.mime.startsWith("text/") ||
        meta.mime.contains("csv") ||
        meta.mime == "application/octet-stream" ||
        lowerName.endsWith(".csv") ||
        lowerName.endsWith(".txt") ||
        lowerName.endsWith(".tsv")

    if (!isTextLike) return SingleRead.Fail(StatementReadFailure.UNSUPPORTED_TYPE)

    val text = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF").trim()
    if (text.isEmpty() || text.count { it == '\uFFFD' } > text.length / 4) {
      return SingleRead.Fail(StatementReadFailure.UNREADABLE)
    }
    return SingleRead.Ok(text)
  }

  private fun probeSizeBytes(context: Context, uri: Uri): Long? =
    runCatching {
      context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
        afd.length.takeIf { it >= 0L }
      }
    }.getOrNull()

  private fun withinByteCap(context: Context, uri: Uri): Boolean =
    runCatching {
      context.contentResolver.openInputStream(uri)?.use { input ->
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (total <= MAX_STATEMENT_BYTES) {
          val n = input.read(buf)
          if (n < 0) break
          total += n
        }
        total <= MAX_STATEMENT_BYTES
      }
    }.getOrNull() ?: true

  private fun readBoundedBytes(context: Context, uri: Uri): ByteArray? =
    runCatching {
      context.contentResolver.openInputStream(uri)?.use { input ->
        val out = ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        while (out.size() <= MAX_STATEMENT_BYTES) {
          val n = input.read(buf)
          if (n < 0) break
          out.write(buf, 0, n)
        }
        out.toByteArray()
      }
    }.getOrNull()

  private fun queryDisplayMeta(context: Context, uri: Uri): Pair<String?, Long?> =
    runCatching {
      context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
        null,
        null,
        null,
      )?.use { c ->
        if (!c.moveToFirst()) return@use null to null
        val name = if (!c.isNull(0)) c.getString(0) else null
        val size = if (!c.isNull(1)) c.getLong(1) else null
        name to size
      }
    }.getOrNull() ?: (null to null)
}
