package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.ExportRunner
import io.github.raghavsatyadev.cashbackpicker.data.RestoreRunner
import io.github.raghavsatyadev.cashbackpicker.platform.FileOwner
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
import org.jetbrains.compose.resources.StringResource
import io.github.raghavsatyadev.cashbackpicker.resources.backup_delete_file
import io.github.raghavsatyadev.cashbackpicker.resources.backup_delete_offer
import io.github.raghavsatyadev.cashbackpicker.resources.backup_delete_offer_locked
import io.github.raghavsatyadev.cashbackpicker.resources.backup_file_delete_failed
import io.github.raghavsatyadev.cashbackpicker.resources.backup_file_deleted
import io.github.raghavsatyadev.cashbackpicker.resources.backup_keep_file
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/** What the result dialog says; an enum so it survives a rotation. */
private enum class BackupResult(val message: StringResource) {
  SAVED(Res.string.backup_result_saved),
  SAVE_FAILED(Res.string.backup_result_save_failed),
  UNREADABLE(Res.string.backup_result_unreadable),
  RESTORED(Res.string.backup_result_restored),
  WRONG_FILE(Res.string.backup_result_wrong_file),
  TOO_NEW(Res.string.backup_result_too_new),
  FILE_DELETED(Res.string.backup_file_deleted),
  DELETE_FAILED(Res.string.backup_file_delete_failed),
}

/**
 * Always-available Full Export / Import section ("Your data"), showing wallet, payment count, and
 * scan checkpoints with confirmation before restore.
 */
@OptIn(ExperimentalTime::class)
@Composable
fun BackupSettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  val bridge = LocalPlatformBridge.current
  val exportRunner = koinInject<ExportRunner>()
  val exporting by exportRunner.running.collectAsStateWithLifecycle()
  val exported by exportRunner.finished.collectAsStateWithLifecycle()
  val restoreRunner = koinInject<RestoreRunner>()
  val restoring by restoreRunner.running.collectAsStateWithLifecycle()
  val restored by restoreRunner.finished.collectAsStateWithLifecycle()
  val walletStore = koinInject<WalletStore>()
  val paymentLog = koinInject<PaymentLog>()
  val scanCoordinator = koinInject<ScanCoordinator>()
  val wallet by walletStore.wallet.collectAsStateWithLifecycle()
  val payments by paymentLog.payments.collectAsStateWithLifecycle()
  val checkpoints by scanCoordinator.checkpoints.collectAsStateWithLifecycle()

  val haptics = rememberAppHaptics()
  val scope = rememberCoroutineScope()
  val locked by restoreRunner.locked.collectAsStateWithLifecycle()
  var askPassword by rememberSaveable { mutableStateOf(false) }
  var confirmRestore by rememberSaveable { mutableStateOf(false) }
  var result by rememberSaveable { mutableStateOf<BackupResult?>(null) }
  // The file picker is open, or its file is being read or written.
  var waiting by rememberSaveable { mutableStateOf(false) }
  val busy = waiting || exporting || restoring

  LaunchedEffect(bridge) {
    bridge.fileResults(FileOwner.BACKUP).collect { e ->
      when (e) {
        is BridgeEvent.TextSaved -> {
          waiting = false
          result = if (e.ok) BackupResult.SAVED else BackupResult.SAVE_FAILED
        }
        BridgeEvent.TextSaveCancelled,
        BridgeEvent.TextOpenCancelled -> {
          waiting = false
        }
        is BridgeEvent.TextOpened -> {
          // A file read after the user left this screen must not replace their data later.
          if (!waiting) return@collect
          waiting = false
          val text = e.text
          if (text == null) result = BackupResult.UNREADABLE else restoreRunner.start(text)
        }
        else -> Unit
      }
    }
  }
  LaunchedEffect(exported) {
    val outcome = exported ?: return@LaunchedEffect
    exportRunner.consume()
    val prepared = outcome.getOrNull()
    if (prepared == null) {
      result = BackupResult.SAVE_FAILED
    } else {
      waiting = true
      bridge.saveText(FileOwner.BACKUP, prepared.fileName, "application/json", prepared.payload)
    }
  }
  LaunchedEffect(restored) {
    val outcome = restored ?: return@LaunchedEffect
    result =
      if (outcome.isSuccess) BackupResult.RESTORED
      else
        when ((outcome.exceptionOrNull() as? RestoreException)?.error) {
          RestoreError.NOT_A_BACKUP -> BackupResult.WRONG_FILE
          RestoreError.TOO_NEW -> BackupResult.TOO_NEW
          RestoreError.UNREADABLE,
          null -> BackupResult.UNREADABLE
        }
    if (outcome.isSuccess) haptics.confirm()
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
        LinkRow(exportTitle, exportBody, actionLabel = backupAction, actionEnabled = !busy) {
          if (busy) return@LinkRow
          haptics.tick()
          askPassword = true
        }
        LinkRow(restoreTitle, restoreBody, actionLabel = restoreAction, actionEnabled = !busy) {
          if (busy) return@LinkRow
          haptics.tick()
          confirmRestore = true
        }
      }
    }
  }

  if (askPassword) {
    BackupPasswordDialog(
      saving = true,
      onPassword = {
        askPassword = false
        exportRunner.start(Clock.System.now().toEpochMilliseconds(), it)
      },
      onDismiss = { askPassword = false },
    )
  }
  locked?.let { ask ->
    BackupPasswordDialog(
      saving = false,
      wrong = ask.wrong,
      busy = restoring,
      onPassword = restoreRunner::unlock,
      onDismiss = restoreRunner::forgetLocked,
    )
  }
  if (confirmRestore) {
    RestoreConfirmDialog(
      onConfirm = {
        confirmRestore = false
        waiting = true
        // Some file managers label .json as octet-stream or plain text.
        bridge.openText(FileOwner.BACKUP, listOf("application/json", "text/plain", "application/octet-stream"))
      },
      onDismiss = { confirmRestore = false },
    )
  }
  result?.let { shown ->
    BackupResultDialog(
      stringResource(shown.message),
      // The file has done its job, and one from before passwords holds everything in plain text.
      offer = if (restoreRunner.wasLocked) Res.string.backup_delete_offer_locked else Res.string.backup_delete_offer,
      onDelete =
        if (shown != BackupResult.RESTORED) null
        else
          ({
            result = null
            restoreRunner.consume()
            scope.launch {
              result = if (bridge.deleteOpenedFile(FileOwner.BACKUP)) BackupResult.FILE_DELETED else BackupResult.DELETE_FAILED
            }
          }),
      onDismiss = {
        result = null
        restoreRunner.consume()
      },
    )
  }
}

@Composable
fun RestoreConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
  AlertDialog(
      modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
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
fun BackupResultDialog(
  message: String,
  onDelete: (() -> Unit)? = null,
  offer: StringResource = Res.string.backup_delete_offer,
  onDismiss: () -> Unit,
) {
  AlertDialog(
      modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth(),
      properties = DialogProperties(usePlatformDefaultWidth = false),
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.backup_done)) },
    text = {
      Text(if (onDelete == null) message else message + "\n\n" + stringResource(offer))
    },
    confirmButton = {
      if (onDelete == null) TextButton(onClick = onDismiss) { Text(stringResource(Res.string.backup_ok)) }
      else
        TextButton(onClick = onDelete) {
          Text(stringResource(Res.string.backup_delete_file), color = MaterialTheme.colorScheme.error)
        }
    },
    dismissButton =
      if (onDelete == null) null else ({ TextButton(onClick = onDismiss) { Text(stringResource(Res.string.backup_keep_file)) } }),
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
  PreviewHost(dark = true) { BackupResultDialog("Restored.", onDelete = {}, onDismiss = {}) }
}
