package io.github.raghavsatyadev.cashbackpicker.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.import_close
import io.github.raghavsatyadev.cashbackpicker.resources.ic_error_outline_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_upload
import io.github.raghavsatyadev.cashbackpicker.resources.import_apply
import io.github.raghavsatyadev.cashbackpicker.resources.import_clear_all
import io.github.raghavsatyadev.cashbackpicker.resources.import_earned_change
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_encrypted
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_image_ocr
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_scanned_pdf
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_too_large
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_unreadable
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_unsupported
import io.github.raghavsatyadev.cashbackpicker.resources.import_file_label
import io.github.raghavsatyadev.cashbackpicker.resources.import_matches_summary
import io.github.raghavsatyadev.cashbackpicker.resources.import_no_matches
import io.github.raghavsatyadev.cashbackpicker.resources.import_payee_change
import io.github.raghavsatyadev.cashbackpicker.resources.import_payee_new
import io.github.raghavsatyadev.cashbackpicker.resources.import_pick_another
import io.github.raghavsatyadev.cashbackpicker.resources.import_pick_file
import io.github.raghavsatyadev.cashbackpicker.resources.import_reading
import io.github.raghavsatyadev.cashbackpicker.resources.import_select_all
import io.github.raghavsatyadev.cashbackpicker.resources.import_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.import_title
import io.github.raghavsatyadev.cashbackpicker.resources.import_unnamed_payee
import io.github.raghavsatyadev.cashbackpicker.track.ImportedTxn
import io.github.raghavsatyadev.cashbackpicker.track.ReconcileMatch
import io.github.raghavsatyadev.cashbackpicker.track.StatementReadFailure
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Immutable
data class StatementImportUiState(
  val reading: Boolean = false,
  val fileName: String? = null,
  val parsedLoaded: Boolean = false,
  val matches: ImmutableList<ReconcileMatch> = persistentListOf(),
  val selectedIds: ImmutableSet<String> = persistentSetOf(),
  val failure: StatementReadFailure? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatementImportSheet(
  state: StatementImportUiState,
  onPickFile: () -> Unit,
  onToggleMatch: (String) -> Unit,
  onSelectAll: () -> Unit,
  onClearAll: () -> Unit,
  onApply: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    StatementImportSheetContent(
      state = state,
      onPickFile = onPickFile,
      onToggleMatch = onToggleMatch,
      onSelectAll = onSelectAll,
      onClearAll = onClearAll,
      onApply = onApply,
      onClose = onDismiss,
    )
  }
}

@Composable
fun StatementImportSheetContent(
  state: StatementImportUiState,
  onPickFile: () -> Unit,
  onToggleMatch: (String) -> Unit,
  onSelectAll: () -> Unit,
  onClearAll: () -> Unit,
  onApply: () -> Unit,
  onClose: () -> Unit,
) {
  val s = MaterialTheme.colorScheme
  val haptics = rememberAppHaptics()
  val selectedCount = state.matches.count { it.payment.id in state.selectedIds }

  Column(
    Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(stringResource(Res.string.import_title), style = MaterialTheme.typography.headlineSmall)
    Text(
      stringResource(Res.string.import_subtitle),
      style = MaterialTheme.typography.bodyMedium,
      color = s.onSurfaceVariant,
    )

    if (!state.parsedLoaded) {
      Button(
        onClick = {
          haptics.tick()
          onPickFile()
        },
        enabled = !state.reading,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
      ) {
        Icon(painterResource(Res.drawable.ic_upload), contentDescription = null, Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(stringResource(Res.string.import_pick_file))
      }
    } else {
      Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          state.fileName?.let { stringResource(Res.string.import_file_label, it) }
            ?: stringResource(Res.string.import_title),
          style = MaterialTheme.typography.labelLarge,
          color = s.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(8.dp))
        OutlinedButton(
          onClick = {
            haptics.tick()
            onPickFile()
          },
          enabled = !state.reading,
          shapes = ButtonDefaults.shapes(),
        ) {
          Text(stringResource(Res.string.import_pick_another))
        }
      }
    }

    if (state.reading) {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LinearWavyProgressIndicator(Modifier.fillMaxWidth())
        Text(
          stringResource(Res.string.import_reading),
          style = MaterialTheme.typography.bodySmall,
          color = s.onSurfaceVariant,
        )
      }
    }

    state.failure?.let { reason ->
      Surface(
        color = s.errorContainer,
        contentColor = s.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          Modifier.padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            painterResource(Res.drawable.ic_error_outline_filled),
            contentDescription = null,
            Modifier.size(20.dp),
          )
          Text(stringResource(reason.messageRes()), style = MaterialTheme.typography.bodyMedium)
        }
      }
    }

    if (state.parsedLoaded && !state.reading && state.failure == null) {
      if (state.matches.isEmpty()) {
        Surface(
          color = s.surfaceContainerHigh,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            stringResource(Res.string.import_no_matches),
            style = MaterialTheme.typography.bodyMedium,
            color = s.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      } else {
        Row(
          Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            stringResource(
              Res.string.import_matches_summary,
              state.matches.size.toString(),
              selectedCount.toString(),
            ),
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = s.primary,
            fontWeight = FontWeight.SemiBold,
          )
          val allSelected = selectedCount == state.matches.size
          TextButton(
            onClick = {
              haptics.tick()
              if (allSelected) onClearAll() else onSelectAll()
            },
            shapes = ButtonDefaults.shapes(),
          ) {
            Text(stringResource(if (allSelected) Res.string.import_clear_all else Res.string.import_select_all))
          }
        }

        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
          contentPadding = PaddingValues(vertical = 2.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(state.matches, key = { it.payment.id }) { match ->
            ReconcileMatchRow(
              match = match,
              checked = match.payment.id in state.selectedIds,
              onToggle = {
                haptics.tick()
                onToggleMatch(match.payment.id)
              },
            )
          }
        }
      }
    }

    Row(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TextButton(onClick = onClose, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.import_close))
      }
      if (state.matches.isNotEmpty()) {
        Button(
          onClick = {
            haptics.confirm()
            onApply()
          },
          enabled = selectedCount > 0 && !state.reading,
          shapes = ButtonDefaults.shapes(),
          modifier = Modifier.weight(1f).height(ButtonDefaults.MediumContainerHeight),
        ) {
          Text(stringResource(Res.string.import_apply, selectedCount.toString()))
        }
      }
    }
  }
}

@Composable
private fun ReconcileMatchRow(
  match: ReconcileMatch,
  checked: Boolean,
  onToggle: () -> Unit,
) {
  val s = MaterialTheme.colorScheme
  val shape = MaterialTheme.shapes.large
  Surface(
    color = if (checked) s.secondaryContainer.copy(alpha = 0.65f) else s.surfaceContainerLow,
    shape = shape,
    modifier =
      Modifier.fillMaxWidth()
        .clip(shape)
        .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
  ) {
    Row(
      Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Checkbox(checked = checked, onCheckedChange = null)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          "${IndiaTime.dayLabel(match.payment.atEpochMs)} · ${formatRupees(match.payment.amount)}",
          style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.SemiBold,
        )
        val existingPayee = match.payment.payeeName?.takeIf { it.isNotBlank() }
        if (match.proposedPayee != null) {
          val label =
            if (existingPayee != null) {
              stringResource(Res.string.import_payee_change, existingPayee, match.proposedPayee)
            } else {
              stringResource(Res.string.import_payee_new, match.proposedPayee)
            }
          Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = s.primary,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        } else {
          Text(
            existingPayee ?: match.payment.payeeVpa.ifBlank { stringResource(Res.string.import_unnamed_payee) },
            style = MaterialTheme.typography.bodySmall,
            color = s.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        match.proposedEarned?.let { nextEarned ->
          Text(
            stringResource(
              Res.string.import_earned_change,
              "+" + formatRupees(match.payment.earned),
              "+" + formatRupees(nextEarned),
            ),
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = s.tertiary,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

private fun StatementReadFailure.messageRes(): StringResource =
  when (this) {
    StatementReadFailure.ENCRYPTED_PDF -> Res.string.import_err_encrypted
    StatementReadFailure.SCANNED_OR_EMPTY_PDF -> Res.string.import_err_scanned_pdf
    StatementReadFailure.IMAGE_OCR_UNAVAILABLE -> Res.string.import_err_image_ocr
    StatementReadFailure.TOO_LARGE -> Res.string.import_err_too_large
    StatementReadFailure.UNSUPPORTED_TYPE -> Res.string.import_err_unsupported
    StatementReadFailure.UNREADABLE -> Res.string.import_err_unreadable
  }

@Preview(showBackground = true)
@Composable
private fun StatementImportIdleLightPreview() {
  PreviewHost(dark = false) {
    StatementImportSheetContent(
      state = StatementImportUiState(),
      onPickFile = {},
      onToggleMatch = {},
      onSelectAll = {},
      onClearAll = {},
      onApply = {},
      onClose = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun StatementImportMatchesLightPreview() {
  PreviewHost(dark = false) { StatementImportMatchesSample() }
}

@Preview(showBackground = true)
@Composable
private fun StatementImportMatchesDarkPreview() {
  PreviewHost(dark = true) { StatementImportMatchesSample() }
}

@Preview(showBackground = true)
@Composable
private fun StatementImportErrorPreview() {
  PreviewHost(dark = false) {
    StatementImportSheetContent(
      state = StatementImportUiState(failure = StatementReadFailure.IMAGE_OCR_UNAVAILABLE),
      onPickFile = {},
      onToggleMatch = {},
      onSelectAll = {},
      onClearAll = {},
      onApply = {},
      onClose = {},
    )
  }
}

@Composable
private fun StatementImportMatchesSample() {
  val p1 = PreviewFixtures.samplePayments[0]
  val p2 = PreviewFixtures.samplePayments[2]
  val matches =
    persistentListOf(
      ReconcileMatch(
        payment = p1.copy(payeeName = null, earned = 0.0),
        imported = ImportedTxn(p1.amount, p1.atEpochMs, "Blinkit Instant", 37.5),
        proposedPayee = "Blinkit Instant",
        proposedEarned = 37.5,
      ),
      ReconcileMatch(
        payment = p2,
        imported = ImportedTxn(p2.amount, p2.atEpochMs, "Blue Tokai Coffee", 11.4),
        proposedPayee = null,
        proposedEarned = 11.4,
      ),
    )
  StatementImportSheetContent(
    state =
      StatementImportUiState(
        fileName = "kiwi_dec_2026.pdf",
        parsedLoaded = true,
        matches = matches,
        selectedIds = persistentSetOf(p1.id),
      ),
    onPickFile = {},
    onToggleMatch = {},
    onSelectAll = {},
    onClearAll = {},
    onApply = {},
    onClose = {},
  )
}
