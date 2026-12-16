@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.onboarding.OnboardingAnswers
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowLabels
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowScaffold
import io.github.raghavsatyadev.appkit.onboarding.rememberOnboardingFlowState
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeToggleButton
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSync
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.platform.LocalReminderAccess
import io.github.raghavsatyadev.cashbackpicker.platform.LocalSurfaceAccess
import io.github.raghavsatyadev.cashbackpicker.platform.LocalTrackingAccess
import io.github.raghavsatyadev.cashbackpicker.platform.TrackingStatus
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_back
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_continue
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ready_cta
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_skip
import io.github.raghavsatyadev.cashbackpicker.resources.theme_switch_to_dark
import io.github.raghavsatyadev.cashbackpicker.resources.theme_switch_to_light
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.track.GmailSync
import io.github.raghavsatyadev.cashbackpicker.track.ScanCoordinator
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Live platform capability snapshot for in-flow onboarding setup actions. */
@Immutable
data class OnboardingSetupEnv(
  val canRequestTile: Boolean = false,
  val tileAdded: Boolean = false,
  val canPinWidget: Boolean = false,
  val widgetPinned: Boolean = false,
  val notificationsAllowed: Boolean = false,
  val gmailAvailable: Boolean = false,
  val gmailConnecting: Boolean = false,
  val trackingStatus: TrackingStatus = TrackingStatus(),
)

/** Callbacks wired to platform bridges for in-flow onboarding setup steps. */
data class OnboardingSetupActions(
  val onRequestTile: () -> Unit = {},
  val onPinWidget: () -> Unit = {},
  val onEnableCapAlerts: () -> Unit = {},
  val onEnableMilestoneAlerts: () -> Unit = {},
  val onEnableBillAlerts: () -> Unit = {},
  val onConnectGmail: () -> Unit = {},
  val onOpenListenerSettings: () -> Unit = {},
  val onRequestSms: () -> Unit = {},
  val onOpenAppInfo: () -> Unit = {},
)

/**
 * Adaptive branching first-run setup powered by AppKit [OnboardingFlowScaffold].
 * Skippable at every step; skipping or finishing marks onboarding done and saves the chosen goal.
 */
@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel, onDone: () -> Unit) {
  val bridge = LocalPlatformBridge.current
  val trackingAccess = LocalTrackingAccess.current
  val reminderAccess = LocalReminderAccess.current
  val surfaceAccess = LocalSurfaceAccess.current
  val catalogSync = koinInject<CatalogSync>()
  val syncTrigger = koinInject<CatalogSyncTrigger>()
  val gmailSync = koinInject<GmailSync>()
  val scanCoordinator = koinInject<ScanCoordinator>()
  val syncStatus by catalogSync.status.collectAsStateWithLifecycle()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()

  var trackingStatus by remember { mutableStateOf(trackingAccess.status()) }
  var notificationsAllowed by remember { mutableStateOf(reminderAccess.notificationsAllowed()) }
  var tileAdded by remember { mutableStateOf(false) }
  var widgetPinned by remember { mutableStateOf(false) }
  var gmailConnecting by remember { mutableStateOf(false) }
  val showRestricted = remember(trackingAccess) { trackingAccess.restrictedLikely() }

  LifecycleResumeEffect(trackingAccess, reminderAccess) {
    trackingStatus = trackingAccess.status()
    notificationsAllowed = reminderAccess.notificationsAllowed()
    onPauseOrDispose {}
  }

  LaunchedEffect(Unit) { viewModel.onEvent(OnboardingEvent.InstalledApps(bridge.installedUpiApps())) }

  fun withNotifications(enable: () -> Unit) {
    if (notificationsAllowed) {
      enable()
    } else {
      reminderAccess.requestNotifications { granted ->
        notificationsAllowed = granted
        if (granted) enable()
      }
    }
  }

  val setupEnv =
    OnboardingSetupEnv(
      canRequestTile = surfaceAccess.canRequestTile(),
      tileAdded = tileAdded,
      canPinWidget = surfaceAccess.canPinWidget(),
      widgetPinned = widgetPinned,
      notificationsAllowed = notificationsAllowed,
      gmailAvailable = gmailSync.available,
      gmailConnecting = gmailConnecting,
      trackingStatus = trackingStatus,
    )

  val setupActions =
    OnboardingSetupActions(
      onRequestTile = { surfaceAccess.requestAddTile { tileAdded = it } },
      onPinWidget = {
        surfaceAccess.pinWidget()
        widgetPinned = true
      },
      onEnableCapAlerts = {
        withNotifications { viewModel.onEvent(OnboardingEvent.SetReminders { it.copy(capUsedUp = true) }) }
      },
      onEnableMilestoneAlerts = {
        withNotifications {
          viewModel.onEvent(OnboardingEvent.SetReminders { it.copy(nearMilestone = true, feeWaiverAtRisk = true) })
        }
      },
      onEnableBillAlerts = {
        withNotifications {
          viewModel.onEvent(OnboardingEvent.SetReminders { it.copy(billDue = true) })
        }
      },
      onConnectGmail = {
        if (!gmailConnecting) {
          gmailConnecting = true
          scope.launch {
            val ok = gmailSync.connect()
            gmailConnecting = false
            if (ok) {
              scanCoordinator.scheduleAutoScan()
              scanCoordinator.startOrResume(ScanSource.GMAIL, fullScan = false)
              withNotifications {
                viewModel.onEvent(OnboardingEvent.SetReminders { it.copy(txnDetected = true) })
              }
            }
          }
        }
      },
      onOpenListenerSettings = {
        viewModel.onEvent(OnboardingEvent.SetTracking { it.copy(notifications = true) })
        trackingAccess.openListenerSettings()
      },
      onRequestSms = {
        trackingAccess.requestSms { granted ->
          trackingStatus = trackingAccess.status()
          if (granted) {
            viewModel.onEvent(OnboardingEvent.SetTracking { it.copy(sms = true) })
            scanCoordinator.scheduleAutoScan()
            scanCoordinator.startOrResume(ScanSource.SMS, fullScan = false)
            withNotifications {
              viewModel.onEvent(OnboardingEvent.SetReminders { it.copy(txnDetected = true) })
            }
          }
        }
      },
      onOpenAppInfo = trackingAccess::openAppInfo,
    )

  OnboardingContent(
    state = state,
    onEvent = viewModel::onEvent,
    onSource = bridge::openUrl,
    onDone = {
      viewModel.onEvent(OnboardingEvent.Finish)
      onDone()
    },
    showRestricted = showRestricted,
    syncStatus = syncStatus,
    onRetrySync = syncTrigger::triggerSyncNow,
    setupEnv = setupEnv,
    setupActions = setupActions,
  )
}

@Composable
fun OnboardingContent(
  state: OnboardingState,
  onEvent: (OnboardingEvent) -> Unit,
  onSource: (String) -> Unit,
  onDone: () -> Unit,
  showRestricted: Boolean = false,
  initialPage: Int = 0,
  syncStatus: CatalogSyncStatus = CatalogSyncStatus(),
  onRetrySync: () -> Unit = {},
  setupEnv: OnboardingSetupEnv = OnboardingSetupEnv(),
  setupActions: OnboardingSetupActions = OnboardingSetupActions(),
) {
  var showFullCardSheet by remember { mutableStateOf(false) }
  val copy = rememberOnboardingCopy(state)
  val labels =
    OnboardingFlowLabels(
      back = stringResource(Res.string.onboard_back),
      next = stringResource(Res.string.onboard_continue),
      skip = stringResource(Res.string.onboard_skip),
      done = stringResource(Res.string.onboard_ready_cta),
    )

  val initialGoal = state.settings.onboardingGoal ?: OnboardingGoalIds.CHECKOUT_FAST
  val initialAnswers = remember(initialGoal) { OnboardingAnswers().withOption(OnboardingGoalIds.GOAL_STEP, initialGoal) }

  val flowState =
    rememberOnboardingFlowState(
      initialAnswers = initialAnswers,
      onComplete = { finalAnswers ->
        onEvent(OnboardingEvent.SaveGoal(finalAnswers.selectedOption(OnboardingGoalIds.GOAL_STEP)))
        onDone()
      },
    ) { answers ->
      resolveOnboardingSteps(
        answers = answers,
        copy = copy,
        state = state,
        onEvent = onEvent,
        showRestricted = showRestricted,
        syncStatus = syncStatus,
        onRetrySync = onRetrySync,
        onOpenFullPicker = { showFullCardSheet = true },
        setupEnv = setupEnv,
        setupActions = setupActions,
      )
    }

  LaunchedEffect(initialPage) {
    if (initialPage == Setup.Page.CARDS.ordinal) {
      flowState.jumpTo(OnboardingGoalIds.WALLET_STEP)
    }
  }

  OnboardingFlowScaffold(
    state = flowState,
    labels = labels,
    onSkip = {
      onEvent(OnboardingEvent.SaveGoal(flowState.answers.selectedOption(OnboardingGoalIds.GOAL_STEP)))
      onDone()
    },
    topBarTrailing = {
      ExpressiveThemeToggleButton(
        mode = state.settings.themeMode,
        onModeChange = { onEvent(OnboardingEvent.SetThemeMode(it)) },
        toLightLabel = stringResource(Res.string.theme_switch_to_light),
        toDarkLabel = stringResource(Res.string.theme_switch_to_dark),
      )
    },
  )

  if (showFullCardSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showFullCardSheet = false },
      sheetState = sheetState,
    ) {
      Box(Modifier.fillMaxSize().padding(bottom = 16.dp)) {
        SetupCards(state = state, onEvent = onEvent, onSource = onSource)
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingWelcomeLightPreview() {
  PreviewHost(dark = false) {
    OnboardingContent(state = sampleOnboardingState(), onEvent = {}, onSource = {}, onDone = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingWelcomeDarkPreview() {
  PreviewHost(dark = true) {
    OnboardingContent(state = sampleOnboardingState(), onEvent = {}, onSource = {}, onDone = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingCardsStepPreview() {
  PreviewHost(dark = false) {
    OnboardingContent(
      state = sampleOnboardingState(),
      onEvent = {},
      onSource = {},
      onDone = {},
      initialPage = Setup.Page.CARDS.ordinal,
    )
  }
}

fun sampleOnboardingState() =
  OnboardingState(
    loaded = true,
    wallet = PreviewFixtures.wallet,
    issuers = persistentListOf("HDFC Bank", "YES Bank"),
    cards = PreviewFixtures.cards,
    apps = PreviewFixtures.apps,
    installedIds = PreviewFixtures.installedIds,
    catalog = Catalog(version = 1, updatedOn = "2026-12-15", cards = PreviewFixtures.cards, apps = PreviewFixtures.apps),
  )
