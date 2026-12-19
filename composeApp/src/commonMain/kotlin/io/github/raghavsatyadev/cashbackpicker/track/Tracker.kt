package io.github.raghavsatyadev.cashbackpicker.track

import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.TrackingPrefs
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidenceDao
import io.github.raghavsatyadev.cashbackpicker.data.db.AlertEvidenceEntity
import io.github.raghavsatyadev.cashbackpicker.data.db.amountToPaise
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import kotlin.math.abs
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What one ingest did, for logs and tests. */
enum class IngestResult {
  LOGGED,
  REVIEW,
  DUPLICATE,
  IGNORED,
  SOURCE_OFF,
  NOT_A_PAYMENT,
}

/** Rich outcome from [Tracker.ingestDetailed] so alert notifiers know what was added. */
data class IngestOutcome(
  val result: IngestResult,
  val pending: PendingTxn? = null,
  val logged: LoggedPayment? = null,
)

/**
 * Takes alerts from SMS, notifications and mail, parses them on the device, records parsed-only
 * evidence in Room, and performs deferred cross-source reconciliation. Nothing touches the network.
 */
@OptIn(ExperimentalTime::class)
class Tracker(
  private val settings: SettingsStore,
  private val walletStore: WalletStore,
  private val paymentLog: PaymentLog,
  private val pendingStore: PendingStore,
  private val catalogs: CatalogRepository,
  private val evidenceDao: AlertEvidenceDao,
  private val feedbackStore: AlertFeedbackStore,
  private val templates: AlertTemplates = AlertTemplates.Default,
) {
  private val mutex = Mutex()

  /** [force] skips the source switch; the debug and scan paths use it after their own checks. */
  suspend fun ingest(alert: RawAlert, force: Boolean = false): IngestResult = ingestDetailed(alert, force).result

  /**
   * Like [ingest], returning the newly queued [PendingTxn] or auto-logged [LoggedPayment]. A scan that
   * reads newest first passes [settleLater] and calls [settleCaps] at the end.
   */
  suspend fun ingestDetailed(alert: RawAlert, force: Boolean = false, settleLater: Boolean = false): IngestOutcome =
    mutex.withLock {
      if (!force && !settings.settings.value.tracking.allows(alert.source)) {
        return@withLock IngestOutcome(IngestResult.SOURCE_OFF)
      }
      val catalog = catalogs.catalog()
      val activeTemplates = catalog.alertTemplates ?: templates
      val parsed = TxnParser.parse(alert, activeTemplates) ?: return@withLock IngestOutcome(IngestResult.NOT_A_PAYMENT)
      val amountPaise = amountToPaise(parsed.amount)
      val sourceItemId = AlertReconciler.stableSourceItemId(alert, parsed)
      val existingEvidence = evidenceDao.findBySourceItem(alert.source.name, sourceItemId)
      if (existingEvidence?.matchedPaymentId != null && !isMergedRepeat(existingEvidence, alert.sentAtEpochMs)) {
        return@withLock IngestOutcome(IngestResult.DUPLICATE)
      }

      val nowMs = Clock.System.now().toEpochMilliseconds()
      val evidenceId = existingEvidence?.id ?: newId(nowMs)

      if (parsed.kind != TxnKind.DEBIT || parsed.instrument == Instrument.BANK_ACCOUNT || parsed.instrument == Instrument.DEBIT_CARD) {
        evidenceDao.upsert(AlertReconciler.toEvidenceEntity(evidenceId, sourceItemId, parsed, null, nowMs))
        return@withLock IngestOutcome(IngestResult.IGNORED)
      }

      val wallet = walletStore.wallet.value
      val (learned, candidates) = Tracking.candidateCards(parsed, wallet, catalog, activeTemplates)
      if (
        learned == null &&
          ((parsed.last4 != null &&
            Tracking.nonCardKey(parsed.bank, parsed.last4) in settings.settings.value.tracking.nonCardLast4s) ||
            feedbackStore.isSuppressed(AlertFeedbackLearner.signatureOf(alert, parsed)))
      ) {
        evidenceDao.upsert(AlertReconciler.toEvidenceEntity(evidenceId, sourceItemId, parsed, null, nowMs))
        return@withLock IngestOutcome(IngestResult.IGNORED)
      }
      val trusted =
        alert.senderVerified && (alert.source != PaymentSource.EMAIL || activeTemplates.mailRuleFor(alert.sender) != null)
      val autoCardId =
        if (
          trusted &&
            learned != null &&
            ((parsed.bank != null && learned.alertBank == parsed.bank) || parsed.confidence >= Tracking.AUTO_LOG_CONFIDENCE)
        ) {
          learned.cardId
        } else {
          null
        }

      val minMs = parsed.atEpochMs - AlertReconciler.WIDE_WINDOW_MS
      val maxMs = parsed.atEpochMs + AlertReconciler.WIDE_WINDOW_MS
      val incoming = AlertReconciler.toEvidenceEntity(evidenceId, sourceItemId, parsed, null, nowMs)
      fun separate(ev: AlertEvidenceEntity) = RepeatPurchase.isSeparate(ev, incoming, alert.sentAtEpochMs)
      val allEvidence = evidenceDao.findNearAmount(amountPaise, minMs, maxMs).filter { it.id != evidenceId }
      val allPayments = paymentLog.findNearAmount(amountPaise, minMs, maxMs)
      // Payments that stand for another purchase of the same amount; this alert must not join them.
      val repeatIds =
        (allPayments.map { it.id } + allEvidence.mapNotNull { it.matchedPaymentId })
          .distinct()
          .filter { id ->
            val payment = allPayments.firstOrNull { it.id == id } ?: paymentLog.getById(id) ?: return@filter false
            ownerOf(payment, alert.source.name)?.let(::separate) == true
          }
          .toSet()
      val nearPayments = allPayments.filter { it.id !in repeatIds }
      val nearEvidence = allEvidence.filter { it.matchedPaymentId !in repeatIds }
      // A waiting alert shares its id with its own evidence.
      val repeatPendingIds = allEvidence.filter(::separate).mapTo(HashSet()) { it.id }
      val waiting = pendingStore.pending.value.filter { it.id !in repeatPendingIds }
      val evidenceByPayment = nearEvidence.filter { it.matchedPaymentId != null }.groupBy { it.matchedPaymentId!! }

      val matchedPayment =
        AlertReconciler.findMatchingPayment(
          parsed = parsed,
          candidateCardIds = candidates,
          nearPayments = nearPayments,
          evidenceByPaymentId = evidenceByPayment,
          wallet = wallet,
          catalog = catalog,
          templates = activeTemplates,
        )
          ?: AlertReconciler
            .findMatchingEvidence(parsed, nearEvidence.filter { it.matchedPaymentId != null })
            ?.matchedPaymentId
            ?.let { paymentLog.getById(it) }

      if (matchedPayment != null) {
        val enriched0 = AlertReconciler.enrichPayment(matchedPayment, parsed, autoCardId)
        val enriched =
          if (enriched0.cardId != null && matchedPayment.cardId == null && enriched0.earned == 0.0) {
            estimate(enriched0, wallet, catalog, settleLater)
          } else {
            enriched0
          }
        if (enriched != matchedPayment) paymentLog.updateSuspend(enriched)
        evidenceDao.upsert(AlertReconciler.toEvidenceEntity(evidenceId, sourceItemId, parsed, enriched.id, nowMs))
        return@withLock IngestOutcome(IngestResult.DUPLICATE)
      }

      val matchingPending = findMatchingPending(parsed, candidates, waiting)
      if (matchingPending != null) {
        val enrichedPending = enrichPending(matchingPending, parsed, candidates.singleOrNull())
        if (autoCardId != null) {
          val payment = estimate(Tracking.confirm(enrichedPending, autoCardId), wallet, catalog, settleLater)
          insert(payment)
          pendingStore.remove(enrichedPending.id)
          evidenceDao.linkPayment(enrichedPending.id, payment.id)
          evidenceDao.upsert(AlertReconciler.toEvidenceEntity(evidenceId, sourceItemId, parsed, payment.id, nowMs))
          return@withLock IngestOutcome(IngestResult.LOGGED, logged = payment)
        }
        if (enrichedPending != matchingPending) pendingStore.update(enrichedPending.id) { enrichedPending }
        evidenceDao.upsert(AlertReconciler.toEvidenceEntity(evidenceId, sourceItemId, parsed, null, nowMs))
        return@withLock IngestOutcome(IngestResult.DUPLICATE)
      }

      val decided = Tracking.decide(parsed, wallet, catalog, nearPayments, waiting, activeTemplates)
      val decision = if (!trusted && decided is Decision.Log) Decision.Review(decided.cardId) else decided
      when (decision) {
        is Decision.Log -> {
          val paymentId = newId(parsed.atEpochMs)
          val unlinkedMatches =
            nearEvidence.filter {
              it.matchedPaymentId == null && !separate(it) && AlertReconciler.findMatchingEvidence(parsed, listOf(it)) != null
            }
          val basePayment = Tracking.toPayment(parsed, decision.cardId, paymentId)
          val enriched = AlertReconciler.enrichPaymentFromEvidence(basePayment, unlinkedMatches)
          val estimated = estimate(enriched, wallet, catalog, settleLater)
          insert(estimated)
          evidenceDao.upsert(AlertReconciler.toEvidenceEntity(evidenceId, sourceItemId, parsed, estimated.id, nowMs))
          unlinkedMatches.forEach { evidenceDao.linkPayment(it.id, estimated.id) }
          IngestOutcome(IngestResult.LOGGED, logged = estimated)
        }
        is Decision.Review -> {
          val pendingId = existingEvidence?.id ?: newId(parsed.atEpochMs)
          evidenceDao.upsert(AlertReconciler.toEvidenceEntity(pendingId, sourceItemId, parsed, null, nowMs))
          val pendingItem = Tracking.toPending(parsed, decision.suggestedCardId, pendingId, alert.sender, alert.text)
          val added =
            if (pendingStore.pending.value.none { it.id == pendingId }) {
              pendingStore.add(pendingItem)
              pendingItem
            } else {
              null
            }
          IngestOutcome(IngestResult.REVIEW, pending = added)
        }
        Decision.Duplicate -> {
          evidenceDao.upsert(AlertReconciler.toEvidenceEntity(evidenceId, sourceItemId, parsed, null, nowMs))
          IngestOutcome(IngestResult.DUPLICATE)
        }
        Decision.Ignore -> {
          evidenceDao.upsert(AlertReconciler.toEvidenceEntity(evidenceId, sourceItemId, parsed, null, nowMs))
          IngestOutcome(IngestResult.IGNORED)
        }
      }
    }

  /**
   * Logs a pending alert on [cardId] and remembers its bank + last four, then logs every other
   * waiting alert with the same bank + last four on that card too. Returns how many were logged.
   */
  suspend fun confirm(id: String, cardId: String): Int =
    mutex.withLock {
      val t = pendingStore.pending.value.firstOrNull { it.id == id } ?: return@withLock 0
      logPending(t, cardId)
      feedbackStore.unlearnMatching(AlertFeedbackLearner.signatureOf(t))
      t.last4?.let { last4 ->
        val maxLast4s = catalogs.catalog().card(cardId)?.maxNetworks?.coerceAtLeast(1) ?: 1
        walletStore.setLast4(cardId, last4, t.bank, maxCount = maxLast4s)
        val key = Tracking.nonCardKey(t.bank, last4)
        if (key in settings.settings.value.tracking.nonCardLast4s) {
          settings.setTracking { it.copy(nonCardLast4s = it.nonCardLast4s - key) }
        }
      }
      pendingStore.remove(id)
      pruneStale()
      1 + approveLearned()
    }

  /**
   * Logs waiting alerts whose bank + last four the user matched before (an older alert, a backup
   * restore or a backfill can leave some behind). Returns how many were logged.
   */
  suspend fun autoApproveKnown(): Int =
    mutex.withLock {
      feedbackStore.repairHpPayCoinFeedback(Clock.System.now().toEpochMilliseconds())
      // First, so a learned last four can't log a queued bank-account alert as a card spend.
      pruneStale()
      approveLearned()
    }

  /** Drops queued alerts that are not card spends (see [Tracking.isStalePending]). Returns how many. */
  suspend fun pruneStalePending(): Int = mutex.withLock { pruneStale() }

  private suspend fun pruneStale(): Int {
    val catalog = catalogs.catalog()
    val activeTemplates = catalog.alertTemplates ?: templates
    return pendingStore.removeWhere {
      Tracking.isStalePending(it, catalog, activeTemplates) ||
        feedbackStore.isSuppressed(AlertFeedbackLearner.signatureOf(it))
    }
  }

  private suspend fun approveLearned(): Int {
    val catalog = catalogs.catalog()
    val activeTemplates = catalog.alertTemplates ?: templates
    val wallet = walletStore.wallet.value
    var n = 0
    for (t in pendingStore.pending.value) {
      if (t.source == PaymentSource.EMAIL && (t.sender?.let(activeTemplates::mailRuleFor) == null)) continue
      val card = Tracking.learnedCard(t.last4, t.bank, wallet) ?: continue
      logPending(t, card.cardId)
      pendingStore.remove(t.id)
      n++
    }
    return n
  }

  private suspend fun logPending(t: PendingTxn, cardId: String) {
    val payment = log(Tracking.confirm(t, cardId))
    evidenceDao.linkPayment(t.id, payment.id)
    val own = evidenceDao.findByMatchedPaymentId(payment.id).firstOrNull { it.id == t.id }
    val amountPaise = amountToPaise(t.amount)
    val near =
      evidenceDao.findNearAmount(
        amountPaise = amountPaise,
        minEpochMs = t.atEpochMs - AlertReconciler.TIGHT_WINDOW_MS,
        maxEpochMs = t.atEpochMs + AlertReconciler.TIGHT_WINDOW_MS,
      )
    near
      .filter { it.matchedPaymentId == null && (own == null || !RepeatPurchase.isSeparate(it, own, null)) }
      .forEach { evidenceDao.linkPayment(it.id, payment.id) }
  }

  /** A "Paid elsewhere" entry from the quick-add sheet. */
  suspend fun addManual(cardId: String, amount: Double, note: String?, atEpochMs: Long) =
    mutex.withLock {
      log(
        LoggedPayment(
          id = newId(atEpochMs),
          atEpochMs = atEpochMs,
          month = IndiaTime.monthKey(atEpochMs),
          payeeName = note?.trim()?.takeIf { it.isNotEmpty() },
          amount = amount,
          cardId = cardId,
          source = PaymentSource.MANUAL,
        )
      )
    }

  /** Adds [p] with its estimated reward, so it counts against caps like an in-app payment. */
  private suspend fun log(p: LoggedPayment): LoggedPayment {
    val estimated = estimate(p, walletStore.wallet.value, catalogs.catalog())
    insert(estimated)
    return estimated
  }

  /** [p] was already checked against the log, so a shared dedupeKey means a quick repeat, not a copy. */
  private suspend fun insert(p: LoggedPayment) {
    val added = paymentLog.addAllSuspend(listOf(p))
    if (added == 0 && p.dedupeKey != null) paymentLog.addAllSuspend(listOf(p.copy(dedupeKey = null)))
  }

  private suspend fun ownerOf(payment: LoggedPayment, source: String): AlertEvidenceEntity? =
    RepeatPurchase.owner(payment, evidenceDao.findByMatchedPaymentId(payment.id), source)

  /**
   * True when [evidence] was linked to a payment that stands for another purchase (older versions
   * merged repeats), so it should be read again. False when the user deleted that payment.
   */
  suspend fun isMergedRepeat(evidence: AlertEvidenceEntity, sentAtEpochMs: Long? = null): Boolean {
    val payment = paymentLog.getById(evidence.matchedPaymentId ?: return false) ?: return false
    val owner = ownerOf(payment, evidence.source) ?: return false
    return owner.id != evidence.id && RepeatPurchase.isSeparate(owner, evidence, sentAtEpochMs)
  }

  /** Holds estimated cashback to each card's limits, oldest payment first (see [CapSettler]). */
  suspend fun settleCaps() = mutex.withLock { settleCapsLocked() }

  private suspend fun settleCapsLocked() {
    val catalog = catalogs.catalog()
    if (catalog.cards.isEmpty()) return
    val before = paymentLog.getAllFromDb()
    val changed = CapSettler.settle(walletStore.wallet.value, catalog, before)
    if (changed.isEmpty()) return
    val read = before.associateBy { it.id }
    paymentLog.updateAllSuspend(
      changed.associate { next ->
        next.id to
          { now: LoggedPayment ->
            val was = read[now.id]
            // Skip a row the user changed while this ran.
            if (now.earned == was?.earned && now.cardId == was.cardId) now.copy(earned = next.earned, capKey = next.capKey)
            else now
          }
      }
    )
  }

  /** Saves the user's edit and keeps its cashback counting under the right limit. */
  suspend fun editPayment(edited: LoggedPayment) =
    mutex.withLock {
      val wallet = walletStore.wallet.value
      val catalog = catalogs.catalog()
      val before = paymentLog.getById(edited.id) ?: return@withLock
      val sameCard = edited.cardId == before.cardId
      val samePayee = edited.payeeName == before.payeeName
      val next =
        when {
          edited.cardId == null -> edited.copy(capKey = null)
          sameCard && before.capKey != null && (samePayee || edited.source == PaymentSource.IN_APP) -> edited
          // The card changed and the cashback was never typed in, so work it out for the new card.
          !sameCard &&
            edited.earned == before.earned &&
            if (before.cardId == null) before.earned == 0.0 else CapSettler.isPlainEstimate(before, wallet, catalog) ->
            estimate(edited.copy(earned = 0.0, capKey = null), wallet, catalog)
          else -> edited.copy(capKey = Estimate.capKeyFor(edited, wallet, catalog))
        }
      paymentLog.updateSuspend(next)
      settleCapsLocked()
    }

  private suspend fun estimate(
    p: LoggedPayment,
    wallet: Wallet,
    catalog: Catalog,
    settleLater: Boolean = false,
  ): LoggedPayment {
    val cardId = p.cardId ?: return p
    if (settleLater) return Estimate.onCard(p, wallet, catalog, emptyList())
    val owned = wallet.cards.firstOrNull { it.cardId == cardId }
    val ids = listOf(cardId) + (owned?.formerIds ?: emptyList())
    val minMs = p.atEpochMs - 370L * 86_400_000L
    val cardPayments = paymentLog.findForCardsBetween(ids, minMs, p.atEpochMs)
    return Estimate.onCard(p, wallet, catalog, cardPayments)
  }

  private fun findMatchingPending(
    parsed: ParsedTxn,
    candidates: List<String>,
    pending: List<PendingTxn>,
  ): PendingTxn? {
    val targetPaise = amountToPaise(parsed.amount)
    return pending
      .filter { item ->
        if (amountToPaise(item.amount) != targetPaise) return@filter false
        if (item.last4 != null && parsed.last4 != null && item.last4 != parsed.last4) return@filter false
        if (item.bank != null && parsed.bank != null && item.bank != parsed.bank) return@filter false
        if (item.suggestedCardId != null && candidates.isNotEmpty() && item.suggestedCardId !in candidates) return@filter false
        val dt = abs(item.atEpochMs - parsed.atEpochMs)
        dt <= AlertReconciler.TIGHT_WINDOW_MS ||
          (dt <= AlertReconciler.WIDE_WINDOW_MS &&
            ((item.last4 != null && item.last4 == parsed.last4) ||
              (item.bank != null && item.bank == parsed.bank) ||
              (!item.merchant.isNullOrBlank() && item.merchant.equals(parsed.merchant, ignoreCase = true)) ||
              (!item.vpa.isNullOrBlank() && item.vpa.equals(parsed.vpa, ignoreCase = true))))
      }
      .minByOrNull { abs(it.atEpochMs - parsed.atEpochMs) }
  }

  private fun enrichPending(existing: PendingTxn, parsed: ParsedTxn, suggested: String?): PendingTxn =
    existing.copy(
      last4 = existing.last4 ?: parsed.last4,
      bank = existing.bank ?: parsed.bank,
      merchant = existing.merchant?.takeIf { TxnParser.isValidMerchant(it) } ?: parsed.merchant,
      vpa = existing.vpa ?: parsed.vpa,
      suggestedCardId = existing.suggestedCardId ?: suggested,
    )

  /**
   * Records user feedback for [id] under [tag], trains a local suppression rule immediately, and
   * removes both [id] and any matching alerts already waiting in the queue. Returns total removed.
   */
  fun dismiss(id: String, tag: DismissTag): Int {
    val target = pendingStore.pending.value.firstOrNull { it.id == id }
    pendingStore.remove(id)
    if (target == null) return 0
    val nowMs = Clock.System.now().toEpochMilliseconds()
    val trained = feedbackStore.recordAndTrain(target, tag, nowMs)
    if ((tag.reason == DismissReason.NOT_A_CARD || tag == DismissTag.FALSE_CLOSED_CARD) && target.last4 != null) {
      val key = Tracking.nonCardKey(target.bank, target.last4)
      settings.setTracking { it.copy(nonCardLast4s = it.nonCardLast4s + key) }
    }
    val extra =
      if (trained != null) {
        pendingStore.removeWhere { AlertFeedbackLearner.matches(trained, AlertFeedbackLearner.signatureOf(it)) }
      } else {
        0
      }
    return 1 + extra
  }

  /** Drops every queued alert from [source] (used when its source is switched off). */
  suspend fun forgetPending(source: PaymentSource) = mutex.withLock { pendingStore.removeFrom(source) }

  private fun newId(at: Long) = "$at-${Random.nextInt(1_000_000)}"
}

fun TrackingPrefs.allows(source: PaymentSource): Boolean =
  when (source) {
    PaymentSource.SMS -> sms
    PaymentSource.NOTIFICATION -> notifications
    PaymentSource.EMAIL -> gmail
    PaymentSource.IN_APP,
    PaymentSource.MANUAL -> true
  }
