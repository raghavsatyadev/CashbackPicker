package io.github.raghavsatyadev.cashbackpicker.ui.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentLog
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.track.Estimate
import io.github.raghavsatyadev.cashbackpicker.track.ImportedTxn
import io.github.raghavsatyadev.cashbackpicker.track.NewImportedTxn
import io.github.raghavsatyadev.cashbackpicker.track.ReconcileMatch
import io.github.raghavsatyadev.cashbackpicker.track.StatementReadProgress
import io.github.raghavsatyadev.cashbackpicker.track.StatementReadResult
import io.github.raghavsatyadev.cashbackpicker.track.StatementReconciler
import io.github.raghavsatyadev.cashbackpicker.ui.components.paymentNames
import io.github.raghavsatyadev.cashbackpicker.ui.filter.HistoryQuery
import kotlin.random.Random
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
) {
  val totalEarned: Double
    get() = payments.sumOf { it.earned }

  val totalSpent: Double
    get() = payments.sumOf { it.amount }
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
) : ViewModel() {
  private val catalog = MutableStateFlow<Catalog?>(null)
  private val query = MutableStateFlow(HistoryQuery())
  private val _importState = MutableStateFlow(StatementImportUiState())
  private var lastParsedTxns: List<ImportedTxn> = emptyList()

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
        HistoryUiState(
          query = q,
          payments = q.apply(payments, names::get).toImmutableList(),
          hasAny = payments.isNotEmpty(),
          months = payments.map { it.month }.distinct().sortedDescending().toImmutableList(),
          names = names.toImmutableMap(),
          cards = buildCardOptions(wallet, c).toImmutableList(),
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

  init {
    viewModelScope.launch { catalogs.catalogs.collect { catalog.value = it } }
  }

  suspend fun applySelectedImport(): ImportApplyResult {
    val current = importState.value
    val selectedMatches = current.matches.filter { it.payment.id in current.selectedMatchIds }
    val selectedNew = current.newPayments.filter { it.id in current.selectedNewIds }
    val updated = if (selectedMatches.isNotEmpty()) applyMatches(selectedMatches) else 0
    val added = if (selectedNew.isNotEmpty()) addNewPayments(selectedNew, current.selectedCardId) else 0
    lastParsedTxns = emptyList()
    _importState.value = StatementImportUiState()
    return ImportApplyResult(updated = updated, added = added)
  }

  fun onEvent(event: HistoryEvent) {
    when (event) {
      is HistoryEvent.Query -> query.value = event.query
      is HistoryEvent.Update -> paymentLog.update(event.payment)
      is HistoryEvent.Delete -> paymentLog.remove(event.payment.id)
      is HistoryEvent.Restore -> paymentLog.restore(event.payment)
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
      is HistoryEvent.ApplyReconcile -> viewModelScope.launch { applyMatches(event.matches) }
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
        val batches = result.items.map { StatementReconciler.parse(it.content) }
        lastParsedTxns = StatementReconciler.deduplicateBatches(batches)
        val fileNames = result.items.mapNotNull { it.displayName }.toImmutableList()
        val cardId = _importState.value.selectedCardId
        applyReconcileSnapshot(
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
    applyReconcileSnapshot(
      selectedCardId = cardId,
      fileNames = current.fileNames,
      partialFailures = current.partialFailureCount,
    )
  }

  private fun applyReconcileSnapshot(
    selectedCardId: String?,
    fileNames: ImmutableList<String>,
    partialFailures: Int,
  ) {
    val existing = paymentLog.payments.value
    val reconciled = StatementReconciler.reconcileBatch(existing, lastParsedTxns, selectedCardId)
    val newItems = buildNewPayments(reconciled.unmatched, selectedCardId, existing)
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
        selectedNewIds = newItems.map { n -> n.id }.toImmutableSet(),
        failure = null,
      )
    }
  }

  private fun buildNewPayments(
    unmatched: List<NewImportedTxn>,
    selectedCardId: String?,
    existing: List<LoggedPayment>,
  ): List<ImportNewPayment> {
    if (unmatched.isEmpty()) return emptyList()
    val nowMs = Clock.System.now().toEpochMilliseconds()
    val cat = catalog.value
    val wallet = walletStore.wallet.value
    val card = selectedCardId?.let { cat?.card(it) }
    val running = existing.toMutableList()
    return unmatched.mapIndexed { index, item ->
      val txn = item.txn
      val atMs = txn.dateEpochMs ?: nowMs
      val explicit = txn.cashback?.takeIf { it >= 0.0 }
      val estimated =
        if (explicit == null && selectedCardId != null && cat != null) {
          val draft =
            LoggedPayment(
              id = "draft-$index",
              atEpochMs = atMs,
              month = IndiaTime.monthKey(atMs),
              payeeName = txn.merchant,
              amount = txn.amount,
              funding = card?.funding ?: Funding.RUPAY_CREDIT,
              cardId = selectedCardId,
              source = PaymentSource.MANUAL,
              dedupeKey = item.dedupeKey,
            )
          val result = Estimate.onCard(draft, wallet, cat, running)
          running.add(result)
          result.earned to result.capKey
        } else {
          0.0 to null
        }
      val displayEarned = explicit ?: estimated.first
      val isEstimated = explicit == null && estimated.first > 0.0
      ImportNewPayment(
        id = "${item.dedupeKey}#$index",
        txn = txn,
        dedupeKey = item.dedupeKey,
        displayEarned = displayEarned,
        isEstimated = isEstimated,
        capKey = estimated.second,
      )
    }
  }

  private suspend fun applyMatches(matches: List<ReconcileMatch>): Int {
    val cat = catalog.value
    val updates =
      matches.associate { m ->
        m.payment.id to { p: LoggedPayment ->
          val nextCardId = m.proposedCardId ?: p.cardId
          val nextFunding = m.proposedCardId?.let { cat?.card(it)?.funding } ?: p.funding
          p.copy(
            payeeName = m.proposedPayee ?: p.payeeName,
            earned = m.proposedEarned ?: p.earned,
            cardId = nextCardId,
            funding = nextFunding,
          )
        }
      }
    return paymentLog.updateAllSuspend(updates)
  }

  private suspend fun addNewPayments(items: List<ImportNewPayment>, selectedCardId: String?): Int {
    val nowMs = Clock.System.now().toEpochMilliseconds()
    val card = selectedCardId?.let { catalog.value?.card(it) }
    val funding = card?.funding ?: Funding.RUPAY_CREDIT
    val entries =
      items.mapIndexed { index, item ->
        val atMs = item.txn.dateEpochMs ?: nowMs
        LoggedPayment(
          id = "$atMs-${Random.nextInt(1_000_000)}-$index",
          atEpochMs = atMs,
          month = IndiaTime.monthKey(atMs),
          payeeName = item.txn.merchant?.trim()?.takeIf { it.isNotBlank() },
          amount = item.txn.amount,
          earned = item.displayEarned,
          funding = funding,
          cardId = selectedCardId,
          capKey = item.capKey,
          source = PaymentSource.MANUAL,
          dedupeKey = item.dedupeKey,
        )
      }
    return paymentLog.addAllSuspend(entries)
  }

  private fun buildCardOptions(wallet: Wallet, cat: Catalog?): List<ImportCardOption> {
    if (cat == null) return emptyList()
    return wallet.cards.mapNotNull { owned ->
      val product = cat.card(owned.cardId) ?: return@mapNotNull null
      if (product.kind != CardKind.CREDIT && product.kind != CardKind.DEBIT) return@mapNotNull null
      val suffix = owned.last4?.let { " ••$it" }.orEmpty()
      ImportCardOption(id = product.id, label = "${product.name}$suffix", kind = product.kind)
    }
  }
}
