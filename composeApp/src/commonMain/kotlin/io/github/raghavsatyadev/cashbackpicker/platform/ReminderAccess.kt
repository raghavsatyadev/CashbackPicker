package io.github.raghavsatyadev.cashbackpicker.platform

import androidx.compose.runtime.staticCompositionLocalOf

/** Phone access reminders need. Reminders are worked out and posted on the device only. */
interface ReminderAccess {
  /** True when the platform needs a runtime permission prompt for notifications (Android 13+). */
  fun notificationsPermissionNeeded(): Boolean = false

  /** True when the app may post notifications (always true below Android 13 unless blocked). */
  fun notificationsAllowed(): Boolean

  /** Asks for notification access in context; [onResult] gets false when denied. */
  fun requestNotifications(onResult: (granted: Boolean) -> Unit)

  fun openNotificationSettings()

  /** Debug builds: checks every reminder now, re-posting ones already sent. */
  fun runNow()
}

/** For previews and platforms without notifications. */
object NoReminderAccess : ReminderAccess {
  override fun notificationsAllowed() = false

  override fun requestNotifications(onResult: (Boolean) -> Unit) = onResult(false)

  override fun openNotificationSettings() = Unit

  override fun runNow() = Unit
}

val LocalReminderAccess = staticCompositionLocalOf<ReminderAccess> { NoReminderAccess }
