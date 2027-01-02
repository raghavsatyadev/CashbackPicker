package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyThemeToggleButton
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSync
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStage
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.lookup.LookupMode
import io.github.raghavsatyadev.cashbackpicker.lookup.MerchantLookupEngine
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantSuggestion
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.app_name
import io.github.raghavsatyadev.cashbackpicker.resources.home_hero_prompt
import io.github.raghavsatyadev.cashbackpicker.resources.home_paste_empty
import io.github.raghavsatyadev.cashbackpicker.resources.home_qr_not_found
import io.github.raghavsatyadev.cashbackpicker.resources.home_qr_reader_downloading
import io.github.raghavsatyadev.cashbackpicker.resources.ic_settings_outline
import io.github.raghavsatyadev.cashbackpicker.resources.pay_saved_no_reward
import io.github.raghavsatyadev.cashbackpicker.resources.settings_open
import io.github.raghavsatyadev.cashbackpicker.resources.theme_switch_to_dark
import io.github.raghavsatyadev.cashbackpicker.resources.theme_switch_to_light
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction
import io.github.raghavsatyadev.cashbackpicker.surfaces.PasteCheck
import io.github.raghavsatyadev.cashbackpicker.ui.components.CatalogSyncCard
import io.github.raghavsatyadev.appkit.energy.EnergyScaffold
import io.github.raghavsatyadev.appkit.energy.EnergySnackbarHost
import io.github.raghavsatyadev.appkit.energy.PanelGap
import io.github.raghavsatyadev.appkit.energy.StageLight
import io.github.raghavsatyadev.appkit.energy.energyTopBarColors
import io.github.raghavsatyadev.appkit.energy.rememberGlidingHue
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energy
import io.github.raghavsatyadev.cashbackpicker.ui.lookup.LookupBar
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.LocalTabBarInset
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * Focused Hero Home screen answering one question fast: "Which card should I pay with right now?"
 * Merchant/category search + category keys + instant #1 Best Card result. Scanning lives in the floating bar.
 * Full wallet management, history ledger, analytics, and statement import live in their dedicated tabs.
 */
@Composable
fun HomeScreen(
  viewModel: HomeViewModel,
  onQrText: (String) -> Unit,
  onWallet: () -> Unit,
  onHistory: () -> Unit,
  onInsights: () -> Unit,
  onLookup: (Category?) -> Unit,
  onCard: (String) -> Unit = {},
  onSettings: () -> Unit = {},
  showSettingsAction: Boolean = true,
  entry: EntryAction? = null,
  onEntryHandled: () -> Unit = {},
  openReview: Boolean = false,
  onReviewOpened: () -> Unit = {},
) {
  val bridge = LocalPlatformBridge.current
  var scannerDown by rememberSaveable { mutableStateOf(false) }
  var explainScan by rememberSaveable { mutableStateOf(false) }
  var pastingLink by rememberSaveable { mutableStateOf(false) }
  var reviewing by rememberSaveable { mutableStateOf(false) }
  var addingManual by rememberSaveable { mutableStateOf(false) }
  var seeingDiff by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(openReview) {
    if (openReview) {
      reviewing = true
      onReviewOpened()
    }
  }
  val settingsStore = koinInject<SettingsStore>()
  val syncStatus by koinInject<CatalogSync>().status.collectAsStateWithLifecycle()
  val syncTrigger = koinInject<CatalogSyncTrigger>()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val settings by settingsStore.settings.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  LaunchedEffect(Unit) { viewModel.onEvent(HomeEvent.InstalledApps(bridge.installedUpiApps())) }

  LaunchedEffect(Unit) {
    viewModel.effects.collect { effect ->
      when (effect) {
        HomeEffect.SavedNoReward ->
          scope.launch { snackbar.showSnackbar(getString(Res.string.pay_saved_no_reward)) }
      }
    }
  }

  LaunchedEffect(Unit) {
    bridge.events.collect { event ->
      val msg =
        when (event) {
          BridgeEvent.QrNotFound -> Res.string.home_qr_not_found
          BridgeEvent.ScannerNotReady -> Res.string.home_qr_reader_downloading
          BridgeEvent.ScannerUnavailable -> null.also { scannerDown = true }
          else -> null
        }
      msg?.let { snackbar.showSnackbar(getString(it)) }
    }
  }
  val onScan =
    remember(bridge, settingsStore) {
      {
        if (settingsStore.settings.value.scanExplained) bridge.scanWithCamera() else explainScan = true
      }
    }
  val onPaste: () -> Unit =
    remember(bridge, onQrText) {
      {
        val text = PasteCheck.upiText(bridge.clipboardText())
        if (text == null) {
          pastingLink = true
        } else {
          onQrText(text)
        }
        Unit
      }
    }
  HomeEntryEffect(
    entry,
    onScan = onScan,
    onPaste = onPaste,
    onPhoto = bridge::pickQrImage,
    onHandled = onEntryHandled,
  )
  TilePromptEffect()
  HomeContent(
    state = state,
    snackbar = snackbar,
    onWallet = onWallet,
    onHistory = onHistory,
    onInsights = onInsights,
    onReview = { reviewing = true },
    onManual = { addingManual = true },
    onDiff = { seeingDiff = true },
    themeMode = settings.themeMode,
    onThemeMode = { mode -> settingsStore.update { it.copy(themeMode = mode) } },
    onLookup = onLookup,
    onPickImage = bridge::pickQrImage,
    onPasteLink = onPaste,
    onCategory = { viewModel.onEvent(HomeEvent.SelectCategory(it)) },
    onCard = onCard,
    onSettings = onSettings,
    showSettingsAction = showSettingsAction,
    syncStatus = syncStatus,
    onRetrySync = syncTrigger::triggerSyncNow,
    sheetOpen = reviewing || addingManual || pastingLink,
    onCoinLanded = { viewModel.onEvent(HomeEvent.CoinLanded(it)) },
  )
  val diff = state.catalogDiff
  if (seeingDiff && diff != null) {
    CatalogDiffSheet(
      diff,
      onClose = {
        seeingDiff = false
        viewModel.onEvent(HomeEvent.DismissDiff)
      },
    )
  }
  if (reviewing) {
    ReviewSheet(
      pending = state.pending,
      cards = state.cards,
      lastTrainedCleared = state.lastTrainedCleared,
      onConfirm = { id, card -> viewModel.onEvent(HomeEvent.Confirm(id, card)) },
      onDismissTxn = { id, tag -> viewModel.onEvent(HomeEvent.Dismiss(id, tag)) },
      onClose = {
        viewModel.onEvent(HomeEvent.ClearReviewNotice)
        reviewing = false
      },
    )
  }
  if (addingManual) {
    ManualPaymentSheet(
      state.cards,
      onSave = { card, amount, note ->
        viewModel.onEvent(HomeEvent.AddManual(card, amount, note))
        addingManual = false
      },
      onClose = { addingManual = false },
    )
  }
  if (explainScan) {
    ScanExplainSheet(
      onDismiss = { explainScan = false },
      onOpen = {
        explainScan = false
        settingsStore.update { it.copy(scanExplained = true) }
        bridge.scanWithCamera()
      },
    )
  }
  if (pastingLink) {
    PasteLinkSheet(
      onSubmit = { upi ->
        pastingLink = false
        onQrText(upi)
      },
      onDismiss = { pastingLink = false },
    )
  }
  if (scannerDown) {
    ScannerUnavailableSheet(
      onDismiss = { scannerDown = false },
      onPickImage = {
        scannerDown = false
        bridge.pickQrImage()
      },
      onPasteLink = {
        scannerDown = false
        onPaste()
      },
    )
  }
}

@Composable
fun HomeContent(
  state: HomeUiState,
  snackbar: SnackbarHostState,
  onWallet: () -> Unit,
  onHistory: () -> Unit,
  onInsights: () -> Unit = {},
  onReview: () -> Unit = {},
  onManual: () -> Unit = {},
  onDiff: () -> Unit = {},
  themeMode: AppThemeMode = AppThemeMode.DARK,
  onThemeMode: (AppThemeMode) -> Unit = {},
  /** Opens merchant search, already on a kind of spend if given; the bar is hidden when null. */
  onLookup: ((Category?) -> Unit)? = null,
  onPickImage: (() -> Unit)? = null,
  onPasteLink: (() -> Unit)? = null,
  onCategory: (Category) -> Unit = {},
  onCard: (String) -> Unit = {},
  onSettings: () -> Unit = {},
  showSettingsAction: Boolean = true,
  syncStatus: CatalogSyncStatus = CatalogSyncStatus(),
  onRetrySync: () -> Unit = {},
  /** True while a tracking sheet covers the screen: a coin waits for it to close. */
  sheetOpen: Boolean = false,
  onCoinLanded: (Long) -> Unit = {},
) {
  val listState = rememberLazyListState()
  val stageHue = rememberGlidingHue(state.selectedCategory.energy())
  val showQuickActions = onLookup != null || onPickImage != null || onPasteLink != null
  // Prompt, lookup bar + quick actions when shown, and category keys come before the best card.
  val bestCardItem = 2 + (if (onLookup != null) 1 else 0) + (if (showQuickActions) 1 else 0)
  HomeCoinHost(state, sheetOpen, listState, bestCardItem, onCoinLanded) { earnedThisMonth, topPick ->
    EnergyScaffold(
      topBar = {
        TopAppBar(
          colors = energyTopBarColors(),
          title = { Text(stringResource(Res.string.app_name), fontWeight = FontWeight.SemiBold) },
          actions = {
            EnergyThemeToggleButton(
              mode = themeMode,
              onModeChange = onThemeMode,
              toLightLabel = stringResource(Res.string.theme_switch_to_light),
              toDarkLabel = stringResource(Res.string.theme_switch_to_dark),
              modifier = Modifier.padding(end = if (showSettingsAction) 6.dp else 10.dp),
            )
            if (showSettingsAction) {
              val settingsLabel = stringResource(Res.string.settings_open)
              IconTooltip(settingsLabel) {
                EnergyIconButton(onClick = onSettings, modifier = Modifier.padding(end = 8.dp)) {
                  Icon(painterResource(Res.drawable.ic_settings_outline), settingsLabel, Modifier.size(20.dp))
                }
              }
            }
          },
        )
      },
      snackbarHost = { EnergySnackbarHost(snackbar, Modifier.padding(bottom = LocalTabBarInset.current)) },
    ) { padding ->
      StageLight(hue = stageHue, gain = { 0.36f })
      LazyColumn(
        state = listState,
        contentPadding =
          PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = padding.calculateTopPadding() + 4.dp,
            bottom = padding.calculateBottomPadding() + 24.dp + LocalTabBarInset.current,
          ),
        verticalArrangement = Arrangement.spacedBy(PanelGap),
      ) {
        item(key = "prompt") {
          Text(
            text = stringResource(Res.string.home_hero_prompt),
            // Balanced lines: no single word left on the second line.
            style = MaterialTheme.typography.headlineSmall.copy(lineBreak = LineBreak.Heading),
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 8.dp),
          )
        }
        if (onLookup != null) {
          item(key = "lookup") { LookupBar(onClick = { onLookup(null) }) }
        }
        if (showQuickActions) {
          item(key = "quick-actions") {
            HomeQuickActions(
              onPickImage = onPickImage ?: {},
              onPasteLink = onPasteLink ?: {},
            )
          }
        }
        if (state.walletEmpty) {
          item(key = "setup") { SetupCard(onWallet) }
        } else if (state.catalogMissing && state.cards.isEmpty()) {
          item(key = "card-list") { CatalogSyncCard(syncStatus, onRetrySync, Modifier.animateItem()) }
        } else {
          if (state.catalogMissing) {
            item(key = "card-list") { CatalogSyncCard(syncStatus, onRetrySync, Modifier.animateItem()) }
          }
          item(key = "categories") {
            HomeCategoryKeys(selected = state.selectedCategory, onSelect = onCategory, Modifier.padding(vertical = 12.dp))
          }
          item(key = "best-card") {
            HomeBestCardHero(
              category = state.selectedCategory,
              topPick = topPick,
              onCard = onCard,
              onCompareAll = { onLookup?.invoke(state.selectedCategory) ?: onWallet() },
            )
          }
        }
        state.catalogDiff?.let { d ->
          item(key = "catalog-diff") { CatalogBanner(d, onDiff, Modifier.animateItem()) }
        }
        // Reviewing means picking a card, which needs the card list.
        if (state.pending.isNotEmpty() && !state.catalogMissing) {
          item(key = "pending") {
            HomePendingBanner(pendingCount = state.pending.size, onReview = onReview)
          }
        }
        item(key = "compact-strip") {
          HomeCompactStrip(
            earnedThisMonth = earnedThisMonth,
            hasCards = state.cards.isNotEmpty(),
            onInsights = onInsights,
            onManual = onManual,
          )
        }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun HomeLightPreview() {
  PreviewHost(dark = false) {
    HomeContent(
      state = sampleHomeState(),
      snackbar = remember { SnackbarHostState() },
      onWallet = {},
      onHistory = {},
      onLookup = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun HomeDarkPreview() {
  PreviewHost(dark = true) {
    HomeContent(
      state = sampleHomeState(),
      snackbar = remember { SnackbarHostState() },
      onWallet = {},
      onHistory = {},
      onLookup = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun HomeEmptyWalletPreview() {
  PreviewHost(dark = false) {
    HomeContent(
      state = HomeUiState(walletEmpty = true),
      snackbar = remember { SnackbarHostState() },
      onWallet = {},
      onHistory = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun HomeNoCardListPreview() {
  PreviewHost(dark = false) {
    HomeContent(
      state = HomeUiState(walletEmpty = false, catalogMissing = true),
      snackbar = remember { SnackbarHostState() },
      onWallet = {},
      onHistory = {},
      onLookup = {},
      syncStatus = CatalogSyncStatus(CatalogSyncStage.FAILED),
    )
  }
}

fun sampleHomeState(): HomeUiState {
  val catalog = Catalog(version = 1, updatedOn = "2026-12-15", cards = PreviewFixtures.cards, apps = PreviewFixtures.apps)
  val ranking =
    MerchantLookupEngine.rank(
      query = "",
      resolvedMerchant = MerchantSuggestion(null, "", Category.DINING),
      category = Category.DINING,
      amount = null,
      mode = LookupMode.UPI_QR,
      wallet = PreviewFixtures.wallet,
      catalog = catalog,
      payments = emptyList(),
      installed = emptyMap(),
      nowMs = 1_796_303_400_000L,
    )
  return HomeUiState(
    earnedThisMonth = 612.5,
    paymentsThisMonth = 18,
    recent = PreviewFixtures.samplePayments,
    names = PreviewFixtures.sampleNames,
    walletEmpty = false,
    cards =
      persistentListOf(
        CardChoice(
          id = PreviewFixtures.kiwiCard.id,
          name = PreviewFixtures.kiwiCard.name,
          issuer = PreviewFixtures.kiwiCard.issuer,
          network = PreviewFixtures.kiwiCard.network,
          artColor = PreviewFixtures.kiwiCard.artColor,
          last4 = "4821",
        )
      ),
    selectedCategory = Category.DINING,
    topPick = ranking.results.firstOrNull(),
    runnerUpCount = (ranking.results.size - 1).coerceAtLeast(0),
  )
}
