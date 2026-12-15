package io.github.raghavsatyadev.cashbackpicker.track

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

enum class StatementReadFailure {
  UNREADABLE,
  TOO_LARGE,
  ENCRYPTED_PDF,
  SCANNED_OR_EMPTY_PDF,
  IMAGE_OCR_UNAVAILABLE,
  OCR_MODEL_UNAVAILABLE,
  UNSUPPORTED_TYPE,
}

enum class OcrModelStatus {
  READY,
  UNAVAILABLE,
}

data class StatementReadItem(
  val content: String,
  val displayName: String?,
)

sealed interface StatementReadResult {
  data class Batch(
    val items: List<StatementReadItem>,
    val failures: List<Pair<String?, StatementReadFailure>> = emptyList(),
  ) : StatementReadResult

  data class NeedsPassword(
    val lockedFileNames: List<String>,
    val unlockedItems: List<StatementReadItem>,
    val otherFailures: List<Pair<String?, StatementReadFailure>> = emptyList(),
    val wrongPasswordAttempt: Boolean = false,
  ) : StatementReadResult

  data class Unavailable(val reason: StatementReadFailure) : StatementReadResult
}

sealed interface StatementReadProgress {
  data class Reading(
    val completed: Int,
    val total: Int,
    val currentName: String? = null,
  ) : StatementReadProgress

  data class DownloadingOcrModel(val progressPercent: Int? = null) : StatementReadProgress
}

/** On-device OCR hook for screenshot images. */
interface ImageOcr {
  suspend fun ensureReady(onDownloadProgress: (Int?) -> Unit): OcrModelStatus = OcrModelStatus.READY

  suspend fun extractText(uriString: String): String?
}

@Stable
class StatementPicker(
  val launch: () -> Unit,
  val retry: () -> Unit,
  val canRetry: Boolean,
  val unlockWithPassword: (password: String, label: String, saveToVault: Boolean) -> Unit = { _, _, _ -> },
  val skipLocked: () -> Unit = {},
)

/**
 * Launches the system multi-document picker for on-device statement reading (PDF, CSV, plain text,
 * or screenshot images via on-device OCR). Returns nothing if the user cancels.
 */
@Composable
expect fun rememberStatementPicker(
  imageOcr: ImageOcr? = null,
  preferredCardId: String? = null,
  onProgress: (StatementReadProgress) -> Unit = {},
  onReading: (Boolean) -> Unit = {},
  onResult: (StatementReadResult) -> Unit,
): StatementPicker
