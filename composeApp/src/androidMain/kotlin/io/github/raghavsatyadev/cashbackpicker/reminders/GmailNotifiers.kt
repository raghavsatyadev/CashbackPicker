package io.github.raghavsatyadev.cashbackpicker.reminders

import android.app.ActivityManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.raghavsatyadev.cashbackpicker.compose.R
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.gmail_signin_body
import io.github.raghavsatyadev.cashbackpicker.resources.gmail_signin_title
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_notif
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_title
import io.github.raghavsatyadev.cashbackpicker.track.LockedStatements
import org.jetbrains.compose.resources.getString

/** Tells the user a background scan stopped because Gmail needs a new sign-in; the app asks for it once open. */
internal object GmailSignInNotifier {
  private const val NOTIF_ID = 4202

  suspend fun post(context: Context) =
    postGmailNote(context, NOTIF_ID, getString(Res.string.gmail_signin_title), getString(Res.string.gmail_signin_body))

  fun cancel(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIF_ID)
}

/** Asks for the password of newly found card statements when a scan ends in the background; the open app shows a banner. */
internal object StatementPasswordNotifier {
  private const val NOTIF_ID = 4203

  suspend fun postIfNew(context: Context, locked: LockedStatements) {
    if (appInFront() || !locked.claimNotification()) return
    val banks = locked.summary.value.senders.take(3).joinToString(", ")
    postGmailNote(context, NOTIF_ID, getString(Res.string.stmt_locked_title), getString(Res.string.stmt_locked_notif, banks))
  }

  private fun appInFront(): Boolean {
    val process = ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState)
    return process.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
  }
}

@android.annotation.SuppressLint("MissingPermission") // canPost checked first.
private suspend fun postGmailNote(context: Context, id: Int, title: String, body: String) {
  if (!ReminderNotifier.canPost(context)) return
  ReminderNotifier.ensureChannels(context)
  val launch =
    (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
  val tap =
    PendingIntent.getActivity(context, id, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  val notification =
    NotificationCompat.Builder(context, ReminderNotifier.CHANNEL_TXN_ALERTS)
      .setSmallIcon(R.drawable.ic_notif_reminder)
      .setColor(ReminderNotifier.ACCENT)
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setContentIntent(tap)
      .setAutoCancel(true)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .build()
  NotificationManagerCompat.from(context).notify(id, notification)
}
