package io.github.raghavsatyadev.cashbackpicker.ui.home

import io.github.raghavsatyadev.cashbackpicker.ui.navigation.LocalTabBarInset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeToggleButton
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.app_name
import io.github.raghavsatyadev.cashbackpicker.resources.home_paste_empty
import io.github.raghavsatyadev.cashbackpicker.resources.home_qr_not_found
import io.github.raghavsatyadev.cashbackpicker.resources.home_recent
import io.github.raghavsatyadev.cashbackpicker.resources.home_see_all
import io.github.raghavsatyadev.cashbackpicker.resources.home_tagline
import io.github.raghavsatyadev.cashbackpicker.resources.theme_switch_to_dark
import io.github.raghavsatyadev.cashbackpicker.resources.theme_switch_to_light
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction
import io.github.raghavsatyadev.cashbackpicker.surfaces.PasteCheck
import io.github.raghavsatyadev.cashbackpicker.ui.components.PaymentRow
import io.github.raghavsatyadev.cashbackpicker.ui.lookup.LookupBar
import io.github.raghavsatyadev.cashbackpicker.ui.components.ScanHero
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.staggerIn
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Start screen: scan (camera, photo or pasted link), this month's rewards, recent payments. */
@Composable
fun HomeScreen(
  viewModel: HomeViewModel,
  onQrText: (String) -> Unit,
  onWallet: () -> Unit,
  onHistory: () -> Unit,
  onInsights: () -> Unit,
  onLookup: () -> Unit,
  entry: EntryAction? = null,
  onEntryHandled: () -> Unit = {},
) {
  val bridge = LocalPlatformBridge.current
  var scannerDown by remember { mutableStateOf(false) }
  var explainScan by remember { mutableStateOf(false) }
  var reviewing by remember { mutableStateOf(false) }
  var addingManual by remember { mutableStateOf(false) }
  var seeingDiff by remember { mutableStateOf(false) }
  val settingsStore = koinInject<SettingsStore>()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val settings by settingsStore.settings.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  LaunchedEffect(Unit) {
    bridge.events.collect { event ->
      val msg =
        when (event) {
          BridgeEvent.QrNotFound -> Res.string.home_qr_not_found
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
    remember(bridge, scope, snackbar, onQrText) {
      {
        val text = PasteCheck.upiText(bridge.clipboardText())
        if (text == null) {
          scope.launch { snackbar.showSnackbar(getString(Res.string.home_paste_empty)) }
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
    onScan = onScan,
    onPickImage = bridge::pickQrImage,
    onPaste = onPaste,
    onWallet = onWallet,
    onHistory = onHistory,
    onInsights = onInsights,
    onReview = { reviewing = true },
    onManual = { addingManual = true },
    onDiff = { seeingDiff = true },
    themeMode = settings.themeMode,
    onThemeMode = { mode -> settingsStore.update { it.copy(themeMode = mode) } },
    onLookup = onLookup,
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
      state.pending,
      state.cards,
      onConfirm = { id, card -> viewModel.onEvent(HomeEvent.Confirm(id, card)) },
      onDismissTxn = { viewModel.onEvent(HomeEvent.Dismiss(it)) },
      onClose = { reviewing = false },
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
  if (scannerDown) {
    ScannerUnavailableSheet(
      onDismiss = { scannerDown = false },
      onPickImage = {
        scannerDown = false
        bridge.pickQrImage()
      },
    )
  }
}

@Composable
fun HomeContent(
  state: HomeUiState,
  snackbar: SnackbarHostState,
  onScan: () -> Unit,
  onPickImage: () -> Unit,
  onPaste: () -> Unit,
  onWallet: () -> Unit,
  onHistory: () -> Unit,
  onInsights: () -> Unit = {},
  onReview: () -> Unit = {},
  onManual: () -> Unit = {},
  onDiff: () -> Unit = {},
  themeMode: AppThemeMode = AppThemeMode.DARK,
  onThemeMode: (AppThemeMode) -> Unit = {},
  /** Opens merchant search; the bar is hidden when null. */
  onLookup: (() -> Unit)? = null,
) {
  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(Res.string.app_name), fontWeight = FontWeight.SemiBold) },
        actions = {
          ExpressiveThemeToggleButton(
            mode = themeMode,
            onModeChange = onThemeMode,
            modifier = Modifier.padding(end = 12.dp),
            toLightLabel = stringResource(Res.string.theme_switch_to_light),
            toDarkLabel = stringResource(Res.string.theme_switch_to_dark),
          )
        },
      )
    },
    snackbarHost = { SnackbarHost(snackbar) },
  ) { padding ->
    LazyColumn(
      contentPadding =
        PaddingValues(
          start = 20.dp,
          end = 20.dp,
          top = padding.calculateTopPadding(),
          bottom = padding.calculateBottomPadding() + 24.dp + LocalTabBarInset.current,
        ),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      if (onLookup != null) item(key = "lookup") { LookupBar(onLookup) }
      item(key = "hero") {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.fillMaxWidth(),
        ) {
          ScanHero(Modifier.size(200.dp), onClick = onScan)
          Text(
            stringResource(Res.string.home_tagline),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }
      state.catalogDiff?.let { d ->
        item(key = "catalog-diff") { CatalogBanner(d, onDiff, Modifier.animateItem()) }
      }
      item(key = "actions") { ScanActions(onScan, onPickImage, onPaste) }
      if (state.walletEmpty) item(key = "setup") { SetupCard(onWallet) }
      item(key = "month") { MonthCard(state, onInsights) }
      if (state.cards.isNotEmpty())
        item(key = "track") { TrackRow(state.pending.size, onReview, onManual) }
      if (state.recent.isNotEmpty()) {
        item(key = "recent-title") {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              stringResource(Res.string.home_recent),
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onHistory, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 48.dp)) {
              Text(stringResource(Res.string.home_see_all))
            }
          }
        }
        itemsIndexed(state.recent, key = { _, p -> p.id }) { i, p ->
          PaymentRow(p, state.names, Modifier.staggerIn(i))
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
      onScan = {},
      onPickImage = {},
      onPaste = {},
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
      onScan = {},
      onPickImage = {},
      onPaste = {},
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
      onScan = {},
      onPickImage = {},
      onPaste = {},
      onWallet = {},
      onHistory = {},
    )
  }
}

fun sampleHomeState() =
  HomeUiState(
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
  )
