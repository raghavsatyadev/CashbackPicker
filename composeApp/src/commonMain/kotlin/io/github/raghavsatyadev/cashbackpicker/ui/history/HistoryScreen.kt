package io.github.raghavsatyadev.cashbackpicker.ui.history

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.empty_history_body
import io.github.raghavsatyadev.cashbackpicker.resources.empty_history_title
import io.github.raghavsatyadev.cashbackpicker.resources.filter_bank
import io.github.raghavsatyadev.cashbackpicker.resources.filter_cards
import io.github.raghavsatyadev.cashbackpicker.resources.filter_search_history
import io.github.raghavsatyadev.cashbackpicker.resources.history_deleted
import io.github.raghavsatyadev.cashbackpicker.resources.history_import
import io.github.raghavsatyadev.cashbackpicker.resources.history_summary
import io.github.raghavsatyadev.cashbackpicker.resources.history_title
import io.github.raghavsatyadev.cashbackpicker.resources.history_undo
import io.github.raghavsatyadev.cashbackpicker.resources.home_scan
import io.github.raghavsatyadev.cashbackpicker.resources.ic_upload
import io.github.raghavsatyadev.cashbackpicker.resources.import_applied
import io.github.raghavsatyadev.cashbackpicker.resources.import_applied_added
import io.github.raghavsatyadev.cashbackpicker.resources.import_applied_both
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.track.rememberStatementPicker
import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.EnergyFlowLoader
import io.github.raghavsatyadev.cashbackpicker.ui.components.EnergyFlowVariant
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.rememberRupeeSpeech
import io.github.raghavsatyadev.cashbackpicker.ui.components.spokenAs
import io.github.raghavsatyadev.cashbackpicker.ui.energy.AuroraShape
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyHue
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyScaffold
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.aurora
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energyTopBarColors
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.energy.rememberEnergyTime
import io.github.raghavsatyadev.cashbackpicker.ui.energy.rewardNumerals
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ChipRow
import io.github.raghavsatyadev.cashbackpicker.ui.filter.HistoryQuery
import io.github.raghavsatyadev.cashbackpicker.ui.filter.HistorySort
import io.github.raghavsatyadev.cashbackpicker.ui.filter.NoMatch
import io.github.raghavsatyadev.cashbackpicker.ui.filter.SearchField
import io.github.raghavsatyadev.cashbackpicker.ui.filter.SortChip
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ToggleChip
import io.github.raghavsatyadev.cashbackpicker.ui.filter.label
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.LocalTabBarInset
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.animateCountUp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun HistoryScreen(
  viewModel: HistoryViewModel,
  onBack: () -> Unit,
  onScan: (() -> Unit)? = null,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val importState by viewModel.importState.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showImport by rememberSaveable { mutableStateOf(false) }
  val picker =
    rememberStatementPicker(
      preferredCardId = importState.selectedCardId,
      onProgress = { viewModel.onEvent(HistoryEvent.ImportProgress(it)) },
      onReading = { viewModel.onEvent(HistoryEvent.ImportReading(it)) },
      onResult = { viewModel.onEvent(HistoryEvent.ImportResult(it)) },
    )
  HistoryContent(
    state,
    snackbar = snackbar,
    onQuery = { viewModel.onEvent(HistoryEvent.Query(it)) },
    onUpdate = { viewModel.onEvent(HistoryEvent.Update(it)) },
    onDelete = { p ->
      viewModel.onEvent(HistoryEvent.Delete(p))
      scope.launch {
        snackbar.currentSnackbarData?.dismiss()
        val result =
          snackbar.showSnackbar(
            getString(Res.string.history_deleted),
            getString(Res.string.history_undo),
          )
        if (result == SnackbarResult.ActionPerformed) viewModel.onEvent(HistoryEvent.Restore(p))
      }
    },
    onBack = onBack,
    onScan = onScan,
    onImportStatement = { showImport = true },
  )
  if (showImport) {
    StatementImportSheet(
      state = importState,
      canRetry = picker.canRetry,
      onPickFile = picker.launch,
      onRetry = picker.retry,
      onSelectCard = { viewModel.onEvent(HistoryEvent.SelectImportCard(it)) },
      onToggleMatch = { viewModel.onEvent(HistoryEvent.ToggleImportMatch(it)) },
      onSelectAllMatches = { viewModel.onEvent(HistoryEvent.SelectAllImportMatches) },
      onClearMatches = { viewModel.onEvent(HistoryEvent.ClearImportMatches) },
      onToggleNew = { viewModel.onEvent(HistoryEvent.ToggleImportNew(it)) },
      onSelectAllNew = { viewModel.onEvent(HistoryEvent.SelectAllImportNew) },
      onClearNew = { viewModel.onEvent(HistoryEvent.ClearImportNew) },
      onUnlockPassword = picker.unlockWithPassword,
      onSkipLocked = picker.skipLocked,
      onDismissPasswordPrompt = { viewModel.onEvent(HistoryEvent.DismissPasswordPrompt) },
      onApply = {
        showImport = false
        scope.launch {
          val result = viewModel.applySelectedImport()
          if (result.updated > 0 || result.added > 0) {
            snackbar.currentSnackbarData?.dismiss()
            val message =
              when {
                result.updated > 0 && result.added > 0 ->
                  getString(Res.string.import_applied_both, result.updated.toString(), result.added.toString())
                result.added > 0 ->
                  getString(Res.string.import_applied_added, result.added.toString())
                else ->
                  getString(Res.string.import_applied, result.updated.toString())
              }
            snackbar.showSnackbar(message)
          }
        }
      },
      onDismiss = {
        showImport = false
        viewModel.onEvent(HistoryEvent.ResetImport)
      },
    )
  }
}

@Composable
fun HistoryContent(
  state: HistoryUiState,
  onQuery: (HistoryQuery) -> Unit,
  onBack: () -> Unit,
  onDelete: (LoggedPayment) -> Unit = {},
  onUpdate: (LoggedPayment) -> Unit = {},
  snackbar: SnackbarHostState = remember { SnackbarHostState() },
  onScan: (() -> Unit)? = null,
  onImportStatement: (() -> Unit)? = null,
) {
  val q = state.query
  var editingId by rememberSaveable { mutableStateOf<String?>(null) }
  val editing = remember(editingId, state.payments) { editingId?.let { id -> state.payments.firstOrNull { it.id == id } } }
  val days =
    remember(state.payments, q.sort) {
      if (q.sort.groupsByDay()) paymentDays(state.payments) else emptyList()
    }
  val itemFade = AppMotion.effects<Float>()
  val itemPlace = AppMotion.spatial<IntOffset>()
  EnergyScaffold(
    snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = LocalTabBarInset.current)) },
    topBar = {
      TopAppBar(
        colors = energyTopBarColors(),
        title = { Text(stringResource(Res.string.history_title)) },
        navigationIcon = { BackArrow(onBack) },
        actions = {
          if (onImportStatement != null) {
            val importLabel = stringResource(Res.string.history_import)
            IconTooltip(importLabel) {
              IconButton(onClick = onImportStatement) {
                Icon(painterResource(Res.drawable.ic_upload), importLabel)
              }
            }
          }
        },
      )
    },
  ) { padding ->
    Crossfade(
      targetState = state.loaded,
      animationSpec = AppMotion.effects(),
      label = "history-load",
    ) { loaded ->
      if (!loaded) {
        EnergyFlowLoader(Modifier.padding(padding), EnergyFlowVariant.HISTORY)
        return@Crossfade
      }
      val topReward = remember(state.payments) { state.payments.maxOfOrNull { it.earned } ?: 0.0 }
      LazyColumn(
        // Real padding, not content padding: day headers pin below the bar instead of under it.
        Modifier.padding(top = padding.calculateTopPadding()),
        contentPadding =
          PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = padding.calculateBottomPadding() + 24.dp + LocalTabBarInset.current,
          ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (!state.hasAny) {
        item(key = "empty") {
          EmptyState(
            lottie = LottieFiles.EMPTY_HISTORY,
            title = stringResource(Res.string.empty_history_title),
            body = stringResource(Res.string.empty_history_body),
            action = if (onScan != null) stringResource(Res.string.home_scan) else null,
            onAction = { onScan?.invoke() },
            modifier = Modifier.padding(vertical = 24.dp),
          )
        }
        return@LazyColumn
      }
      item(key = "search") {
        SearchField(
          q.text,
          { onQuery(q.copy(text = it)) },
          stringResource(Res.string.filter_search_history),
        )
      }
      item(key = "chips") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          ChipRow {
            SortChip(q.sort, HistorySort.entries, { it.label() }) { onQuery(q.copy(sort = it)) }
            FundingChip(Funding.RUPAY_CREDIT, stringResource(Res.string.filter_cards), q, onQuery)
            FundingChip(Funding.BANK_ACCOUNT, stringResource(Res.string.filter_bank), q, onQuery)
          }
          if (state.months.size > 1) {
            ChipRow {
              state.months.forEach { month ->
                ToggleChip(q.month == month, IndiaTime.monthLabel(month)) {
                  onQuery(q.copy(month = if (q.month == month) null else month))
                }
              }
            }
          }
        }
      }
      item(key = "summary") { Summary(state) }
      if (state.payments.isEmpty()) {
        item(key = "no-match") { NoMatch(onReset = { onQuery(HistoryQuery()) }) }
      }
      if (q.sort.groupsByDay()) {
        days.forEach { day ->
          stickyHeader(key = "day-${day.label}") { DayHeader(day.label) }
          items(day.payments, key = { it.id }) { p ->
            SwipePaymentRow(
              p,
              state.names,
              onDelete,
              Modifier.animateItem(
                fadeInSpec = itemFade,
                placementSpec = itemPlace,
                fadeOutSpec = itemFade,
              ),
              onClick = { editingId = it.id },
              share = p.shareOf(topReward),
            )
          }
        }
      } else {
        items(state.payments, key = { it.id }) { p ->
          SwipePaymentRow(
            p,
            state.names,
            onDelete,
            Modifier.animateItem(
              fadeInSpec = itemFade,
              placementSpec = itemPlace,
              fadeOutSpec = itemFade,
            ),
            onClick = { editingId = it.id },
              share = p.shareOf(topReward),
          )
        }
      }
    }
    }
  }
  editing?.let { target ->
    PaymentEditSheet(
      payment = target,
      names = state.names,
      cards = state.cards,
      onSave = { updated ->
        onUpdate(updated)
        editingId = null
      },
      onDelete = {
        onDelete(target)
        editingId = null
      },
      onDismiss = { editingId = null },
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun HistoryLightPreview() {
  PreviewHost(dark = false) {
    HistoryContent(state = sampleHistoryState(), onQuery = {}, onBack = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun HistoryDarkPreview() {
  PreviewHost(dark = true) {
    HistoryContent(state = sampleHistoryState(), onQuery = {}, onBack = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun HistoryEmptyPreview() {
  PreviewHost(dark = false) {
    HistoryContent(state = HistoryUiState(hasAny = false), onQuery = {}, onBack = {}, onScan = {})
  }
}

fun sampleHistoryState() =
  HistoryUiState(
    payments = PreviewFixtures.samplePayments,
    hasAny = true,
    months = persistentListOf("2026-12", "2026-11"),
    names = PreviewFixtures.sampleNames,
  )

@Composable
private fun FundingChip(
  funding: Funding,
  label: String,
  q: HistoryQuery,
  onQuery: (HistoryQuery) -> Unit,
) {
  val on = q.funding == funding
  ToggleChip(on, label) { onQuery(q.copy(funding = if (on) null else funding)) }
}

/** This reward beside the largest one listed. */
private fun LoggedPayment.shareOf(top: Double): Float =
  if (top <= 0.0) 0f else (earned / top).toFloat().coerceIn(0f, 1f)

@Composable
private fun Summary(state: HistoryUiState) {
  val animatedSpent by animateCountUp(state.totalSpent)
  val animatedEarned by animateCountUp(state.totalEarned)
  val time = rememberEnergyTime(state.payments.size)
  GlassPanel(
    shape = MaterialTheme.shapes.extraLarge,
    hue = EnergyHue.Gold,
    modifier = Modifier.fillMaxWidth(),
  ) {
    val largeText = LocalDensity.current.fontScale >= 1.5f
    // Side by side the amount leaves too little width for "payments" once the text is large.
    FlowRow(
      modifier =
        Modifier.aurora({ EnergyHue.Gold }, AuroraShape.ARC, time, lift = 0.95f, gain = { 0.6f })
          .padding(horizontal = 20.dp, vertical = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
      itemVerticalAlignment = Alignment.CenterVertically,
      maxItemsInEachRow = if (largeText) 1 else 2,
    ) {
      Text(
        pluralStringResource(
          Res.plurals.history_summary,
          state.payments.size,
          state.payments.size.toString(),
          formatRupees(animatedSpent.toDouble(), paise = false),
        ),
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = if (largeText) 3 else 2,
        modifier = Modifier.weight(1f),
      )
      Text(
        "+" + formatRupees(animatedEarned.toDouble()),
        Modifier.spokenAs("+" + rememberRupeeSpeech().speak(state.totalEarned)),
        style = rewardNumerals(34.sp),
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}
