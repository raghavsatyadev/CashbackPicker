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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.BackupService
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.RestoreError
import io.github.raghavsatyadev.cashbackpicker.data.RestoreException
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.backup_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.settings_action_backup
import io.github.raghavsatyadev.cashbackpicker.resources.settings_action_restore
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
import io.github.raghavsatyadev.cashbackpicker.track.ScanCoordinator
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * Always-available Full Export / Import section ("Your data"), showing wallet, payment count, and
 * scan checkpoints with confirmation before restore.
 */
@OptIn(ExperimentalTime::class)
@Composable
fun BackupSettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  val bridge = LocalPlatformBridge.current
  val service = koinInject<BackupService>()
  val walletStore = koinInject<WalletStore>()
  val paymentLog = koinInject<PaymentLog>()
  val scanCoordinator = koinInject<ScanCoordinator>()
  val wallet by walletStore.wallet.collectAsStateWithLifecycle()
  val payments by paymentLog.payments.collectAsStateWithLifecycle()
  val checkpoints by scanCoordinator.checkpoints.collectAsStateWithLifecycle()

  val scope = rememberCoroutineScope()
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
          val restored = e.text?.let { service.restore(it) }
          result =
            when ((restored?.exceptionOrNull() as? RestoreException)?.error) {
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
  val exportBody =
    stringResource(
      Res.string.backup_export_body,
      wallet.cards.size.toString(),
      wallet.apps.size.toString(),
      payments.size.toString(),
      checkpoints.size.toString(),
    )
  val restoreTitle = stringResource(Res.string.backup_restore)
  val restoreBody = stringResource(Res.string.backup_restore_body)
  val backupAction = stringResource(Res.string.settings_action_backup)
  val restoreAction = stringResource(Res.string.settings_action_restore)

  content {
    item(key = "cat-backup") {
      SettingsCategoryCard(title = header) {
        LinkRow(exportTitle, exportBody, actionLabel = backupAction, actionEnabled = !waiting) {
          if (waiting) return@LinkRow
          haptics.tick()
          waiting = true
          scope.launch {
            val now = Clock.System.now().toEpochMilliseconds()
            val payload = runCatching { service.export(now) }.getOrNull()
            if (payload == null) {
              waiting = false
              result = Res.string.backup_result_save_failed
            } else {
              bridge.saveText(service.fileName(now), "application/json", payload)
            }
          }
        }
        LinkRow(restoreTitle, restoreBody, actionLabel = restoreAction, actionEnabled = !waiting) {
          if (waiting) return@LinkRow
          haptics.tick()
          confirmRestore = true
        }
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
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).widthIn(max = 520.dp),
      properties = DialogProperties(usePlatformDefaultWidth = false),
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.backup_restore_confirm)) },
    text = { Text(stringResource(Res.string.backup_restore_confirm_body)) },
    confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(Res.string.backup_restore_go)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.backup_cancel)) } },
  )
}

@Preview
@Composable
private fun RestoreConfirmDialogLightPreview() {
  PreviewHost(dark = false) { RestoreConfirmDialog(onConfirm = {}, onDismiss = {}) }
}

@Preview
@Composable
private fun RestoreConfirmDialogDarkPreview() {
  PreviewHost(dark = true) { RestoreConfirmDialog(onConfirm = {}, onDismiss = {}) }
}

@Composable
fun BackupResultDialog(message: String, onDismiss: () -> Unit) {
  AlertDialog(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).widthIn(max = 520.dp),
      properties = DialogProperties(usePlatformDefaultWidth = false),
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.backup_done)) },
    text = { Text(message) },
    confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.backup_ok)) } },
  )
}

@Preview
@Composable
private fun BackupResultDialogLightPreview() {
  PreviewHost(dark = false) { BackupResultDialog("Backup saved.", onDismiss = {}) }
}

@Preview
@Composable
private fun BackupResultDialogDarkPreview() {
  PreviewHost(dark = true) { BackupResultDialog("Backup saved.", onDismiss = {}) }
}
