package io.github.raghavsatyadev.cashbackpicker.track

sealed interface PdfExtractResult {
  data class Text(val text: String) : PdfExtractResult

  data object Encrypted : PdfExtractResult

  data object Empty : PdfExtractResult
}

/**
 * Extracts readable text from a PDF on-device, trying [passwords] when the PDF is encrypted.
 * Never invokes network or external services.
 */
expect fun extractPdfText(bytes: ByteArray, passwords: List<String> = emptyList()): PdfExtractResult
