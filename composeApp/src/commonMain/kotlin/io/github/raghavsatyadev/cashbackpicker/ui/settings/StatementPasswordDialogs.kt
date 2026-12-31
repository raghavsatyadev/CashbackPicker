@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.action_done
import io.github.raghavsatyadev.cashbackpicker.resources.common_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.detail_pdf_pw_clear
import io.github.raghavsatyadev.cashbackpicker.resources.detail_pdf_pw_dialog_title
import io.github.raghavsatyadev.cashbackpicker.resources.detail_pdf_pw_update
import io.github.raghavsatyadev.cashbackpicker.resources.ic_check_circle_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_info_outline
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_add_bank
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_custom_bank_label
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_save
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_opened
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_also_opens
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_hide
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_label_placeholder
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_password_label
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_result_left
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_result_none_waiting
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_result_not_for
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_result_offline
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_result_save_failed
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_result_signed_out
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_result_tested_on
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_result_untested
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_result_works
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_result_wrong
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_shared
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_show
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_testing
import io.github.raghavsatyadev.cashbackpicker.track.CardPasswordRow
import io.github.raghavsatyadev.cashbackpicker.track.CardPasswordState
import io.github.raghavsatyadev.cashbackpicker.track.OtherPasswordRow
import io.github.raghavsatyadev.cashbackpicker.track.PasswordCheck
import io.github.raghavsatyadev.cashbackpicker.track.PasswordResult
import io.github.raghavsatyadev.cashbackpicker.track.StatementCard
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyButton
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val COMMON_INDIAN_BANKS =
  listOf(
    "HDFC Bank", "ICICI Bank", "Axis Bank", "SBI Card",
    "IDFC FIRST Bank", "Kotak Mahindra", "YES Bank", "IndusInd Bank",
  )

/** Sets, changes or clears the statement password of one card. Shared by the card's page and the settings list. */
@Composable
internal fun CardPasswordDialog(row: CardPasswordRow, onSave: suspend (String) -> PasswordResult, onClear: () -> Unit, onDismiss: () -> Unit) {
  val saved = row.state == CardPasswordState.SAVED
  PasswordDialog(
    title = stringResource(Res.string.detail_pdf_pw_dialog_title),
    savedFor = row.card.title,
    saved = saved,
    onSave = onSave,
    onDismiss = onDismiss,
  ) { busy ->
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
      TextButton(onClick = onClear, enabled = !busy, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.detail_pdf_pw_clear), color = if (busy) Color.Unspecified else MaterialTheme.colorScheme.error)
      }
    }
  }
}

/** The same for a bank without a card in the wallet; [row] is null to add a new one. */
@Composable
internal fun BankPasswordDialog(row: OtherPasswordRow?, onDismiss: () -> Unit, onSave: suspend (bank: String, password: String) -> PasswordResult) {
  var bank by rememberSaveable { mutableStateOf(row?.label.orEmpty()) }
  PasswordDialog(
    title = row?.label ?: stringResource(Res.string.settings_stmt_pw_add_bank),
    savedFor = bank.trim(),
    saved = row?.entryId != null,
    canSave = bank.isNotBlank(),
    onSave = { onSave(bank.trim(), it) },
    onDismiss = onDismiss,
  ) { busy ->
    PasswordHintText(bank, row?.locked?.hint, cardName = row?.locked?.cardName, cardDigits = row?.locked?.cardDigits)
    if (row == null) {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        COMMON_INDIAN_BANKS.forEach { preset ->
          FilterChip(selected = bank.equals(preset, ignoreCase = true), onClick = { bank = preset }, enabled = !busy, label = { Text(preset) })
        }
      }
      OutlinedTextField(
        value = bank,
        onValueChange = { bank = it },
        label = { Text(stringResource(Res.string.settings_stmt_pw_custom_bank_label)) },
        placeholder = { Text(stringResource(Res.string.stmt_pw_label_placeholder)) },
        singleLine = true,
        enabled = !busy,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

/** Stays open while [onSave] tests the password, then says whether it works. */
@Composable
private fun PasswordDialog(
  title: String,
  savedFor: String,
  saved: Boolean,
  onSave: suspend (String) -> PasswordResult,
  onDismiss: () -> Unit,
  canSave: Boolean = true,
  content: @Composable ColumnScope.(busy: Boolean) -> Unit,
) {
  // Not saveable: a password must not end up in the saved instance state.
  var password by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  var result by remember { mutableStateOf<PasswordResult?>(null) }
  val scope = rememberCoroutineScope()
  val haptics = rememberAppHaptics()
  val submit = {
    if (canSave && password.isNotBlank() && !busy) {
      haptics.tick()
      busy = true
      result = null
      scope.launch {
        try {
          result = onSave(password).also { if (it.check == PasswordCheck.WORKS) haptics.confirm() else haptics.tick() }
        } finally {
          busy = false
        }
      }
    }
  }
  val done = result?.takeIf { it.check != PasswordCheck.WRONG && it.check != PasswordCheck.SAVE_FAILED }
  AlertDialog(
    modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
    properties = DialogProperties(usePlatformDefaultWidth = false),
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (done != null) {
          PasswordResultContent(savedFor, done)
        } else {
          content(busy)
          StatementPasswordField(
            password,
            onValueChange = {
              password = it
              result = null
            },
            onDone = { submit() },
            enabled = !busy,
            error =
              when (result?.check) {
                PasswordCheck.WRONG -> stringResource(Res.string.stmt_pw_result_wrong)
                PasswordCheck.SAVE_FAILED -> stringResource(Res.string.stmt_pw_result_save_failed)
                else -> null
              },
          )
          if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(stringResource(Res.string.stmt_pw_testing), style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
    },
    confirmButton = {
      if (done != null) {
        EnergyButton(onClick = onDismiss) { Text(stringResource(Res.string.action_done)) }
      } else {
        EnergyButton(onClick = submit, enabled = canSave && password.isNotBlank() && !busy) {
          Text(stringResource(if (saved) Res.string.detail_pdf_pw_update else Res.string.settings_stmt_pw_save))
        }
      }
    },
    dismissButton = if (done != null) null else ({ TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_cancel)) } }),
  )
}

/** Shown once the password is saved; a wrong one is an error on the field instead. */
@Composable
private fun PasswordResultContent(savedFor: String, result: PasswordResult) {
  val s = MaterialTheme.colorScheme
  val works = result.check == PasswordCheck.WORKS
  Row(
    Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(
      painterResource(if (works) Res.drawable.ic_check_circle_filled else Res.drawable.ic_info_outline),
      contentDescription = null,
      modifier = Modifier.size(28.dp),
      tint = if (works) s.primary else s.tertiary,
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(stringResource(if (works) Res.string.stmt_pw_result_works else Res.string.stmt_pw_result_untested), style = MaterialTheme.typography.titleMedium)
      Text(savedFor, style = MaterialTheme.typography.titleSmall)
      Text(
        when (result.check) {
          PasswordCheck.OFFLINE -> stringResource(Res.string.stmt_pw_result_offline)
          PasswordCheck.SIGNED_OUT -> stringResource(Res.string.stmt_pw_result_signed_out)
          PasswordCheck.UNTESTED -> stringResource(Res.string.stmt_pw_result_none_waiting)
          PasswordCheck.WORKS if result.testedAtMs != null -> stringResource(Res.string.stmt_pw_result_tested_on, IndiaTime.dayLabel(result.testedAtMs))
          else -> stringResource(Res.string.stmt_locked_opened, result.opened.toString(), result.payments.toString())
        },
        style = MaterialTheme.typography.bodyMedium,
      )
      if (result.failedCards.isNotEmpty()) {
        Text(stringResource(Res.string.stmt_pw_result_not_for, result.failedCards.joinToString(", ") { "••$it" }), style = MaterialTheme.typography.bodyMedium)
      }
      if (works && result.left > 0) Text(stringResource(Res.string.stmt_pw_result_left, result.left.toString()), style = MaterialTheme.typography.bodyMedium)
    }
  }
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
    CardPasswordDialog(CardPasswordRow(card, locked = 3, holderName = "ASHA RANI PATEL"), { PasswordResult(PasswordCheck.WRONG) }, {}, {})
  }
}

@Preview
@Composable
private fun CardPasswordDialogSavedDarkPreview() {
  PreviewHost(dark = true) {
    val card = StatementCard("kiwi", "Kiwi YES Bank Neon", "YES Bank via Kiwi", setOf("yes"), listOf("4821"))
    CardPasswordDialog(CardPasswordRow(card, CardPasswordState.SAVED, "1", alsoOpens = listOf("ICICI Bank ••3333")), { PasswordResult(PasswordCheck.WORKS) }, {}, {})
  }
}

@Preview
@Composable
private fun BankPasswordDialogPreview() {
  PreviewHost(dark = false) { BankPasswordDialog(null, {}, { _, _ -> PasswordResult(PasswordCheck.WORKS) }) }
}

@Preview(showBackground = true)
@Composable
private fun PasswordResultLightPreview() = PasswordResultPreview(dark = false)

@Preview(showBackground = true)
@Composable
private fun PasswordResultDarkPreview() = PasswordResultPreview(dark = true)

@Composable
private fun PasswordResultPreview(dark: Boolean) {
  PreviewHost(dark = dark) {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
      PasswordResultContent("HDFC Bank ••2222", PasswordResult(PasswordCheck.WORKS, opened = 3, payments = 41, left = 1))
      PasswordResultContent("ICICI Bank ••3333 / 4444", PasswordResult(PasswordCheck.WORKS, testedAtMs = 1_764_000_000_000, failedCards = listOf("4444")))
      PasswordResultContent("HDFC Bank ••2222", PasswordResult(PasswordCheck.UNTESTED))
      PasswordResultContent("HDFC Bank ••2222", PasswordResult(PasswordCheck.OFFLINE))
      StatementPasswordField("ASHA0101", {}, {}, error = stringResource(Res.string.stmt_pw_result_wrong))
    }
  }
}
