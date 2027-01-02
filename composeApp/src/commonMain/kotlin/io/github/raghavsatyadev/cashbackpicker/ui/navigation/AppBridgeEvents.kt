package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.PlatformBridge
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin

private sealed interface DeferredNav {
  data class QrText(val text: String, val origin: QrOrigin) : DeferredNav

  data class OpenCard(val cardId: String) : DeferredNav

  data object OpenWallet : DeferredNav
}

private val DeferredNavSaver =
  listSaver<DeferredNav?, Any>(
    save = { nav ->
      when (nav) {
        null -> emptyList()
        is DeferredNav.QrText -> listOf("qr", nav.text, nav.origin.name)
        is DeferredNav.OpenCard -> listOf("card", nav.cardId)
        DeferredNav.OpenWallet -> listOf("wallet")
      }
    },
    restore = { list ->
      when (list.firstOrNull() as? String) {
        "qr" -> DeferredNav.QrText(list[1] as String, QrOrigin.valueOf(list[2] as String))
        "card" -> DeferredNav.OpenCard(list[1] as String)
        "wallet" -> DeferredNav.OpenWallet
        else -> null
      }
    },
  )

/**
 * Routes external [BridgeEvent]s into navigation actions, deferring screen-opening events while
 * [onboardingActive] is true so setup is never covered by notifications, widgets or shares.
 */
@Composable
internal fun AppBridgeEventEffect(
  bridge: PlatformBridge,
  onboardingActive: Boolean,
  settingsStore: SettingsStore,
  onOpenQr: (String, QrOrigin) -> Unit,
  onOpenCard: (String) -> Unit,
  onOpenWallet: () -> Unit,
  onPopToHome: () -> Unit,
  onEntry: (EntryAction) -> Unit,
  onOpenReview: () -> Unit,
) {
  var deferred by rememberSaveable(stateSaver = DeferredNavSaver) { mutableStateOf<DeferredNav?>(null) }
  val isOnboarding by rememberUpdatedState(onboardingActive)
  val openQr by rememberUpdatedState(onOpenQr)
  val openCard by rememberUpdatedState(onOpenCard)
  val openWallet by rememberUpdatedState(onOpenWallet)
  val popToHome by rememberUpdatedState(onPopToHome)
  val runEntry by rememberUpdatedState(onEntry)
  val openRev by rememberUpdatedState(onOpenReview)

  fun dispatch(nav: DeferredNav) {
    when (nav) {
      is DeferredNav.QrText -> {
        settingsStore.update { s -> s.copy(scanCount = s.scanCount + 1) }
        openQr(nav.text, nav.origin)
      }
      is DeferredNav.OpenCard -> openCard(nav.cardId)
      DeferredNav.OpenWallet -> openWallet()
    }
  }

  LaunchedEffect(onboardingActive, deferred) {
    val pending = deferred
    if (!onboardingActive && pending != null) {
      deferred = null
      dispatch(pending)
    }
  }

  LaunchedEffect(bridge) {
    bridge.events.collect { event ->
      when (event) {
        is BridgeEvent.QrText -> {
          val nav = DeferredNav.QrText(event.text, event.origin)
          if (isOnboarding) deferred = nav else dispatch(nav)
        }
        is BridgeEvent.Entry -> {
          if (!isOnboarding) popToHome()
          runEntry(event.action)
        }
        is BridgeEvent.OpenCard -> {
          val nav = DeferredNav.OpenCard(event.cardId)
          if (isOnboarding) deferred = nav else dispatch(nav)
        }
        BridgeEvent.OpenReview -> {
          if (!isOnboarding) popToHome()
          openRev()
        }
        BridgeEvent.OpenWallet -> {
          val nav = DeferredNav.OpenWallet
          if (isOnboarding) deferred = nav else dispatch(nav)
        }
        else -> Unit
      }
    }
  }
}
