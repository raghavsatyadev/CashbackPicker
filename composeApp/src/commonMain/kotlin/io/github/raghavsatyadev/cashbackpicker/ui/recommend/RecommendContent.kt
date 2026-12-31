package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.components.LocalHapticsOn
import io.github.raghavsatyadev.appkit.motion.FlyToTargetHost
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStage
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.back
import io.github.raghavsatyadev.cashbackpicker.resources.home_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.ic_arrow_back_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_edit
import io.github.raghavsatyadev.cashbackpicker.resources.ic_help_outline
import io.github.raghavsatyadev.cashbackpicker.resources.ic_payments_filled
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_open_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_other_options
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_skipped
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_swipe_action
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_title
import io.github.raghavsatyadev.cashbackpicker.resources.why_open
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.ui.components.CatalogSyncCard
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.OptionCard
import io.github.raghavsatyadev.cashbackpicker.ui.components.ThemedLottie
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.appkit.energy.EnergyDivider
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyRow
import io.github.raghavsatyadev.appkit.energy.EnergyScaffold
import io.github.raghavsatyadev.appkit.energy.EnergySectionHeader
import io.github.raghavsatyadev.appkit.energy.EnergySnackbarHost
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue
import io.github.raghavsatyadev.appkit.energy.StageLight
import io.github.raghavsatyadev.appkit.energy.energyTopBarColors
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.cashbackpicker.ui.filter.NoMatch
import io.github.raghavsatyadev.cashbackpicker.ui.filter.OptionQuery
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.staggerIn
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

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
  payeeOpen: Boolean = false,
  syncStatus: CatalogSyncStatus = CatalogSyncStatus(),
  onRetrySync: () -> Unit = {},
  onCard: ((String) -> Unit)? = null,
) {
  val paySource = rememberPaySource()
  val listState = rememberLazyListState()
  val floorInset = with(LocalDensity.current) { 96.dp.toPx() }
  val flight = state.coinFlight
  LaunchedEffect(state.pending, flight) {
    if (state.pending == null && flight == null) {
      paySource.clear()
    }
  }
  // What the user can change about the ranking: an edit ends the hold on the old one.
  val inputs =
    listOf(
      state.amountText,
      state.recommendation?.category,
      state.channel,
      state.selectedContextId,
      state.query,
    )
  val shownRec = heldRecommendation(state.recommendation, flight, inputs)
  val plan = shownRec?.let { RankedOptions.of(it, state.query, flight) }
  var showWhy by rememberSaveable { mutableStateOf(false) }
  var showCardSwipe by rememberSaveable { mutableStateOf(false) }
  // Null: closed. Empty: only change the app. Else the key of the option to pay once an app is picked.
  var payAppSheet by rememberSaveable { mutableStateOf<String?>(null) }
  // A code to scan again needs an app to scan it in, so a way that works in any app asks which.
  fun pay(option: PayOption) {
    if (option.needsApp && state.plainPay.apps.isNotEmpty()) payAppSheet = option.key
    else onEvent(RecommendEvent.Pay(option))
  }
  val stageHue =
    if (shownRec?.guess?.kind == PayeeKind.PERSON) EnergyHue.Violet else LocalAppEnergyHue.current
  FlyToTargetHost(
    modifier = Modifier.fillMaxSize().onGloballyPositioned { paySource.host = it.boundsInRoot() },
    state = paySource.state,
    hapticsEnabled = LocalHapticsOn.current,
  ) {
    Box(Modifier.fillMaxSize()) {
      EnergyScaffold(
        snackbarHost = { EnergySnackbarHost(snackbar) },
        topBar = {
          TopAppBar(
            colors = energyTopBarColors(),
            title = { Text(stringResource(Res.string.recommend_title)) },
            navigationIcon = {
              val backLabel = stringResource(Res.string.back)
              IconTooltip(backLabel) {
                EnergyIconButton(onClick = onBack) {
                  Icon(painterResource(Res.drawable.ic_arrow_back_filled), backLabel)
                }
              }
            },
            actions = {
              val walletLabel = stringResource(Res.string.home_wallet)
              IconTooltip(walletLabel) {
                EnergyIconButton(onClick = onWallet) {
                  Icon(painterResource(Res.drawable.ic_edit), walletLabel)
                }
              }
            },
          )
        },
        bottomBar = {
          state.pending?.let { pending ->
            PaymentPanel(
              pending = pending,
              amount = state.amount,
              canCopyAmount = state.canCopyAmount,
              reusePhoto = state.reusePhoto,
              onChooseApp = { payAppSheet = pending.option.key }.takeIf { state.plainPay.apps.isNotEmpty() },
              isDebug = isDebug,
              onEvent = { event ->
                paySource.remember(event)
                onEvent(event)
              },
              modifier = Modifier.navigationBarsPadding().padding(16.dp),
            )
          }
        },
      ) { padding ->
        StageLight(hue = { stageHue }, gain = { 0.34f })
        val qr = state.qr
        val rec = shownRec
        when {
          state.problem != null -> InvalidQrContent(state.problem, onRecover, Modifier.padding(padding))
          qr == null || rec == null ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
              ThemedLottie(LottieFiles.THINKING, Modifier.size(160.dp))
            }
          else -> {
            val (best, others, shown, groups, flightGroup) = plan ?: return@EnergyScaffold
            LazyColumn(
              state = listState,
              contentPadding =
                PaddingValues(
                  start = 16.dp,
                  end = 16.dp,
                  top = padding.calculateTopPadding() + 4.dp,
                  bottom = padding.calculateBottomPadding() + 20.dp,
                ),
              verticalArrangement = Arrangement.spacedBy(8.dp),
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
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                  AmountField(
                    state.amountText,
                    state.amountFixed,
                    onChange = { onEvent(RecommendEvent.AmountChanged(it)) },
                  )
                  if (!state.amountFixed) {
                    AmountPresetRow(state.amount, onPick = { onEvent(RecommendEvent.Preset(it)) })
                  }
                  if (state.canCopyAmount) CopyAmountButton(state.amount) { onEvent(RecommendEvent.Copy(CopyItem.AMOUNT)) }
                }
              }
              best?.let { best ->
                item(key = best.key) {
                  val place = AppMotion.spatial<IntOffset>()
                  OptionCard(
                    option = best,
                    hero = true,
                    onPay = { pay(best) },
                    onSource = onSource,
                    // Placement animates when a preset or category pick changes the winner.
                    modifier = Modifier.animateItem(placementSpec = place).staggerIn(0),
                    onCard = onCard,
                    shareCardBounds = true,
                    reusePhoto = state.reusePhoto,
                    meter = state.pickMeter(best.cardId, best.meterKey),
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
                      if (state.plainPay.app == null && state.plainPay.apps.isNotEmpty()) payAppSheet = PLAIN_KEY
                      else onEvent(RecommendEvent.PayPlain)
                    },
                    onChange = { payAppSheet = "" },
                    modifier = Modifier.animateItem(),
                    reason = rec.noRewardReason(state.catalogMissing),
                    secondary = rec.options.isNotEmpty(),
                    origin = state.origin,
                    reusePhoto = state.reusePhoto,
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
                val hasSwipe = state.walletCards.isNotEmpty()
                val hasOpenWallet = !hasSwipe && !state.catalogMissing
                val hasWhy = state.whyNot.isNotEmpty()
                val actionTint = if (isDarkEnergy) LocalAppEnergyHue.current.darkInk else LocalAppEnergyHue.current.ink
                Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  RecommendNotes(state)
                  if (hasSwipe || hasOpenWallet || hasWhy) {
                    GlassPanel(
                      shape = MaterialTheme.shapes.extraLarge,
                      modifier = Modifier.padding(top = 4.dp),
                    ) {
                      Column {
                        if (hasSwipe) {
                          EnergyRow(
                            title = stringResource(Res.string.recommend_swipe_action),
                            leading = {
                              Icon(
                                painterResource(Res.drawable.ic_payments_filled),
                                contentDescription = null,
                                tint = actionTint,
                                modifier = Modifier.size(20.dp),
                              )
                            },
                            onClick = { showCardSwipe = true },
                          )
                        } else if (hasOpenWallet) {
                          EnergyRow(
                            title = stringResource(Res.string.recommend_open_wallet),
                            leading = {
                              Icon(
                                painterResource(Res.drawable.ic_edit),
                                contentDescription = null,
                                tint = actionTint,
                                modifier = Modifier.size(20.dp),
                              )
                            },
                            onClick = onWallet,
                          )
                        }
                        if ((hasSwipe || hasOpenWallet) && hasWhy) {
                          EnergyDivider(Modifier.padding(horizontal = 16.dp))
                        }
                        if (hasWhy) {
                          EnergyRow(
                            title = stringResource(Res.string.why_open),
                            leading = {
                              Icon(
                                painterResource(Res.drawable.ic_help_outline),
                                contentDescription = null,
                                tint = actionTint,
                                modifier = Modifier.size(20.dp),
                              )
                            },
                            onClick = { showWhy = true },
                          )
                        }
                      }
                    }
                  }
                }
              }
              if (others.isNotEmpty()) {
                item(key = "others-header") {
                  EnergySectionHeader(
                    title = stringResource(Res.string.recommend_other_options),
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                  )
                }
              }
              if (others.size > 2) {
                item(key = "filters") {
                  OptionFilters(state.query, others, { onEvent(RecommendEvent.Query(it)) })
                }
              }
              if (others.isNotEmpty() && shown.isEmpty()) {
                item(key = "no-match") { NoMatch(onReset = { onEvent(RecommendEvent.Query(OptionQuery())) }) }
              }
              itemsIndexed(groups, key = { _, g -> g.key }) { i, group ->
                val place = AppMotion.spatial<IntOffset>()
                CardGroupCard(
                  group = group,
                  onPay = ::pay,
                  onSource = onSource,
                  modifier = Modifier.animateItem(placementSpec = place).staggerIn(i + 1),
                  onCard = onCard,
                  // The best pick already carries its card's shared bounds.
                  shareCardBounds = group.first.cardId != best?.cardId,
                  meter =
                    if (i == flightGroup) state.pickMeter(group.first.cardId, flight?.targetKey.orEmpty())
                    else null,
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
      }
      if (state.problem == null && plan != null) {
        RecommendFlightLayer(state, plan, paySource, listState, floorInset, onEvent)
      }
      if (showWhy) WhyNotSheet(state.whyNot, onDismiss = { showWhy = false })
      payAppSheet?.let { key ->
        PayAppSheet(
          state.plainPay,
          onPick = {
            payAppSheet = null
            val option =
              state.pending?.option?.takeIf { o -> o.key == key }
                ?: state.recommendation?.options?.firstOrNull { o -> o.key == key }
            onEvent(RecommendEvent.PickPayApp(it, payNow = key.isNotEmpty(), option = option))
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
            val event = RecommendEvent.LogCardSwipe(cardId, amt)
            paySource.remember(event)
            onEvent(event)
          },
          onClose = { showCardSwipe = false },
        )
      }
    }
  }
}

/** A scan that works in any UPI app, with none picked yet. */
private val PayOption.needsApp: Boolean
  get() = mode == PayMode.SCAN && appPackage == null && OptionWarning.NOT_INSTALLED !in warnings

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
      onCard = {},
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
      onCard = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun RecommendScannedPreview() {
  PreviewHost(dark = true) {
    RecommendContent(sampleScannedState(), isDebug = false, onEvent = {}, onBack = {}, onWallet = {}, onSource = {}, onCard = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun RecommendPersonPreview() {
  PreviewHost(dark = false) {
    RecommendContent(samplePersonState(), isDebug = false, onEvent = {}, onBack = {}, onWallet = {}, onSource = {}, onCard = {})
  }
}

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
      onCard = {},
    )
  }
}
