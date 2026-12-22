package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.detail_import_statements
import io.github.raghavsatyadev.cashbackpicker.resources.detail_pdf_password
import io.github.raghavsatyadev.cashbackpicker.resources.detail_pdf_password_saved
import io.github.raghavsatyadev.cashbackpicker.resources.detail_pdf_pw_cleared_toast
import io.github.raghavsatyadev.cashbackpicker.resources.detail_pdf_pw_saved_toast
import io.github.raghavsatyadev.cashbackpicker.resources.ic_check_circle_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_upload
import io.github.raghavsatyadev.cashbackpicker.resources.import_applied
import io.github.raghavsatyadev.cashbackpicker.resources.import_applied_added
import io.github.raghavsatyadev.cashbackpicker.resources.import_applied_both
import io.github.raghavsatyadev.cashbackpicker.track.CardPasswordRow
import io.github.raghavsatyadev.cashbackpicker.track.rememberStatementPicker
import io.github.raghavsatyadev.cashbackpicker.ui.history.HistoryEvent
import io.github.raghavsatyadev.cashbackpicker.ui.history.HistoryViewModel
import io.github.raghavsatyadev.cashbackpicker.ui.history.StatementImportSheet
import io.github.raghavsatyadev.cashbackpicker.ui.settings.CardPasswordDialog
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Per-card manual statement controls: upload PDF/CSV statements pre-selected to this card, or
 * set/update/clear its encrypted PDF password in the on-device Keystore vault.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CardStatementActionsRow(
  hasSavedPassword: Boolean,
  onImportStatements: () -> Unit,
  onManagePdfPassword: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberAppHaptics()
  val s = MaterialTheme.colorScheme
  FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    FilledTonalButton(
      onClick = {
        haptics.tick()
        onImportStatements()
      },
      shapes = ButtonDefaults.shapes(),
      modifier = Modifier.heightIn(min = 44.dp),
    ) {
      Icon(painterResource(Res.drawable.ic_upload), contentDescription = null, Modifier.size(18.dp))
      Spacer(Modifier.size(8.dp))
      Text(stringResource(Res.string.detail_import_statements))
    }
    OutlinedButton(
      onClick = {
        haptics.tick()
        onManagePdfPassword()
      },
      shapes = ButtonDefaults.shapes(),
      modifier = Modifier.heightIn(min = 44.dp),
    ) {
      Text(stringResource(Res.string.detail_pdf_password))
      if (hasSavedPassword) {
        Spacer(Modifier.size(6.dp))
        Surface(
          shape = MaterialTheme.shapes.small,
          color = s.primaryContainer,
          contentColor = s.onPrimaryContainer,
        ) {
          Row(
            Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Icon(
              painterResource(Res.drawable.ic_check_circle_filled),
              contentDescription = null,
              Modifier.size(12.dp),
            )
            Text(
              stringResource(Res.string.detail_pdf_password_saved),
              style = MaterialTheme.typography.labelSmall,
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun CardStatementOverlayHost(
  cardId: String,
  password: CardPasswordRow?,
  showImport: Boolean,
  showPasswordDialog: Boolean,
  importViewModel: HistoryViewModel,
  snackbar: SnackbarHostState,
  onSavePassword: (String) -> Unit,
  onClearPassword: () -> Unit,
  onDismissImport: () -> Unit,
  onDismissPassword: () -> Unit,
) {
  val importState by importViewModel.importState.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()
  val haptics = rememberAppHaptics()
  val picker =
    rememberStatementPicker(
      preferredCardId = importState.selectedCardId ?: cardId,
      onProgress = { importViewModel.onEvent(HistoryEvent.ImportProgress(it)) },
      onReading = { importViewModel.onEvent(HistoryEvent.ImportReading(it)) },
      onResult = { importViewModel.onEvent(HistoryEvent.ImportResult(it)) },
    )
  LaunchedEffect(showImport, cardId) {
    if (showImport) {
      importViewModel.onEvent(HistoryEvent.SelectImportCard(cardId))
    }
  }
  if (showImport) {
    StatementImportSheet(
      state = importState,
      canRetry = picker.canRetry,
      onPickFile = picker.launch,
      onRetry = picker.retry,
      onSelectCard = { importViewModel.onEvent(HistoryEvent.SelectImportCard(it)) },
      onToggleMatch = { importViewModel.onEvent(HistoryEvent.ToggleImportMatch(it)) },
      onSelectAllMatches = { importViewModel.onEvent(HistoryEvent.SelectAllImportMatches) },
      onClearMatches = { importViewModel.onEvent(HistoryEvent.ClearImportMatches) },
      onToggleNew = { importViewModel.onEvent(HistoryEvent.ToggleImportNew(it)) },
      onSelectAllNew = { importViewModel.onEvent(HistoryEvent.SelectAllImportNew) },
      onClearNew = { importViewModel.onEvent(HistoryEvent.ClearImportNew) },
      onUnlockPassword = picker.unlockWithPassword,
      onSkipLocked = picker.skipLocked,
      onDismissPasswordPrompt = { importViewModel.onEvent(HistoryEvent.DismissPasswordPrompt) },
      onApply = {
        onDismissImport()
        scope.launch {
          val result = importViewModel.applySelectedImport()
          if (result.updated > 0 || result.added > 0) {
            snackbar.currentSnackbarData?.dismiss()
            val message =
              when {
                result.updated > 0 && result.added > 0 ->
                  getString(Res.string.import_applied_both, result.updated.toString(), result.added.toString())
                result.added > 0 ->
                  getString(Res.string.import_applied_added, result.added.toString())
                else ->
                  getString(Res.string.import_applied, result.updated.toString())
              }
            snackbar.showSnackbar(message)
          }
        }
      },
      onDismiss = {
        onDismissImport()
        importViewModel.onEvent(HistoryEvent.ResetImport)
      },
    )
  }
  if (showPasswordDialog && password != null) {
    CardPasswordDialog(
      row = password,
      onSave = { pw ->
        haptics.confirm()
        onSavePassword(pw)
        onDismissPassword()
        scope.launch {
          snackbar.currentSnackbarData?.dismiss()
          snackbar.showSnackbar(getString(Res.string.detail_pdf_pw_saved_toast))
        }
      },
      onClear = {
        haptics.tick()
        onClearPassword()
        onDismissPassword()
        scope.launch {
          snackbar.currentSnackbarData?.dismiss()
          snackbar.showSnackbar(getString(Res.string.detail_pdf_pw_cleared_toast))
        }
      },
      onDismiss = onDismissPassword,
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun CardStatementActionsUnsavedLightPreview() {
  PreviewHost(dark = false) {
    Surface(Modifier.padding(16.dp)) {
      CardStatementActionsRow(
        hasSavedPassword = false,
        onImportStatements = {},
        onManagePdfPassword = {},
      )
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun CardStatementActionsSavedDarkPreview() {
  PreviewHost(dark = true) {
    Surface(Modifier.padding(16.dp)) {
      CardStatementActionsRow(
        hasSavedPassword = true,
        onImportStatements = {},
        onManagePdfPassword = {},
      )
    }
  }
}
