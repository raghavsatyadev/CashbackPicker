package io.github.raghavsatyadev.cashbackpicker.reminders

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.raghavsatyadev.cashbackpicker.compose.R
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.notif_bill_days
import io.github.raghavsatyadev.cashbackpicker.resources.notif_bill_title
import io.github.raghavsatyadev.cashbackpicker.resources.notif_bill_today
import io.github.raghavsatyadev.cashbackpicker.resources.notif_cap_body
import io.github.raghavsatyadev.cashbackpicker.resources.notif_cap_title
import io.github.raghavsatyadev.cashbackpicker.resources.notif_channel
import io.github.raghavsatyadev.cashbackpicker.resources.notif_channel_body
import io.github.raghavsatyadev.cashbackpicker.resources.notif_channel_tips_casual
import io.github.raghavsatyadev.cashbackpicker.resources.notif_channel_tips_casual_body
import io.github.raghavsatyadev.cashbackpicker.resources.notif_channel_tips_important
import io.github.raghavsatyadev.cashbackpicker.resources.notif_channel_tips_important_body
import io.github.raghavsatyadev.cashbackpicker.resources.notif_channel_txn
import io.github.raghavsatyadev.cashbackpicker.resources.notif_channel_txn_body
import io.github.raghavsatyadev.cashbackpicker.resources.notif_fee_body
import io.github.raghavsatyadev.cashbackpicker.resources.notif_fee_title
import io.github.raghavsatyadev.cashbackpicker.resources.notif_group_important
import io.github.raghavsatyadev.cashbackpicker.resources.notif_group_tips
import io.github.raghavsatyadev.cashbackpicker.resources.notif_milestone_bonus
import io.github.raghavsatyadev.cashbackpicker.resources.notif_milestone_fee
import io.github.raghavsatyadev.cashbackpicker.resources.notif_milestone_tier
import io.github.raghavsatyadev.cashbackpicker.resources.notif_milestone_title
import io.github.raghavsatyadev.cashbackpicker.resources.notif_nudge_body
import io.github.raghavsatyadev.cashbackpicker.resources.notif_nudge_title
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/**
 * Posts value-add notifications across separate Android channel groups & channels:
 * - Important notifications: [CHANNEL] (bill/cap/milestone/fee) and [CHANNEL_TXN_ALERTS] (SMS/email).
 * - Tips & nudges (marketing): [CHANNEL_TIPS_IMPORTANT] (missed cashback) and [CHANNEL_TIPS_CASUAL] (monthly check-in).
 */
object ReminderNotifier {
  const val GROUP_IMPORTANT = "important"
  const val GROUP_TIPS = "marketing"

  /** Important: bill dates, milestones, fee waivers and caps (keeps legacy ID). */
  const val CHANNEL = "reminders"
  /** Important: fresh SMS / email / notification payments waiting to be added to a card. */
  const val CHANNEL_TXN_ALERTS = "txn_alerts"
  /** Important tips: missed-cashback & "pay via CashbackPicker next time" nudges. */
  const val CHANNEL_TIPS_IMPORTANT = "tips_important"
  /** Casual tips: monthly "update spent so far" check-ins. */
  const val CHANNEL_TIPS_CASUAL = "tips_casual"

  /** Launch-intent extras MainActivity turns into navigation. */
  const val EXTRA_CARD = "io.github.raghavsatyadev.cashbackpicker.OPEN_CARD"
  const val EXTRA_WALLET = "io.github.raghavsatyadev.cashbackpicker.OPEN_WALLET"
  const val EXTRA_REVIEW = "io.github.raghavsatyadev.cashbackpicker.OPEN_REVIEW"
  /** Charcoal Dust tertiary (gold), the brand accent. */
  internal const val ACCENT = 0xFFE0A100.toInt()

  fun canPost(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

  suspend fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = context.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannelGroups(
      listOf(
        NotificationChannelGroup(GROUP_IMPORTANT, getString(Res.string.notif_group_important)),
        NotificationChannelGroup(GROUP_TIPS, getString(Res.string.notif_group_tips)),
      )
    )
    val channels =
      listOf(
        NotificationChannel(CHANNEL, getString(Res.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
          description = getString(Res.string.notif_channel_body)
          group = GROUP_IMPORTANT
        },
        NotificationChannel(
            CHANNEL_TXN_ALERTS,
            getString(Res.string.notif_channel_txn),
            NotificationManager.IMPORTANCE_DEFAULT,
          )
          .apply {
            description = getString(Res.string.notif_channel_txn_body)
            group = GROUP_IMPORTANT
          },
        NotificationChannel(
            CHANNEL_TIPS_IMPORTANT,
            getString(Res.string.notif_channel_tips_important),
            NotificationManager.IMPORTANCE_DEFAULT,
          )
          .apply {
            description = getString(Res.string.notif_channel_tips_important_body)
            group = GROUP_TIPS
          },
        NotificationChannel(
            CHANNEL_TIPS_CASUAL,
            getString(Res.string.notif_channel_tips_casual),
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply {
            description = getString(Res.string.notif_channel_tips_casual_body)
            group = GROUP_TIPS
          },
      )
    nm.createNotificationChannels(channels)
  }

  private fun channelFor(kind: ReminderKind): String =
    when (kind) {
      ReminderKind.SPENT_NUDGE -> CHANNEL_TIPS_CASUAL
      ReminderKind.BILL_DUE,
      ReminderKind.NEAR_MILESTONE,
      ReminderKind.FEE_WAIVER,
      ReminderKind.CAP_USED -> CHANNEL
    }

  @android.annotation.SuppressLint("MissingPermission") // canPost() is checked by the caller.
  suspend fun post(context: Context, reminder: Reminder) {
    ensureChannels(context)
    val (title, body) = text(reminder)
    val launch =
      (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        if (reminder.cardId != null) putExtra(EXTRA_CARD, reminder.cardId) else putExtra(EXTRA_WALLET, true)
      }
    val tap =
      PendingIntent.getActivity(
        context,
        reminder.key.hashCode(),
        launch,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val channelId = channelFor(reminder.kind)
    val notification =
      NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_notif_reminder)
        .setColor(ACCENT)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(tap)
        .setAutoCancel(true)
        .setCategory(
          if (reminder.kind == ReminderKind.SPENT_NUDGE) NotificationCompat.CATEGORY_RECOMMENDATION
          else NotificationCompat.CATEGORY_REMINDER
        )
        .build()
    NotificationManagerCompat.from(context).notify(reminder.key.hashCode(), notification)
  }

  private suspend fun text(r: Reminder): Pair<String, String> {
    val name = r.cardName.orEmpty()
    val amount = r.amount?.let { formatRupees(it, paise = false) }.orEmpty()
    return when (r.kind) {
      ReminderKind.BILL_DUE -> {
        val days = r.days ?: 0
        getString(Res.string.notif_bill_title, name) to
          if (days == 0) getString(Res.string.notif_bill_today)
          else getPluralString(Res.plurals.notif_bill_days, days, days.toString())
      }
      ReminderKind.NEAR_MILESTONE ->
        getString(Res.string.notif_milestone_title, amount, name) to
          when {
            r.ratePercent != null -> getString(Res.string.notif_milestone_tier, formatRate(r.ratePercent))
            r.milestoneKind == MilestoneKind.FEE_WAIVER -> getString(Res.string.notif_milestone_fee)
            else -> getString(Res.string.notif_milestone_bonus, r.bonusRupees?.let { formatRupees(it, paise = false) }.orEmpty())
          }
      ReminderKind.FEE_WAIVER -> {
        val days = r.days ?: 0
        getString(Res.string.notif_fee_title, name) to
          getPluralString(Res.plurals.notif_fee_body, days, days.toString(), amount)
      }
      ReminderKind.CAP_USED -> getString(Res.string.notif_cap_title, name) to getString(Res.string.notif_cap_body, amount)
      ReminderKind.SPENT_NUDGE -> getString(Res.string.notif_nudge_title) to getString(Res.string.notif_nudge_body)
    }
  }
}
