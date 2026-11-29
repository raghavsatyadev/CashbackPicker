package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.cashbackpicker.data.BackupService
import io.github.raghavsatyadev.cashbackpicker.data.RestoreError
import io.github.raghavsatyadev.cashbackpicker.data.RestoreException
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.backup_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.backup_done
import io.github.raghavsatyadev.cashbackpicker.resources.backup_export
import io.github.raghavsatyadev.cashbackpicker.resources.backup_export_body
import io.github.raghavsatyadev.cashbackpicker.resources.backup_header
import io.github.raghavsatyadev.cashbackpicker.resources.backup_ok
import io.github.raghavsatyadev.cashbackpicker.resources.backup_restore
import io.github.raghavsatyadev.cashbackpicker.resources.backup_restore_body
import io.github.raghavsatyadev.cashbackpicker.resources.backup_restore_confirm
import io.github.raghavsatyadev.cashbackpicker.resources.backup_restore_confirm_body
import io.github.raghavsatyadev.cashbackpicker.resources.backup_restore_go
import io.github.raghavsatyadev.cashbackpicker.resources.backup_result_restored
import io.github.raghavsatyadev.cashbackpicker.resources.backup_result_save_failed
import io.github.raghavsatyadev.cashbackpicker.resources.backup_result_saved
import io.github.raghavsatyadev.cashbackpicker.resources.backup_result_too_new
import io.github.raghavsatyadev.cashbackpicker.resources.backup_result_unreadable
import io.github.raghavsatyadev.cashbackpicker.resources.backup_result_wrong_file
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import kotlin.time.Clock
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Hands [content] the "Your data" rows: save a backup file, restore from one. */
@Composable
fun BackupSettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  val bridge = LocalPlatformBridge.current
  val service = koinInject<BackupService>()
  val haptics = rememberAppHaptics()
  var confirmRestore by remember { mutableStateOf(false) }
  var result by remember { mutableStateOf<StringResource?>(null) }
  // Only react to the bridge's file events that this section started.
  var waiting by remember { mutableStateOf(false) }
  LaunchedEffect(bridge) {
    bridge.events.collect { e ->
      if (!waiting) return@collect
      when (e) {
        is BridgeEvent.TextSaved -> {
          waiting = false
          result = if (e.ok) Res.string.backup_result_saved else Res.string.backup_result_save_failed
        }
        is BridgeEvent.TextOpened -> {
          waiting = false
          val restored = e.text?.let(service::restore)
          result =
            when (val err = (restored?.exceptionOrNull() as? RestoreException)?.error) {
              null -> if (restored == null) Res.string.backup_result_unreadable else Res.string.backup_result_restored
              RestoreError.NOT_A_BACKUP -> Res.string.backup_result_wrong_file
              RestoreError.TOO_NEW -> Res.string.backup_result_too_new
              RestoreError.UNREADABLE -> Res.string.backup_result_unreadable
            }
          if (restored?.isSuccess == true) haptics.confirm()
        }
        else -> Unit
      }
    }
  }
  val header = stringResource(Res.string.backup_header)
  val exportTitle = stringResource(Res.string.backup_export)
  val exportBody = stringResource(Res.string.backup_export_body)
  val restoreTitle = stringResource(Res.string.backup_restore)
  val restoreBody = stringResource(Res.string.backup_restore_body)
  content {
    item { Header(header) }
    item {
      LinkRow(exportTitle, exportBody) {
        haptics.tick()
        val now = Clock.System.now().toEpochMilliseconds()
        waiting = true
        bridge.saveText(service.fileName(now), "application/json", service.export(now))
      }
    }
    item {
      LinkRow(restoreTitle, restoreBody) {
        haptics.tick()
        confirmRestore = true
      }
    }
  }
  if (confirmRestore) {
    RestoreConfirmDialog(
      onConfirm = {
        confirmRestore = false
        waiting = true
        // Some file managers label .json as octet-stream or plain text.
        bridge.openText(listOf("application/json", "text/plain", "application/octet-stream"))
      },
      onDismiss = { confirmRestore = false },
    )
  }
  result?.let { BackupResultDialog(stringResource(it)) { result = null } }
}

@Composable
fun RestoreConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.backup_restore_confirm)) },
    text = { Text(stringResource(Res.string.backup_restore_confirm_body)) },
    confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(Res.string.backup_restore_go)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.backup_cancel)) } },
  )
}

@Preview
@Composable
private fun RestoreConfirmDialogPreview() {
  PreviewHost(dark = false) { RestoreConfirmDialog(onConfirm = {}, onDismiss = {}) }
}

@Composable
fun BackupResultDialog(message: String, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.backup_done)) },
    text = { Text(message) },
    confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.backup_ok)) } },
  )
}

@Preview
@Composable
private fun BackupResultDialogPreview() {
  PreviewHost(dark = true) { BackupResultDialog("Backup saved.", onDismiss = {}) }
}
