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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.platform.LocalTrackingAccess
import io.github.raghavsatyadev.cashbackpicker.platform.TrackingStatus
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.common_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.listener_body
import io.github.raghavsatyadev.cashbackpicker.resources.listener_open
import io.github.raghavsatyadev.cashbackpicker.resources.listener_title
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_body
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_open
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_found
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_local
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_local_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_off
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_failed
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_signin_failed
import io.github.raghavsatyadev.cashbackpicker.track.GmailSync
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_needs_access
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_notifications
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_notifications_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_sms
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_sms_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_tracking
import io.github.raghavsatyadev.cashbackpicker.resources.settings_tracking_body
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private enum class TrackSheet {
  LISTENER,
  RESTRICTED,
}

/**
 * Holds the auto-tracking state and sheets, and hands [content] the Settings rows to show. A
 * source switch is "on" only when the user wants it and Android allows it.
 */
@OptIn(ExperimentalTime::class)
@Composable
fun TrackingSettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  val access = LocalTrackingAccess.current
  val store = koinInject<SettingsStore>()
  val prefs by store.settings.collectAsStateWithLifecycle()
  var status by remember { mutableStateOf(access.status()) }
  var sheet by remember { mutableStateOf<TrackSheet?>(null) }
  val scope = rememberCoroutineScope()
  val haptics = rememberAppHaptics()
  val gmailSync = koinInject<GmailSync>()
  var gmailFound by remember { mutableStateOf<Int?>(null) }
  LifecycleResumeEffect(access) {
    status = access.status()
    onPauseOrDispose {}
  }
  val tracking = prefs.tracking

  fun startSms() {
    store.setTracking { it.copy(sms = true) }
    if (tracking.smsBackfilledAt == null) {
      scope.launch {
        val now = Clock.System.now().toEpochMilliseconds()
        access.backfillSms(now - BACKFILL_MS)
        store.setTracking { it.copy(smsBackfilledAt = now) }
      }
    }
  }

  val onSms: (Boolean) -> Unit = { on ->
    haptics.tick()
    when {
      !on -> store.setTracking { it.copy(sms = false) }
      status.smsGranted -> startSms()
      else ->
        access.requestSms { granted ->
          status = access.status()
          if (granted) startSms() else if (access.restrictedLikely()) sheet = TrackSheet.RESTRICTED
        }
    }
  }
  val onNotifications: (Boolean) -> Unit = { on ->
    haptics.tick()
    store.setTracking { it.copy(notifications = on) }
    if (on && !status.listenerOn) sheet = if (access.restrictedLikely()) TrackSheet.RESTRICTED else TrackSheet.LISTENER
  }

  // Real Google sign-in when the build has an OAuth client; Dev builds without one read the local Gmail mock.
  val gmail = if (!gmailSync.available) null else GmailRow(tracking.gmail, gmailFound, gmailSync.usesGoogle) { on ->
    haptics.tick()
    if (!on) {
      scope.launch { gmailSync.disconnect() }
      gmailFound = null
    } else {
      scope.launch {
        val now = Clock.System.now().toEpochMilliseconds()
        gmailFound = if (gmailSync.connect()) gmailSync.run(now, now - BACKFILL_MS) ?: -1 else -1
      }
    }
  }

  content {
    trackingRows(tracking.sms, tracking.notifications, status, onSms, onNotifications, gmail) { sheet = TrackSheet.LISTENER }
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
        secondary = Res.string.common_cancel,
        onSecondary = { sheet = null },
        onDismiss = { sheet = null },
      )
    null -> Unit
  }
}

private fun LazyListScope.trackingRows(
  sms: Boolean,
  notifications: Boolean,
  status: TrackingStatus,
  onSms: (Boolean) -> Unit,
  onNotifications: (Boolean) -> Unit,
  gmail: GmailRow?,
  onFixListener: () -> Unit,
) {
  item { Header(stringResource(Res.string.settings_tracking)) }
  item {
    Text(
      stringResource(Res.string.settings_tracking_body),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
  }
  item {
    val smsOn = sms && status.smsGranted
    SwitchRow(
      stringResource(Res.string.settings_track_sms),
      stringResource(if (sms && !status.smsGranted) Res.string.settings_track_needs_access else Res.string.settings_track_sms_body),
      smsOn,
      onSms,
    )
  }
  item {
    val needsAccess = notifications && !status.listenerOn
    SwitchRow(
      stringResource(Res.string.settings_track_notifications),
      stringResource(if (needsAccess) Res.string.settings_track_needs_access else Res.string.settings_track_notifications_body),
      notifications && status.listenerOn,
    ) { on -> if (on && needsAccess) onFixListener() else onNotifications(on) }
  }
  item {
    if (gmail == null) {
      ListItem(
        headlineContent = { Text(stringResource(Res.string.settings_track_gmail)) },
        supportingContent = { Text(stringResource(Res.string.settings_track_gmail_off)) },
      )
    } else {
      val body =
        when (val n = gmail.found) {
          null -> stringResource(if (gmail.google) Res.string.settings_track_gmail_body else Res.string.settings_track_gmail_local_body)
          -1 -> stringResource(if (gmail.google) Res.string.settings_track_gmail_signin_failed else Res.string.settings_track_gmail_failed)
          else -> stringResource(Res.string.settings_track_gmail_found, n.toString())
        }
      SwitchRow(stringResource(if (gmail.google) Res.string.settings_track_gmail else Res.string.settings_track_gmail_local), body, gmail.on, gmail.onChange)
    }
  }
}

/** Gmail switch state; [found] is the last sync's payment count, -1 when it failed. */
private class GmailRow(val on: Boolean, val found: Int?, val google: Boolean, val onChange: (Boolean) -> Unit)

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

/** How far back the one-off SMS backfill reads: about one card cycle and a half. */
private const val BACKFILL_MS = 45L * 24 * 60 * 60 * 1000
