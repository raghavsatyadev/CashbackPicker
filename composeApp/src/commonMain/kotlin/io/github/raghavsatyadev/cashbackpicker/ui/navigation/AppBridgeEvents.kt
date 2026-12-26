package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.PlatformBridge
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin

/** Brings [route] to the top by popping anything above it, or pushes it if not yet in the stack. */
internal fun MutableList<NavKey>.openSingleTop(route: NavKey) {
  val idx = indexOf(route)
  if (idx >= 0) {
    while (size > idx + 1) removeAt(lastIndex)
  } else {
    add(route)
  }
}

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
 * Routes external [BridgeEvent]s into [backStack], deferring screen-opening events while
 * [OnboardingRoute] is active so setup is never covered by notifications, widgets or shares.
 */
@Composable
internal fun AppBridgeEventEffect(
  bridge: PlatformBridge,
  backStack: MutableList<NavKey>,
  settingsStore: SettingsStore,
  onOpenQr: (String, QrOrigin) -> Unit,
  onOpenWallet: () -> Unit,
  onEntry: (EntryAction) -> Unit,
  onOpenReview: () -> Unit,
) {
  var deferred by rememberSaveable(stateSaver = DeferredNavSaver) { mutableStateOf<DeferredNav?>(null) }
  val onboardingActive = OnboardingRoute in backStack

  fun dispatch(nav: DeferredNav) {
    when (nav) {
      is DeferredNav.QrText -> {
        settingsStore.update { s -> s.copy(scanCount = s.scanCount + 1) }
        onOpenQr(nav.text, nav.origin)
      }
      is DeferredNav.OpenCard -> {
        // Clear to Home first so predictive back slides smoothly to Home instead of holding for a missing tile.
        backStack.removeAll { it != HomeRoute }
        backStack.add(CardDetailRoute(nav.cardId, fromTile = false))
      }
      DeferredNav.OpenWallet -> onOpenWallet()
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
          if (OnboardingRoute in backStack) deferred = nav else dispatch(nav)
        }
        is BridgeEvent.Entry -> {
          backStack.removeAll { r -> r != HomeRoute && r != OnboardingRoute }
          onEntry(event.action)
        }
        is BridgeEvent.OpenCard -> {
          val nav = DeferredNav.OpenCard(event.cardId)
          if (OnboardingRoute in backStack) deferred = nav else dispatch(nav)
        }
        BridgeEvent.OpenReview -> {
          backStack.removeAll { r -> r != HomeRoute && r != OnboardingRoute }
          onOpenReview()
        }
        BridgeEvent.OpenWallet -> {
          val nav = DeferredNav.OpenWallet
          if (OnboardingRoute in backStack) deferred = nav else dispatch(nav)
        }
        else -> Unit
      }
    }
  }
}
