package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.cashbackpicker.data.BackupLock
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.backup_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.backup_pw_again
import io.github.raghavsatyadev.cashbackpicker.resources.backup_pw_body_open
import io.github.raghavsatyadev.cashbackpicker.resources.backup_pw_body_save
import io.github.raghavsatyadev.cashbackpicker.resources.backup_pw_differs
import io.github.raghavsatyadev.cashbackpicker.resources.backup_pw_go_open
import io.github.raghavsatyadev.cashbackpicker.resources.backup_pw_go_save
import io.github.raghavsatyadev.cashbackpicker.resources.backup_pw_label
import io.github.raghavsatyadev.cashbackpicker.resources.backup_pw_short
import io.github.raghavsatyadev.cashbackpicker.resources.backup_pw_title_open
import io.github.raghavsatyadev.cashbackpicker.resources.backup_pw_title_save
import io.github.raghavsatyadev.cashbackpicker.resources.backup_pw_wrong
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

/** Asks for the backup password: twice when [saving], as a typing mistake would lock the file for good. */
@Composable
fun BackupPasswordDialog(
  saving: Boolean,
  onPassword: (String) -> Unit,
  onDismiss: () -> Unit,
  wrong: Boolean = false,
  busy: Boolean = false,
) {
  // Not saveable: a password must not end up in the saved instance state.
  var password by remember { mutableStateOf("") }
  var again by remember { mutableStateOf("") }
  var typedSince by remember(wrong, busy) { mutableStateOf(false) }
  val ready = !busy && if (saving) password.length >= BackupLock.MIN_PASSWORD && password == again else password.isNotEmpty()
  val showWrong = wrong && !busy && !typedSince
  AlertDialog(
    modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
    properties = DialogProperties(usePlatformDefaultWidth = false),
    onDismissRequest = { if (!busy) onDismiss() },
    title = { Text(stringResource(if (saving) Res.string.backup_pw_title_save else Res.string.backup_pw_title_open)) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(if (saving) Res.string.backup_pw_body_save else Res.string.backup_pw_body_open))
        PasswordBox(
          stringResource(Res.string.backup_pw_label),
          password,
          !busy,
          showWrong,
          if (showWrong) stringResource(Res.string.backup_pw_wrong)
          else if (saving) stringResource(Res.string.backup_pw_short, BackupLock.MIN_PASSWORD) else null,
          last = !saving,
          onDone = { if (ready) onPassword(password) },
        ) {
          password = it
          typedSince = true
        }
        if (saving) {
          // Said only once as much is typed as in the first box.
          val differs = again.length >= password.length && again.isNotEmpty() && again != password
          PasswordBox(
            stringResource(Res.string.backup_pw_again),
            again,
            !busy,
            differs,
            if (differs) stringResource(Res.string.backup_pw_differs) else null,
            last = true,
            onDone = { if (ready) onPassword(password) },
          ) {
            again = it
          }
        }
      }
    },
    confirmButton = {
      TextButton({ onPassword(password) }, enabled = ready) {
        Text(stringResource(if (saving) Res.string.backup_pw_go_save else Res.string.backup_pw_go_open))
      }
    },
    dismissButton = { TextButton(onDismiss, enabled = !busy) { Text(stringResource(Res.string.backup_cancel)) } },
  )
}

@Composable
private fun PasswordBox(
  label: String,
  value: String,
  enabled: Boolean,
  error: Boolean,
  note: String?,
  last: Boolean,
  onDone: () -> Unit,
  onValue: (String) -> Unit,
) {
  OutlinedTextField(
    value = value,
    onValueChange = onValue,
    label = { Text(label) },
    enabled = enabled,
    isError = error,
    supportingText = note?.let { { Text(it) } },
    singleLine = true,
    visualTransformation = PasswordVisualTransformation(),
    keyboardOptions =
      KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = if (last) ImeAction.Done else ImeAction.Next),
    keyboardActions = KeyboardActions(onDone = { onDone() }),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth(),
  )
}

@Preview
@Composable
private fun BackupPasswordSaveLightPreview() {
  PreviewHost(dark = false) { BackupPasswordDialog(saving = true, onPassword = {}, onDismiss = {}) }
}

@Preview
@Composable
private fun BackupPasswordWrongDarkPreview() {
  PreviewHost(dark = true) { BackupPasswordDialog(saving = false, onPassword = {}, onDismiss = {}, wrong = true) }
}
