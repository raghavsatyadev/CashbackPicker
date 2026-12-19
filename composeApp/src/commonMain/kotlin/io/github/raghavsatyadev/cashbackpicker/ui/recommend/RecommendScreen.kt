package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.foundation.layout.FlowRow
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSync
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStage
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.ui.components.CatalogSyncCard
import io.github.raghavsatyadev.cashbackpicker.ui.components.ThemedLottie
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.GuessReason
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.back
import io.github.raghavsatyadev.cashbackpicker.resources.home_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.ic_arrow_back_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_edit
import io.github.raghavsatyadev.cashbackpicker.resources.home_paste_empty
import io.github.raghavsatyadev.cashbackpicker.resources.pay_saved_no_reward
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_other_options
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_skipped
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_title
import io.github.raghavsatyadev.cashbackpicker.rules.Recommendation
import io.github.raghavsatyadev.cashbackpicker.ui.components.CelebrationOverlay
import io.github.raghavsatyadev.cashbackpicker.ui.components.OptionCard
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.filter.NoMatch
import io.github.raghavsatyadev.cashbackpicker.ui.filter.OptionQuery
import io.github.raghavsatyadev.cashbackpicker.ui.home.CardChoice
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.staggerIn
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.surfaces.PasteCheck
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import io.github.raghavsatyadev.cashbackpicker.upi.PaymentResult
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Wires the ViewModel to the platform: effects out through the bridge, payment results back in. */
@Composable
fun RecommendScreen(
  viewModel: RecommendViewModel,
  onBack: () -> Unit,
  onWallet: () -> Unit,
  onQrText: (String) -> Unit,
  fromImage: Boolean = false,
) {
  val bridge = LocalPlatformBridge.current
  val settingsStore = koinInject<SettingsStore>()
  val syncStatus by koinInject<CatalogSync>().status.collectAsStateWithLifecycle()
  val syncTrigger = koinInject<CatalogSyncTrigger>()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  // Same as Home: the camera explanation shows once there, so a scan from here goes back to Home first.
  fun recover(action: QrRecovery) {
    when (action) {
      QrRecovery.SCAN -> if (settingsStore.settings.value.scanExplained) bridge.scanWithCamera() else onBack()
      QrRecovery.PHOTO -> bridge.pickQrImage()
      QrRecovery.PASTE ->
        PasteCheck.upiText(bridge.clipboardText())?.let(onQrText)
          ?: scope.launch { snackbar.showSnackbar(getString(Res.string.home_paste_empty)) }
    }
  }
  LaunchedEffect(Unit) { viewModel.onEvent(RecommendEvent.InstalledApps(bridge.installedUpiApps())) }
  // Coming back with a newly installed app ranks the options again.
  LifecycleResumeEffect(Unit) {
    viewModel.onEvent(RecommendEvent.InstalledApps(bridge.installedUpiApps()))
    onPauseOrDispose {}
  }
  LaunchedEffect(Unit) {
    viewModel.effects.collect { effect ->
      when (effect) {
        is RecommendEffect.OpenPayment -> bridge.pay(effect.uri, effect.packageName)
        is RecommendEffect.OpenStore -> bridge.openUrl(effect.url)
        is RecommendEffect.OpenApp ->
          if (!bridge.openApp(effect.packageName)) {
            viewModel.onEvent(RecommendEvent.Returned(PaymentResult.CouldNotOpen))
          }
        RecommendEffect.SavedNoReward ->
          scope.launch { snackbar.showSnackbar(getString(Res.string.pay_saved_no_reward)) }
      }
    }
  }
  LaunchedEffect(Unit) {
    bridge.events.collect { event ->
      if (event is BridgeEvent.PaymentReturned) viewModel.onEvent(RecommendEvent.Returned(event.result))
    }
  }
  RecommendContent(
    state = state,
    isDebug = bridge.isDebug,
    onEvent = viewModel::onEvent,
    onBack = onBack,
    onWallet = onWallet,
    onSource = bridge::openUrl,
    onRecover = ::recover,
    snackbar = snackbar,
    fromImage = fromImage,
    syncStatus = syncStatus,
    onRetrySync = syncTrigger::triggerSyncNow,
  )
}

@Composable
fun RecommendContent(
  state: RecommendUiState,
  isDebug: Boolean,
  onEvent: (RecommendEvent) -> Unit,
  onBack: () -> Unit,
  onWallet: () -> Unit,
  onSource: (String) -> Unit,
  onRecover: (QrRecovery) -> Unit = {},
  snackbar: SnackbarHostState = remember { SnackbarHostState() },
  fromImage: Boolean = false,
  payeeOpen: Boolean = false,
  syncStatus: CatalogSyncStatus = CatalogSyncStatus(),
  onRetrySync: () -> Unit = {},
) {
  var showWhy by rememberSaveable { mutableStateOf(false) }
  var showCardSwipe by rememberSaveable { mutableStateOf(false) }
  // Null: closed. True: pay as soon as an app is picked.
  var payAppSheet by rememberSaveable { mutableStateOf<Boolean?>(null) }
  Box(Modifier.fillMaxSize()) {
    Scaffold(
      snackbarHost = { SnackbarHost(snackbar) },
      topBar = {
        TopAppBar(
          title = { Text(stringResource(Res.string.recommend_title)) },
          navigationIcon = {
            val backLabel = stringResource(Res.string.back)
            IconTooltip(backLabel) {
              IconButton(onClick = onBack) {
                Icon(painterResource(Res.drawable.ic_arrow_back_filled), backLabel)
              }
            }
          },
          actions = {
            val walletLabel = stringResource(Res.string.home_wallet)
            IconTooltip(walletLabel) {
              IconButton(onClick = onWallet) {
                Icon(painterResource(Res.drawable.ic_edit), walletLabel)
              }
            }
          },
        )
      },
      bottomBar = {
        state.pending?.let {
          PaymentPanel(
            pending = it,
            isDebug = isDebug,
            onEvent = onEvent,
            modifier = Modifier.navigationBarsPadding().padding(16.dp),
          )
        }
      },
    ) { padding ->
      val qr = state.qr
      val rec = state.recommendation
      when {
        state.problem != null -> InvalidQrContent(state.problem, onRecover, Modifier.padding(padding))
        qr == null || rec == null ->
          Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            ThemedLottie(LottieFiles.THINKING, Modifier.size(160.dp))
          }
        else ->
          LazyColumn(
            contentPadding =
              PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
              ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            item(key = "payee") {
              PayeeHeader(
                qr,
                rec.guess,
                rec.category,
                categoryFromUser = state.categoryFromUser,
                refusesCredit = rec.shopRefusesCredit,
                extras = state.spendExtras(),
                onKind = { kind, noCredit -> onEvent(RecommendEvent.SetKind(kind, noCredit)) },
                startOpen = payeeOpen,
              ) {
                SpendDetails(state, onEvent)
              }
            }
            item(key = "amount") {
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AmountField(
                  state.amountText,
                  state.amountFixed,
                  onChange = { onEvent(RecommendEvent.AmountChanged(it)) },
                )
                if (!state.amountFixed) {
                  AmountPresetRow(state.amount, onPick = { onEvent(RecommendEvent.Preset(it)) })
                }
              }
            }
            rec.options.firstOrNull()?.let { best ->
              item(key = best.key) {
                val place = AppMotion.spatial<IntOffset>()
                OptionCard(
                  option = best,
                  hero = true,
                  onPay = { onEvent(RecommendEvent.Pay(best)) },
                  onSource = onSource,
                  // Placement animates when a preset or category pick changes the winner.
                  modifier = Modifier.animateItem(placementSpec = place).staggerIn(0),
                )
              }
            }
            if (state.plainPay.needed) {
              item(key = "plain-pay") {
                PlainPayCard(
                  state.plainPay,
                  hasAmount = state.amount != null,
                  onPay = {
                    // First time, with apps to choose from: pick one, then pay in it.
                    if (state.plainPay.app == null && state.plainPay.apps.isNotEmpty()) payAppSheet = true
                    else onEvent(RecommendEvent.PayPlain)
                  },
                  onChange = { payAppSheet = false },
                  modifier = Modifier.animateItem(),
                  reason = rec.noRewardReason(state.catalogMissing),
                  secondary = rec.options.isNotEmpty(),
                )
              }
            }
            if (state.catalogMissing) {
              // Below the pay button: the payment itself doesn't wait for the download.
              item(key = "card-list") { CatalogSyncCard(syncStatus, onRetrySync, Modifier.animateItem()) }
            }
            state.ask?.let { ask ->
              item(key = "ask-category") {
                CategoryAskCard(
                  ask,
                  onPick = { onEvent(RecommendEvent.PickCategory(it)) },
                  onDismiss = { onEvent(RecommendEvent.DismissAsk) },
                  modifier = Modifier.animateItem(),
                )
              }
            }
            item(key = "notes-actions") {
              // One item: with no notes it adds no empty gap.
              Column(Modifier.animateItem()) {
                RecommendNotes(state, fromImage)
                FlowRow {
                  // Without the card list every wallet looks empty, so don't ask for cards.
                  if (state.walletCards.isNotEmpty()) CardSwipeQuickAction(onClick = { showCardSwipe = true })
                  else if (!state.catalogMissing) OpenWalletButton(onWallet)
                  if (state.whyNot.isNotEmpty()) WhyNotButton(onClick = { showWhy = true })
                }
              }
            }
            val others = rec.options.drop(1)
            if (others.isNotEmpty()) {
              item(key = "others-header") {
                Text(
                  stringResource(Res.string.recommend_other_options),
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                )
              }
            }
            if (others.size > 2) {
              item(key = "filters") {
                OptionFilters(state.query, others, { onEvent(RecommendEvent.Query(it)) })
              }
            }
            val shown = state.query.apply(others)
            if (others.isNotEmpty() && shown.isEmpty()) {
              item(key = "no-match") { NoMatch(onReset = { onEvent(RecommendEvent.Query(OptionQuery())) }) }
            }
            itemsIndexed(cardGroups(shown), key = { _, g -> g.key }) { i, group ->
              val place = AppMotion.spatial<IntOffset>()
              CardGroupCard(
                group = group,
                onPay = { onEvent(RecommendEvent.Pay(it)) },
                onSource = onSource,
                modifier = Modifier.animateItem(placementSpec = place).staggerIn(i + 1),
              )
            }
            missingWays(state.query.apply(rec.notInstalled), { onEvent(RecommendEvent.Pay(it)) }, onSource)
            rec.skipped.forEach { skip ->
              item(key = "skip-${skip.cardName}") {
                Note(stringResource(Res.string.recommend_skipped, skip.cardName, stringResource(skip.category.label())))
              }
            }
          }
      }
    }
    if (showWhy) WhyNotSheet(state.whyNot, onDismiss = { showWhy = false })
    payAppSheet?.let { payNow ->
      PayAppSheet(
        state.plainPay,
        onPick = {
          payAppSheet = null
          onEvent(RecommendEvent.PickPayApp(it, payNow))
        },
        onDismiss = { payAppSheet = null },
      )
    }
    val qr = state.qr
    if (showCardSwipe && qr != null && state.walletCards.isNotEmpty()) {
      CardSwipeLogSheet(
        payeeLabel = qr.payeeName ?: qr.payeeVpa,
        category = state.recommendation?.category,
        cards = state.walletCards,
        defaultCardId = state.defaultSwipeCardId,
        initialAmountText = state.amountText,
        amountFixed = state.amountFixed,
        onLog = { cardId, amt ->
          showCardSwipe = false
          onEvent(RecommendEvent.LogCardSwipe(cardId, amt))
        },
        onClose = { showCardSwipe = false },
      )
    }
    state.celebration?.let {
      CelebrationOverlay(it.earned, it.via, onDismiss = { onEvent(RecommendEvent.DismissCelebration) })
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun RecommendLightPreview() {
  PreviewHost(dark = false) {
    RecommendContent(
      state = sampleRecommendState(),
      isDebug = true,
      onEvent = {},
      onBack = {},
      onWallet = {},
      onSource = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun RecommendDarkPreview() {
  PreviewHost(dark = true) {
    RecommendContent(
      state = sampleRecommendState(),
      isDebug = true,
      onEvent = {},
      onBack = {},
      onWallet = {},
      onSource = {},
    )
  }
}

fun sampleRecommendState() =
  RecommendUiState(
    qr = PreviewFixtures.sampleQr,
    amountText = "1250",
    recommendation = PreviewFixtures.sampleRecommendation.copy(notInstalled = sampleMissingWays()),
    walletCards =
      PreviewFixtures.cards
        .map { CardChoice(it.id, it.name, it.issuer, it.network, it.artColor, last4 = "4821") }
        .toImmutableList(),
    defaultSwipeCardId = PreviewFixtures.cards.firstOrNull()?.id,
  )

/** A shop QR with no amount: the first thing seen after most scans. */
fun sampleScannedState(): RecommendUiState {
  val rec = PreviewFixtures.sampleRecommendation
  return sampleRecommendState()
    .copy(
      qr = PreviewFixtures.sampleQr.copy(amount = null),
      amountText = "",
      recommendation =
        rec.copy(
          options = rec.options.map { it.copy(rewardRupees = null) }.toImmutableList(),
        ),
    )
}

@Preview(showBackground = true)
@Composable
private fun RecommendScannedPreview() {
  PreviewHost(dark = true) {
    RecommendContent(sampleScannedState(), isDebug = false, onEvent = {}, onBack = {}, onWallet = {}, onSource = {})
  }
}

/** A person, with nothing in the wallet that earns: the pay button must still be there. */
fun samplePersonState() =
  RecommendUiState(
    qr = PreviewFixtures.sampleQr,
    amountText = "500",
    recommendation =
      Recommendation(
        PayeeGuess(PayeeKind.PERSON, Confidence.SURE, GuessReason.USER_SAID),
        category = null,
        creditNotAllowed = true,
      ),
    walletCards = sampleRecommendState().walletCards,
    plainPay = samplePlainPay(),
  )

@Preview(showBackground = true)
@Composable
private fun RecommendPersonPreview() {
  PreviewHost(dark = false) {
    RecommendContent(samplePersonState(), isDebug = false, onEvent = {}, onBack = {}, onWallet = {}, onSource = {})
  }
}

/** The card list was never downloaded: say so, offer a retry, and still let the payment go through. */
fun sampleNoCardListState() =
  RecommendUiState(
    qr = PreviewFixtures.sampleQr,
    amountText = "500",
    recommendation = PreviewFixtures.sampleRecommendation.copy(options = persistentListOf()),
    catalogMissing = true,
    plainPay = samplePlainPay(),
  )

@Preview(showBackground = true)
@Composable
private fun RecommendNoCardListPreview() {
  PreviewHost(dark = false) {
    RecommendContent(
      sampleNoCardListState(),
      isDebug = false,
      onEvent = {},
      onBack = {},
      onWallet = {},
      onSource = {},
      syncStatus = CatalogSyncStatus(CatalogSyncStage.FAILED),
    )
  }
}
