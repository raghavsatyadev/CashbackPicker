package io.github.raghavsatyadev.cashbackpicker.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.platform.LocalUpdateAccess
import io.github.raghavsatyadev.cashbackpicker.platform.UpdatePhase
import io.github.raghavsatyadev.cashbackpicker.platform.UpdateState
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.update_available_body
import io.github.raghavsatyadev.cashbackpicker.resources.update_available_title
import io.github.raghavsatyadev.cashbackpicker.resources.update_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.update_continue
import io.github.raghavsatyadev.cashbackpicker.resources.update_download
import io.github.raghavsatyadev.cashbackpicker.resources.update_downloading
import io.github.raghavsatyadev.cashbackpicker.resources.update_failed_body
import io.github.raghavsatyadev.cashbackpicker.resources.update_install
import io.github.raghavsatyadev.cashbackpicker.resources.update_later
import io.github.raghavsatyadev.cashbackpicker.resources.update_permission_body
import io.github.raghavsatyadev.cashbackpicker.resources.update_ready_body
import io.github.raghavsatyadev.cashbackpicker.resources.update_retry
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

/** Shows the update dialog over whatever screen is open. */
@Composable
fun UpdateHost() {
  val access = LocalUpdateAccess.current
  if (!access.enabled) return
  val state by access.state.collectAsState()
  UpdateDialog(state, onUpdate = access::update, onDismiss = access::dismiss)
}

@Composable
fun UpdateDialog(state: UpdateState, onUpdate: () -> Unit, onDismiss: () -> Unit) {
  val body =
    when (state.phase) {
      UpdatePhase.AVAILABLE -> stringResource(Res.string.update_available_body, state.version)
      UpdatePhase.DOWNLOADING -> stringResource(Res.string.update_downloading, state.version)
      UpdatePhase.NEEDS_PERMISSION -> stringResource(Res.string.update_permission_body)
      UpdatePhase.READY -> stringResource(Res.string.update_ready_body, state.version)
      UpdatePhase.DOWNLOAD_FAILED -> stringResource(Res.string.update_failed_body)
      UpdatePhase.IDLE,
      UpdatePhase.CHECKING,
      UpdatePhase.UP_TO_DATE,
      UpdatePhase.CHECK_FAILED -> return
    }
  val action =
    when (state.phase) {
      UpdatePhase.AVAILABLE -> stringResource(Res.string.update_download)
      UpdatePhase.NEEDS_PERMISSION -> stringResource(Res.string.update_continue)
      UpdatePhase.READY -> stringResource(Res.string.update_install)
      UpdatePhase.DOWNLOAD_FAILED -> stringResource(Res.string.update_retry)
      else -> null
    }
  val downloading = state.phase == UpdatePhase.DOWNLOADING
  AlertDialog(
    // A stray tap outside must not cancel a running download.
    onDismissRequest = { if (!downloading) onDismiss() },
    title = { Text(stringResource(Res.string.update_available_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(body)
        if (downloading) {
          if (LocalAnimationsEnabled.current) {
            LinearWavyProgressIndicator(
              progress = { state.progress },
              modifier = Modifier.fillMaxWidth(),
            )
          } else {
            LinearProgressIndicator(
              progress = { state.progress },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }
    },
    confirmButton = {
      if (action != null) TextButton(onClick = onUpdate) { Text(action) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(
          stringResource(if (downloading) Res.string.update_cancel else Res.string.update_later)
        )
      }
    },
  )
}

@Preview
@Composable
private fun UpdateAvailableLightPreview() {
  PreviewHost(dark = false) {
    UpdateDialog(UpdateState(UpdatePhase.AVAILABLE, "0.2.0"), onUpdate = {}, onDismiss = {})
  }
}

@Preview
@Composable
private fun UpdateDownloadingDarkPreview() {
  PreviewHost(dark = true) {
    UpdateDialog(
      UpdateState(UpdatePhase.DOWNLOADING, "0.2.0", progress = 0.4f),
      onUpdate = {},
      onDismiss = {},
    )
  }
}
