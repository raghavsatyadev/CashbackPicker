package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.onboarding.OnboardingIcons
import io.github.raghavsatyadev.appkit.onboarding.OnboardingMedia
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSetupItem
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSetupStatus
import io.github.raghavsatyadev.appkit.onboarding.OnboardingStep
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSummaryHighlight
import io.github.raghavsatyadev.appkit.onboarding.OnboardingVideoSource
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.ThemedLottie

/** The setup guide. Everyone sees every step; nothing here turns a feature on or off by itself. */
internal fun resolveOnboardingSteps(
  copy: OnboardingCopy,
  state: OnboardingState,
  onEvent: (OnboardingEvent) -> Unit,
  showRestricted: Boolean,
  syncStatus: CatalogSyncStatus,
  onRetrySync: () -> Unit,
  onOpenFullPicker: () -> Unit,
  setupEnv: OnboardingSetupEnv,
  setupActions: OnboardingSetupActions,
): List<OnboardingStep> {
  return listOf(
    OnboardingStep.WalkthroughStep(
      id = OnboardingStepIds.TOUR,
      eyebrow = copy.tourEyebrow,
      title = copy.tourTitle,
      subtitle = copy.tourSubtitle,
      media = OnboardingMedia.Graphic { CheckoutScannerGraphic(it) },
      highlights = listOf(copy.tourCheckout, copy.tourCaps, copy.tourImport),
    ),
    OnboardingStep.WalkthroughStep(
      id = OnboardingStepIds.WALLET,
      eyebrow = copy.walletEyebrow,
      title = copy.walletTitle,
      subtitle = copy.walletSubtitle,
      interactiveDemo = { mod ->
        OnboardingInlineWalletPicker(
          state = state,
          onEvent = onEvent,
          onOpenFullPicker = onOpenFullPicker,
          syncStatus = syncStatus,
          onRetrySync = onRetrySync,
          modifier = mod,
        )
      },
    ),
    checkoutSetupStep(copy, state, onEvent, setupEnv, setupActions),
    capsSetupStep(copy, state, setupEnv, setupActions),
    importSetupStep(copy, state, showRestricted, setupEnv, setupActions),
    OnboardingStep.WalkthroughStep(
      id = OnboardingStepIds.DEMO,
      eyebrow = copy.demoEyebrow,
      title = copy.demoTitle,
      subtitle = copy.demoSubtitle,
      media =
        OnboardingMedia.Video(
          source =
            OnboardingVideoSource(
              uri = "",
              title = copy.demoVideoTitle,
              subtitle = copy.demoVideoSubtitle,
              durationLabel = "0:08",
            ),
          fallbackGraphic = { CheckoutFlowStoryboardGraphic(it) },
        ),
      highlights = copy.demoBullets,
      interactiveDemo = { mod -> OnboardingLivePickDemo(state = state, modifier = mod) },
    ),
    OnboardingStep.ReadyStep(
      id = OnboardingStepIds.READY,
      eyebrow = copy.readyEyebrow,
      title = copy.readyTitle,
      subtitle = copy.readySubtitle,
      media =
        OnboardingMedia.Graphic { mod ->
          Box(mod.fillMaxSize(), contentAlignment = Alignment.Center) {
            ThemedLottie(LottieFiles.CELEBRATE, Modifier.size(180.dp))
          }
        },
      summaryItems =
        listOf(
          OnboardingSummaryHighlight(copy.summaryWalletLabel, copy.summaryWalletValue, OnboardingIcons.Check),
          OnboardingSummaryHighlight(copy.summaryIncludedLabel, copy.summaryIncludedValue, OnboardingIcons.Shield),
        ),
      primaryActionLabel = copy.readyCta,
    ),
  )
}

private fun checkoutSetupStep(
  copy: OnboardingCopy,
  state: OnboardingState,
  onEvent: (OnboardingEvent) -> Unit,
  setupEnv: OnboardingSetupEnv,
  setupActions: OnboardingSetupActions,
): OnboardingStep.SetupStep {
  val items = buildList {
    add(
      OnboardingSetupItem(
        id = "camera_qr",
        title = copy.cameraTitle,
        subtitle = copy.cameraBody,
        actionLabel = copy.cameraAction,
        status =
          if (state.settings.scanExplained) OnboardingSetupStatus.Completed
          else OnboardingSetupStatus.Pending,
        icon = OnboardingIcons.Shield,
        onAction = { onEvent(OnboardingEvent.ConfirmScanExplain) },
      )
    )
    if (setupEnv.canRequestTile) {
      add(
        OnboardingSetupItem(
          id = "qs_tile",
          title = copy.tileTitle,
          subtitle = copy.tileBody,
          actionLabel = copy.tileAction,
          status = if (setupEnv.tileAdded) OnboardingSetupStatus.Completed else OnboardingSetupStatus.Pending,
          icon = OnboardingIcons.Sparkle,
          onAction = setupActions.onRequestTile,
        )
      )
    }
    if (setupEnv.canPinWidget) {
      add(
        OnboardingSetupItem(
          id = "home_widget",
          title = copy.widgetTitle,
          subtitle = copy.widgetBody,
          actionLabel = copy.widgetAction,
          status = if (setupEnv.widgetPinned) OnboardingSetupStatus.Completed else OnboardingSetupStatus.Pending,
          icon = OnboardingIcons.Play,
          onAction = setupActions.onPinWidget,
        )
      )
    }
  }
  return OnboardingStep.SetupStep(
    id = OnboardingStepIds.SETUP_CHECKOUT,
    eyebrow = copy.checkoutSetupEyebrow,
    title = copy.checkoutSetupTitle,
    subtitle = copy.checkoutSetupSubtitle,
    media =
      OnboardingMedia.Video(
        source =
          OnboardingVideoSource(
            uri = "",
            title = copy.demoVideoTitle,
            subtitle = copy.demoVideoSubtitle,
            durationLabel = "0:06",
          ),
        fallbackGraphic = { CheckoutFlowStoryboardGraphic(it) },
      ),
    items = items,
  )
}

private fun capsSetupStep(
  copy: OnboardingCopy,
  state: OnboardingState,
  setupEnv: OnboardingSetupEnv,
  setupActions: OnboardingSetupActions,
): OnboardingStep.SetupStep {
  val reminders = state.settings.reminders
  return OnboardingStep.SetupStep(
    id = OnboardingStepIds.SETUP_CAPS,
    eyebrow = copy.capsSetupEyebrow,
    title = copy.capsSetupTitle,
    subtitle = copy.capsSetupSubtitle,
    media = OnboardingMedia.Graphic { CapMilestoneGraphic(it) },
    items =
      listOf(
        OnboardingSetupItem(
          id = "cap_alerts",
          title = copy.capAlertTitle,
          subtitle = copy.capAlertBody,
          actionLabel = copy.capsEnableLabel,
          status =
            if (reminders.capUsedUp && setupEnv.notificationsAllowed) OnboardingSetupStatus.Completed
            else OnboardingSetupStatus.Pending,
          icon = OnboardingIcons.Sparkle,
          onAction = setupActions.onEnableCapAlerts,
        ),
        OnboardingSetupItem(
          id = "milestone_alerts",
          title = copy.milestoneTitle,
          subtitle = copy.milestoneBody,
          actionLabel = copy.capsEnableLabel,
          status =
            if (reminders.nearMilestone && setupEnv.notificationsAllowed) OnboardingSetupStatus.Completed
            else OnboardingSetupStatus.Pending,
          icon = OnboardingIcons.Check,
          onAction = setupActions.onEnableMilestoneAlerts,
        ),
        OnboardingSetupItem(
          id = "bill_alerts",
          title = copy.billTitle,
          subtitle = copy.billBody,
          actionLabel = copy.capsEnableLabel,
          status =
            if (reminders.billDue && setupEnv.notificationsAllowed) OnboardingSetupStatus.Completed
            else OnboardingSetupStatus.Pending,
          icon = OnboardingIcons.Shield,
          onAction = setupActions.onEnableBillAlerts,
        ),
      ),
  )
}

private fun importSetupStep(
  copy: OnboardingCopy,
  state: OnboardingState,
  showRestricted: Boolean,
  setupEnv: OnboardingSetupEnv,
  setupActions: OnboardingSetupActions,
): OnboardingStep.SetupStep {
  val tracking = state.settings.tracking
  val items = buildList {
    if (setupEnv.gmailAvailable) {
      add(
        OnboardingSetupItem(
          id = "gmail",
          title = copy.gmailTitle,
          subtitle = copy.gmailBody,
          actionLabel = copy.gmailAction,
          status =
            when {
              tracking.gmail -> OnboardingSetupStatus.Completed
              setupEnv.gmailConnecting -> OnboardingSetupStatus.InProgress
              else -> OnboardingSetupStatus.Pending
            },
          icon = OnboardingIcons.Sparkle,
          onAction = setupActions.onConnectGmail,
        )
      )
    }
    add(
      OnboardingSetupItem(
        id = "notif_alerts",
        title = copy.notifTitle,
        subtitle = copy.notifBody,
        actionLabel = copy.notifAction,
        status =
          if (setupEnv.trackingStatus.listenerOn) OnboardingSetupStatus.Completed
          else OnboardingSetupStatus.Pending,
        icon = OnboardingIcons.Shield,
        onAction = setupActions.onOpenListenerSettings,
      )
    )
    add(
      OnboardingSetupItem(
        id = "sms_alerts",
        title = copy.smsTitle,
        subtitle = copy.smsBody,
        actionLabel = copy.smsAction,
        status =
          if (setupEnv.trackingStatus.smsGranted && tracking.sms) OnboardingSetupStatus.Completed
          else OnboardingSetupStatus.Pending,
        icon = OnboardingIcons.Check,
        onAction = setupActions.onRequestSms,
      )
    )
    if (showRestricted) {
      add(
        OnboardingSetupItem(
          id = "restricted",
          title = copy.restrictedTitle,
          subtitle = copy.restrictedBody,
          actionLabel = copy.restrictedAction,
          status = OnboardingSetupStatus.Pending,
          icon = OnboardingIcons.Warning,
          onAction = setupActions.onOpenAppInfo,
        )
      )
    }
  }
  return OnboardingStep.SetupStep(
    id = OnboardingStepIds.SETUP_IMPORT,
    eyebrow = copy.importSetupEyebrow,
    title = copy.importSetupTitle,
    subtitle = copy.importSetupSubtitle,
    media = OnboardingMedia.Graphic { OnDeviceSyncGraphic(it) },
    items = items,
  )
}
