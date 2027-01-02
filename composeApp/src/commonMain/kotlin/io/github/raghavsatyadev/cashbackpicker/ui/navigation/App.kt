package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsHost
import io.github.raghavsatyadev.appkit.nav.selectTopLevelTab
import io.github.raghavsatyadev.appkit.theme.ThemeRevealHost
import io.github.raghavsatyadev.appkit.updater.ui.UpdateDialog
import io.github.raghavsatyadev.cashbackpicker.a2ui.LocalA2uiBundle
import io.github.raghavsatyadev.cashbackpicker.data.CatalogLoadState
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSync
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.platform.LocalAppUpdates
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.platform.PlatformBridge
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction
import io.github.raghavsatyadev.cashbackpicker.ui.onboarding.OnboardingScreen
import io.github.raghavsatyadev.cashbackpicker.ui.onboarding.Setup
import io.github.raghavsatyadev.cashbackpicker.ui.settings.GmailBannerHost
import io.github.raghavsatyadev.cashbackpicker.ui.settings.rememberUpdateStrings
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.CashbackTheme
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Root of the app, backed by pure Android `androidx.navigation:navigation-compose:2.10.2`
 * (`NavHost` + `SeekableTransitionState`).
 */
@Composable
fun App(
  bridge: PlatformBridge,
  onFirstContentLoaded: () -> Unit = {},
  onDarkChange: (Boolean) -> Unit = {},
) {
  val animations = remember(bridge) { bridge.animationsEnabled() }
  val settingsStore = koinInject<SettingsStore>()
  val catalogRepo = koinInject<CatalogRepository>()
  val catalogSync = koinInject<CatalogSync>()
  val catalogSyncTrigger = koinInject<CatalogSyncTrigger>()
  val catalogLoadState by catalogRepo.loadState.collectAsState()
  val a2uiBundle = (catalogLoadState as? CatalogLoadState.Ready)?.catalog?.a2ui
  LaunchedEffect(catalogLoadState) {
    when (catalogLoadState) {
      is CatalogLoadState.Empty -> catalogSyncTrigger.triggerSyncNow()
      is CatalogLoadState.Ready -> {
        if (catalogSync.hasNewerOnServer()) catalogSyncTrigger.triggerSyncNow()
      }
      CatalogLoadState.Loading -> Unit
    }
  }
  val settings by settingsStore.settings.collectAsState()
  val dark = settings.themeMode.isDark
  LaunchedEffect(dark) { onDarkChange(dark) }

  CompositionLocalProvider(
    LocalPlatformBridge provides bridge,
    LocalA2uiBundle provides a2uiBundle,
  ) {
    ThemeRevealHost(themeKey = settings.themeMode) {
      CashbackTheme(
        dark = dark,
        animationsEnabled = animations,
        wallpaperColours = settings.useWallpaperColours,
        hapticsOn = settings.hapticsOn,
      ) {
        UpdateDialog(LocalAppUpdates.current, strings = rememberUpdateStrings())
        DiagnosticsHost()
        val walletStore = koinInject<WalletStore>()
        val initialFirstRun = remember {
          Setup.shouldShow(settingsStore.settings.value.onboardingDone, walletStore.wallet.value)
        }
        var firstRunOnboarding by rememberSaveable { mutableStateOf(initialFirstRun) }
        LaunchedEffect(Unit) {
          if (!initialFirstRun && !settings.onboardingDone) {
            settingsStore.update { it.copy(onboardingDone = true) }
          }
        }

        val rootVmOwner = checkNotNull(LocalViewModelStoreOwner.current)
        val navController = rememberNavController()
        val currentEntry by navController.currentBackStackEntryAsState()
        val currentDest = currentEntry?.destination
        val onboarding = firstRunOnboarding || currentDest?.hasRoute<OnboardingRoute>() == true

        var activeTab by rememberSaveable { mutableStateOf(RailTab.HOME) }
        RailTab.directOf(currentDest)?.let { direct ->
          if (activeTab != direct) activeTab = direct
        }

        var walletDetailCardId by rememberSaveable { mutableStateOf<String?>(null) }
        var whatIfDetailCardId by rememberSaveable { mutableStateOf<String?>(null) }
        var entry by rememberSaveable { mutableStateOf<EntryAction?>(null) }
        var openReview by rememberSaveable { mutableStateOf(false) }

        fun selectTab(tab: RailTab) {
          val atRoot =
            when (tab) {
              RailTab.HOME -> currentDest?.hasRoute<HomeRoute>() == true
              RailTab.WALLET -> currentDest?.hasRoute<WalletRoute>() == true
              RailTab.HISTORY -> currentDest?.hasRoute<HistoryRoute>() == true
              RailTab.INSIGHTS -> currentDest?.hasRoute<InsightsRoute>() == true
              RailTab.SETTINGS -> currentDest?.hasRoute<SettingsRoute>() == true
            }
          if (atRoot) return
          if (activeTab == tab) {
            navController.popBackStack(tab.route, inclusive = false)
          } else {
            activeTab = tab
            navController.selectTopLevelTab(tab.route)
          }
        }

        fun openQr(raw: String, origin: QrOrigin) {
          val replacing = currentDest?.hasRoute<RecommendRoute>() == true
          navController.navigate(RecommendRoute(raw, origin)) {
            if (replacing) popUpTo<RecommendRoute> { inclusive = true }
            launchSingleTop = true
          }
        }

        fun openManage() {
          if (currentDest?.hasRoute<ManageWalletRoute>() != true) {
            navController.navigate(ManageWalletRoute) { launchSingleTop = true }
          }
        }

        AppBridgeEventEffect(
          bridge = bridge,
          onboardingActive = onboarding,
          settingsStore = settingsStore,
          onOpenQr = ::openQr,
          onOpenCard = { cardId ->
            selectTab(RailTab.HOME)
            navController.navigate(CardDetailRoute(cardId, fromTile = false)) {
              launchSingleTop = true
            }
          },
          onOpenWallet = { selectTab(RailTab.WALLET) },
          onPopToHome = { selectTab(RailTab.HOME) },
          onEntry = { entry = it },
          onOpenReview = { openReview = true },
        )

        LaunchedEffect(Unit) {
          withFrameNanos {}
          onFirstContentLoaded()
        }

        if (firstRunOnboarding) {
          OnboardingScreen(
            koinViewModel(),
            onDone = { firstRunOnboarding = false },
          )
          return@CashbackTheme
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
          val width = this.maxWidth
          val rail = width >= 600.dp && !onboarding
          val twoPane = width >= 840.dp
          val onPhoneBottomTab =
            currentDest?.let { d ->
              d.hasRoute<HomeRoute>() ||
                d.hasRoute<WalletRoute>() ||
                d.hasRoute<HistoryRoute>() ||
                d.hasRoute<InsightsRoute>()
            } == true
          val bottomBar = !rail && !onboarding && onPhoneBottomTab
          val phoneChrome = !rail && !onboarding
          val animEnabled = LocalAnimationsEnabled.current

          // Foldable unfold sync: fold an open CardDetailRoute into the right pane of Wallet/What-if.
          LaunchedEffect(twoPane, currentEntry) {
            if (twoPane && currentDest?.hasRoute<CardDetailRoute>() == true) {
              val detailId = runCatching { currentEntry?.toRoute<CardDetailRoute>()?.cardId }.getOrNull()
              val prevDest = navController.previousBackStackEntry?.destination
              if (detailId != null && prevDest != null) {
                when {
                  prevDest.hasRoute<WalletRoute>() || prevDest.hasRoute<ManageWalletRoute>() -> {
                    walletDetailCardId = detailId
                    navController.popBackStack()
                  }
                  prevDest.hasRoute<WhatIfRoute>() -> {
                    whatIfDetailCardId = detailId
                    navController.popBackStack()
                  }
                }
              }
            }
          }

          fun openCard(id: String, fromTile: Boolean = true) {
            when {
              twoPane &&
                (currentDest?.hasRoute<WalletRoute>() == true ||
                  currentDest?.hasRoute<ManageWalletRoute>() == true) -> walletDetailCardId = id
              twoPane && currentDest?.hasRoute<WhatIfRoute>() == true -> whatIfDetailCardId = id
              else -> {
                val replacing = currentDest?.hasRoute<CardDetailRoute>() == true
                navController.navigate(CardDetailRoute(id, fromTile)) {
                  if (replacing) popUpTo<CardDetailRoute> { inclusive = true }
                  launchSingleTop = true
                }
              }
            }
          }

          val startScan: () -> Unit = {
            selectTab(RailTab.HOME)
            entry = EntryAction.SCAN
          }

          GmailBannerHost(
            enabled = !onboarding,
            Modifier.fillMaxSize()
              .appShortcuts(
                enabled = !onboarding,
                onEntry = {
                  selectTab(RailTab.HOME)
                  entry = it
                },
                onTab = ::selectTab,
                onBack = { navController.popBackStack() },
              ),
          ) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
              if (rail) {
                AdaptiveRail(
                  selected = activeTab,
                  expanded = width >= 1200.dp,
                  onSelect = ::selectTab,
                  onScan = startScan,
                )
              }
              val backdrop =
                Modifier.weight(1f)
                  .fillMaxSize()
                  .clipToBounds()
                  .background(MaterialTheme.colorScheme.background)
              val contentModifier =
                if (rail) {
                  backdrop.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                } else {
                  backdrop
                }
              Box(contentModifier) {
                CompositionLocalProvider(
                  LocalTabBarInset provides if (phoneChrome) TabBarInset else 0.dp
                ) {
                  CashbackNavHost(
                    navController = navController,
                    currentDest = currentDest,
                    rootVmOwner = rootVmOwner,
                    animEnabled = animEnabled,
                    rail = rail,
                    twoPane = twoPane,
                    walletDetailCardId = walletDetailCardId,
                    onClearWalletDetail = { walletDetailCardId = null },
                    whatIfDetailCardId = whatIfDetailCardId,
                    onClearWhatIfDetail = { whatIfDetailCardId = null },
                    entry = entry,
                    onEntryHandled = { entry = null },
                    openReview = openReview,
                    onReviewOpened = { openReview = false },
                    onSelectTab = ::selectTab,
                    onOpenQr = ::openQr,
                    onOpenManage = ::openManage,
                    onOpenCard = ::openCard,
                    onStartScan = startScan,
                  )
                }
                androidx.compose.animation.AnimatedVisibility(
                  visible = bottomBar,
                  enter =
                    if (animEnabled)
                      slideInVertically(AppMotion.spatial<IntOffset>()) { it } +
                        fadeIn(AppMotion.effects<Float>())
                    else EnterTransition.None,
                  exit =
                    if (animEnabled)
                      slideOutVertically(AppMotion.effects<IntOffset>(fast = true)) { it } +
                        fadeOut(AppMotion.effects<Float>(fast = true))
                    else ExitTransition.None,
                  modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                  FloatingTabBar(
                    selected = activeTab,
                    onSelect = ::selectTab,
                    onScan = startScan,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
