package io.github.raghavsatyadev.cashbackpicker.screenshots

import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStage
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.sampleScannedState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.ui.history.HistoryContent
import io.github.raghavsatyadev.cashbackpicker.ui.history.HistoryUiState
import io.github.raghavsatyadev.cashbackpicker.ui.history.sampleHistoryState
import io.github.raghavsatyadev.cashbackpicker.ui.home.HomeContent
import io.github.raghavsatyadev.cashbackpicker.ui.home.HomeUiState
import io.github.raghavsatyadev.cashbackpicker.ui.home.sampleHomeState
import io.github.raghavsatyadev.cashbackpicker.ui.insights.InsightsContent
import io.github.raghavsatyadev.cashbackpicker.ui.insights.sampleInsightsState
import io.github.raghavsatyadev.cashbackpicker.ui.onboarding.OnboardingContent
import io.github.raghavsatyadev.cashbackpicker.ui.onboarding.OnboardingStepIds
import io.github.raghavsatyadev.cashbackpicker.ui.onboarding.sampleOnboardingState
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.ParseProblem
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.RecommendContent
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.RecommendUiState
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.RecommendNotesSample
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.PlainPaySample
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.sampleNoCardListState
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.samplePersonState
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.sampleRecommendState
import io.github.raghavsatyadev.cashbackpicker.ui.settings.SettingsContent
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.CardDetailContent
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.WalletContent
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.sampleCardDetailState
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.sampleWalletState
import io.github.raghavsatyadev.cashbackpicker.ui.whatif.WhatIfContent
import io.github.raghavsatyadev.cashbackpicker.ui.whatif.sampleWhatIfState

@Composable
private fun Home(state: HomeUiState, syncStatus: CatalogSyncStatus = CatalogSyncStatus()) {
  ScreenHost {
    HomeContent(
      state = state,
      snackbar = remember { SnackbarHostState() },
      onScan = {},
      onPickImage = {},
      onPaste = {},
      onWallet = {},
      onHistory = {},
      syncStatus = syncStatus,
    )
  }
}

/** Home: scan hero, this month's card and recent payments. */
@PreviewTest @ScreenPreviews @Composable fun HomeScreenshot() = Home(sampleHomeState())

/** Home before any card is added: the set-up prompt. */
@PreviewTest
@ScreenPreviews
@Composable
fun HomeEmptyWalletScreenshot() = Home(HomeUiState(walletEmpty = true))

/** Home with cards in the wallet but no card list: a retry instead of the set-up prompt. */
@PreviewTest
@ScreenPreviews
@Composable
fun HomeNoCardListScreenshot() =
  Home(HomeUiState(walletEmpty = false, catalogMissing = true), CatalogSyncStatus(CatalogSyncStage.FAILED))

/** Recommend: payee header, best-pick hero and the runner-up options. */
@PreviewTest
@ScreenPreviews
@Composable
fun RecommendScreenshot() {
  ScreenHost {
    RecommendContent(
      sampleRecommendState(),
      isDebug = false,
      onEvent = {},
      onBack = {},
      onWallet = {},
      onSource = {},
    )
  }
}

/** Recommend right after scanning a shop QR with no amount. */
@PreviewTest
@ScreenPreviews
@Composable
fun RecommendScannedScreenshot() {
  ScreenHost {
    RecommendContent(sampleScannedState(), isDebug = false, onEvent = {}, onBack = {}, onWallet = {}, onSource = {})
  }
}

/** The same screen with the payee's "Change" open. */
@PreviewTest
@ScreenPreviews
@Composable
fun RecommendPayeeOpenScreenshot() {
  ScreenHost {
    RecommendContent(
      sampleScannedState(),
      isDebug = false,
      onEvent = {},
      onBack = {},
      onWallet = {},
      onSource = {},
      payeeOpen = true,
    )
  }
}

/** Recommend for a person when nothing earns: the plain pay button still shows. */
@PreviewTest
@ScreenPreviews
@Composable
fun RecommendPersonScreenshot() {
  ScreenHost {
    RecommendContent(samplePersonState(), isDebug = false, onEvent = {}, onBack = {}, onWallet = {}, onSource = {})
  }
}

/** The card list was never downloaded: the reason, a retry, and the plain pay button. */
@PreviewTest
@ScreenPreviews
@Composable
fun RecommendNoCardListScreenshot() {
  ScreenHost {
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

/** The plain pay card's states and the payment app picker. */
@PreviewTest
@ScreenPreviews
@Composable
fun PlainPayScreenshot() {
  ScreenHost { PlainPaySample() }
}

/** Notes for an app this phone doesn't have and for a QR read from a photo. */
@PreviewTest
@ScreenPreviews
@Composable
fun RecommendNotesScreenshot() {
  ScreenHost { RecommendNotesSample() }
}

/** Recommend for a QR that isn't a UPI payment. */
@PreviewTest
@ScreenPreviews
@Composable
fun RecommendInvalidQrScreenshot() {
  ScreenHost {
    RecommendContent(
      RecommendUiState(problem = ParseProblem.NOT_UPI),
      isDebug = false,
      onEvent = {},
      onBack = {},
      onWallet = {},
      onSource = {},
    )
  }
}

/** Wallet: unified focus deck with live card analytics and `Cards | Insights` mode toggle. */
@PreviewTest
@ScreenPreviews
@Composable
fun WalletScreenshot() {
  ScreenHost {
    WalletContent(
      sampleWalletState(),
      insightsState = sampleInsightsState(),
      onBack = {},
      onManage = {},
    )
  }
}

/** Card detail: art hero, progress, rules and sources. */
@PreviewTest
@ScreenPreviews
@Composable
fun CardDetailScreenshot() {
  ScreenHost {
    CardDetailContent(
      sampleCardDetailState(),
      onBack = {},
      onSource = {},
      onReport = {},
      onEvent = {},
    )
  }
}

/** Insights: month summary, streak, per-card analytics and categories. */
@PreviewTest
@ScreenPreviews
@Composable
fun InsightsScreenshot() {
  ScreenHost {
    InsightsContent(
      sampleInsightsState(),
      remember { SnackbarHostState() },
      onEvent = {},
      onExport = {},
      onBack = {},
    )
  }
}

/** What-if: what other cards would have earned this month. */
@PreviewTest
@ScreenPreviews
@Composable
fun WhatIfScreenshot() {
  ScreenHost { WhatIfContent(sampleWhatIfState(), onBack = {}, onCard = {}) }
}

/** History with payments, and the empty state. */
@PreviewTest
@ScreenPreviews
@Composable
fun HistoryScreenshot() {
  ScreenHost { HistoryContent(sampleHistoryState(), onQuery = {}, onBack = {}) }
}

@PreviewTest
@ScreenPreviews
@Composable
fun HistoryEmptyScreenshot() {
  ScreenHost { HistoryContent(HistoryUiState(hasAny = false), onQuery = {}, onBack = {}) }
}

/** Settings. */
@PreviewTest
@ScreenPreviews
@Composable
fun SettingsScreenshot() {
  ScreenHost {
    SettingsContent(PreviewFixtures.sampleSettings, onEvent = {}, onBack = {}, onEditWallet = {})
  }
}

/** Onboarding: the first page, and the pick-your-cards page. */
@PreviewTest
@ScreenPreviews
@Composable
fun OnboardingWelcomeScreenshot() {
  ScreenHost {
    OnboardingContent(sampleOnboardingState(), onEvent = {}, onSource = {}, onDone = {})
  }
}

@PreviewTest
@ScreenPreviews
@Composable
fun OnboardingCardsScreenshot() {
  ScreenHost {
    OnboardingContent(
      sampleOnboardingState(),
      onEvent = {},
      onSource = {},
      onDone = {},
      initialStepId = OnboardingStepIds.WALLET,
    )
  }
}
