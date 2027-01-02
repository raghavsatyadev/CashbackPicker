package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.raghavsatyadev.appkit.nav.LocalSharedTransitionScope
import io.github.raghavsatyadev.appkit.nav.ProvideNavVisibility
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction
import io.github.raghavsatyadev.cashbackpicker.ui.components.LocalShowBack
import io.github.raghavsatyadev.cashbackpicker.ui.history.HistoryScreen
import io.github.raghavsatyadev.cashbackpicker.ui.home.HomeScreen
import io.github.raghavsatyadev.cashbackpicker.ui.insights.InsightsScreen
import io.github.raghavsatyadev.cashbackpicker.ui.lookup.LookupScreen
import io.github.raghavsatyadev.cashbackpicker.ui.onboarding.OnboardingScreen
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.RecommendScreen
import io.github.raghavsatyadev.cashbackpicker.ui.settings.SettingsTabHost
import io.github.raghavsatyadev.cashbackpicker.ui.settings.StatementPasswordsScreen
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CardDetailScreen
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.ManageWalletScreen
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.WalletScreen
import io.github.raghavsatyadev.cashbackpicker.ui.whatif.WhatIfScreen
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Pure Android `androidx.navigation.compose.NavHost` (`2.10.2`) destination graph wrapped in
 * [SharedTransitionLayout] for 1:1 predictive-back scrubbing via `SeekableTransitionState`.
 */
@Composable
internal fun CashbackNavHost(
  navController: NavHostController,
  currentDest: NavDestination?,
  rootVmOwner: ViewModelStoreOwner,
  animEnabled: Boolean,
  rail: Boolean,
  twoPane: Boolean,
  walletDetailCardId: String?,
  onClearWalletDetail: () -> Unit,
  whatIfDetailCardId: String?,
  onClearWhatIfDetail: () -> Unit,
  entry: EntryAction?,
  onEntryHandled: () -> Unit,
  openReview: Boolean,
  onReviewOpened: () -> Unit,
  onSelectTab: (RailTab) -> Unit,
  onOpenQr: (String, QrOrigin) -> Unit,
  onOpenManage: () -> Unit,
  onOpenCard: (String, Boolean) -> Unit,
  onStartScan: () -> Unit,
) {
  SharedTransitionLayout {
    val sharedScope = this@SharedTransitionLayout.takeUnless { twoPane }
    CompositionLocalProvider(LocalSharedTransitionScope provides sharedScope) {
      NavHost(
        navController = navController,
        startDestination = HomeRoute,
        enterTransition = { navEnterTransition(animEnabled, !twoPane, rail) },
        exitTransition = { navExitTransition(animEnabled, !twoPane, rail) },
        popEnterTransition = { navPopEnterTransition(animEnabled, !twoPane) },
        popExitTransition = { navPopExitTransition(animEnabled, !twoPane) },
        predictivePopEnterTransition = { navPopEnterTransition(animEnabled, !twoPane) },
        predictivePopExitTransition = { navPopExitTransition(animEnabled, !twoPane) },
      ) {
        composable<HomeRoute> {
          ProvideCardHostVisibility(navController, this) {
            HomeScreen(
              viewModel = koinViewModel(viewModelStoreOwner = rootVmOwner),
              onQrText = { onOpenQr(it, QrOrigin.LINK) },
              onWallet = onOpenManage,
              onHistory = { onSelectTab(RailTab.HISTORY) },
              onInsights = { onSelectTab(RailTab.INSIGHTS) },
              onLookup = { category: Category? ->
                if (currentDest?.hasRoute<LookupRoute>() != true) {
                  navController.navigate(LookupRoute(category)) { launchSingleTop = true }
                }
              },
              onCard = { onOpenCard(it, true) },
              onSettings = { onSelectTab(RailTab.SETTINGS) },
              showSettingsAction = !rail,
              entry = entry,
              onEntryHandled = onEntryHandled,
              openReview = openReview,
              onReviewOpened = onReviewOpened,
            )
          }
        }
        composable<LookupRoute>(typeMap = lookupTypeMap) { backStackEntry ->
          val key = backStackEntry.toRoute<LookupRoute>()
          LookupScreen(
            onBack = { navController.popBackStack() },
            onCard = { onOpenCard(it, false) },
            onWallet = onOpenManage,
            category = key.category,
          )
        }
        composable<RecommendRoute>(typeMap = recommendTypeMap) { backStackEntry ->
          val route = backStackEntry.toRoute<RecommendRoute>()
          ProvideCardHostVisibility(navController, this) {
            RecommendScreen(
              viewModel =
                koinViewModel(key = "${route.origin}:${route.raw}") {
                  parametersOf(route.raw, route.origin)
                },
              onBack = { navController.popBackStack() },
              onWallet = onOpenManage,
              onQrText = { onOpenQr(it, QrOrigin.LINK) },
              onCard = { onOpenCard(it, true) },
            )
          }
        }
        composable<WalletRoute> {
          CompositionLocalProvider(LocalShowBack provides false) {
            ProvideCardHostVisibility(navController, this) {
              WalletTwoPaneHost(
                twoPane = twoPane,
                selectedCardId = walletDetailCardId,
                onClearSelection = onClearWalletDetail,
              ) {
                WalletScreen(
                  viewModel = koinViewModel(viewModelStoreOwner = rootVmOwner),
                  onBack = { navController.popBackStack() },
                  onManage = onOpenManage,
                  onCard = { onOpenCard(it, true) },
                )
              }
            }
          }
        }
        composable<ManageWalletRoute> {
          ProvideCardHostVisibility(navController, this) {
            WalletTwoPaneHost(
              twoPane = twoPane,
              selectedCardId = walletDetailCardId,
              onClearSelection = onClearWalletDetail,
            ) {
              ManageWalletScreen(
                viewModel = koinViewModel(),
                onBack = { navController.popBackStack() },
                onCard = { onOpenCard(it, true) },
              )
            }
          }
        }
        composable<CardDetailRoute> { backStackEntry ->
          val route = backStackEntry.toRoute<CardDetailRoute>()
          val content: @Composable () -> Unit = {
            CardDetailScreen(
              viewModel = koinViewModel(key = route.cardId) { parametersOf(route.cardId) },
              onBack = { navController.popBackStack() },
              fallbackCardId = route.cardId,
            )
          }
          if (route.fromTile && sharedScope != null) {
            ProvideNavVisibility(this, content)
          } else {
            content()
          }
        }
        composable<HistoryRoute> {
          CompositionLocalProvider(LocalShowBack provides false) {
            HistoryScreen(
              viewModel = koinViewModel(viewModelStoreOwner = rootVmOwner),
              onBack = { navController.popBackStack() },
              onScan = onStartScan,
            )
          }
        }
        composable<InsightsRoute> {
          CompositionLocalProvider(LocalShowBack provides false) {
            ProvideCardHostVisibility(navController, this, allowWhatIf = true) {
              InsightsScreen(
                viewModel = koinViewModel(viewModelStoreOwner = rootVmOwner),
                onBack = { navController.popBackStack() },
                onWhatIf = {
                  if (currentDest?.hasRoute<WhatIfRoute>() != true) {
                    navController.navigate(WhatIfRoute) { launchSingleTop = true }
                  }
                },
                onCard = { onOpenCard(it, true) },
                onScan = onStartScan,
              )
            }
          }
        }
        composable<WhatIfRoute> {
          ProvideNavVisibility(this) {
            WalletTwoPaneHost(
              twoPane = twoPane,
              selectedCardId = whatIfDetailCardId,
              onClearSelection = onClearWhatIfDetail,
            ) {
              WhatIfScreen(
                viewModel = koinViewModel(),
                onBack = { navController.popBackStack() },
                onCard = { onOpenCard(it, true) },
              )
            }
          }
        }
        composable<SettingsRoute> {
          CompositionLocalProvider(LocalShowBack provides !rail) {
            SettingsTabHost(
              onBack = { navController.popBackStack() },
              onEditWallet = onOpenManage,
              onRedoSetup = {
                if (currentDest?.hasRoute<OnboardingRoute>() != true) {
                  navController.navigate(OnboardingRoute) { launchSingleTop = true }
                }
              },
              onOpenStatementPasswords = {
                if (currentDest?.hasRoute<StatementPasswordsRoute>() != true) {
                  navController.navigate(StatementPasswordsRoute) { launchSingleTop = true }
                }
              },
            )
          }
        }
        composable<StatementPasswordsRoute> {
          StatementPasswordsScreen(onBack = { navController.popBackStack() })
        }
        composable<OnboardingRoute> {
          OnboardingScreen(
            viewModel = koinViewModel(),
            onDone = { navController.popBackStack() },
          )
        }
      }
    }
  }
}

@Composable
private fun WalletTwoPaneHost(
  twoPane: Boolean,
  selectedCardId: String?,
  onClearSelection: () -> Unit,
  listContent: @Composable () -> Unit,
) {
  if (!twoPane) {
    listContent()
    return
  }
  val backState = rememberNavigationEventState(NavigationEventInfo.None)
  NavigationBackHandler(
    state = backState,
    isBackEnabled = selectedCardId != null,
    onBackCompleted = onClearSelection,
  )
  ListDetailPanes(
    list = listContent,
    detailKey = selectedCardId,
    detail =
      selectedCardId?.let { id ->
        {
          CompositionLocalProvider(LocalShowBack provides false) {
            CardDetailScreen(
              viewModel = koinViewModel(key = "pane-$id") { parametersOf(id) },
              onBack = onClearSelection,
              fallbackCardId = id,
            )
          }
        }
      },
  )
}
