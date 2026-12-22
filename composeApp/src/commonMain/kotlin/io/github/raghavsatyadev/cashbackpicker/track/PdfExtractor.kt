package io.github.raghavsatyadev.cashbackpicker.track

sealed interface PdfExtractResult {
  /** [password] is the one that opened it, null when none was needed. */
  class Text(val text: String, val password: String? = null) : PdfExtractResult

  data object Encrypted : PdfExtractResult

  data object Empty : PdfExtractResult
}

/**
 * Extracts readable text from a PDF on-device, trying [passwords] when the PDF is encrypted.
 * Never invokes network or external services.
 */
expect fun extractPdfText(bytes: ByteArray, passwords: List<String> = emptyList()): PdfExtractResult
