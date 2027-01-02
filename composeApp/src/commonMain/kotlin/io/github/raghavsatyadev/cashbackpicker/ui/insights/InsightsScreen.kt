package io.github.raghavsatyadev.cashbackpicker.ui.insights

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.FileOwner
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.empty_history_body
import io.github.raghavsatyadev.cashbackpicker.resources.empty_history_title
import io.github.raghavsatyadev.cashbackpicker.resources.home_scan
import io.github.raghavsatyadev.cashbackpicker.resources.ic_download
import io.github.raghavsatyadev.cashbackpicker.resources.insights_cards
import io.github.raghavsatyadev.cashbackpicker.resources.insights_categories
import io.github.raghavsatyadev.cashbackpicker.resources.insights_empty_month_title
import io.github.raghavsatyadev.cashbackpicker.resources.insights_export
import io.github.raghavsatyadev.cashbackpicker.resources.insights_export_failed
import io.github.raghavsatyadev.cashbackpicker.resources.insights_exported
import io.github.raghavsatyadev.cashbackpicker.resources.insights_prev
import io.github.raghavsatyadev.cashbackpicker.resources.insights_title
import io.github.raghavsatyadev.cashbackpicker.resources.empty_scan_action
import io.github.raghavsatyadev.cashbackpicker.ui.components.BackArrow
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.EnergyFlowLoader
import io.github.raghavsatyadev.cashbackpicker.ui.components.EnergyFlowVariant
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyScaffold
import io.github.raghavsatyadev.appkit.energy.EnergySectionHeader
import io.github.raghavsatyadev.appkit.energy.EnergySnackbarHost
import io.github.raghavsatyadev.appkit.energy.energyTopBarColors
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.LocalTabBarInset
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.staggerIn
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun InsightsScreen(
  viewModel: InsightsViewModel,
  onBack: () -> Unit,
  onWhatIf: () -> Unit = {},
  onCard: (String) -> Unit = {},
  onScan: (() -> Unit)? = null,
) {
  val bridge = LocalPlatformBridge.current
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  LaunchedEffect(Unit) {
    bridge.fileResults(FileOwner.INSIGHTS).collect { event ->
      if (event is BridgeEvent.TextSaved) {
        snackbar.showSnackbar(
          getString(
            if (event.ok) Res.string.insights_exported else Res.string.insights_export_failed
          )
        )
      }
    }
  }
  InsightsContent(
    state = state,
    snackbar = snackbar,
    onEvent = viewModel::onEvent,
    onExport = { bridge.saveText(FileOwner.INSIGHTS, viewModel.csvFileName(), "text/csv", viewModel.csv()) },
    onBack = onBack,
    onWhatIf = onWhatIf,
    onCard = onCard,
    onScan = onScan,
  )
}

@Composable
fun InsightsContent(
  state: InsightsUiState,
  snackbar: SnackbarHostState,
  onEvent: (InsightsEvent) -> Unit,
  onExport: () -> Unit,
  onBack: () -> Unit,
  onWhatIf: () -> Unit = {},
  onCard: (String) -> Unit = {},
  onScan: (() -> Unit)? = null,
) {
  EnergyScaffold(
    snackbarHost = { EnergySnackbarHost(snackbar, Modifier.padding(bottom = LocalTabBarInset.current)) },
    topBar = {
      TopAppBar(
        colors = energyTopBarColors(),
        title = { Text(stringResource(Res.string.insights_title)) },
        navigationIcon = { BackArrow(onBack) },
        actions = {
          if (state.hasAnyPayments) {
            val exportLabel = stringResource(Res.string.insights_export)
            IconTooltip(exportLabel) {
              EnergyIconButton(onClick = onExport) {
                Icon(painterResource(Res.drawable.ic_download), exportLabel)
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
      label = "insights-load",
    ) { loaded ->
      if (!loaded) {
        EnergyFlowLoader(Modifier.padding(padding), EnergyFlowVariant.INSIGHTS)
        return@Crossfade
      }
      LazyColumn(
        // The list ends above the navigation bar, so the gesture handle can't strike through a card.
        modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
        contentPadding =
          PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = padding.calculateTopPadding(),
            bottom = 24.dp + LocalTabBarInset.current,
          ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item(key = "month") {
          MonthSwitcher(
            month = state.month,
            canGoBack = state.canGoBack,
            canGoForward = state.canGoForward,
            onPrev = { onEvent(InsightsEvent.PrevMonth) },
            onNext = { onEvent(InsightsEvent.NextMonth) },
          )
        }
        val summary = state.summary
        if (state.monthEmpty || summary == null) {
        item(key = "empty") {
          val emptyAction: Pair<String, () -> Unit>? =
            when {
              !state.hasAnyPayments && onScan != null ->
                stringResource(Res.string.empty_scan_action) to onScan
              state.hasAnyPayments && state.canGoBack ->
                stringResource(Res.string.insights_prev) to { onEvent(InsightsEvent.PrevMonth) }
              onScan != null -> stringResource(Res.string.empty_scan_action) to onScan
              else -> null
            }
          EmptyState(
            lottie = LottieFiles.EMPTY_HISTORY,
            title =
              stringResource(
                if (state.hasAnyPayments) Res.string.insights_empty_month_title
                else Res.string.empty_history_title
              ),
            body = stringResource(Res.string.empty_history_body),
            action = emptyAction?.first,
            onAction = emptyAction?.second ?: {},
            modifier = Modifier.padding(vertical = 16.dp),
          )
        }
      } else {
        item(key = "summary") { MonthSummaryCard(summary, Modifier.animateItem().staggerIn(0)) }
        if (summary.missingApps > 0.0) {
          item(key = "missing-apps") {
            MissingAppsCard(summary.missingApps, state.missingAppNames, Modifier.animateItem())
          }
        }
        if (state.categories.isNotEmpty()) {
          item(key = "categories-title") {
            SectionTitle(stringResource(Res.string.insights_categories))
          }
          item(key = "categories") {
            CategoryChart(state.categories, Modifier.animateItem().staggerIn(1))
          }
        }
      }
      if (state.hasAnyPayments) {
        item(key = "streak") {
          StreakCard(
            streak = state.streak,
            celebrate = state.celebrate,
            onCelebrated = { onEvent(InsightsEvent.Celebrated(it)) },
            modifier = Modifier.animateItem().staggerIn(2),
          )
        }
      }
      if (state.cards.isNotEmpty()) {
        item(key = "cards-title") { SectionTitle(stringResource(Res.string.insights_cards)) }
        // One analytics row per owned card; each grows into its Card Details. No staggerIn on
        // shared containers: it replays on return and would hide the landing target.
        items(state.cards, key = { "card-${it.cardId}" }) { card ->
          CardAnalyticsRow(card, onCard, Modifier.animateItem())
        }
      }
      if (state.hasAnyPayments) {
        item(key = "what-if") { WhatIfEntry(onWhatIf, Modifier.animateItem()) }
      }
    }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun InsightsLightPreview() {
  PreviewHost(dark = false) {
    InsightsContent(
      state = sampleInsightsState(),
      snackbar = remember { SnackbarHostState() },
      onEvent = {},
      onExport = {},
      onBack = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun InsightsDarkPreview() {
  PreviewHost(dark = true) {
    InsightsContent(
      state = sampleInsightsState(),
      snackbar = remember { SnackbarHostState() },
      onEvent = {},
      onExport = {},
      onBack = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun InsightsEmptyPreview() {
  PreviewHost(dark = false) {
    InsightsContent(
      state = InsightsUiState(month = "2026-11", hasAnyPayments = false),
      snackbar = remember { SnackbarHostState() },
      onEvent = {},
      onExport = {},
      onBack = {},
      onScan = {},
    )
  }
}

fun sampleInsightsState() =
  InsightsUiState(
    month = "2026-11",
    summary = PreviewFixtures.sampleMonthSummary,
    missingAppNames = persistentListOf("super.money"),
    categories =
      persistentListOf(
        Category.GROCERY to 295.0,
        Category.DINING to 186.5,
        Category.SHOPPING to 131.0,
      ),
    cards = PreviewFixtures.sampleCardInsights,
    streak = 7,
    canGoBack = true,
    canGoForward = false,
    hasAnyPayments = true,
  )

@Composable
private fun SectionTitle(text: String) {
  EnergySectionHeader(title = text, modifier = Modifier.padding(top = 8.dp))
}
