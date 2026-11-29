package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction
import io.github.raghavsatyadev.cashbackpicker.ui.settings.SurfaceSettings
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.ui.onboarding.OnboardingScreen
import io.github.raghavsatyadev.cashbackpicker.ui.onboarding.Setup
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.ui.insights.InsightsScreen
import io.github.raghavsatyadev.cashbackpicker.platform.PlatformBridge
import io.github.raghavsatyadev.cashbackpicker.ui.history.HistoryScreen
import io.github.raghavsatyadev.cashbackpicker.ui.home.HomeScreen
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.RecommendScreen
import io.github.raghavsatyadev.cashbackpicker.ui.settings.PayeeMemorySettings
import io.github.raghavsatyadev.cashbackpicker.ui.settings.ReminderSettings
import io.github.raghavsatyadev.cashbackpicker.ui.whatif.WhatIfScreen
import io.github.raghavsatyadev.cashbackpicker.ui.settings.SettingsScreen
import io.github.raghavsatyadev.cashbackpicker.ui.settings.TrackingSettings
import io.github.raghavsatyadev.cashbackpicker.ui.theme.CashbackTheme
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.WalletScreen
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CardDetailScreen
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Root of the app. The platform hands in its bridge; everything else is shared. */
@Composable
fun App(bridge: PlatformBridge) {
  val animations = remember(bridge) { bridge.animationsEnabled() }
  val settingsStore = koinInject<SettingsStore>()
  val settings by settingsStore.settings.collectAsState()
  CompositionLocalProvider(LocalPlatformBridge provides bridge) {
    CashbackTheme(
      animationsEnabled = animations,
      wallpaperColours = settings.useWallpaperColours,
      hapticsOn = settings.hapticsOn,
    ) {
      val walletStore = koinInject<WalletStore>()
      val firstRun = remember { Setup.shouldShow(settingsStore.settings.value.onboardingDone, walletStore.wallet.value) }
      val backStack = if (firstRun) rememberNavBackStack(navConfig, HomeRoute, OnboardingRoute) else rememberNavBackStack(navConfig, HomeRoute)
      // A wallet set up before onboarding existed counts as done.
      LaunchedEffect(Unit) { if (!firstRun && !settings.onboardingDone) settingsStore.update { it.copy(onboardingDone = true) } }
      fun openOnboarding() {
        if (backStack.lastOrNull() != OnboardingRoute) backStack.add(OnboardingRoute)
      }
      fun open(raw: String) {
        // A new scan replaces any result already on screen.
        backStack.removeAll { it is RecommendRoute }
        backStack.add(RecommendRoute(raw))
      }
      fun openWallet() {
        if (backStack.lastOrNull() != WalletRoute) backStack.add(WalletRoute)
      }
      fun openHistory() {
        if (backStack.lastOrNull() != HistoryRoute) backStack.add(HistoryRoute)
      }
      fun openInsights() {
        if (backStack.lastOrNull() != InsightsRoute) backStack.add(InsightsRoute)
      }
      fun openSettings() {
        if (backStack.lastOrNull() != SettingsRoute) backStack.add(SettingsRoute)
      }
      // A shortcut, tile or widget tap waits here until Home is on screen to run it.
      var entry by remember { mutableStateOf<EntryAction?>(null) }
      val motion = rememberNavMotion()
      LaunchedEffect(bridge) {
        bridge.events.collect {
          when (it) {
            is BridgeEvent.QrText -> {
              settingsStore.update { s -> s.copy(scanCount = s.scanCount + 1) }
              open(it.text)
            }
            is BridgeEvent.Entry -> {
              backStack.removeAll { r -> r != HomeRoute && r != OnboardingRoute }
              entry = it.action
            }
            is BridgeEvent.OpenCard -> {
              backStack.removeAll { r -> r is CardDetailRoute }
              backStack.add(CardDetailRoute(it.cardId))
            }
            BridgeEvent.OpenWallet -> openWallet()
            else -> Unit
          }
        }
      }
      NavDisplay(
        backStack = backStack,
        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
        entryDecorators =
          listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        transitionSpec = motion.push,
        popTransitionSpec = motion.pop,
        predictivePopTransitionSpec = motion.predictivePop,
        entryProvider =
          entryProvider<NavKey> {
            entry<HomeRoute> { HomeScreen(koinViewModel(), onQrText = ::open, onWallet = ::openWallet, onHistory = ::openHistory, onInsights = ::openInsights, onSettings = ::openSettings, entry = entry, onEntryHandled = { entry = null }) }
            entry<RecommendRoute> { route ->
              RecommendScreen(
                viewModel = koinViewModel(key = route.raw) { parametersOf(route.raw) },
                onBack = { backStack.remove(route) },
                onWallet = ::openWallet,
              )
            }
            entry<WalletRoute> {
              WalletScreen(
                koinViewModel(),
                onBack = { backStack.remove(WalletRoute) },
                onCard = { backStack.add(CardDetailRoute(it)) },
              )
            }
            entry<CardDetailRoute> { route ->
              CardDetailScreen(
                koinViewModel(key = route.cardId) { parametersOf(route.cardId) },
                onBack = { backStack.remove(route) },
              )
            }
            entry<HistoryRoute> {
              HistoryScreen(koinViewModel(), onBack = { backStack.remove(HistoryRoute) })
            }
            entry<InsightsRoute> {
              InsightsScreen(
                koinViewModel(),
                onBack = { backStack.remove(InsightsRoute) },
                onWhatIf = { if (backStack.lastOrNull() != WhatIfRoute) backStack.add(WhatIfRoute) },
              )
            }
            entry<WhatIfRoute> {
              WhatIfScreen(
                koinViewModel(),
                onBack = { backStack.remove(WhatIfRoute) },
                onCard = { backStack.add(CardDetailRoute(it)) },
              )
            }
            entry<SettingsRoute> {
              PayeeMemorySettings { payees ->
              SurfaceSettings { surfaces ->
              ReminderSettings { reminders ->
                TrackingSettings { tracking ->
                  SettingsScreen(
                    koinViewModel(),
                    onBack = { backStack.remove(SettingsRoute) },
                    onEditWallet = ::openWallet,
                    onRedoSetup = ::openOnboarding,
                    extra = {
                      tracking()
                      reminders()
                      surfaces()
                      payees()
                    },
                  )
                }
              }
              }
              }
            }
            entry<OnboardingRoute> {
              OnboardingScreen(koinViewModel(), onDone = { backStack.remove(OnboardingRoute) })
            }
          },
      )
    }
  }
}
