package io.github.raghavsatyadev.cashbackpicker.track

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_STATEMENT_BYTES = 15 * 1024 * 1024

@Composable
actual fun rememberStatementPicker(
  imageOcr: ImageOcr?,
  onReading: (Boolean) -> Unit,
  onResult: (StatementReadResult) -> Unit,
): () -> Unit {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val launcher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      onReading(true)
      scope.launch {
        try {
          val result = StatementReader.readUri(context, uri, imageOcr)
          onResult(result)
        } finally {
          onReading(false)
        }
      }
    }
  return {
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
  }
}

internal object StatementReader {
  suspend fun readUri(context: Context, uri: Uri, imageOcr: ImageOcr? = null): StatementReadResult =
    withContext(Dispatchers.IO) {
      val resolver = context.contentResolver
      val mime = resolver.getType(uri)?.lowercase().orEmpty()
      val name = queryDisplayName(context, uri)
      val lowerName = name?.lowercase().orEmpty()

      if (mime.startsWith("image/") || lowerName.endsWith(".png") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") || lowerName.endsWith(".webp")) {
        if (imageOcr == null) {
          return@withContext StatementReadResult.Unavailable(StatementReadFailure.IMAGE_OCR_UNAVAILABLE)
        }
        val ocrText = runCatching { imageOcr.extractText(uri.toString()) }.getOrNull()?.trim()
        return@withContext if (!ocrText.isNullOrEmpty()) {
          StatementReadResult.Text(ocrText, name)
        } else {
          StatementReadResult.Unavailable(StatementReadFailure.UNREADABLE)
        }
      }

      val bytes = readBoundedBytes(context, uri)
        ?: return@withContext StatementReadResult.Unavailable(StatementReadFailure.UNREADABLE)
      if (bytes.size > MAX_STATEMENT_BYTES) {
        return@withContext StatementReadResult.Unavailable(StatementReadFailure.TOO_LARGE)
      }

      val isPdf =
        mime == "application/pdf" ||
          lowerName.endsWith(".pdf") ||
          (bytes.size >= 5 && String(bytes, 0, 5, Charsets.US_ASCII) == "%PDF-")

      if (isPdf) {
        return@withContext when (val extracted = PdfTextExtractor.extract(bytes)) {
          is PdfExtractResult.Text -> StatementReadResult.Text(extracted.text, name)
          PdfExtractResult.Encrypted -> StatementReadResult.Unavailable(StatementReadFailure.ENCRYPTED_PDF)
          PdfExtractResult.Empty -> StatementReadResult.Unavailable(StatementReadFailure.SCANNED_OR_EMPTY_PDF)
        }
      }

      val isTextLike =
        mime.startsWith("text/") ||
          mime.contains("csv") ||
          mime == "application/octet-stream" ||
          lowerName.endsWith(".csv") ||
          lowerName.endsWith(".txt") ||
          lowerName.endsWith(".tsv")

      if (!isTextLike) {
        return@withContext StatementReadResult.Unavailable(StatementReadFailure.UNSUPPORTED_TYPE)
      }

      val text =
        String(bytes, Charsets.UTF_8)
          .removePrefix("\uFEFF")
          .trim()
      if (text.isEmpty() || text.count { it == '\uFFFD' } > text.length / 4) {
        return@withContext StatementReadResult.Unavailable(StatementReadFailure.UNREADABLE)
      }
      StatementReadResult.Text(text, name)
    }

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

  private fun queryDisplayName(context: Context, uri: Uri): String? =
    runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
      }
    }.getOrNull()
}
