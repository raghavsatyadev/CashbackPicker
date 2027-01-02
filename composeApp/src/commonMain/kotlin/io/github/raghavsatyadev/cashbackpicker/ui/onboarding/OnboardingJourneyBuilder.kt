package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergySheet
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFeature
import io.github.raghavsatyadev.appkit.onboarding.OnboardingIcons
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSetupItem
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSetupStatus
import io.github.raghavsatyadev.appkit.onboarding.OnboardingStep
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSummaryHighlight
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.platform.TrackingStatus
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.sms_disclosure_allow
import io.github.raghavsatyadev.cashbackpicker.resources.sms_disclosure_body
import io.github.raghavsatyadev.cashbackpicker.resources.sms_disclosure_title
import io.github.raghavsatyadev.cashbackpicker.ui.components.EmptyState
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import org.jetbrains.compose.resources.stringResource

/** Live platform capability snapshot for in-flow onboarding setup actions. */
@Immutable
data class OnboardingSetupEnv(
  val smsSupported: Boolean = true,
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

/** Prominent pre-permission SMS disclosure sheet shown ahead of `READ_SMS`/`RECEIVE_SMS`. */
@Composable
internal fun OnboardingSmsDisclosureSheet(
  onDismiss: () -> Unit,
  onAllow: () -> Unit,
) {
  EnergySheet(onDismissRequest = onDismiss) {
    EmptyState(
      lottie = LottieFiles.ONBOARD_WALLET,
      title = stringResource(Res.string.sms_disclosure_title),
      body = stringResource(Res.string.sms_disclosure_body),
      action = stringResource(Res.string.sms_disclosure_allow),
      onAction = onAllow,
      modifier = Modifier.padding(bottom = 24.dp),
    )
  }
}

/** Builds the first-run onboarding steps. All setup runs in-flow and every step is skippable. */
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
): List<OnboardingStep> = buildList {
  add(featuresStep(copy))
  add(walletStep(copy, state, onEvent, syncStatus, onRetrySync, onOpenFullPicker))
  if (setupEnv.notificationsNeeded) {
    add(notificationsStep(copy, setupEnv, setupActions))
  }
  add(trackingStep(copy, state, showRestricted, setupEnv, setupActions))
  add(readyStep(copy))
}

private fun featuresStep(copy: OnboardingCopy): OnboardingStep.WalkthroughStep =
  OnboardingStep.WalkthroughStep(
    id = OnboardingStepIds.FEATURES,
    eyebrow = copy.featuresEyebrow,
    title = copy.featuresTitle,
    subtitle = copy.featuresSubtitle,
    features =
      listOf(
        OnboardingFeature(copy.featRankTitle, copy.featRankDesc, OnboardingIcons.Sparkle),
        OnboardingFeature(copy.featCapsTitle, copy.featCapsDesc, OnboardingIcons.Check),
        OnboardingFeature(copy.featRedirectTitle, copy.featRedirectDesc, OnboardingIcons.Shield),
      ),
  )

private fun walletStep(
  copy: OnboardingCopy,
  state: OnboardingState,
  onEvent: (OnboardingEvent) -> Unit,
  syncStatus: CatalogSyncStatus,
  onRetrySync: () -> Unit,
  onOpenFullPicker: () -> Unit,
): OnboardingStep.CustomStep =
  OnboardingStep.CustomStep(
    id = OnboardingStepIds.WALLET,
    eyebrow = copy.walletEyebrow,
    title = copy.walletTitle,
    subtitle = copy.walletSubtitle,
  ) {
    OnboardingInlineWalletPicker(
      state = state,
      onEvent = onEvent,
      onOpenFullPicker = onOpenFullPicker,
      syncStatus = syncStatus,
      onRetrySync = onRetrySync,
    )
  }

private fun notificationsStep(
  copy: OnboardingCopy,
  setupEnv: OnboardingSetupEnv,
  setupActions: OnboardingSetupActions,
): OnboardingStep.PermissionStep =
  OnboardingStep.PermissionStep(
    id = OnboardingStepIds.NOTIFICATIONS,
    eyebrow = copy.notifEyebrow,
    title = copy.notifTitle,
    subtitle = copy.notifSubtitle,
    granted = setupEnv.notificationsAllowed,
    actionLabel = copy.notifAction,
    onRequest = setupActions.onRequestNotifications,
    reasons =
      listOf(
        OnboardingFeature(copy.notifReasonCapTitle, copy.notifReasonCapDesc, OnboardingIcons.Sparkle),
        OnboardingFeature(copy.notifReasonMilestoneTitle, copy.notifReasonMilestoneDesc, OnboardingIcons.Check),
        OnboardingFeature(copy.notifReasonBillTitle, copy.notifReasonBillDesc, OnboardingIcons.Shield),
      ),
    required = false,
    grantedLabel = copy.notifAllowed,
    notNowLabel = copy.notifNotNow,
    deniedMessage = if (setupEnv.notificationsDenied && !setupEnv.notificationsAllowed) copy.notifDenied else null,
    settingsLabel = copy.notifSettings,
    onOpenSettings = setupActions.onOpenNotificationSettings,
  )

private fun trackingStep(
  copy: OnboardingCopy,
  state: OnboardingState,
  showRestricted: Boolean,
  setupEnv: OnboardingSetupEnv,
  setupActions: OnboardingSetupActions,
): OnboardingStep.SetupStep {
  val tracking = state.settings.tracking
  val items = buildList {
    if (setupEnv.smsSupported) {
      add(
        OnboardingSetupItem(
          id = "sms_alerts",
          title = copy.smsTitle,
          subtitle = copy.smsBody,
          actionLabel = copy.smsAction,
          status =
            when {
              setupEnv.trackingStatus.smsGranted && tracking.sms -> OnboardingSetupStatus.Completed
              setupEnv.smsDenied -> OnboardingSetupStatus.NeedsAttention(copy.smsDenied)
              else -> OnboardingSetupStatus.Pending
            },
          icon = OnboardingIcons.Check,
          onAction = setupActions.onRequestSms,
        )
      )
    }
    add(
      OnboardingSetupItem(
        id = "notif_alerts",
        title = copy.notifAccessTitle,
        subtitle = copy.notifAccessBody,
        actionLabel = copy.notifAccessAction,
        status =
          if (setupEnv.trackingStatus.listenerOn) OnboardingSetupStatus.Completed
          else OnboardingSetupStatus.Pending,
        icon = OnboardingIcons.Shield,
        onAction = setupActions.onOpenListenerSettings,
      )
    )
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
              setupEnv.gmailFailed -> OnboardingSetupStatus.NeedsAttention(copy.gmailFailed)
              else -> OnboardingSetupStatus.Pending
            },
          icon = OnboardingIcons.Sparkle,
          onAction = setupActions.onConnectGmail,
        )
      )
    }
    if (showRestricted) {
      add(
        OnboardingSetupItem(
          id = "restricted",
          title = copy.restrictedTitle,
          subtitle = copy.restrictedBody,
          actionLabel = copy.restrictedAction,
          status = OnboardingSetupStatus.Pending,
          icon = OnboardingIcons.Warning,
          onAction = setupActions.onOpenRestrictedHelp,
        )
      )
    }
  }
  return OnboardingStep.SetupStep(
    id = OnboardingStepIds.TRACKING,
    eyebrow = copy.importSetupEyebrow,
    title = copy.importSetupTitle,
    subtitle = copy.importSetupSubtitle,
    items = items,
  )
}

/** Only rows that are really set up get a check mark. */
private fun checkIf(done: Boolean) = if (done) OnboardingIcons.Check else null

private fun readyStep(copy: OnboardingCopy): OnboardingStep.ReadyStep =
  OnboardingStep.ReadyStep(
    id = OnboardingStepIds.READY,
    eyebrow = copy.readyEyebrow,
    title = copy.readyTitle,
    subtitle = copy.readySubtitle,
    summaryItems =
      listOf(
        OnboardingSummaryHighlight(copy.summaryWalletLabel, copy.summaryWalletValue, checkIf(copy.walletSet)),
        OnboardingSummaryHighlight(copy.summaryAlertsLabel, copy.summaryAlertsValue, checkIf(copy.alertsSet)),
        OnboardingSummaryHighlight(copy.summaryTrackingLabel, copy.summaryTrackingValue, checkIf(copy.trackingSet)),
        OnboardingSummaryHighlight(copy.summaryShortcutsLabel, copy.summaryShortcutsValue, icon = null),
      ),
    primaryActionLabel = copy.readyCta,
  )
