package io.github.raghavsatyadev.cashbackpicker.track

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * PDFBox-Android fallback and encrypted-PDF unlocker.
 * Runs 100% on-device; never logs passwords or document text.
 */
internal object PdfBoxExtractor {
  private val initialized = AtomicBoolean(false)

  fun ensureInitialized(context: Context) {
    if (initialized.compareAndSet(false, true)) {
      runCatching { PDFBoxResourceLoader.init(context.applicationContext) }
        .onFailure { initialized.set(false) }
    }
  }

  fun extract(bytes: ByteArray, passwords: List<String>): PdfExtractResult {
    val candidates =
      buildList {
        add("")
        for (pw in passwords) {
          if (pw.isNotEmpty() && pw !in this) add(pw)
        }
      }

    var sawInvalidPassword = false
    for (candidate in candidates) {
      try {
        val rawText =
          ByteArrayInputStream(bytes).use { input ->
            val doc =
              if (candidate.isEmpty()) PDDocument.load(input)
              else PDDocument.load(input, candidate)
            doc.use { loaded ->
              PDFTextStripper().apply { sortByPosition = true }.getText(loaded)
            }
          }
        val cleaned =
          rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(Regex("""[ \t]+\n"""), "\n")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
        return if (cleaned.any { it.isLetterOrDigit() }) {
          PdfExtractResult.Text(cleaned, candidate.ifEmpty { null })
        } else {
          PdfExtractResult.Empty
        }
      } catch (_: InvalidPasswordException) {
        sawInvalidPassword = true
      } catch (_: SecurityException) {
        sawInvalidPassword = true
      } catch (_: Throwable) {
        // Malformed or unsupported PDF structure; stop retrying passwords.
        return if (sawInvalidPassword) PdfExtractResult.Encrypted else PdfExtractResult.Empty
      }
    }
    return if (sawInvalidPassword) PdfExtractResult.Encrypted else PdfExtractResult.Empty
  }
}
