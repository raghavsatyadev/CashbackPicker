package io.github.raghavsatyadev.cashbackpicker.data

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/**
 * Opt-in notifications & reminders. Grouped into:
 * - Important notifications: bill due, milestones, fee waivers, caps, and detected SMS/email payments.
 * - Important tips: missed-cashback & "use CashbackPicker next time" nudges on external payments.
 * - Casual nudges: monthly "update spent so far" check-in.
 * Each is off until the user turns it on and can be disabled per-item or per-category in Settings.
 */
@Serializable
data class ReminderPrefs(
  val billDue: Boolean = false,
  val nearMilestone: Boolean = false,
  val feeWaiverAtRisk: Boolean = false,
  val capUsedUp: Boolean = false,
  /** Alert when a fresh SMS/email/app notification detects a payment that needs a tap to add. */
  val txnDetected: Boolean = false,
  /** Rate-limited important tip when an external payment could have earned more via CashbackPicker. */
  val missedCashbackTip: Boolean = false,
  /** Casual monthly nudge to update "spent elsewhere" on each card. */
  val spentNudge: Boolean = false,
) {
  val importantOn: Boolean get() = billDue || nearMilestone || feeWaiverAtRisk || capUsedUp || txnDetected
  val importantTipsOn: Boolean get() = missedCashbackTip
  val casualTipsOn: Boolean get() = spentNudge
  val scheduledOn: Boolean get() = billDue || nearMilestone || feeWaiverAtRisk || capUsedUp || spentNudge
  val anyOn: Boolean get() = importantOn || importantTipsOn || casualTipsOn
}

/** Which outside-spend sources the user turned on (Phase 8). All parse on the device only. */
@Serializable
data class TrackingPrefs(
  val sms: Boolean = false,
  val notifications: Boolean = false,
  val gmail: Boolean = false,
  /** Epoch ms of the last SMS backfill, so it runs once per cycle. */
  val smsBackfilledAt: Long? = null,
  /** Epoch ms of the last Gmail sync. */
  val gmailSyncedAt: Long? = null,
  /** Bank + last-four keys (e.g. "HDFC:1234") the user marked as bank/non-card alerts. */
  val nonCardLast4s: Set<String> = emptySet(),
)

@Serializable
data class AppSettings(
  val onboardingDone: Boolean = false,
  val useWallpaperColours: Boolean = false,
  /** Light or dark; a legacy "SYSTEM" reads back as dark. */
  @Serializable(with = AppThemeModeSerializer::class)
  val themeMode: AppThemeMode = AppThemeMode.DARK,
  val hapticsOn: Boolean = true,
  /** The camera explainer was shown before the first scan. */
  val scanExplained: Boolean = false,
  val reminders: ReminderPrefs = ReminderPrefs(),
  val tracking: TrackingPrefs = TrackingPrefs(),
  /** Successful scans, to ask once about the Quick Settings tile after the third. */
  val scanCount: Int = 0,
  val tilePrompted: Boolean = false,
  /** Highest best-pick streak already celebrated. */
  val streakCelebrated: Int = 0,
  /** Package of the UPI app the pay button opens when no reward needs a certain app; null asks. */
  val payAppPackage: String? = null,
  /** When WardenPlus is installed, route UPI app launches through its protected launcher. */
  val launchViaWardenPlus: Boolean = true,
)

class SettingsStore(settings: Settings) {
  private val slot = JsonSlot(settings, "settings.v1", AppSettings.serializer(), AppSettings())
  val settings: StateFlow<AppSettings> = slot.flow

  fun update(transform: (AppSettings) -> AppSettings) = slot.update(transform)

  /** Restore: swaps all settings. */
  fun replaceAll(settings: AppSettings) = slot.update { settings }

  fun setTracking(transform: (TrackingPrefs) -> TrackingPrefs) = slot.update {
    it.copy(tracking = transform(it.tracking))
  }

  fun setReminders(transform: (ReminderPrefs) -> ReminderPrefs) = slot.update {
    it.copy(reminders = transform(it.reminders))
  }
}
