package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.scan_explain_body
import io.github.raghavsatyadev.cashbackpicker.resources.scan_explain_ok
import io.github.raghavsatyadev.cashbackpicker.resources.scan_explain_title
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import org.koin.compose.koinInject
import io.github.raghavsatyadev.cashbackpicker.resources.app_name
import io.github.raghavsatyadev.cashbackpicker.resources.home_month_empty
import io.github.raghavsatyadev.cashbackpicker.resources.home_month_payments
import io.github.raghavsatyadev.cashbackpicker.resources.home_month_title
import io.github.raghavsatyadev.cashbackpicker.resources.home_paste
import io.github.raghavsatyadev.cashbackpicker.resources.home_paste_empty
import io.github.raghavsatyadev.cashbackpicker.resources.home_pick_image
import io.github.raghavsatyadev.cashbackpicker.resources.home_qr_not_found
import io.github.raghavsatyadev.cashbackpicker.resources.home_recent
import io.github.raghavsatyadev.cashbackpicker.resources.home_see_all
import io.github.raghavsatyadev.cashbackpicker.resources.home_scan
import io.github.raghavsatyadev.cashbackpicker.resources.home_scanner_unavailable
import io.github.raghavsatyadev.cashbackpicker.resources.home_setup_action
import io.github.raghavsatyadev.cashbackpicker.resources.home_setup_hint
import io.github.raghavsatyadev.cashbackpicker.resources.home_tagline
import io.github.raghavsatyadev.cashbackpicker.resources.home_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.ic_edit
import io.github.raghavsatyadev.cashbackpicker.resources.ic_link_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_qr_code_scanner_filled
import io.github.raghavsatyadev.cashbackpicker.resources.rounded_image_24
import io.github.raghavsatyadev.cashbackpicker.ui.components.ScanHero
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.spokenAs
import io.github.raghavsatyadev.cashbackpicker.ui.components.rememberRupeeSpeech
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.animateCountUp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.staggerIn
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.raghavsatyadev.cashbackpicker.resources.ic_settings_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_trending_up
import io.github.raghavsatyadev.cashbackpicker.resources.insights_open
import io.github.raghavsatyadev.cashbackpicker.resources.scanner_unavailable_body
import io.github.raghavsatyadev.cashbackpicker.resources.scanner_unavailable_title
import io.github.raghavsatyadev.cashbackpicker.resources.settings_open
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction
import io.github.raghavsatyadev.cashbackpicker.surfaces.PasteCheck
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Start screen: scan (camera, photo or pasted link), this month's rewards, recent payments. */
@Composable
fun HomeScreen(
  viewModel: HomeViewModel,
  onQrText: (String) -> Unit,
  onWallet: () -> Unit,
  onHistory: () -> Unit,
  onInsights: () -> Unit,
  onSettings: () -> Unit,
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
  val onScan = { if (settingsStore.settings.value.scanExplained) bridge.scanWithCamera() else explainScan = true }
  val onPaste = {
    val text = PasteCheck.upiText(bridge.clipboardText())
    if (text == null) {
      scope.launch { snackbar.showSnackbar(getString(Res.string.home_paste_empty)) }
    } else {
      onQrText(text)
    }
  }
  HomeEntryEffect(entry, onScan = onScan, onPaste = { onPaste() }, onPhoto = bridge::pickQrImage, onHandled = onEntryHandled)
  TilePromptEffect()
  HomeContent(
    state = state,
    snackbar = snackbar,
    onScan = onScan,
    onPickImage = bridge::pickQrImage,
    onPaste = { onPaste() },
    onWallet = onWallet,
    onHistory = onHistory,
    onInsights = onInsights,
    onSettings = onSettings,
    onReview = { reviewing = true },
    onManual = { addingManual = true },
    onDiff = { seeingDiff = true },
  )
  val diff = state.catalogDiff
  if (seeingDiff && diff != null) {
    CatalogDiffSheet(diff, onClose = {
      seeingDiff = false
      viewModel.onEvent(HomeEvent.DismissDiff)
    })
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
  onSettings: () -> Unit = {},
  onReview: () -> Unit = {},
  onManual: () -> Unit = {},
  onDiff: () -> Unit = {},
) {
  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(Res.string.app_name), fontWeight = FontWeight.SemiBold) },
        actions = {
          IconButton(onClick = onInsights) {
            Icon(painterResource(Res.drawable.ic_trending_up), stringResource(Res.string.insights_open))
          }
          IconButton(onClick = onWallet) {
            Icon(painterResource(Res.drawable.ic_edit), stringResource(Res.string.home_wallet))
          }
          IconButton(onClick = onSettings) {
            Icon(painterResource(Res.drawable.ic_settings_filled), stringResource(Res.string.settings_open))
          }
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
          bottom = padding.calculateBottomPadding() + 24.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item(key = "hero") {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
          ScanHero(Modifier.size(200.dp))
          Text(
            stringResource(Res.string.home_tagline),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }
      state.catalogDiff?.let { d -> item(key = "catalog-diff") { CatalogBanner(d, onDiff, Modifier.animateItem()) } }
      item(key = "actions") { ScanActions(onScan, onPickImage, onPaste) }
      if (state.walletEmpty) item(key = "setup") { SetupCard(onWallet) }
      item(key = "month") { MonthCard(state, onInsights) }
      if (state.cards.isNotEmpty()) item(key = "track") { TrackRow(state.pending.size, onReview, onManual) }
      if (state.recent.isNotEmpty()) {
        item(key = "recent-title") {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              stringResource(Res.string.home_recent),
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onHistory, shapes = ButtonDefaults.shapes()) {
              Text(stringResource(Res.string.home_see_all))
            }
          }
        }
        itemsIndexed(state.recent, key = { _, p -> p.id }) { i, p -> RecentRow(p, Modifier.staggerIn(i)) }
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

private fun sampleHomeState() =
  HomeUiState(
    earnedThisMonth = 612.5,
    paymentsThisMonth = 18,
    recent = PreviewFixtures.samplePayments,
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

@Composable
private fun ScanActions(onScan: () -> Unit, onPickImage: () -> Unit, onPaste: () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Button(
      onClick = onScan,
      shapes = ButtonDefaults.shapes(),
      modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
      contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
    ) {
      Icon(
        painterResource(Res.drawable.ic_qr_code_scanner_filled),
        contentDescription = null,
        modifier = Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)),
      )
      Text(
        stringResource(Res.string.home_scan),
        style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
        modifier = Modifier.padding(start = 10.dp),
      )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FilledTonalButton(onClick = onPickImage, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f)) {
        Icon(painterResource(Res.drawable.rounded_image_24), contentDescription = null, Modifier.size(18.dp))
        Text(stringResource(Res.string.home_pick_image), Modifier.padding(start = 8.dp))
      }
      FilledTonalButton(onClick = onPaste, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f)) {
        Icon(painterResource(Res.drawable.ic_link_filled), contentDescription = null, Modifier.size(18.dp))
        Text(stringResource(Res.string.home_paste), Modifier.padding(start = 8.dp))
      }
    }
  }
}

@Composable
private fun SetupCard(onWallet: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.tertiaryContainer,
    shape = MaterialTheme.shapes.extraLarge,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
      Text(
        stringResource(Res.string.home_setup_hint),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.weight(1f),
      )
      OutlinedButton(onClick = onWallet, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.home_setup_action))
      }
    }
  }
}

@Composable
private fun MonthCard(state: HomeUiState, onClick: () -> Unit) {
  val counted by animateCountUp(state.earnedThisMonth)
  val speech = rememberRupeeSpeech()
  Surface(
    color = MaterialTheme.colorScheme.primaryContainer,
    shape = MaterialTheme.shapes.extraLarge,
    modifier = Modifier.fillMaxWidth(),
    onClick = onClick,
  ) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(stringResource(Res.string.home_month_title), style = MaterialTheme.typography.titleSmall)
      Text(
        formatRupees(counted.toDouble()),
        Modifier.spokenAs(speech.speak(state.earnedThisMonth)),
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Bold,
      )
      Text(
        if (state.paymentsThisMonth == 0) stringResource(Res.string.home_month_empty)
        else pluralStringResource(Res.plurals.home_month_payments, state.paymentsThisMonth, state.paymentsThisMonth.toString()),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
}

@Composable
private fun RecentRow(p: LoggedPayment, modifier: Modifier) {
  val speech = rememberRupeeSpeech()
  ListItem(
    modifier = modifier,
    headlineContent = { Text(p.payeeName ?: p.payeeVpa, maxLines = 1) },
    supportingContent = { Text(formatRupees(p.amount), Modifier.spokenAs(speech.speak(p.amount))) },
    trailingContent = {
      Text(
        "+" + formatRupees(p.earned),
        Modifier.spokenAs("+" + speech.speak(p.earned)),
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
      )
    },
    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
  )
}

@Composable
private fun ScannerUnavailableSheet(onDismiss: () -> Unit, onPickImage: () -> Unit) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    EmptyState(
      lottie = LottieFiles.SCANNER_UNAVAILABLE,
      title = stringResource(Res.string.scanner_unavailable_title),
      body = stringResource(Res.string.scanner_unavailable_body),
      action = stringResource(Res.string.home_pick_image),
      onAction = onPickImage,
      modifier = Modifier.padding(bottom = 24.dp),
    )
  }
}

/** Shown once before the first scan: the camera runs in Play services and we only get the text. */
@Composable
private fun ScanExplainSheet(onDismiss: () -> Unit, onOpen: () -> Unit) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    EmptyState(
      lottie = LottieFiles.ONBOARD_SCAN,
      title = stringResource(Res.string.scan_explain_title),
      body = stringResource(Res.string.scan_explain_body),
      action = stringResource(Res.string.scan_explain_ok),
      onAction = onOpen,
      modifier = Modifier.padding(bottom = 24.dp),
    )
  }
}
