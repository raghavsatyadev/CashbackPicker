package io.github.raghavsatyadev.cashbackpicker.track

import androidx.compose.runtime.Composable

enum class StatementReadFailure {
  UNREADABLE,
  TOO_LARGE,
  ENCRYPTED_PDF,
  SCANNED_OR_EMPTY_PDF,
  IMAGE_OCR_UNAVAILABLE,
  UNSUPPORTED_TYPE,
}

sealed interface StatementReadResult {
  data class Text(val content: String, val displayName: String?) : StatementReadResult

  data class Unavailable(val reason: StatementReadFailure) : StatementReadResult
}

/** Optional on-device OCR hook for screenshot images when an OCR library is wired in. */
fun interface ImageOcr {
  suspend fun extractText(uriString: String): String?
}

/**
 * Launches the system document picker for on-device statement reading (PDF, CSV, plain text,
 * or image when [imageOcr] is supplied). Returns nothing if the user cancels.
 */
@Composable
expect fun rememberStatementPicker(
  imageOcr: ImageOcr? = null,
  onReading: (Boolean) -> Unit = {},
  onResult: (StatementReadResult) -> Unit,
): () -> Unit
