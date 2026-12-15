@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_add
import io.github.raghavsatyadev.cashbackpicker.resources.ic_delete
import io.github.raghavsatyadev.cashbackpicker.resources.ic_info_outline
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_add
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_delete_cd
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_empty
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_gmail_locked
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_gmail_locked_senders
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_masked_hint
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_save
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_sheet_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_title
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_bank_hint
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_hide
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_label_hint
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_label_placeholder
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_password_label
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_show
import io.github.raghavsatyadev.cashbackpicker.track.GmailLockedPdfSummary
import io.github.raghavsatyadev.cashbackpicker.track.SavedStatementPassword
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Bottom sheet for managing Keystore-encrypted bank/card PDF statement passwords.
 * Displays saved labels only (never plaintext passwords).
 */
@Composable
fun StatementPasswordsSheet(
  entries: ImmutableList<SavedStatementPassword>,
  lockedSummary: GmailLockedPdfSummary,
  onAdd: (label: String, password: String) -> Unit,
  onDelete: (id: String) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    StatementPasswordsSheetContent(
      entries = entries,
      lockedSummary = lockedSummary,
      onAdd = onAdd,
      onDelete = onDelete,
    )
  }
}

@Composable
fun StatementPasswordsSheetContent(
  entries: ImmutableList<SavedStatementPassword>,
  lockedSummary: GmailLockedPdfSummary,
  onAdd: (label: String, password: String) -> Unit,
  onDelete: (id: String) -> Unit,
) {
  val s = MaterialTheme.colorScheme
  val haptics = rememberAppHaptics()
  var adding by rememberSaveable { mutableStateOf(entries.isEmpty()) }
  var label by rememberSaveable { mutableStateOf("") }
  var password by rememberSaveable { mutableStateOf("") }
  var passwordVisible by rememberSaveable { mutableStateOf(false) }

  val saveNew = {
    if (password.isNotBlank()) {
      haptics.confirm()
      onAdd(label, password)
      label = ""
      password = ""
      passwordVisible = false
      adding = false
    }
  }

  Column(
    Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 20.dp).navigationBarsPadding(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(stringResource(Res.string.settings_stmt_pw_title), style = MaterialTheme.typography.headlineSmall)
    Text(
      stringResource(Res.string.settings_stmt_pw_sheet_body),
      style = MaterialTheme.typography.bodyMedium,
      color = s.onSurfaceVariant,
    )

    if (lockedSummary.lockedCount > 0) {
      Surface(
        color = s.tertiaryContainer,
        contentColor = s.onTertiaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          Modifier.padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(painterResource(Res.drawable.ic_info_outline), contentDescription = null, Modifier.size(20.dp))
          val msg =
            if (lockedSummary.senders.isNotEmpty()) {
              stringResource(
                Res.string.settings_stmt_pw_gmail_locked_senders,
                lockedSummary.lockedCount.toString(),
                lockedSummary.senders.joinToString(", "),
              )
            } else {
              stringResource(Res.string.settings_stmt_pw_gmail_locked, lockedSummary.lockedCount.toString())
            }
          Text(msg, style = MaterialTheme.typography.bodySmall)
        }
      }
    }

    if (entries.isEmpty()) {
      Text(
        stringResource(Res.string.settings_stmt_pw_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = s.onSurfaceVariant,
      )
    } else {
      Surface(
        color = s.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
      ) {
        LazyColumn(Modifier.fillMaxWidth()) {
          items(entries, key = { it.id }) { item ->
            ListItem(
              headlineContent = {
                Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
              },
              supportingContent = {
                Text(stringResource(Res.string.settings_stmt_pw_masked_hint))
              },
              trailingContent = {
                IconButton(
                  onClick = {
                    haptics.tick()
                    onDelete(item.id)
                  }
                ) {
                  Icon(
                    painterResource(Res.drawable.ic_delete),
                    contentDescription = stringResource(Res.string.settings_stmt_pw_delete_cd, item.label),
                    tint = s.onSurfaceVariant,
                  )
                }
              },
              colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
          }
        }
      }
    }

    if (adding) {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          stringResource(Res.string.stmt_pw_bank_hint),
          style = MaterialTheme.typography.bodySmall,
          color = s.onSurfaceVariant,
        )
        OutlinedTextField(
          value = label,
          onValueChange = { label = it },
          label = { Text(stringResource(Res.string.stmt_pw_label_hint)) },
          placeholder = { Text(stringResource(Res.string.stmt_pw_label_placeholder)) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text(stringResource(Res.string.stmt_pw_password_label)) },
          singleLine = true,
          visualTransformation =
            if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions =
            KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Done,
            ),
          keyboardActions = KeyboardActions(onDone = { saveNew() }),
          trailingIcon = {
            TextButton(onClick = { passwordVisible = !passwordVisible }) {
              Text(stringResource(if (passwordVisible) Res.string.stmt_pw_hide else Res.string.stmt_pw_show))
            }
          },
          modifier = Modifier.fillMaxWidth(),
        )
        Button(
          onClick = saveNew,
          enabled = password.isNotBlank(),
          shapes = ButtonDefaults.shapes(),
          modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
        ) {
          Text(stringResource(Res.string.settings_stmt_pw_save))
        }
      }
    } else {
      Button(
        onClick = {
          haptics.tick()
          adding = true
        },
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
      ) {
        Icon(painterResource(Res.drawable.ic_add), contentDescription = null, Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(stringResource(Res.string.settings_stmt_pw_add))
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun StatementPasswordsPopulatedLightPreview() {
  PreviewHost(dark = false) {
    StatementPasswordsSheetContent(
      entries =
        persistentListOf(
          SavedStatementPassword("1", "HDFC", 1_760_000_000_000L),
          SavedStatementPassword("2", "SBI Card", 1_760_100_000_000L),
        ),
      lockedSummary = GmailLockedPdfSummary(lockedCount = 2, senders = listOf("ICICI Bank", "Axis Bank")),
      onAdd = { _, _ -> },
      onDelete = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun StatementPasswordsEmptyDarkPreview() {
  PreviewHost(dark = true) {
    StatementPasswordsSheetContent(
      entries = persistentListOf(),
      lockedSummary = GmailLockedPdfSummary(),
      onAdd = { _, _ -> },
      onDelete = {},
    )
  }
}
