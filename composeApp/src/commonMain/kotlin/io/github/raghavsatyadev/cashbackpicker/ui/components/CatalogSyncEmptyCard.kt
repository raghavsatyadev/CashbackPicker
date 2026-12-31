package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyBar
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.OnEnergy
import io.github.raghavsatyadev.appkit.energy.fill
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStage
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_sync_body
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_sync_failed_body
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_sync_failed_title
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
) {
  Box(
    modifier.fillMaxSize().padding(24.dp).testTag(CATALOG_SYNC_EMPTY_TAG),
    contentAlignment = Alignment.Center,
  ) {
    CatalogSyncCard(status, onRetry, Modifier.widthIn(max = 420.dp))
  }
}

/** The card alone, for a screen that still has other things to show without the card list. */
@Composable
fun CatalogSyncCard(
  status: CatalogSyncStatus,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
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

  GlassPanel(
    shape = MaterialTheme.shapes.extraLarge,
    color = s.surfaceContainerLow,
    modifier = modifier.fillMaxWidth(),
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
        EnergyBar(
          progress = { progress },
          hue = EnergyHue.Emerald,
          modifier = Modifier.fillMaxWidth(),
          thickness = 8.dp,
        )
        FlowRow(
          Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          SyncStagePill(stringResource(Res.string.catalog_sync_stage_fetch), active = stepIndex >= 0)
          SyncStagePill(stringResource(Res.string.catalog_sync_stage_verify), active = stepIndex >= 1)
          SyncStagePill(stringResource(Res.string.catalog_sync_stage_save), active = stepIndex >= 2)
        }
      } else {
        EnergyButton(
          onClick = onRetry,
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(CATALOG_SYNC_RETRY_TAG),
        ) {
          Text(stringResource(Res.string.catalog_sync_retry))
        }
      }
    }
  }
}

@Composable
private fun SyncStagePill(label: String, active: Boolean) {
  val s = MaterialTheme.colorScheme
  Box(
    modifier =
      Modifier.clip(CircleShape)
        .let { m ->
          if (active) m.background(Brush.horizontalGradient(EnergyHue.Emerald.fill()))
          else m.background(s.surfaceContainerLow).border(1.dp, s.outlineVariant.copy(alpha = 0.55f), CircleShape)
        }
  ) {
    Text(
      label,
      style = MaterialTheme.typography.labelMedium,
      color = if (active) OnEnergy else s.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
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
private fun CatalogSyncSavingLightPreview() {
  PreviewHost(dark = false) {
    CatalogSyncEmptyContent(
      status = CatalogSyncStatus(stage = CatalogSyncStage.SAVING),
      onRetry = {},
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
