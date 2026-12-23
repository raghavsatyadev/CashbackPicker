package io.github.raghavsatyadev.cashbackpicker.track

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.reminders.TransactionAlertNotifier
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

/** Hands alerts to the shared [Tracker]. Text is parsed in memory and never stored. */
internal object AlertIngest {
  private const val TAG = "AlertIngest"
  private val errorHandler = CoroutineExceptionHandler { _, t ->
    Log.w(TAG, "Unhandled ${t::class.simpleName}")
  }
  val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + errorHandler)

  fun logFailure(where: String, t: Throwable) {
    Log.w(TAG, "$where failed (${t::class.simpleName})")
  }

  /** Debug builds also take `adb shell cmd notification post` (com.android.shell) and any SMS sender. */
  private const val SHELL = "com.android.shell"
  private val dltSender = Regex("""^[A-Z]{2}-[A-Z0-9]{5,8}(-[A-Z])?$""")

  fun tracker(): Tracker = GlobalContext.get().get()

  fun isDebug(context: Context) = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

  /** A catalogue update can ship new senders and packages; the built-in list is the fallback. */
  suspend fun templates(): AlertTemplates =
    GlobalContext.get().get<CatalogRepository>().catalog().alertTemplates ?: AlertTemplates.Default

  suspend fun wantsPackage(context: Context, pkg: String) =
    pkg in templates().packages || (pkg == SHELL && isDebug(context))

  /** Bank senders are DLT headers (`VM-AXISBK-S`); personal numbers are skipped. */
  fun wantsSender(context: Context, sender: String, templates: AlertTemplates) =
    templates.ruleFor(sender) != null || dltSender.matches(sender.uppercase()) || isDebug(context)
}

/** Reads payment notifications from UPI, bank and mail apps on the allow-list. */
class AlertListenerService : NotificationListenerService() {
  override fun onNotificationPosted(sbn: StatusBarNotification) {
    val n = sbn.notification
    if (n.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT) != 0) return
    val extras = n.extras
    val text =
      listOfNotNull(
          extras.getCharSequence(Notification.EXTRA_TITLE),
          extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT),
        )
        .joinToString(" ")
    if (text.isBlank()) return
    val alert = RawAlert(PaymentSource.NOTIFICATION, sbn.packageName, text, sbn.postTime)
    val context = applicationContext
    AlertIngest.scope.launch {
      try {
        if (AlertIngest.wantsPackage(context, sbn.packageName)) {
          val outcome = AlertIngest.tracker().ingestDetailed(alert)
          runCatching { TransactionAlertNotifier.onRealTimeIngest(context, outcome) }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Throwable) {
        AlertIngest.logFailure("notification ingest", e)
      }
    }
  }
}

/** New bank SMS. Multipart messages are joined per sender before parsing. */
class SmsReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
    val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
    val alerts =
      parts
        .filterNotNull()
        .groupBy { it.originatingAddress.orEmpty() }
        .map { (sender, list) ->
          RawAlert(PaymentSource.SMS, sender, list.joinToString("") { it.messageBody.orEmpty() }, list.first().timestampMillis)
        }
    if (alerts.isEmpty()) return
    val pending = goAsync()
    AlertIngest.scope.launch {
      try {
        val templates = AlertIngest.templates()
        val appContext = context.applicationContext
        alerts
          .filter { AlertIngest.wantsSender(context, it.sender, templates) }
          .forEach {
            try {
              val outcome = AlertIngest.tracker().ingestDetailed(it)
              runCatching { TransactionAlertNotifier.onRealTimeIngest(appContext, outcome) }
            } catch (e: CancellationException) {
              throw e
            } catch (e: Throwable) {
              AlertIngest.logFailure("sms ingest", e)
            }
          }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Throwable) {
        AlertIngest.logFailure("sms receiver", e)
      } finally {
        pending.finish()
      }
    }
  }
}

/** One-off read of recent inbox SMS so the current cycle is covered from day one. */
internal object SmsBackfill {
  suspend fun run(context: Context, sinceMs: Long): Int {
    val tracker = AlertIngest.tracker()
    val templates = AlertIngest.templates()
    var found = 0
    val cursor =
      runCatching {
          context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(
              Telephony.Sms._ID,
              Telephony.Sms.ADDRESS,
              Telephony.Sms.BODY,
              Telephony.Sms.DATE,
              Telephony.Sms.DATE_SENT,
            ),
            "${Telephony.Sms.DATE} > ?",
            arrayOf(sinceMs.toString()),
            "${Telephony.Sms.DATE} ASC",
          )
        }
        .getOrNull() ?: return 0
    cursor.use { c ->
      while (c.moveToNext()) {
        val smsId = c.getLong(0)
        val sender = c.getString(1).orEmpty()
        if (!AlertIngest.wantsSender(context, sender, templates)) continue
        val result =
          try {
            tracker.ingest(
              RawAlert(
                source = PaymentSource.SMS,
                sender = sender,
                text = c.getString(2).orEmpty(),
                atEpochMs = c.getLong(3),
                sourceItemId = "sms:$smsId",
                sentAtEpochMs = c.getLong(4).takeIf { it > 0L },
              ),
              force = true,
            )
          } catch (e: CancellationException) {
            throw e
          } catch (e: Throwable) {
            AlertIngest.logFailure("sms backfill", e)
            IngestResult.NOT_A_PAYMENT
          }
        if (result != IngestResult.NOT_A_PAYMENT) found++
      }
    }
    return found
  }
}
