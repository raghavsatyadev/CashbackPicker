package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarExitDirection
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.NavigationBackHandler
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import io.github.raghavsatyadev.cashbackpicker.a2ui.LocalA2uiBundle
import io.github.raghavsatyadev.cashbackpicker.data.CatalogLoadState
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSync
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.platform.BridgeEvent
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.platform.PlatformBridge
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import io.github.raghavsatyadev.cashbackpicker.ui.components.LocalShowBack
import io.github.raghavsatyadev.cashbackpicker.ui.history.HistoryScreen
import io.github.raghavsatyadev.cashbackpicker.ui.home.HomeScreen
import io.github.raghavsatyadev.cashbackpicker.ui.lookup.LookupScreen
import io.github.raghavsatyadev.cashbackpicker.ui.insights.InsightsScreen
import io.github.raghavsatyadev.cashbackpicker.ui.onboarding.OnboardingScreen
import io.github.raghavsatyadev.cashbackpicker.ui.onboarding.Setup
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.RecommendScreen
import io.github.raghavsatyadev.cashbackpicker.ui.settings.SettingsTabHost
import io.github.raghavsatyadev.cashbackpicker.ui.settings.StatementPasswordsScreen
import io.github.raghavsatyadev.cashbackpicker.ui.settings.rememberUpdateStrings
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.settings.GmailBannerHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.CashbackTheme
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.appkit.theme.ThemeRevealHost
import io.github.raghavsatyadev.appkit.updater.ui.UpdateDialog
import io.github.raghavsatyadev.cashbackpicker.platform.LocalAppUpdates
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CardDetailScreen
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.ManageWalletScreen
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.WalletScreen
import io.github.raghavsatyadev.cashbackpicker.ui.whatif.WhatIfScreen
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsHost
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Root of the app. The platform hands in its bridge; everything else is shared.
 * [onFirstContentLoaded] fires once the themed navigation host has drawn its first frame (Android
 * reports it to the system as fully drawn).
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
        // Lightweight GET /v1/manifest check; only triggers a full pull if the server is newer.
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
        val firstRun = remember {
          Setup.shouldShow(settingsStore.settings.value.onboardingDone, walletStore.wallet.value)
        }
        val rootVmOwner = checkNotNull(LocalViewModelStoreOwner.current)
        val backStack =
          if (firstRun) rememberNavBackStack(navConfig, HomeRoute, OnboardingRoute)
          else rememberNavBackStack(navConfig, HomeRoute)
        // A wallet set up before onboarding existed counts as done.
        LaunchedEffect(Unit) {
          if (!firstRun && !settings.onboardingDone)
            settingsStore.update { it.copy(onboardingDone = true) }
        }
        fun openOnboarding() {
          if (backStack.lastOrNull() != OnboardingRoute) backStack.add(OnboardingRoute)
        }
        fun open(raw: String, origin: QrOrigin) {
          // A new scan replaces any result already on screen.
          backStack.removeAll { it is RecommendRoute }
          backStack.add(RecommendRoute(raw, origin))
        }
        fun openWallet() = backStack.openSingleTop(WalletRoute)
        fun openManage() = backStack.openSingleTop(ManageWalletRoute)
        fun openHistory() = backStack.openSingleTop(HistoryRoute)
        fun openInsights() = backStack.openSingleTop(InsightsRoute)
        // Another card replaces the one on top, so a list-detail pair stays a pair.
        fun openCard(id: String, fromTile: Boolean = true) {
          if (backStack.lastOrNull() is CardDetailRoute) backStack.removeAt(backStack.lastIndex)
          backStack.add(CardDetailRoute(id, fromTile))
        }
        // True after a tab tap, false after a back: tapping Home fades, going back to it slides.
        val tabTap = remember { booleanArrayOf(false) }
        // A rail tab sits straight on Home, so switching tabs never piles routes up.
        fun selectTab(tab: RailTab) {
          if (RailTab.of(backStack) == tab && backStack.last() == tab.route) return
          tabTap[0] = true
          backStack.removeAll { it != HomeRoute }
          if (tab != RailTab.HOME) backStack.add(tab.route)
        }
        fun back() {
          tabTap[0] = false
          if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        }
        // A shortcut, tile or widget tap waits here until Home is on screen to run it.
        var entry by rememberSaveable { mutableStateOf<EntryAction?>(null) }
        var openReview by rememberSaveable { mutableStateOf(false) }
        AppBridgeEventEffect(
          bridge = bridge,
          backStack = backStack,
          settingsStore = settingsStore,
          onOpenQr = ::open,
          onOpenWallet = ::openWallet,
          onEntry = { entry = it },
          onOpenReview = { openReview = true },
        )
        LaunchedEffect(Unit) {
          withFrameNanos {}
          onFirstContentLoaded()
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
          val width = this.maxWidth
          val onboarding = backStack.lastOrNull() == OnboardingRoute
          val rail = width >= 600.dp && !onboarding
          val onPhoneBottomTab =
            backStack.lastOrNull().let {
              it == HomeRoute || it == WalletRoute || it == HistoryRoute || it == InsightsRoute
            }
          val bottomBar = !rail && !onboarding && onPhoneBottomTab
          val navChromeNow = rememberUpdatedState(rail || !onboarding)
          val twoPane = width >= 840.dp
          val strategies = remember(twoPane) { listOf(ListDetailStrategy(twoPane)) }
          // Two-pane drops the shared scope, so container transforms fall back to plain slides.
          val motion = rememberNavMotion(!twoPane) { tabTap[0] }
          // A top-level tab root has no back arrow: the rail or bottom bar switches tabs directly.
          @Composable
          fun RailRoot(route: NavKey, content: @Composable () -> Unit) {
            // Latch the last in-stack index: a route leaving the stack reads -1 while it animates
            // out,
            // and must keep the arrow it had (a tab swapped out had none; Settings -> Wallet
            // popping had one).
            val last = remember { IntArray(1) { backStack.indexOf(route) } }
            backStack.indexOf(route).let { if (it >= 0) last[0] = it }
            CompositionLocalProvider(
              LocalShowBack provides !(navChromeNow.value && last[0] == 1),
              content,
            )
          }
          // Never in onboarding, which does not introduce Gmail.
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
                onBack = ::back,
              )
          ) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
              if (rail)
                AdaptiveRail(
                  RailTab.of(backStack),
                  expanded = width >= 1200.dp,
                  onSelect = ::selectTab,
                )
              // Clip so the outgoing screen slides under, not over, the rail.
              // On phones the floating tab bar overlays the page and slides away while a list
              // scrolls down.
              val tabBarScroll =
                FloatingToolbarDefaults.exitAlwaysScrollBehavior(
                  FloatingToolbarExitDirection.Bottom
                )
              val tabNow = RailTab.of(backStack)
              val cardSharing = remember { TabCardSharing() }
              LaunchedEffect(tabNow, bottomBar) { tabBarScroll.state.offset = 0f }
              // Themed backdrop: during a tab fade-through the window background would show
              // through.
              // Keep phone nested-scroll + tab-bar inset stable across detail pushes so Wallet
              // never jumps mid-transition.
              val phoneChrome = !rail && !onboarding
              val backdrop =
                Modifier.weight(1f)
                  .fillMaxSize()
                  .clipToBounds()
                  .background(MaterialTheme.colorScheme.background)
              val contentModifier =
                when {
                  phoneChrome -> backdrop.nestedScroll(tabBarScroll)
                  // The rail already pads the start edge (camera cutout), so top bars must not add it.
                  rail ->
                    backdrop.consumeWindowInsets(
                      WindowInsets.safeDrawing.only(WindowInsetsSides.Start)
                    )
                  else -> backdrop
                }
              val startScan: () -> Unit = {
                selectTab(RailTab.HOME)
                entry = EntryAction.SCAN
              }
              Box(contentModifier) {
                CompositionLocalProvider(
                  LocalTabBarInset provides if (phoneChrome) TabBarInset else 0.dp
                ) {
                  // SharedTransitionLayout wraps rememberSceneState + NavDisplay so
                  // SharedEntryInSceneNavEntryDecorator
                  // coordinates shared bounds across push, pop, and predictive back. Disabled in
                  // two-pane mode.
                  SharedTransitionLayout {
                    val sharedScope = this@SharedTransitionLayout.takeUnless { twoPane }
                    val decoratedEntries =
                      rememberDecoratedNavEntries(
                        backStack = backStack,
                        entryDecorators =
                          listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                          ),
                        entryProvider =
                          entryProvider<NavKey> {
                            entry<HomeRoute>(metadata = tabRoot + cardHost) {
                              CompositionLocalProvider(
                                LocalEntryVisibilityScope provides cardSharing.scopeFor(HomeRoute)
                              ) {
                                HomeScreen(
                                  koinViewModel(viewModelStoreOwner = rootVmOwner),
                                  onQrText = { open(it, QrOrigin.LINK) },
                                  onWallet = ::openManage,
                                  onHistory = ::openHistory,
                                  onInsights = ::openInsights,
                                  onLookup = { category ->
                                    if (backStack.lastOrNull() !is LookupRoute) backStack.add(LookupRoute(category))
                                  },
                                  onCard = ::openCard,
                                  onSettings = { selectTab(RailTab.SETTINGS) },
                                  entry = entry,
                                  onEntryHandled = { entry = null },
                                  openReview = openReview,
                                  onReviewOpened = { openReview = false },
                                )
                              }
                            }
                            entry<LookupRoute> { key ->
                              LookupScreen(
                                { backStack.remove(key) },
                                onCard = { openCard(it, fromTile = false) },
                                onWallet = ::openManage,
                                category = key.category,
                              )
                            }
                            entry<RecommendRoute>(metadata = cardHost) { route ->
                              CompositionLocalProvider(
                                LocalEntryVisibilityScope provides cardSharing.scopeForPick(route)
                              ) {
                                RecommendScreen(
                                  viewModel =
                                    koinViewModel(key = "${route.origin}:${route.raw}") { parametersOf(route.raw, route.origin) },
                                  onBack = { backStack.remove(route) },
                                  onWallet = ::openManage,
                                  onQrText = { open(it, QrOrigin.LINK) },
                                  onCard = ::openCard,
                                )
                              }
                            }
                            entry<WalletRoute>(metadata = listPane + tabRoot + cardHost) {
                              RailRoot(WalletRoute) {
                                CompositionLocalProvider(
                                  LocalEntryVisibilityScope provides
                                    cardSharing.scopeFor(WalletRoute)
                                ) {
                                  WalletScreen(
                                    koinViewModel(viewModelStoreOwner = rootVmOwner),
                                    onBack = { backStack.remove(WalletRoute) },
                                    onManage = ::openManage,
                                    onCard = ::openCard,
                                  )
                                }
                              }
                            }
                            entry<ManageWalletRoute>(metadata = listPane + cardHost) {
                              CompositionLocalProvider(
                                LocalEntryVisibilityScope provides
                                  cardSharing.scopeFor(ManageWalletRoute)
                              ) {
                                ManageWalletScreen(
                                  koinViewModel(),
                                  onBack = { backStack.remove(ManageWalletRoute) },
                                  onCard = ::openCard,
                                )
                              }
                            }
                            entry<CardDetailRoute>(
                              metadata = { if (it.fromTile) detailPane + growsFromCard else detailPane }
                            ) { route ->
                              CompositionLocalProvider(
                                LocalEntryVisibilityScope provides
                                  LocalNavAnimatedContentScope.current.takeIf {
                                    route.fromTile && sharedScope != null
                                  }
                              ) {
                                CardDetailScreen(
                                  viewModel =
                                    koinViewModel(key = route.cardId) {
                                      parametersOf(route.cardId)
                                    },
                                  onBack = { backStack.remove(route) },
                                  fallbackCardId = route.cardId,
                                )
                              }
                            }
                            entry<HistoryRoute>(metadata = tabRoot) {
                              RailRoot(HistoryRoute) {
                                HistoryScreen(
                                  koinViewModel(viewModelStoreOwner = rootVmOwner),
                                  onBack = { backStack.remove(HistoryRoute) },
                                  onScan = startScan,
                                )
                              }
                            }
                            entry<InsightsRoute>(metadata = tabRoot + cardHost + whatIfHost) {
                              RailRoot(InsightsRoute) {
                                CompositionLocalProvider(
                                  LocalEntryVisibilityScope provides cardSharing.scopeFor(InsightsRoute)
                                ) {
                                  InsightsScreen(
                                    koinViewModel(viewModelStoreOwner = rootVmOwner),
                                    onBack = { backStack.remove(InsightsRoute) },
                                    onWhatIf = {
                                      if (backStack.lastOrNull() != WhatIfRoute)
                                        backStack.add(WhatIfRoute)
                                    },
                                    onCard = ::openCard,
                                    onScan = startScan,
                                  )
                                }
                              }
                            }
                            entry<WhatIfRoute>(metadata = listPane + cardHost + growsFromWhatIf) {
                              CompositionLocalProvider(
                                LocalEntryVisibilityScope provides
                                  LocalNavAnimatedContentScope.current
                              ) {
                                WhatIfScreen(
                                  koinViewModel(),
                                  onBack = { backStack.remove(WhatIfRoute) },
                                  onCard = ::openCard,
                                )
                              }
                            }
                            entry<SettingsRoute>(metadata = tabRoot) {
                              val settingsContent: @Composable () -> Unit = {
                                SettingsTabHost(
                                  onBack = { backStack.remove(SettingsRoute) },
                                  onEditWallet = ::openManage,
                                  onRedoSetup = ::openOnboarding,
                                  onOpenStatementPasswords = {
                                    if (backStack.lastOrNull() != StatementPasswordsRoute) {
                                      backStack.add(StatementPasswordsRoute)
                                    }
                                  },
                                )
                              }
                              if (rail) RailRoot(SettingsRoute, settingsContent)
                              else settingsContent()
                            }
                            entry<StatementPasswordsRoute> {
                              StatementPasswordsScreen(
                                onBack = { backStack.remove(StatementPasswordsRoute) },
                              )
                            }
                            entry<OnboardingRoute> {
                              OnboardingScreen(
                                koinViewModel(),
                                onDone = { backStack.remove(OnboardingRoute) },
                              )
                            }
                          },
                      )
                    val sceneState =
                      rememberSceneState(
                        entries = decoratedEntries,
                        sceneStrategies = strategies,
                        sharedTransitionScope = sharedScope,
                        onBack = ::back,
                      )
                    val backEventState = rememberNavigationEventState(sceneState)
                    NavigationBackHandler(sceneState, backEventState, onBackCompleted = ::back)
                    TrackCardSharing(cardSharing, backStack, backEventState)
                    // One state object for every back (edge swipe, back key, in-app button):
                    // swapping it mid-gesture stops the screen following the finger.
                    CompositionLocalProvider(LocalSharedTransitionScope provides sharedScope) {
                      NavDisplay(
                        sceneState = sceneState,
                        navigationEventState = backEventState,
                        transitionSpec = motion.push,
                        popTransitionSpec = motion.pop,
                        predictivePopTransitionSpec = motion.predictivePop,
                      )
                    }
                  }
                }
                val animateChrome = LocalAnimationsEnabled.current
                androidx.compose.animation.AnimatedVisibility(
                  visible = bottomBar,
                  enter =
                    if (animateChrome)
                      slideInVertically(AppMotion.spatial<IntOffset>()) { it } +
                        fadeIn(AppMotion.effects<Float>())
                    else EnterTransition.None,
                  exit =
                    if (animateChrome)
                      slideOutVertically(AppMotion.effects<IntOffset>(fast = true)) { it } +
                        fadeOut(AppMotion.effects<Float>(fast = true))
                    else ExitTransition.None,
                  modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                  FloatingTabBar(
                    tabNow,
                    onSelect = ::selectTab,
                    onScan = startScan,
                    scrollBehavior = tabBarScroll,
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
