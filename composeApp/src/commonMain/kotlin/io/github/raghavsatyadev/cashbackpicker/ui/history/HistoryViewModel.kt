package io.github.raghavsatyadev.cashbackpicker.ui.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.insights.Insights
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.PointValues
import io.github.raghavsatyadev.cashbackpicker.track.CardStatementPdf
import io.github.raghavsatyadev.cashbackpicker.track.CycleCashbackPlan
import io.github.raghavsatyadev.cashbackpicker.track.ImportedTxn
import io.github.raghavsatyadev.cashbackpicker.track.ReconcileMatch
import io.github.raghavsatyadev.cashbackpicker.track.StatementCashbackAiRefiner
import io.github.raghavsatyadev.cashbackpicker.track.StatementCycleCashback
import io.github.raghavsatyadev.cashbackpicker.track.StatementReadItem
import io.github.raghavsatyadev.cashbackpicker.track.StatementReadProgress
import io.github.raghavsatyadev.cashbackpicker.track.StatementReadResult
import io.github.raghavsatyadev.cashbackpicker.track.StatementReconciler
import io.github.raghavsatyadev.cashbackpicker.track.Tracker
import io.github.raghavsatyadev.cashbackpicker.track.fillDaysFrom
import io.github.raghavsatyadev.cashbackpicker.ui.components.paymentNames
import io.github.raghavsatyadev.cashbackpicker.ui.filter.HistoryQuery
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class HistoryUiState(
  val query: HistoryQuery = HistoryQuery(),
  /** Payments after search, filters and sort. */
  val payments: ImmutableList<LoggedPayment> = persistentListOf(),
  /** True when the log has anything at all, so "no match" and "nothing yet" read differently. */
  val hasAny: Boolean = false,
  /** Months that have payments, newest first. */
  val months: ImmutableList<String> = persistentListOf(),
  /** Card and app names by id. */
  val names: ImmutableMap<String, String> = persistentMapOf(),
  /** Owned wallet cards (with last 4 digits when set) for attaching or reassigning a payment. */
  val cards: ImmutableList<ImportCardOption> = persistentListOf(),
  val loaded: Boolean = true,
) {
  val totalEarned: Double
    get() = payments.sumOf { it.earned }

  val totalSpent: Double
    get() = payments.sumOf { it.netAmount }
}

data class ImportApplyResult(val updated: Int, val added: Int)

sealed interface HistoryEvent {
  data class Query(val query: HistoryQuery) : HistoryEvent

  data class Update(val payment: LoggedPayment) : HistoryEvent

  data class Delete(val payment: LoggedPayment) : HistoryEvent

  /** Undo of [Delete]. */
  data class Restore(val payment: LoggedPayment) : HistoryEvent

  data class ImportReading(val reading: Boolean) : HistoryEvent

  data class ImportProgress(val progress: StatementReadProgress) : HistoryEvent

  data class ImportResult(val result: StatementReadResult) : HistoryEvent

  data class SelectImportCard(val cardId: String?) : HistoryEvent

  data class ToggleImportMatch(val paymentId: String) : HistoryEvent

  data object SelectAllImportMatches : HistoryEvent

  data object ClearImportMatches : HistoryEvent

  data class ToggleImportNew(val newId: String) : HistoryEvent

  data object SelectAllImportNew : HistoryEvent

  data object ClearImportNew : HistoryEvent

  data object ResetImport : HistoryEvent

  data object DismissPasswordPrompt : HistoryEvent

  data class ApplyReconcile(val matches: List<ReconcileMatch>) : HistoryEvent
}

/** Every logged payment, searchable and sortable. */
class HistoryViewModel(
  private val paymentLog: PaymentLog,
  private val walletStore: WalletStore,
  catalogs: CatalogRepository,
  private val tracker: Tracker,
) : ViewModel() {
  private val catalog = MutableStateFlow<Catalog?>(null)
  private val query = MutableStateFlow(HistoryQuery())
  private val _importState = MutableStateFlow(StatementImportUiState())
  private var lastRawItems: List<StatementReadItem> = emptyList()
  private var lastParsedTxns: List<ImportedTxn> = emptyList()
  private var aiRefineJob: Job? = null

  val importState: StateFlow<StatementImportUiState> =
    combine(_importState, walletStore.wallet, catalog) { imp, wallet, cat ->
        val options = buildCardOptions(wallet, cat)
        val validCardId = imp.selectedCardId?.takeIf { id -> options.any { it.id == id } }
        imp.copy(cards = options.toImmutableList(), selectedCardId = validCardId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatementImportUiState())

  val state: StateFlow<HistoryUiState> =
    combine(paymentLog.payments, walletStore.wallet, catalog, query) { payments, wallet, c, q ->
        val names = c?.paymentNames().orEmpty()
        val merchants = c?.merchants.orEmpty()
        val categorized =
          payments.map { p ->
            if (p.category != null) p
            else Insights.effectiveCategoryOrNull(p, wallet, merchants)?.let { p.copy(category = it) } ?: p
          }
        HistoryUiState(
          query = q,
          payments = q.apply(categorized, names::get).toImmutableList(),
          hasAny = payments.isNotEmpty(),
          months = payments.map { it.month }.distinct().sortedDescending().toImmutableList(),
          names = names.toImmutableMap(),
          cards = buildCardOptions(wallet, c).toImmutableList(),
        )
      }
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, HistoryUiState(loaded = false))

  init {
    viewModelScope.launch { catalogs.catalogsOrEmpty.collect { catalog.value = it } }
  }

  suspend fun applySelectedImport(): ImportApplyResult {
    aiRefineJob?.cancel()
    aiRefineJob = null
    val current = importState.value
    val selectedMatches = current.matches.filter { it.payment.id in current.selectedMatchIds }
    val selectedNew = current.newPayments.filter { it.id in current.selectedNewIds }
    var updated = if (selectedMatches.isNotEmpty()) applyMatches(selectedMatches) else 0
    var added = 0
    if (selectedNew.isNotEmpty()) {
      // Final authoritative DB check prevents concurrent SMS/Notification/Gmail inserts from
      // creating duplicates while the import sheet was open; matching rows enrich instead.
      val freshExisting = paymentLog.getAllFromDb()
      val finalReconcile =
        StatementReconciler.reconcileBatch(
          freshExisting,
          selectedNew.map { it.txn },
          current.selectedCardId,
          relatedCardIds(current.selectedCardId),
        )
      if (finalReconcile.matches.isNotEmpty()) updated += applyMatches(finalReconcile.matches)
      val survivingKeys = finalReconcile.unmatched.mapTo(HashSet()) { it.dedupeKey }
      val toInsert = selectedNew.filter { it.dedupeKey in survivingKeys }
      if (toInsert.isNotEmpty()) {
        added = paymentLog.addAllSuspend(importBuilder().entries(toInsert, current.selectedCardId))
      }
    }
    if (current.cycleCashbackPlans.isNotEmpty()) {
      var dbRows = paymentLog.getAllFromDb()
      for (plan in computeCycleCashbackPlans(current.selectedCardId, dbRows)) {
        val updates = plan.updates.mapValues { (_, nextEarned) -> { p: LoggedPayment -> p.copy(earned = nextEarned) } }
        val changed = paymentLog.updateAllSuspend(updates)
        if (changed > 0) {
          updated += changed
          dbRows = paymentLog.getAllFromDb()
        }
      }
    }
    tracker.settleCaps()
    lastRawItems.forEach { walletStore.fillDaysFrom(it.content, current.selectedCardId) }
    lastRawItems = emptyList()
    lastParsedTxns = emptyList()
    _importState.value = StatementImportUiState()
    return ImportApplyResult(updated = updated, added = added)
  }

  fun onEvent(event: HistoryEvent) {
    when (event) {
      is HistoryEvent.Query -> query.value = event.query
      is HistoryEvent.Update -> viewModelScope.launch { tracker.editPayment(event.payment) }
      is HistoryEvent.Delete -> viewModelScope.launch { tracker.deletePayment(event.payment.id) }
      is HistoryEvent.Restore -> viewModelScope.launch { tracker.restorePayment(event.payment) }
      is HistoryEvent.ImportReading ->
        _importState.update {
          it.copy(
            reading = event.reading,
            downloadingOcrModel = if (event.reading) it.downloadingOcrModel else false,
            ocrDownloadPercent = if (event.reading) it.ocrDownloadPercent else null,
            readingCompleted = if (event.reading) 0 else it.readingCompleted,
            readingTotal = if (event.reading) 0 else it.readingTotal,
            failure = if (event.reading) null else it.failure,
          )
        }
      is HistoryEvent.ImportProgress -> handleImportProgress(event.progress)
      is HistoryEvent.ImportResult -> handleImportResult(event.result)
      is HistoryEvent.SelectImportCard -> handleSelectCard(event.cardId)
      is HistoryEvent.ToggleImportMatch ->
        _importState.update { s ->
          val next =
            if (event.paymentId in s.selectedMatchIds) s.selectedMatchIds - event.paymentId
            else s.selectedMatchIds + event.paymentId
          s.copy(selectedMatchIds = next.toImmutableSet())
        }
      HistoryEvent.SelectAllImportMatches ->
        _importState.update { s -> s.copy(selectedMatchIds = s.matches.map { it.payment.id }.toImmutableSet()) }
      HistoryEvent.ClearImportMatches ->
        _importState.update { s -> s.copy(selectedMatchIds = persistentSetOf()) }
      is HistoryEvent.ToggleImportNew ->
        _importState.update { s ->
          val next =
            if (event.newId in s.selectedNewIds) s.selectedNewIds - event.newId
            else s.selectedNewIds + event.newId
          s.copy(selectedNewIds = next.toImmutableSet())
        }
      HistoryEvent.SelectAllImportNew ->
        _importState.update { s -> s.copy(selectedNewIds = s.newPayments.map { it.id }.toImmutableSet()) }
      HistoryEvent.ClearImportNew ->
        _importState.update { s -> s.copy(selectedNewIds = persistentSetOf()) }
      HistoryEvent.ResetImport -> {
        aiRefineJob?.cancel()
        aiRefineJob = null
        lastRawItems = emptyList()
        lastParsedTxns = emptyList()
        _importState.value = StatementImportUiState()
      }
      HistoryEvent.DismissPasswordPrompt -> {
        _importState.update {
          it.copy(
            lockedFileNames = persistentListOf(),
            unlockedCountBeforePrompt = 0,
            wrongPasswordAttempt = false,
          )
        }
      }
      is HistoryEvent.ApplyReconcile ->
        viewModelScope.launch {
          applyMatches(event.matches)
          tracker.settleCaps()
        }
    }
  }

  private fun handleImportProgress(progress: StatementReadProgress) {
    _importState.update { s ->
      when (progress) {
        is StatementReadProgress.DownloadingOcrModel ->
          s.copy(downloadingOcrModel = true, ocrDownloadPercent = progress.progressPercent)
        is StatementReadProgress.Reading ->
          s.copy(
            downloadingOcrModel = false,
            ocrDownloadPercent = null,
            readingCompleted = progress.completed,
            readingTotal = progress.total,
          )
      }
    }
  }

  private fun handleImportResult(result: StatementReadResult) {
    when (result) {
      is StatementReadResult.Unavailable -> {
        lastParsedTxns = emptyList()
        _importState.update {
          it.copy(
            reading = false,
            downloadingOcrModel = false,
            ocrDownloadPercent = null,
            lockedFileNames = persistentListOf(),
            unlockedCountBeforePrompt = 0,
            wrongPasswordAttempt = false,
            parsedLoaded = false,
            failure = result.reason,
          )
        }
      }
      is StatementReadResult.NeedsPassword -> {
        _importState.update {
          it.copy(
            reading = false,
            downloadingOcrModel = false,
            ocrDownloadPercent = null,
            lockedFileNames = result.lockedFileNames.toImmutableList(),
            unlockedCountBeforePrompt = result.unlockedItems.size,
            wrongPasswordAttempt = result.wrongPasswordAttempt,
            failure = null,
          )
        }
      }
      is StatementReadResult.Batch -> {
        lastRawItems = result.items
        result.items.forEach { walletStore.fillDaysFrom(it.content) }
        val fileNames = result.items.mapNotNull { it.displayName }.toImmutableList()
        val cardId = _importState.value.selectedCardId
        reparseAndReconcile(
          selectedCardId = cardId,
          fileNames = fileNames,
          partialFailures = result.failures.size,
        )
      }
    }
  }

  private fun handleSelectCard(cardId: String?) {
    val current = _importState.value
    if (!current.parsedLoaded) {
      _importState.update { it.copy(selectedCardId = cardId) }
      return
    }
    reparseAndReconcile(
      selectedCardId = cardId,
      fileNames = current.fileNames,
      partialFailures = current.partialFailureCount,
    )
  }

  private fun reparseAndReconcile(
    selectedCardId: String?,
    fileNames: ImmutableList<String>,
    partialFailures: Int,
  ) {
    aiRefineJob?.cancel()
    val pointValue = effectivePointValue(selectedCardId)
    val batches = lastRawItems.map { StatementReconciler.parse(it.content, pointValueRupees = pointValue) }
    lastParsedTxns = StatementReconciler.deduplicateBatches(batches)
    applyReconcileSnapshot(
      selectedCardId = selectedCardId,
      fileNames = fileNames,
      partialFailures = partialFailures,
      aiCashbackCount = 0,
    )
    val rawTexts = lastRawItems.map { it.content }
    val snapshotTxns = lastParsedTxns
    if (snapshotTxns.any { it.cashback == null }) {
      aiRefineJob =
        viewModelScope.launch {
          val refined = StatementCashbackAiRefiner.refine(rawTexts, snapshotTxns, pointValue)
          if (refined.enrichedCount > 0 && _importState.value.parsedLoaded) {
            lastParsedTxns = refined.txns
            applyReconcileSnapshot(
              selectedCardId = selectedCardId,
              fileNames = fileNames,
              partialFailures = partialFailures,
              aiCashbackCount = refined.enrichedCount,
            )
          }
        }
    }
  }

  private fun applyReconcileSnapshot(
    selectedCardId: String?,
    fileNames: ImmutableList<String>,
    partialFailures: Int,
    aiCashbackCount: Int = _importState.value.aiCashbackCount,
  ) {
    val existing = paymentLog.payments.value
    val related = relatedCardIds(selectedCardId)
    val reconciled =
      StatementReconciler.reconcileBatch(
        existing = existing,
        imported = lastParsedTxns,
        selectedCardId = selectedCardId,
        relatedCardIds = related,
      )
    val newItems = importBuilder().newPayments(reconciled.unmatched, selectedCardId, existing)
    val cyclePlans = computeCycleCashbackPlans(selectedCardId, existing)
    _importState.update {
      it.copy(
        reading = false,
        downloadingOcrModel = false,
        ocrDownloadPercent = null,
        lockedFileNames = persistentListOf(),
        unlockedCountBeforePrompt = 0,
        wrongPasswordAttempt = false,
        fileNames = fileNames,
        partialFailureCount = partialFailures,
        selectedCardId = selectedCardId,
        parsedLoaded = true,
        matches = reconciled.matches.toImmutableList(),
        selectedMatchIds = reconciled.matches.map { m -> m.payment.id }.toImmutableSet(),
        newPayments = newItems.toImmutableList(),
        // Without a date a row would land in today's month and cap, so the user ticks it themselves.
        selectedNewIds = newItems.filter { n -> n.txn.dateEpochMs != null }.map { n -> n.id }.toImmutableSet(),
        cycleCashbackPlans = cyclePlans.toImmutableList(),
        aiCashbackCount = aiCashbackCount,
        failure = null,
      )
    }
  }

  private fun computeCycleCashbackPlans(
    selectedCardId: String?,
    existing: List<LoggedPayment>,
  ): List<CycleCashbackPlan> {
    if (lastRawItems.isEmpty()) return emptyList()
    val hasPerRow = lastParsedTxns.any { it.cashback != null }
    val wallet = walletStore.wallet.value
    val plans = mutableListOf<CycleCashbackPlan>()
    for (item in lastRawItems) {
      val endings = CardStatementPdf.cardEndings(item.content)
      val printed = wallet.cards.filter { c -> c.allLast4s.any { it in endings } }
      val selected = wallet.cards.firstOrNull { it.cardId == selectedCardId }
      val canBeSelected = endings.isEmpty() || selected in printed || selected?.allLast4s?.isEmpty() == true
      val owned = printed.singleOrNull() ?: selected?.takeIf { canBeSelected } ?: continue
      val credits =
        StatementCycleCashback.extract(
          rawText = item.content,
          pointValueRupees = effectivePointValue(owned.cardId),
          hasPerRowCashback = hasPerRow,
        )
      for (credit in credits) {
        StatementCycleCashback.reconcile(
          credit = credit,
          cardId = owned.cardId,
          formerIds = owned.formerIds.toSet(),
          statementDay = owned.statementDay,
          payments = existing,
        )?.let(plans::add)
      }
    }
    return plans
  }

  private fun effectivePointValue(cardId: String?): Double? {
    if (cardId == null) return null
    val card = catalog.value?.card(cardId) ?: return null
    val owned = walletStore.wallet.value.cards.firstOrNull { it.cardId == cardId }
    return PointValues.effective(card, owned)
  }

  private fun relatedCardIds(cardId: String?): Set<String> {
    if (cardId == null) return emptySet()
    return buildSet {
      walletStore.wallet.value.cards.forEach { owned ->
        if (owned.cardId == cardId || cardId in owned.formerIds) {
          add(owned.cardId)
          addAll(owned.formerIds)
        }
      }
    }
  }

  private fun importBuilder() = StatementImportBuilder(catalog.value, walletStore.wallet.value)

  private suspend fun applyMatches(matches: List<ReconcileMatch>): Int =
    paymentLog.updateAllSuspend(importBuilder().matchUpdates(matches, paymentLog.payments.value))

  private fun buildCardOptions(wallet: Wallet, cat: Catalog?): List<ImportCardOption> {
    if (cat == null) return emptyList()
    return wallet.cards.mapNotNull { owned ->
      val product = cat.card(owned.cardId) ?: return@mapNotNull null
      if (product.kind != CardKind.CREDIT && product.kind != CardKind.DEBIT) return@mapNotNull null
      val suffix = owned.displayLast4?.let { " ••$it" }.orEmpty()
      ImportCardOption(id = product.id, label = "${product.name}$suffix", kind = product.kind)
    }
  }
}
