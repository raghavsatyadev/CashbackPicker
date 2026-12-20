package io.github.raghavsatyadev.cashbackpicker.reminders

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.raghavsatyadev.cashbackpicker.compose.R
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.notif_tip_logged_body
import io.github.raghavsatyadev.cashbackpicker.resources.notif_tip_logged_title
import io.github.raghavsatyadev.cashbackpicker.resources.notif_tip_missed_body
import io.github.raghavsatyadev.cashbackpicker.resources.notif_tip_missed_title
import io.github.raghavsatyadev.cashbackpicker.resources.notif_txn_batch_body
import io.github.raghavsatyadev.cashbackpicker.resources.notif_txn_batch_title
import io.github.raghavsatyadev.cashbackpicker.resources.notif_txn_body
import io.github.raghavsatyadev.cashbackpicker.resources.notif_txn_title_generic
import io.github.raghavsatyadev.cashbackpicker.resources.notif_txn_title_merchant
import io.github.raghavsatyadev.cashbackpicker.resources.track_source_email
import io.github.raghavsatyadev.cashbackpicker.resources.track_source_notification
import io.github.raghavsatyadev.cashbackpicker.resources.track_source_sms
import io.github.raghavsatyadev.cashbackpicker.rules.Cycles
import io.github.raghavsatyadev.cashbackpicker.rules.EngineInput
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.RewardEngine
import io.github.raghavsatyadev.cashbackpicker.track.Estimate
import io.github.raghavsatyadev.cashbackpicker.track.IngestOutcome
import io.github.raghavsatyadev.cashbackpicker.track.IngestResult
import io.github.raghavsatyadev.cashbackpicker.track.PendingTxn
import io.github.raghavsatyadev.cashbackpicker.track.alertSaysUpi
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext

/**
 * Value-add notifications for freshly detected SMS, app notification, and Gmail card transactions:
 * - Important channel ([ReminderNotifier.CHANNEL_TXN_ALERTS]): prompts the user to add an
 *   unconfirmed transaction to a card and reminds them to pay via CashbackPicker next time.
 * - Important tips channel ([ReminderNotifier.CHANNEL_TIPS_IMPORTANT]): rate-limited (max 1/day)
 *   missed-cashback / "pay via CashbackPicker next time" nudge on auto-logged external spends.
 */
internal object TransactionAlertNotifier {
  /** Only alert on transactions from the last 24 hours; never spam during historical backfills. */
  const val FRESH_WINDOW_MS = 24L * 3_600_000L
  /** Minimum extra reward (in rupees) before calling out a better card in the wallet. */
  private const val MIN_MISSED_RUPEES = 5.0
  private const val BATCH_NOTIF_ID = 4201

  fun isFresh(atEpochMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
    atEpochMs > 0L && nowMs - atEpochMs in 0L..FRESH_WINDOW_MS

  suspend fun onRealTimeIngest(context: Context, outcome: IngestOutcome) {
    val nowMs = System.currentTimeMillis()
    when (outcome.result) {
      IngestResult.REVIEW -> {
        val pending = outcome.pending ?: return
        if (isFresh(pending.atEpochMs, nowMs)) postReviewPrompt(context, pending, nowMs)
      }
      IngestResult.LOGGED -> {
        val payment = outcome.logged ?: return
        if (isFresh(payment.atEpochMs, nowMs)) maybePostExternalSpendTip(context, payment, nowMs)
      }
      else -> Unit
    }
  }

  /** Summarizes freshly detected alerts from a catch-up scan (never called on full history scans). */
  suspend fun onCatchupBatch(
    context: Context,
    source: PaymentSource,
    freshPending: List<PendingTxn>,
    freshLogged: List<LoggedPayment>,
  ) {
    val nowMs = System.currentTimeMillis()
    when (freshPending.size) {
      0 -> Unit
      1 -> postReviewPrompt(context, freshPending.single(), nowMs)
      else -> postReviewBatch(context, source, freshPending, nowMs)
    }
    freshLogged.maxByOrNull { it.amount }?.let { maybePostExternalSpendTip(context, it, nowMs) }
  }

  @android.annotation.SuppressLint("MissingPermission") // ReminderNotifier.canPost checked below.
  private suspend fun postReviewPrompt(context: Context, pending: PendingTxn, nowMs: Long) {
    val koin = GlobalContext.getOrNull() ?: return
    val settings = koin.get<SettingsStore>().settings.value.reminders
    if (!settings.txnDetected || !ReminderNotifier.canPost(context)) return
    val log = koin.get<ReminderLog>()
    val key = "txn-review|${pending.id}"
    if (key in log.sent) return

    ReminderNotifier.ensureChannels(context)
    val amountText = formatRupees(pending.amount, paise = false)
    val merchant = pending.merchant?.trim()?.takeIf { it.isNotEmpty() }
    val title =
      if (merchant != null) getString(Res.string.notif_txn_title_merchant, amountText, merchant)
      else getString(Res.string.notif_txn_title_generic, amountText)
    val body = getString(Res.string.notif_txn_body, sourceLabel(pending.source))

    val tap = reviewPendingIntent(context, key.hashCode()) ?: return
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
    NotificationManagerCompat.from(context).notify(key.hashCode(), notification)
    log.markSent(listOf(key), nowMs)
  }

  @android.annotation.SuppressLint("MissingPermission") // ReminderNotifier.canPost checked below.
  private suspend fun postReviewBatch(
    context: Context,
    source: PaymentSource,
    freshPending: List<PendingTxn>,
    nowMs: Long,
  ) {
    val koin = GlobalContext.getOrNull() ?: return
    val settings = koin.get<SettingsStore>().settings.value.reminders
    if (!settings.txnDetected || !ReminderNotifier.canPost(context)) return
    val log = koin.get<ReminderLog>()
    val unseen = freshPending.filter { "txn-review|${it.id}" !in log.sent }
    if (unseen.isEmpty()) return

    ReminderNotifier.ensureChannels(context)
    val title = getPluralString(Res.plurals.notif_txn_batch_title, unseen.size, unseen.size.toString())
    val body = getString(Res.string.notif_txn_batch_body, sourceLabel(source))
    val tap = reviewPendingIntent(context, BATCH_NOTIF_ID) ?: return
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
    NotificationManagerCompat.from(context).notify(BATCH_NOTIF_ID + source.ordinal, notification)
    log.markSent(unseen.map { "txn-review|${it.id}" }, nowMs)
  }

  @android.annotation.SuppressLint("MissingPermission") // ReminderNotifier.canPost checked below.
  private suspend fun maybePostExternalSpendTip(context: Context, payment: LoggedPayment, nowMs: Long) {
    val koin = GlobalContext.getOrNull() ?: return
    val settings = koin.get<SettingsStore>().settings.value.reminders
    if (!settings.missedCashbackTip || !ReminderNotifier.canPost(context)) return
    val log = koin.get<ReminderLog>()
    val dailyKey = "ext-tip|${IndiaTime.dayKey(nowMs)}"
    if (dailyKey in log.sent) return

    val wallet = koin.get<WalletStore>().wallet.value
    val baseCatalog = koin.get<CatalogRepository>().catalog()
    val catalog = baseCatalog.copy(cards = baseCatalog.cards.filterNot { it.custom }).withCustom(wallet.customCards)
    val usedCardId = payment.cardId ?: return
    val usedOwned = wallet.cards.firstOrNull { it.cardId == usedCardId }
    val usedCardName = usedOwned?.nickname ?: catalog.card(usedCardId)?.name ?: return

    val payments = koin.get<PaymentLog>().getAllFromDb()
    val spend = Estimate.resolveSpend(payment, wallet, catalog)
    val paidByUpi = payment.alertSaysUpi
    val rec =
      RewardEngine.recommend(
        EngineInput(
          guess = PayeeGuess(PayeeKind.SHOP, Confidence.LIKELY, GuessReason.BUSINESS_NAME),
          category = spend.category,
          amount = payment.amount,
          wallet = wallet,
          catalog = catalog,
          installed = emptyMap(),
          earnedInWindow = Cycles.earnedByCap(wallet, catalog, payments, nowMs),
          yearSpend = Milestones.yearSpend(wallet.cards, payments, nowMs),
          mcc = spend.mcc,
          merchantId = spend.merchantId,
          spendPurpose = spend.spendPurpose,
        )
      )
    val better =
      rec.options
        .firstOrNull { opt ->
          opt.cardId != null &&
            opt.cardId != usedCardId &&
            (!paidByUpi || opt.mode.isUpi) &&
            (opt.rewardRupees ?: 0.0) - payment.earned >= MIN_MISSED_RUPEES
        }

    ReminderNotifier.ensureChannels(context)
    val amountText = formatRupees(payment.amount, paise = false)
    val (title, body, targetCardId) =
      if (better != null && better.rewardRupees != null) {
        val extra = formatRupees(better.rewardRupees - payment.earned, paise = false)
        val betterReward = formatRupees(better.rewardRupees, paise = false)
        val betterName = better.cardName ?: usedCardName
        Triple(
          getString(Res.string.notif_tip_missed_title, extra),
          getString(Res.string.notif_tip_missed_body, amountText, usedCardName, betterName, betterReward),
          better.cardId,
        )
      } else {
        Triple(
          getString(Res.string.notif_tip_logged_title, amountText),
          getString(Res.string.notif_tip_logged_body, usedCardName),
          usedCardId,
        )
      }

    val launch =
      (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        if (targetCardId != null) putExtra(ReminderNotifier.EXTRA_CARD, targetCardId)
        else putExtra(ReminderNotifier.EXTRA_WALLET, true)
      }
    val tap =
      PendingIntent.getActivity(
        context,
        dailyKey.hashCode(),
        launch,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val notification =
      NotificationCompat.Builder(context, ReminderNotifier.CHANNEL_TIPS_IMPORTANT)
        .setSmallIcon(R.drawable.ic_notif_reminder)
        .setColor(ReminderNotifier.ACCENT)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(tap)
        .setAutoCancel(true)
        .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
        .build()
    NotificationManagerCompat.from(context).notify(dailyKey.hashCode(), notification)
    log.markSent(listOf(dailyKey), nowMs)
  }

  private fun reviewPendingIntent(context: Context, requestCode: Int): PendingIntent? {
    val launch =
      (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(ReminderNotifier.EXTRA_REVIEW, true)
      }
    return PendingIntent.getActivity(
      context,
      requestCode,
      launch,
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
  }

  private suspend fun sourceLabel(source: PaymentSource): String =
    when (source) {
      PaymentSource.SMS -> getString(Res.string.track_source_sms)
      PaymentSource.EMAIL -> getString(Res.string.track_source_email)
      PaymentSource.NOTIFICATION -> getString(Res.string.track_source_notification)
      PaymentSource.IN_APP,
      PaymentSource.MANUAL -> getString(Res.string.track_source_sms)
    }
}
