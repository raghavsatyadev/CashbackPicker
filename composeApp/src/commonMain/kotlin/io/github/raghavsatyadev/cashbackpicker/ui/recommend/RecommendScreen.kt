package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSync
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.pay_amount_copied
import io.github.raghavsatyadev.cashbackpicker.resources.pay_save_failed
import io.github.raghavsatyadev.cashbackpicker.resources.pay_saved_no_reward
import io.github.raghavsatyadev.cashbackpicker.resources.pay_upi_id
import io.github.raghavsatyadev.cashbackpicker.resources.pay_upi_id_copied
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_amount
import io.github.raghavsatyadev.cashbackpicker.surfaces.PasteCheck
import io.github.raghavsatyadev.cashbackpicker.ui.home.PasteLinkSheet
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.upi.PaymentResult
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject

/** Wires the ViewModel to the platform: effects out through the bridge, payment results back in. */
@Composable
fun RecommendScreen(
  viewModel: RecommendViewModel,
  onBack: () -> Unit,
  onWallet: () -> Unit,
  onQrText: (String) -> Unit,
  onCard: ((String) -> Unit)? = null,
) {
  val bridge = LocalPlatformBridge.current
  val settingsStore = koinInject<SettingsStore>()
  val syncStatus by koinInject<CatalogSync>().status.collectAsStateWithLifecycle()
  val syncTrigger = koinInject<CatalogSyncTrigger>()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var pastingLink by rememberSaveable { mutableStateOf(false) }

  fun recover(action: QrRecovery) {
    when (action) {
      QrRecovery.SCAN -> if (settingsStore.settings.value.scanExplained) bridge.scanWithCamera() else onBack()
      QrRecovery.PHOTO -> bridge.pickQrImage()
      QrRecovery.PASTE -> {
        val text = PasteCheck.upiText(bridge.clipboardText())
        if (text != null) onQrText(text) else pastingLink = true
      }
    }
  }

  LaunchedEffect(Unit) { viewModel.onEvent(RecommendEvent.InstalledApps(bridge.installedUpiApps())) }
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
          if (
            !bridge.openApp(
              effect.packageName,
              effect.scannerDeepLinks,
              effect.scannerActivities,
              viaWardenPlus = settingsStore.settings.value.launchViaWardenPlus,
            )
          ) {
            viewModel.onEvent(RecommendEvent.Returned(PaymentResult.CouldNotOpen))
          }
        is RecommendEffect.Copy -> {
          val amount = effect.item == CopyItem.AMOUNT
          bridge.copyText(getString(if (amount) Res.string.recommend_amount else Res.string.pay_upi_id), effect.text)
          val done = getString(if (amount) Res.string.pay_amount_copied else Res.string.pay_upi_id_copied)
          scope.launch { snackbar.showSnackbar(done) }
        }
        RecommendEffect.SavedNoReward ->
          scope.launch { snackbar.showSnackbar(getString(Res.string.pay_saved_no_reward)) }
        RecommendEffect.SaveFailed ->
          scope.launch { snackbar.showSnackbar(getString(Res.string.pay_save_failed)) }
      }
    }
  }
  LaunchedEffect(bridge) {
    bridge.paymentResults.collect { result ->
      viewModel.onEvent(RecommendEvent.Returned(result))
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
    syncStatus = syncStatus,
    onRetrySync = syncTrigger::triggerSyncNow,
    onCard = onCard,
  )
  if (pastingLink) {
    PasteLinkSheet(
      onSubmit = { upi ->
        pastingLink = false
        onQrText(upi)
      },
      onDismiss = { pastingLink = false },
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun RecommendScreenLightPreview() {
  PreviewHost(dark = false) {
    RecommendContent(
      state = sampleRecommendState(),
      isDebug = false,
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
private fun RecommendScreenDarkPreview() {
  PreviewHost(dark = true) {
    RecommendContent(
      state = sampleRecommendState(),
      isDebug = false,
      onEvent = {},
      onBack = {},
      onWallet = {},
      onSource = {},
      onCard = {},
    )
  }
}
