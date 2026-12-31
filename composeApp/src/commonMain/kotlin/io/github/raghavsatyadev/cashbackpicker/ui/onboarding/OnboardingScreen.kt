@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyMotionSpecs
import io.github.raghavsatyadev.appkit.energy.EnergySheet
import io.github.raghavsatyadev.appkit.energy.EnergyThemeToggleButton
import io.github.raghavsatyadev.appkit.energy.fill
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowLabels
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowScaffold
import io.github.raghavsatyadev.appkit.onboarding.OnboardingIcons
import io.github.raghavsatyadev.appkit.onboarding.rememberOnboardingFlowState
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSync
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.platform.LocalReminderAccess
import io.github.raghavsatyadev.cashbackpicker.platform.LocalTrackingAccess
import io.github.raghavsatyadev.cashbackpicker.platform.TrackingStatus
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_back
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_continue
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ready_cta
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_skip
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_status_attention
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_status_done
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_status_not_started
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_status_required
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_status_setting_up
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_status_skipped
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_step_of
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
  val notificationsNeeded: Boolean = false,
  val notificationsAllowed: Boolean = false,
  val notificationsDenied: Boolean = false,
  val gmailAvailable: Boolean = false,
  val gmailConnecting: Boolean = false,
  val gmailFailed: Boolean = false,
  val smsDenied: Boolean = false,
  val trackingStatus: TrackingStatus = TrackingStatus(),
)

/** Callbacks wired to platform bridges for in-flow onboarding setup steps. */
data class OnboardingSetupActions(
  val onRequestNotifications: () -> Unit = {},
  val onOpenNotificationSettings: () -> Unit = {},
  val onConnectGmail: () -> Unit = {},
  val onOpenListenerSettings: () -> Unit = {},
  val onRequestSms: () -> Unit = {},
  val onOpenRestrictedHelp: () -> Unit = {},
)

/**
 * First-run setup flow powered by AppKit [OnboardingFlowScaffold].
 * Skippable at every step; skipping or finishing marks onboarding done.
 */
@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel, onDone: () -> Unit) {
  val bridge = LocalPlatformBridge.current
  val trackingAccess = LocalTrackingAccess.current
  val reminderAccess = LocalReminderAccess.current
  val catalogSync = koinInject<CatalogSync>()
  val syncTrigger = koinInject<CatalogSyncTrigger>()
  val gmailSync = koinInject<GmailSync>()
  val scanCoordinator = koinInject<ScanCoordinator>()
  val syncStatus by catalogSync.status.collectAsStateWithLifecycle()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()

  var trackingStatus by remember { mutableStateOf(trackingAccess.status()) }
  var showRestricted by remember { mutableStateOf(trackingAccess.restrictedLikely()) }
  var notificationsAllowed by remember { mutableStateOf(reminderAccess.notificationsAllowed()) }
  var notificationsDenied by rememberSaveable { mutableStateOf(false) }
  var gmailConnecting by remember { mutableStateOf(false) }
  var gmailFailed by rememberSaveable { mutableStateOf(false) }
  var smsDenied by rememberSaveable { mutableStateOf(false) }
  var restrictedSheetOpen by rememberSaveable { mutableStateOf(false) }

  LifecycleResumeEffect(trackingAccess, reminderAccess) {
    trackingStatus = trackingAccess.status()
    showRestricted = trackingAccess.restrictedLikely()
    val allowed = reminderAccess.notificationsAllowed()
    notificationsAllowed = allowed
    if (allowed) notificationsDenied = false
    if (trackingStatus.smsGranted) smsDenied = false
    if (trackingStatus.listenerOn) {
      viewModel.onEvent(OnboardingEvent.SetTracking { it.copy(notifications = true) })
    }
    onPauseOrDispose {}
  }

  LaunchedEffect(Unit) { viewModel.onEvent(OnboardingEvent.InstalledApps(bridge.installedUpiApps())) }

  val setupEnv =
    OnboardingSetupEnv(
      notificationsNeeded = reminderAccess.notificationsPermissionNeeded(),
      notificationsAllowed = notificationsAllowed,
      notificationsDenied = notificationsDenied,
      gmailAvailable = gmailSync.available,
      gmailConnecting = gmailConnecting,
      gmailFailed = gmailFailed,
      smsDenied = smsDenied,
      trackingStatus = trackingStatus,
    )

  val setupActions =
    OnboardingSetupActions(
      onRequestNotifications = {
        reminderAccess.requestNotifications { granted ->
          notificationsAllowed = granted
          notificationsDenied = !granted
          if (granted) {
            viewModel.onEvent(
              OnboardingEvent.SetReminders {
                it.copy(capUsedUp = true, nearMilestone = true, feeWaiverAtRisk = true, billDue = true)
              }
            )
          }
        }
      },
      onOpenNotificationSettings = reminderAccess::openNotificationSettings,
      onConnectGmail = {
        if (!gmailConnecting) {
          gmailConnecting = true
          gmailFailed = false
          scope.launch {
            val ok = gmailSync.connect()
            gmailConnecting = false
            gmailFailed = !ok
            if (ok) {
              scanCoordinator.scheduleAutoScan()
              scanCoordinator.startOrResume(ScanSource.GMAIL, fullScan = false)
              if (notificationsAllowed) {
                viewModel.onEvent(OnboardingEvent.SetReminders { it.copy(txnDetected = true) })
              }
            }
          }
        }
      },
      onOpenListenerSettings = {
        if (trackingStatus.listenerOn) {
          viewModel.onEvent(OnboardingEvent.SetTracking { it.copy(notifications = true) })
        }
        trackingAccess.openListenerSettings()
      },
      onRequestSms = {
        trackingAccess.requestSms { granted ->
          trackingStatus = trackingAccess.status()
          showRestricted = trackingAccess.restrictedLikely()
          smsDenied = !granted
          if (granted) {
            viewModel.onEvent(OnboardingEvent.SetTracking { it.copy(sms = true) })
            scanCoordinator.scheduleAutoScan()
            scanCoordinator.startOrResume(ScanSource.SMS, fullScan = false)
            if (notificationsAllowed) {
              viewModel.onEvent(OnboardingEvent.SetReminders { it.copy(txnDetected = true) })
            }
          } else if (showRestricted) {
            restrictedSheetOpen = true
          }
        }
      },
      onOpenRestrictedHelp = { restrictedSheetOpen = true },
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
    onOpenAppInfo = trackingAccess::openAppInfo,
    restrictedSheetOpen = restrictedSheetOpen,
    onDismissRestrictedSheet = { restrictedSheetOpen = false },
  )
}

@Composable
fun OnboardingContent(
  state: OnboardingState,
  onEvent: (OnboardingEvent) -> Unit,
  onSource: (String) -> Unit,
  onDone: () -> Unit,
  showRestricted: Boolean = false,
  initialStepId: String? = null,
  syncStatus: CatalogSyncStatus = CatalogSyncStatus(),
  onRetrySync: () -> Unit = {},
  setupEnv: OnboardingSetupEnv = OnboardingSetupEnv(),
  setupActions: OnboardingSetupActions = OnboardingSetupActions(),
  onOpenAppInfo: () -> Unit = {},
  restrictedSheetOpen: Boolean = false,
  onDismissRestrictedSheet: () -> Unit = {},
) {
  var showFullCardSheet by rememberSaveable { mutableStateOf(false) }
  val copy = rememberOnboardingCopy(state, setupEnv)
  val stepTemplate = stringResource(Res.string.onboard_step_of)
  val labels =
    OnboardingFlowLabels(
      back = stringResource(Res.string.onboard_back),
      next = stringResource(Res.string.onboard_continue),
      skip = stringResource(Res.string.onboard_skip),
      done = stringResource(Res.string.onboard_ready_cta),
      stepOf = { current, count ->
        stepTemplate.replace("%1\$s", "$current").replace("%2\$s", "$count")
      },
      required = stringResource(Res.string.onboard_status_required),
      settingUp = stringResource(Res.string.onboard_status_setting_up),
      completed = stringResource(Res.string.onboard_status_done),
      skipped = stringResource(Res.string.onboard_status_skipped),
      needsAttention = stringResource(Res.string.onboard_status_attention),
      notStarted = stringResource(Res.string.onboard_status_not_started),
    )

  val flowState =
    rememberOnboardingFlowState(
      onComplete = { onDone() },
    ) {
      resolveOnboardingSteps(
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

  LaunchedEffect(initialStepId) {
    if (initialStepId != null) {
      flowState.jumpTo(initialStepId)
    }
  }

  OnboardingFlowScaffold(
    state = flowState,
    labels = labels,
    onSkip = onDone,
    topBarTrailing = {
      EnergyThemeToggleButton(
        mode = state.settings.themeMode,
        onModeChange = { onEvent(OnboardingEvent.SetThemeMode(it)) },
        toLightLabel = stringResource(Res.string.theme_switch_to_light),
        toDarkLabel = stringResource(Res.string.theme_switch_to_dark),
      )
    },
    progressBar = { currentIndex, stepCount, contentDesc, mod ->
      val safeCount = stepCount.coerceAtLeast(1)
      val fill = remember { EnergyHue.Emerald.fill() }
      val track = MaterialTheme.colorScheme.surfaceContainerHighest
      Row(
        modifier = mod.semantics { contentDescription = contentDesc },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        repeat(safeCount) { index ->
          val active = index == currentIndex
          val done = index < currentIndex
          val weight by animateFloatAsState(if (active) 2.2f else 1f, EnergyMotionSpecs.spatial(fast = true), label = "ob-seg")
          Box(
            modifier =
              Modifier.weight(weight)
                .height(6.dp)
                .clip(CircleShape)
                .let { m ->
                  when {
                    active -> m.background(Brush.horizontalGradient(fill))
                    done -> m.background(EnergyHue.Emerald.core.copy(alpha = 0.55f))
                    else -> m.background(track)
                  }
                }
          )
        }
      }
    },
    primaryButton = { ctaLabel, enabled, showArrow, onClick ->
      EnergyButton(
        onClick = onClick,
        enabled = enabled,
        hue = EnergyHue.Emerald,
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().heightIn(min = 52.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = ctaLabel,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (showArrow) {
            Icon(
              imageVector = OnboardingIcons.ArrowForward,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    },
  )

  if (showFullCardSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    EnergySheet(
      onDismissRequest = { showFullCardSheet = false },
      sheetState = sheetState,
    ) {
      Box(Modifier.fillMaxSize().padding(bottom = 16.dp)) {
        SetupCards(state = state, onEvent = onEvent, onSource = onSource)
      }
    }
  }

  if (restrictedSheetOpen) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    EnergySheet(
      onDismissRequest = onDismissRestrictedSheet,
      sheetState = sheetState,
    ) {
      RestrictedPageContent(
        allowed = !showRestricted,
        onOpenAppInfo = onOpenAppInfo,
        onCheck = setupActions.onOpenListenerSettings,
        modifier = Modifier.padding(bottom = 16.dp),
      )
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
      initialStepId = OnboardingStepIds.WALLET,
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingNotificationsStepDarkPreview() {
  PreviewHost(dark = true) {
    OnboardingContent(
      state = sampleOnboardingState(),
      onEvent = {},
      onSource = {},
      onDone = {},
      initialStepId = OnboardingStepIds.NOTIFICATIONS,
      setupEnv = OnboardingSetupEnv(notificationsNeeded = true),
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingTrackingStepLightPreview() {
  PreviewHost(dark = false) {
    OnboardingContent(
      state = sampleOnboardingState(),
      onEvent = {},
      onSource = {},
      onDone = {},
      showRestricted = true,
      initialStepId = OnboardingStepIds.TRACKING,
      setupEnv = OnboardingSetupEnv(gmailAvailable = true),
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingReadyStepDarkPreview() {
  PreviewHost(dark = true) {
    OnboardingContent(
      state = sampleOnboardingState(),
      onEvent = {},
      onSource = {},
      onDone = {},
      initialStepId = OnboardingStepIds.READY,
      setupEnv = OnboardingSetupEnv(notificationsAllowed = true),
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
