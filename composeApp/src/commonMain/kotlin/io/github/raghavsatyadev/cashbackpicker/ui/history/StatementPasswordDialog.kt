package io.github.raghavsatyadev.cashbackpicker.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.common_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_bank_hint
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_dialog_title
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_hide
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_label_hint
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_label_placeholder
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_locked_count
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_locked_more
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_password_label
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_save_checkbox
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_show
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_skip_locked
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_unlock_cta
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_wrong_error
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyButton
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * In-sheet M3 dialog for unlocking password-protected bank/card PDF statements on-device.
 * Supports multi-file batches (e.g. 12 monthly PDFs) and optional Keystore-encrypted saving.
 */
@Composable
fun StatementPasswordDialog(
  lockedFileNames: ImmutableList<String>,
  unlockedCount: Int,
  wrongPasswordAttempt: Boolean,
  busy: Boolean,
  defaultLabel: String = "",
  onUnlock: (password: String, label: String, saveToVault: Boolean) -> Unit,
  onSkipLocked: () -> Unit,
  onDismiss: () -> Unit,
) {
  var password by rememberSaveable { mutableStateOf("") }
  var passwordVisible by rememberSaveable { mutableStateOf(false) }
  var saveToVault by rememberSaveable { mutableStateOf(true) }
  var label by rememberSaveable(defaultLabel) { mutableStateOf(defaultLabel) }
  val haptics = rememberAppHaptics()

  val submit = {
    if (password.isNotBlank() && !busy) {
      haptics.confirm()
      onUnlock(password, label, saveToVault)
    }
  }

  AlertDialog(
      modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
      properties = DialogProperties(usePlatformDefaultWidth = false),
    onDismissRequest = { if (!busy) onDismiss() },
    title = { Text(stringResource(Res.string.stmt_pw_dialog_title)) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val fileSummary =
          when {
            lockedFileNames.size <= 2 -> lockedFileNames.joinToString(", ")
            else ->
              stringResource(
                Res.string.stmt_pw_locked_more,
                lockedFileNames.take(2).joinToString(", "),
                (lockedFileNames.size - 2).toString(),
              )
          }
        Text(
          stringResource(Res.string.stmt_pw_locked_count, lockedFileNames.size.toString(), fileSummary),
          style = MaterialTheme.typography.bodyMedium,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          stringResource(Res.string.stmt_pw_bank_hint),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text(stringResource(Res.string.stmt_pw_password_label)) },
          singleLine = true,
          enabled = !busy,
          isError = wrongPasswordAttempt,
          supportingText =
            if (wrongPasswordAttempt) {
              { Text(stringResource(Res.string.stmt_pw_wrong_error)) }
            } else {
              null
            },
          visualTransformation =
            if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions =
            KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Done,
            ),
          keyboardActions = KeyboardActions(onDone = { submit() }),
          trailingIcon = {
            TextButton(onClick = { passwordVisible = !passwordVisible }) {
              Text(stringResource(if (passwordVisible) Res.string.stmt_pw_hide else Res.string.stmt_pw_show))
            }
          },
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier =
            Modifier.fillMaxWidth()
              .toggleable(
                value = saveToVault,
                enabled = !busy,
                role = Role.Checkbox,
                onValueChange = {
                  haptics.tick()
                  saveToVault = it
                },
              )
              .padding(vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Checkbox(checked = saveToVault, onCheckedChange = null, enabled = !busy)
          Text(
            stringResource(Res.string.stmt_pw_save_checkbox),
            style = MaterialTheme.typography.bodySmall,
          )
        }

        if (saveToVault) {
          OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text(stringResource(Res.string.stmt_pw_label_hint)) },
            placeholder = { Text(stringResource(Res.string.stmt_pw_label_placeholder)) },
            singleLine = true,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    },
    confirmButton = {
      EnergyButton(
        onClick = submit,
        enabled = password.isNotBlank() && !busy,
      ) {
        Text(stringResource(Res.string.stmt_pw_unlock_cta))
      }
    },
    dismissButton = {
      TextButton(
        onClick = {
          haptics.tick()
          if (unlockedCount > 0) onSkipLocked() else onDismiss()
        },
        enabled = !busy,
        shapes = ButtonDefaults.shapes(),
      ) {
        Text(
          stringResource(
            if (unlockedCount > 0) Res.string.stmt_pw_skip_locked else Res.string.common_cancel
          )
        )
      }
    },
  )
}

@Preview(showBackground = true)
@Composable
private fun StatementPasswordDialogLightPreview() {
  PreviewHost(dark = false) {
    StatementPasswordDialog(
      lockedFileNames = persistentListOf("HDFC_Jan_2026.pdf", "HDFC_Feb_2026.pdf", "HDFC_Mar_2026.pdf"),
      unlockedCount = 2,
      wrongPasswordAttempt = false,
      busy = false,
      onUnlock = { _, _, _ -> },
      onSkipLocked = {},
      onDismiss = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun StatementPasswordDialogErrorDarkPreview() {
  PreviewHost(dark = true) {
    StatementPasswordDialog(
      lockedFileNames = persistentListOf("SBI_Card_Statement.pdf"),
      unlockedCount = 0,
      wrongPasswordAttempt = true,
      busy = false,
      onUnlock = { _, _, _ -> },
      onSkipLocked = {},
      onDismiss = {},
    )
  }
}
