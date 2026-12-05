package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.ReminderPrefs
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.platform.LocalReminderAccess
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_bill
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_bill_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_cap
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_cap_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_fee
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_fee_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_milestone
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_milestone_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_notifs_off
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_notifs_off_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_nudge
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_nudge_body
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_run_now
import io.github.raghavsatyadev.cashbackpicker.resources.reminder_run_now_body
import io.github.raghavsatyadev.cashbackpicker.resources.settings_reminders
import io.github.raghavsatyadev.cashbackpicker.resources.settings_reminders_body
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private data class ReminderRow(
  val title: StringResource,
  val body: StringResource,
  val get: (ReminderPrefs) -> Boolean,
  val set: (ReminderPrefs, Boolean) -> ReminderPrefs,
)

private val rows =
  listOf(
    ReminderRow(Res.string.reminder_bill, Res.string.reminder_bill_body, { it.billDue }, { p, v -> p.copy(billDue = v) }),
    ReminderRow(Res.string.reminder_milestone, Res.string.reminder_milestone_body, { it.nearMilestone }, { p, v -> p.copy(nearMilestone = v) }),
    ReminderRow(Res.string.reminder_fee, Res.string.reminder_fee_body, { it.feeWaiverAtRisk }, { p, v -> p.copy(feeWaiverAtRisk = v) }),
    ReminderRow(Res.string.reminder_cap, Res.string.reminder_cap_body, { it.capUsedUp }, { p, v -> p.copy(capUsedUp = v) }),
    ReminderRow(Res.string.reminder_nudge, Res.string.reminder_nudge_body, { it.spentNudge }, { p, v -> p.copy(spentNudge = v) }),
  )

/**
 * Holds the reminder switches and hands [content] the Settings rows. Turning the first one on asks
 * for notification permission; if that's refused the switch stays off.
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
    item { Header(stringResource(Res.string.settings_reminders)) }
    item {
      Text(
        stringResource(Res.string.settings_reminders_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
      )
    }
    if (reminders.anyOn && !allowed) {
      item {
        LinkRow(stringResource(Res.string.reminder_notifs_off), stringResource(Res.string.reminder_notifs_off_body)) {
          access.openNotificationSettings()
        }
      }
    }
    rows.forEach { row ->
      item {
        SwitchRow(stringResource(row.title), stringResource(row.body), row.get(reminders) && allowed) { onChange(row, it) }
      }
    }
    if (debug) {
      item {
        LinkRow(stringResource(Res.string.reminder_run_now), stringResource(Res.string.reminder_run_now_body)) {
          haptics.tick()
          access.runNow()
        }
      }
    }
  }
}
