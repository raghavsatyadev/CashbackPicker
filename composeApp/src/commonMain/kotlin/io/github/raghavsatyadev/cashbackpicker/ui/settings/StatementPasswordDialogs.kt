@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.common_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.detail_pdf_pw_clear
import io.github.raghavsatyadev.cashbackpicker.resources.detail_pdf_pw_dialog_title
import io.github.raghavsatyadev.cashbackpicker.resources.detail_pdf_pw_update
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_add_bank
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_custom_bank_label
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_save
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_also_opens
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_hide
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_label_placeholder
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_password_label
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_shared
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_show
import io.github.raghavsatyadev.cashbackpicker.track.CardPasswordRow
import io.github.raghavsatyadev.cashbackpicker.track.CardPasswordState
import io.github.raghavsatyadev.cashbackpicker.track.OtherPasswordRow
import io.github.raghavsatyadev.cashbackpicker.track.StatementCard
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

private val COMMON_INDIAN_BANKS =
  listOf(
    "HDFC Bank", "ICICI Bank", "Axis Bank", "SBI Card",
    "IDFC FIRST Bank", "Kotak Mahindra", "YES Bank", "IndusInd Bank",
  )

/** Sets, changes or clears the statement password of one card. Shared by the card's page and the settings list. */
@Composable
internal fun CardPasswordDialog(row: CardPasswordRow, onSave: (String) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit) {
  val saved = row.state == CardPasswordState.SAVED
  PasswordDialog(title = stringResource(Res.string.detail_pdf_pw_dialog_title), saved = saved, onSave = onSave, onDismiss = onDismiss) {
    Column {
      Text(row.card.title, style = MaterialTheme.typography.titleMedium)
      Text(row.card.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    PasswordHintText(row.card.bank, row.hint, cardName = row.holderName, cardDigits = row.cardDigits)
    if (row.sharedFrom != null) Text(stringResource(Res.string.stmt_pw_shared, row.sharedFrom), style = MaterialTheme.typography.bodyMedium)
    if (row.alsoOpens.isNotEmpty()) {
      Text(stringResource(Res.string.stmt_pw_also_opens, row.alsoOpens.joinToString(", ")), style = MaterialTheme.typography.bodyMedium)
    }
    if (saved) {
      TextButton(onClick = onClear, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.detail_pdf_pw_clear), color = MaterialTheme.colorScheme.error)
      }
    }
  }
}

/** The same for a bank without a card in the wallet; [row] is null to add a new one. */
@Composable
internal fun BankPasswordDialog(row: OtherPasswordRow?, onDismiss: () -> Unit, onSave: (bank: String, password: String) -> Unit) {
  var bank by rememberSaveable { mutableStateOf(row?.label.orEmpty()) }
  PasswordDialog(
    title = row?.label ?: stringResource(Res.string.settings_stmt_pw_add_bank),
    saved = row?.entryId != null,
    canSave = bank.isNotBlank(),
    onSave = { onSave(bank.trim(), it) },
    onDismiss = onDismiss,
  ) {
    PasswordHintText(bank, row?.locked?.hint, cardName = row?.locked?.cardName, cardDigits = row?.locked?.cardDigits)
    if (row == null) {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        COMMON_INDIAN_BANKS.forEach { preset ->
          FilterChip(selected = bank.equals(preset, ignoreCase = true), onClick = { bank = preset }, label = { Text(preset) })
        }
      }
      OutlinedTextField(
        value = bank,
        onValueChange = { bank = it },
        label = { Text(stringResource(Res.string.settings_stmt_pw_custom_bank_label)) },
        placeholder = { Text(stringResource(Res.string.stmt_pw_label_placeholder)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

@Composable
private fun PasswordDialog(
  title: String,
  saved: Boolean,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit,
  canSave: Boolean = true,
  content: @Composable ColumnScope.() -> Unit,
) {
  // Not saveable: a password must not end up in the saved instance state.
  var password by remember { mutableStateOf("") }
  val ready = canSave && password.isNotBlank()
  AlertDialog(
    modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
    properties = DialogProperties(usePlatformDefaultWidth = false),
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        content()
        StatementPasswordField(password, onValueChange = { password = it }, onDone = { if (ready) onSave(password) })
      }
    },
    confirmButton = {
      Button(onClick = { onSave(password) }, enabled = ready, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(if (saved) Res.string.detail_pdf_pw_update else Res.string.settings_stmt_pw_save))
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } },
  )
}

@Composable
internal fun StatementPasswordField(
  value: String,
  onValueChange: (String) -> Unit,
  onDone: () -> Unit,
  enabled: Boolean = true,
  error: String? = null,
) {
  var visible by remember { mutableStateOf(false) }
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(stringResource(Res.string.stmt_pw_password_label)) },
    singleLine = true,
    enabled = enabled,
    isError = error != null,
    supportingText = error?.let { { Text(it) } },
    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { onDone() }),
    trailingIcon = {
      TextButton(onClick = { visible = !visible }) {
        Text(stringResource(if (visible) Res.string.stmt_pw_hide else Res.string.stmt_pw_show))
      }
    },
    modifier = Modifier.fillMaxWidth(),
  )
}

@Preview
@Composable
private fun CardPasswordDialogNewPreview() {
  PreviewHost(dark = false) {
    val card = StatementCard("swiggy_hdfc", "Swiggy HDFC", "HDFC Bank", setOf("hdfc"), listOf("2222"))
    CardPasswordDialog(CardPasswordRow(card, locked = 3, holderName = "ASHA RANI PATEL"), {}, {}, {})
  }
}

@Preview
@Composable
private fun CardPasswordDialogSavedDarkPreview() {
  PreviewHost(dark = true) {
    val card = StatementCard("kiwi", "Kiwi YES Bank Neon", "YES Bank via Kiwi", setOf("yes"), listOf("4821"))
    CardPasswordDialog(CardPasswordRow(card, CardPasswordState.SAVED, "1", alsoOpens = listOf("ICICI Bank ••3333")), {}, {}, {})
  }
}

@Preview
@Composable
private fun BankPasswordDialogPreview() {
  PreviewHost(dark = false) { BankPasswordDialog(null, {}, { _, _ -> }) }
}
