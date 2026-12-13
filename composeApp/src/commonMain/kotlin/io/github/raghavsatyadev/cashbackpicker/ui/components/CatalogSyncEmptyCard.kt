package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStage
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_sync_body
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_sync_failed_body
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_sync_failed_title
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_sync_live_fallback
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_sync_retry
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_sync_stage_fetch
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_sync_stage_save
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_sync_stage_verify
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_sync_title
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

const val CATALOG_SYNC_EMPTY_TAG = "catalog_sync_empty"
const val CATALOG_SYNC_RETRY_TAG = "catalog_sync_retry"

/**
 * Shown on first launch while Room has no persisted server catalogue yet. Displays the 3-stage
 * Ed25519 sync progress (Fetching -> Verifying -> Saving) or a Retry button when offline/failed.
 */
@Composable
fun CatalogSyncEmptyContent(
  status: CatalogSyncStatus,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
  showLiveFallbackHint: Boolean = false,
) {
  val failed = status.stage == CatalogSyncStage.FAILED
  val s = MaterialTheme.colorScheme
  val stepIndex =
    when (status.stage) {
      CatalogSyncStage.IDLE, CatalogSyncStage.FETCHING -> 0
      CatalogSyncStage.VERIFYING -> 1
      CatalogSyncStage.SAVING, CatalogSyncStage.DONE -> 2
      CatalogSyncStage.FAILED -> -1
    }
  val progress =
    when (status.stage) {
      CatalogSyncStage.FETCHING -> 0.33f
      CatalogSyncStage.VERIFYING -> 0.66f
      CatalogSyncStage.SAVING -> 0.94f
      CatalogSyncStage.DONE -> 1f
      else -> 0f
    }

  Box(
    modifier.fillMaxSize().padding(24.dp).testTag(CATALOG_SYNC_EMPTY_TAG),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = MaterialTheme.shapes.extraLarge,
      color = s.surfaceContainerLow,
      modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
    ) {
      Column(
        Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          stringResource(if (failed) Res.string.catalog_sync_failed_title else Res.string.catalog_sync_title),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.SemiBold,
          textAlign = TextAlign.Center,
        )
        Text(
          stringResource(if (failed) Res.string.catalog_sync_failed_body else Res.string.catalog_sync_body),
          style = MaterialTheme.typography.bodyMedium,
          color = s.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        if (!failed) {
          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
          )
          Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
          ) {
            SyncStagePill(stringResource(Res.string.catalog_sync_stage_fetch), active = stepIndex >= 0)
            SyncStagePill(stringResource(Res.string.catalog_sync_stage_verify), active = stepIndex >= 1)
            SyncStagePill(stringResource(Res.string.catalog_sync_stage_save), active = stepIndex >= 2)
          }
          if (showLiveFallbackHint) {
            Text(
              stringResource(Res.string.catalog_sync_live_fallback),
              style = MaterialTheme.typography.labelMedium,
              color = s.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        } else {
          status.detail?.takeIf { it.isNotBlank() }?.let { reason ->
            Surface(shape = MaterialTheme.shapes.small, color = s.errorContainer) {
              Text(
                reason,
                style = MaterialTheme.typography.labelMedium,
                color = s.onErrorContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }
          }
          Button(
            onClick = onRetry,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(CATALOG_SYNC_RETRY_TAG),
          ) {
            Text(stringResource(Res.string.catalog_sync_retry))
          }
        }
      }
    }
  }
}

@Composable
private fun SyncStagePill(label: String, active: Boolean) {
  val s = MaterialTheme.colorScheme
  Surface(
    shape = MaterialTheme.shapes.small,
    color = if (active) s.tertiaryContainer else s.surfaceContainerHigh,
  ) {
    Text(
      label,
      style = MaterialTheme.typography.labelMedium,
      color = if (active) s.onTertiaryContainer else s.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun CatalogSyncVerifyingLightPreview() {
  PreviewHost(dark = false) {
    CatalogSyncEmptyContent(
      status = CatalogSyncStatus(stage = CatalogSyncStage.VERIFYING),
      onRetry = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun CatalogSyncVerifyingDarkPreview() {
  PreviewHost(dark = true) {
    CatalogSyncEmptyContent(
      status = CatalogSyncStatus(stage = CatalogSyncStage.VERIFYING),
      onRetry = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun CatalogSyncLiveFallbackLightPreview() {
  PreviewHost(dark = false) {
    CatalogSyncEmptyContent(
      status = CatalogSyncStatus(stage = CatalogSyncStage.SAVING),
      onRetry = {},
      showLiveFallbackHint = true,
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun CatalogSyncFailedDarkPreview() {
  PreviewHost(dark = true) {
    CatalogSyncEmptyContent(
      status = CatalogSyncStatus(stage = CatalogSyncStage.FAILED, detail = "bad-signature"),
      onRetry = {},
    )
  }
}
