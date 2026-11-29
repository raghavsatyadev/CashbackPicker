package io.github.raghavsatyadev.cashbackpicker.ui.recommend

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.back
import io.github.raghavsatyadev.cashbackpicker.resources.home_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.ic_arrow_back_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_edit
import io.github.raghavsatyadev.cashbackpicker.resources.ic_error_outline_filled
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_missing_payee
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_no_options
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_not_upi
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_open_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_other_options
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_person_note
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_skipped
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_title
import io.github.raghavsatyadev.cashbackpicker.ui.components.CelebrationOverlay
import io.github.raghavsatyadev.cashbackpicker.ui.components.OptionCard
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.filter.NoMatch
import io.github.raghavsatyadev.cashbackpicker.ui.filter.OptionQuery
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.staggerIn
import io.github.raghavsatyadev.cashbackpicker.rules.CapAdvisor
import io.github.raghavsatyadev.cashbackpicker.upi.PaymentResult
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Wires the ViewModel to the platform: effects out through the bridge, payment results back in. */
@Composable
fun RecommendScreen(viewModel: RecommendViewModel, onBack: () -> Unit, onWallet: () -> Unit) {
  val bridge = LocalPlatformBridge.current
  val state by viewModel.state.collectAsStateWithLifecycle()
  LaunchedEffect(Unit) { viewModel.onEvent(RecommendEvent.InstalledApps(bridge.installedUpiApps())) }
  LaunchedEffect(Unit) {
    viewModel.effects.collect { effect ->
      when (effect) {
        is RecommendEffect.OpenPayment -> bridge.pay(effect.uri, effect.packageName)
        is RecommendEffect.OpenApp ->
          if (!bridge.openApp(effect.packageName)) {
            viewModel.onEvent(RecommendEvent.Returned(PaymentResult.CouldNotOpen))
          }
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
) {
  var showWhy by rememberSaveable { mutableStateOf(false) }
  Box(Modifier.fillMaxSize()) {
    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text(stringResource(Res.string.recommend_title)) },
          navigationIcon = {
            IconButton(onClick = onBack) {
              Icon(painterResource(Res.drawable.ic_arrow_back_filled), stringResource(Res.string.back))
            }
          },
          actions = {
            IconButton(onClick = onWallet) {
              Icon(painterResource(Res.drawable.ic_edit), stringResource(Res.string.home_wallet))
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
        state.problem != null -> ProblemState(state.problem, Modifier.padding(padding))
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
                onKind = { onEvent(RecommendEvent.SetKind(it)) },
              )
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
            item(key = "amount") {
              AmountField(
                state.amountText,
                state.amountFixed,
                onChange = { onEvent(RecommendEvent.AmountChanged(it)) },
              )
            }
            if (!state.amountFixed) {
              item(key = "presets") { AmountPresetRow(state.amount, onPick = { onEvent(RecommendEvent.Preset(it)) }) }
            }
            if (rec.creditNotAllowed) item(key = "person") { Note(stringResource(Res.string.recommend_person_note)) }
            if (rec.options.isEmpty()) {
              item(key = "empty") { EmptyOptions(onWallet) }
            }
            CapAdvisor.advise(rec, state.amount)?.let { advice ->
              item(key = "cap-advice") { CapAdviceLine(advice, Modifier.animateItem()) }
            }
            state.lastTime?.let { last ->
              item(key = "last-time") { LastTimeLine(last, Modifier.animateItem()) }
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
              item(key = "filters") { OptionFilters(state.query, { onEvent(RecommendEvent.Query(it)) }) }
            }
            val shown = state.query.apply(others)
            if (others.isNotEmpty() && shown.isEmpty()) {
              item(key = "no-match") { NoMatch(onReset = { onEvent(RecommendEvent.Query(OptionQuery())) }) }
            }
            itemsIndexed(shown, key = { _, o -> o.key }) { i, option ->
              val place = AppMotion.spatial<IntOffset>()
              OptionCard(
                option = option,
                hero = false,
                onPay = { onEvent(RecommendEvent.Pay(option)) },
                onSource = onSource,
                modifier = Modifier.animateItem(placementSpec = place).staggerIn(i + 1),
              )
            }
            if (state.whyNot.isNotEmpty()) {
              item(key = "why-not") { WhyNotButton(onClick = { showWhy = true }) }
            }
            rec.skipped.forEach { skip ->
              item(key = "skip-${skip.cardName}") {
                Note(stringResource(Res.string.recommend_skipped, skip.cardName, stringResource(skip.category.label())))
              }
            }
          }
      }
    }
    if (showWhy) WhyNotSheet(state.whyNot, onDismiss = { showWhy = false })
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

@Preview(showBackground = true)
@Composable
private fun RecommendInvalidQrPreview() {
  PreviewHost(dark = false) {
    RecommendContent(
      state = RecommendUiState(problem = ParseProblem.NOT_UPI),
      isDebug = false,
      onEvent = {},
      onBack = {},
      onWallet = {},
      onSource = {},
    )
  }
}

private fun sampleRecommendState() =
  RecommendUiState(
    qr = PreviewFixtures.sampleQr,
    amountText = "1250",
    recommendation = PreviewFixtures.sampleRecommendation,
  )

@Composable
private fun Note(text: String) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(16.dp),
    )
  }
}

@Composable
private fun EmptyOptions(onWallet: () -> Unit) {
  Column(
    Modifier.fillMaxWidth().padding(vertical = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      stringResource(Res.string.recommend_no_options),
      style = MaterialTheme.typography.titleMedium,
      textAlign = TextAlign.Center,
    )
    Button(onClick = onWallet, shapes = ButtonDefaults.shapes()) {
      Text(stringResource(Res.string.recommend_open_wallet))
    }
  }
}

@Composable
private fun ProblemState(problem: ParseProblem, modifier: Modifier) {
  Column(
    modifier.fillMaxSize().padding(32.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(
      painterResource(Res.drawable.ic_error_outline_filled),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.error,
    )
    Text(
      stringResource(
        when (problem) {
          ParseProblem.NOT_UPI -> Res.string.recommend_not_upi
          ParseProblem.MISSING_PAYEE -> Res.string.recommend_missing_payee
        }
      ),
      style = MaterialTheme.typography.titleMedium,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 12.dp),
    )
  }
}
