@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanCheckpoint
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import io.github.raghavsatyadev.cashbackpicker.platform.LocalTrackingAccess
import io.github.raghavsatyadev.cashbackpicker.platform.TrackingStatus
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.listener_body
import io.github.raghavsatyadev.cashbackpicker.resources.listener_open
import io.github.raghavsatyadev.cashbackpicker.resources.listener_title
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_body
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_check
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_open
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_count
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_empty
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_locked
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_count
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_empty
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_locked
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_count
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_empty
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_locked
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_failed
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_count
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_empty
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_locked
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_local
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_count
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_empty
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_locked
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_local_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_count
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_empty
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_locked
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_off
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_count
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_empty
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_body_locked
import io.github.raghavsatyadev.cashbackpicker.resources.settings_stmt_pw_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_signin_failed
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_needs_access
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_notifications
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_notifications_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_sms
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_sms_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_tracking
import io.github.raghavsatyadev.cashbackpicker.resources.settings_tracking_body
import io.github.raghavsatyadev.cashbackpicker.track.GmailPdfAttachmentProcessor
import io.github.raghavsatyadev.cashbackpicker.track.GmailSync
import io.github.raghavsatyadev.cashbackpicker.track.ScanCoordinator
import io.github.raghavsatyadev.cashbackpicker.track.StatementPasswordStore
import kotlinx.collections.immutable.toImmutableList
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private enum class TrackSheet {
  LISTENER,
  RESTRICTED,
}

/**
 * Holds auto-tracking state, sheets, and Room-backed scan checkpoints, handing [content] the
 * Settings rows to show.
 */
@Composable
fun TrackingSettings(
  onOpenStatementPasswords: () -> Unit,
  content: @Composable (LazyListScope.() -> Unit) -> Unit,
) {
  val access = LocalTrackingAccess.current
  val store = koinInject<SettingsStore>()
  val prefs by store.settings.collectAsStateWithLifecycle()
  val scanCoordinator = koinInject<ScanCoordinator>()
  val checkpoints by scanCoordinator.checkpoints.collectAsStateWithLifecycle()
  var status by remember { mutableStateOf(access.status()) }
  var sheet by remember { mutableStateOf<TrackSheet?>(null) }
  val scope = rememberCoroutineScope()
  val haptics = rememberAppHaptics()
  val gmailSync = koinInject<GmailSync>()
  val passwordStore = koinInject<StatementPasswordStore>()
  val savedPasswords by passwordStore.entries.collectAsStateWithLifecycle()
  val pdfProcessor = koinInject<GmailPdfAttachmentProcessor>()
  val lockedPdfs by pdfProcessor.lockedSummary.collectAsStateWithLifecycle()
  var gmailSignInFailed by remember { mutableStateOf(false) }
  var gmailConnecting by remember { mutableStateOf(false) }

  LifecycleResumeEffect(access) {
    status = access.status()
    if (status.listenerOn && !prefs.tracking.notifications) {
      store.setTracking { it.copy(notifications = true) }
    }
    onPauseOrDispose {}
  }
  val tracking = prefs.tracking

  fun startSms(fullScan: Boolean) {
    store.setTracking { it.copy(sms = true) }
    scanCoordinator.scheduleAutoScan()
    if (fullScan || tracking.smsBackfilledAt == null) {
      scanCoordinator.startOrResume(ScanSource.SMS, fullScan = fullScan)
    }
  }

  val onSms: (Boolean) -> Unit = { on ->
    haptics.tick()
    when {
      !on -> {
        scanCoordinator.pause(ScanSource.SMS)
        store.setTracking { it.copy(sms = false) }
      }
      status.smsGranted -> startSms(fullScan = false)
      else ->
        access.requestSms { granted ->
          status = access.status()
          if (granted) startSms(fullScan = false) else if (access.restrictedLikely()) sheet = TrackSheet.RESTRICTED
        }
    }
  }

  val onSmsFullScan: () -> Unit = {
    haptics.tick()
    if (status.smsGranted) {
      startSms(fullScan = true)
    } else {
      access.requestSms { granted ->
        status = access.status()
        if (granted) startSms(fullScan = true) else if (access.restrictedLikely()) sheet = TrackSheet.RESTRICTED
      }
    }
  }

  val onNotifications: (Boolean) -> Unit = { on ->
    haptics.tick()
    if (!on) {
      store.setTracking { it.copy(notifications = false) }
    } else if (status.listenerOn) {
      store.setTracking { it.copy(notifications = true) }
    } else {
      sheet = if (access.restrictedLikely()) TrackSheet.RESTRICTED else TrackSheet.LISTENER
    }
  }

  val gmail =
    if (!gmailSync.available) null
    else
      GmailRow(
        on = tracking.gmail,
        signInFailed = gmailSignInFailed,
        google = gmailSync.usesGoogle,
        onChange = { on ->
          haptics.tick()
          if (!on) {
            scanCoordinator.pause(ScanSource.GMAIL)
            scope.launch { gmailSync.disconnect() }
            gmailSignInFailed = false
          } else if (!gmailConnecting) {
            gmailConnecting = true
            scope.launch {
              try {
                val ok = gmailSync.connect()
                gmailSignInFailed = !ok
                if (ok) {
                  scanCoordinator.scheduleAutoScan()
                  scanCoordinator.startOrResume(ScanSource.GMAIL, fullScan = false)
                }
              } finally {
                gmailConnecting = false
              }
            }
          }
        },
        onFullScan = {
          haptics.tick()
          if (tracking.gmail) {
            scanCoordinator.startOrResume(ScanSource.GMAIL, fullScan = true)
          } else if (!gmailConnecting) {
            gmailConnecting = true
            scope.launch {
              try {
                val ok = gmailSync.connect()
                gmailSignInFailed = !ok
                if (ok) {
                  scanCoordinator.scheduleAutoScan()
                  scanCoordinator.startOrResume(ScanSource.GMAIL, fullScan = true)
                }
              } finally {
                gmailConnecting = false
              }
            }
          }
        },
      )

  content {
    trackingRows(
      sms = tracking.sms,
      notifications = tracking.notifications,
      status = status,
      smsCheckpoint = checkpoints[ScanSource.SMS],
      gmailCheckpoint = checkpoints[ScanSource.GMAIL],
      onSms = onSms,
      onSmsFullScan = onSmsFullScan,
      onSmsPause = {
        haptics.tick()
        scanCoordinator.pause(ScanSource.SMS)
      },
      onNotifications = onNotifications,
      gmail = gmail,
      onGmailPause = {
        haptics.tick()
        scanCoordinator.pause(ScanSource.GMAIL)
      },
      onFixListener = { sheet = TrackSheet.LISTENER },
      savedPasswordCount = savedPasswords.size,
      lockedPdfCount = lockedPdfs.lockedCount,
      onOpenStatementPasswords = {
        haptics.tick()
        onOpenStatementPasswords()
      },
    )
  }

  when (sheet) {
    TrackSheet.LISTENER ->
      ExplainSheet(
        title = Res.string.listener_title,
        body = Res.string.listener_body,
        action = Res.string.listener_open,
        onAction = {
          sheet = null
          access.openListenerSettings()
        },
        secondary = Res.string.restricted_title,
        onSecondary = { sheet = TrackSheet.RESTRICTED },
        onDismiss = { sheet = null },
      )
    TrackSheet.RESTRICTED ->
      ExplainSheet(
        title = Res.string.restricted_title,
        body = Res.string.restricted_body,
        action = Res.string.restricted_open,
        onAction = {
          sheet = null
          access.openAppInfo()
        },
        // App info has no ⋮ menu until Android has blocked the switch once.
        secondary = Res.string.restricted_check,
        onSecondary = {
          sheet = null
          access.openListenerSettings()
        },
        onDismiss = { sheet = null },
      )
    null -> Unit
  }
}

private fun LazyListScope.trackingRows(
  sms: Boolean,
  notifications: Boolean,
  status: TrackingStatus,
  smsCheckpoint: ScanCheckpoint?,
  gmailCheckpoint: ScanCheckpoint?,
  onSms: (Boolean) -> Unit,
  onSmsFullScan: () -> Unit,
  onSmsPause: () -> Unit,
  onNotifications: (Boolean) -> Unit,
  gmail: GmailRow?,
  onGmailPause: () -> Unit,
  onFixListener: () -> Unit,
  savedPasswordCount: Int,
  lockedPdfCount: Int,
  onOpenStatementPasswords: () -> Unit,
) {
  item(key = "cat-tracking") {
    SettingsCategoryCard(
      title = stringResource(Res.string.settings_tracking),
      subtitle = stringResource(Res.string.settings_tracking_body),
    ) {
      val smsOn = sms && status.smsGranted
      SwitchRow(
        stringResource(Res.string.settings_track_sms),
        stringResource(if (sms && !status.smsGranted) Res.string.settings_track_needs_access else Res.string.settings_track_sms_body),
        smsOn,
        onSms,
      )
      ScanProgressRow(
        checkpoint = smsCheckpoint,
        onStartOrResume = onSmsFullScan,
        onPause = onSmsPause,
      )
      val needsAccess = notifications && !status.listenerOn
      SwitchRow(
        stringResource(Res.string.settings_track_notifications),
        stringResource(if (needsAccess) Res.string.settings_track_needs_access else Res.string.settings_track_notifications_body),
        notifications && status.listenerOn,
      ) { on -> if (on && needsAccess) onFixListener() else onNotifications(on) }
      if (gmail == null) {
        ListItem(
          headlineContent = { Text(stringResource(Res.string.settings_track_gmail)) },
          supportingContent = { Text(stringResource(Res.string.settings_track_gmail_off)) },
          colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        )
      } else {
        val body =
          if (gmail.signInFailed) {
            stringResource(if (gmail.google) Res.string.settings_track_gmail_signin_failed else Res.string.settings_track_gmail_failed)
          } else {
            stringResource(if (gmail.google) Res.string.settings_track_gmail_body else Res.string.settings_track_gmail_local_body)
          }
        SwitchRow(
          stringResource(if (gmail.google) Res.string.settings_track_gmail else Res.string.settings_track_gmail_local),
          body,
          gmail.on,
          gmail.onChange,
        )
        ScanProgressRow(
          checkpoint = gmailCheckpoint,
          onStartOrResume = gmail.onFullScan,
          onPause = onGmailPause,
        )
      }
      val pwBody =
        when {
          lockedPdfCount > 0 ->
            stringResource(Res.string.settings_stmt_pw_body_locked, lockedPdfCount.toString())
          savedPasswordCount > 0 ->
            stringResource(Res.string.settings_stmt_pw_body_count, savedPasswordCount.toString())
          else -> stringResource(Res.string.settings_stmt_pw_body_empty)
        }
      LinkRow(
        title = stringResource(Res.string.settings_stmt_pw_title),
        body = pwBody,
        onClick = onOpenStatementPasswords,
      )
    }
  }
}

private class GmailRow(
  val on: Boolean,
  val signInFailed: Boolean,
  val google: Boolean,
  val onChange: (Boolean) -> Unit,
  val onFullScan: () -> Unit,
)

@Composable
private fun ExplainSheet(
  title: org.jetbrains.compose.resources.StringResource,
  body: org.jetbrains.compose.resources.StringResource,
  action: org.jetbrains.compose.resources.StringResource,
  onAction: () -> Unit,
  secondary: org.jetbrains.compose.resources.StringResource,
  onSecondary: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    EmptyState(
      lottie = LottieFiles.ONBOARD_WALLET,
      title = stringResource(title),
      body = stringResource(body),
      action = stringResource(action),
      onAction = onAction,
    )
    Row(
      Modifier.fillMaxWidth().padding(bottom = 24.dp).navigationBarsPadding(),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TextButton(onClick = onSecondary, shapes = ButtonDefaults.shapes()) { Text(stringResource(secondary)) }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun ExplainSheetLightPreview() {
  PreviewHost(dark = false) {
    EmptyState(
      lottie = LottieFiles.ONBOARD_WALLET,
      title = stringResource(Res.string.listener_title),
      body = stringResource(Res.string.listener_body),
      action = stringResource(Res.string.listener_open),
      onAction = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun ExplainSheetDarkPreview() {
  PreviewHost(dark = true) {
    EmptyState(
      lottie = LottieFiles.ONBOARD_WALLET,
      title = stringResource(Res.string.restricted_title),
      body = stringResource(Res.string.restricted_body),
      action = stringResource(Res.string.restricted_open),
      onAction = {},
    )
  }
}
