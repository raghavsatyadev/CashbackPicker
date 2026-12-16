package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.data.ReminderPrefs
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.platform.LocalReminderAccess
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_bill
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_bill_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_cap
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_cap_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_cat_important
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_cat_tips_casual
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_cat_tips_important
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_disable_all
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_disable_all_action
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_disable_all_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_fee
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_fee_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_manage_channels
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_manage_channels_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_milestone
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_milestone_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_missed_tip
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_missed_tip_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_notifs_off
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_notifs_off_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_nudge
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_nudge_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_run_now
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_run_now_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_txn_detected
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_txn_detected_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_reminders
import io.github.raghavsatyadev.cashbackpicker.resources.settings_reminders_body
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private data class ReminderRow(
  val title: StringResource,
  val body: StringResource,
  val get: (ReminderPrefs) -> Boolean,
  val set: (ReminderPrefs, Boolean) -> ReminderPrefs,
)

private data class ReminderGroup(
  val heading: StringResource,
  val rows: List<ReminderRow>,
)

private val groups =
  listOf(
    ReminderGroup(
      heading = Res.string.reminder_cat_important,
      rows =
        listOf(
          ReminderRow(Res.string.reminder_bill, Res.string.reminder_bill_body, { it.billDue }, { p, v -> p.copy(billDue = v) }),
          ReminderRow(Res.string.reminder_milestone, Res.string.reminder_milestone_body, { it.nearMilestone }, { p, v -> p.copy(nearMilestone = v) }),
          ReminderRow(Res.string.reminder_fee, Res.string.reminder_fee_body, { it.feeWaiverAtRisk }, { p, v -> p.copy(feeWaiverAtRisk = v) }),
          ReminderRow(Res.string.reminder_cap, Res.string.reminder_cap_body, { it.capUsedUp }, { p, v -> p.copy(capUsedUp = v) }),
          ReminderRow(Res.string.reminder_txn_detected, Res.string.reminder_txn_detected_body, { it.txnDetected }, { p, v -> p.copy(txnDetected = v) }),
        ),
    ),
    ReminderGroup(
      heading = Res.string.reminder_cat_tips_important,
      rows =
        listOf(
          ReminderRow(Res.string.reminder_missed_tip, Res.string.reminder_missed_tip_body, { it.missedCashbackTip }, { p, v -> p.copy(missedCashbackTip = v) }),
        ),
    ),
    ReminderGroup(
      heading = Res.string.reminder_cat_tips_casual,
      rows =
        listOf(
          ReminderRow(Res.string.reminder_nudge, Res.string.reminder_nudge_body, { it.spentNudge }, { p, v -> p.copy(spentNudge = v) }),
        ),
    ),
  )

/**
 * Holds value-add notification switches grouped into Important notifications, Important tips, and
 * Casual nudges. Turning the first switch on asks for notification permission in context; any
 * switch or all categories can be disabled in one tap from inside Settings.
 */
@Composable
fun ReminderSettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  val access = LocalReminderAccess.current
  val debug = LocalPlatformBridge.current.isDebug
  val store = koinInject<SettingsStore>()
  val prefs by store.settings.collectAsStateWithLifecycle()
  var allowed by remember { mutableStateOf(access.notificationsAllowed()) }
  val haptics = rememberAppHaptics()
  LifecycleResumeEffect(access) {
    allowed = access.notificationsAllowed()
    onPauseOrDispose {}
  }
  val reminders = prefs.reminders

  val onChange: (ReminderRow, Boolean) -> Unit = { row, on ->
    haptics.tick()
    when {
      !on || allowed -> store.setReminders { row.set(it, on) }
      else ->
        access.requestNotifications { granted ->
          allowed = granted
          // A denial keeps the reminder off; the "notifications off" row offers settings explicitly.
          if (granted) store.setReminders { row.set(it, true) }
        }
    }
  }

  content {
    item(key = "cat-reminders") {
      ReminderSettingsCard(
        reminders = reminders,
        allowed = allowed,
        debug = debug,
        onToggle = onChange,
        onDisableAll = {
          haptics.confirm()
          store.setReminders { ReminderPrefs() }
        },
        onOpenChannelSettings = {
          haptics.tick()
          access.openNotificationSettings()
        },
        onRunNow = {
          haptics.tick()
          access.runNow()
        },
      )
    }
  }
}

@Composable
private fun ReminderSettingsCard(
  reminders: ReminderPrefs,
  allowed: Boolean,
  debug: Boolean,
  onToggle: (ReminderRow, Boolean) -> Unit,
  onDisableAll: () -> Unit,
  onOpenChannelSettings: () -> Unit,
  onRunNow: () -> Unit,
) {
  SettingsCategoryCard(
    title = stringResource(Res.string.settings_reminders),
    subtitle = stringResource(Res.string.settings_reminders_body),
  ) {
    if (reminders.anyOn && !allowed) {
      LinkRow(
        stringResource(Res.string.reminder_notifs_off),
        stringResource(Res.string.reminder_notifs_off_body),
        onClick = onOpenChannelSettings,
      )
    }
    groups.forEachIndexed { index, group ->
      if (index > 0) {
        HorizontalDivider(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
          color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
      }
      Text(
        text = stringResource(group.heading),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp),
      )
      group.rows.forEach { row ->
        SwitchRow(
          title = stringResource(row.title),
          body = stringResource(row.body),
          checked = row.get(reminders) && allowed,
          onChange = { onToggle(row, it) },
        )
      }
    }
    HorizontalDivider(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
      color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
    )
    if (reminders.anyOn && allowed) {
      LinkRow(
        title = stringResource(Res.string.reminder_disable_all),
        body = stringResource(Res.string.reminder_disable_all_body),
        actionLabel = stringResource(Res.string.reminder_disable_all_action),
        onClick = onDisableAll,
      )
    }
    LinkRow(
      title = stringResource(Res.string.reminder_manage_channels),
      body = stringResource(Res.string.reminder_manage_channels_body),
      onClick = onOpenChannelSettings,
    )
    if (debug) {
      LinkRow(
        title = stringResource(Res.string.reminder_run_now),
        body = stringResource(Res.string.reminder_run_now_body),
        onClick = onRunNow,
      )
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun ReminderSettingsLightPreview() {
  PreviewHost(dark = false) {
    Column {
      ReminderSettingsCard(
        reminders = ReminderPrefs(billDue = true, txnDetected = true, missedCashbackTip = true),
        allowed = true,
        debug = false,
        onToggle = { _, _ -> },
        onDisableAll = {},
        onOpenChannelSettings = {},
        onRunNow = {},
      )
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun ReminderSettingsDarkPreview() {
  PreviewHost(dark = true) {
    Column {
      ReminderSettingsCard(
        reminders = ReminderPrefs(billDue = true, txnDetected = true, spentNudge = true),
        allowed = true,
        debug = false,
        onToggle = { _, _ -> },
        onDisableAll = {},
        onOpenChannelSettings = {},
        onRunNow = {},
      )
    }
  }
}
