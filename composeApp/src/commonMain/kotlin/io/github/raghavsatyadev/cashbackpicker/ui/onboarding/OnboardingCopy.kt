package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import androidx.compose.runtime.Composable
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_feat_caps_desc
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_feat_caps_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_feat_rank_desc
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_feat_rank_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_feat_redirect_desc
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_feat_redirect_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_features_eyebrow
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_features_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_features_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_eyebrow
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_gmail_action
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_gmail_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_gmail_failed
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_gmail_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_notif_action
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_notif_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_notif_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_restricted_action
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_restricted_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_restricted_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_sms_action
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_sms_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_sms_denied
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_sms_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_action
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_allowed
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_denied
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_eyebrow
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_not_now
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_reason_bill_desc
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_reason_bill_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_reason_cap_desc
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_reason_cap_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_reason_milestone_desc
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_reason_milestone_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_settings
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_notif_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ready_cta
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ready_eyebrow
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ready_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ready_subtitle_empty
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ready_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ready_title_empty
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_alerts
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_alerts_allowed
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_alerts_off
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_alerts_on
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_shortcuts
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_shortcuts_value
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_source_gmail
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_source_notifs
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_source_sms
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_tracking
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_tracking_connected
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_tracking_off
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_wallet_empty
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_wallet_count
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_wallet_eyebrow
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_wallet_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_wallet_title
import org.jetbrains.compose.resources.stringResource

/** Resolved localized strings for the CashbackPicker setup guide. */
internal data class OnboardingCopy(
  val featuresEyebrow: String,
  val featuresTitle: String,
  val featuresSubtitle: String,
  val featRankTitle: String,
  val featRankDesc: String,
  val featCapsTitle: String,
  val featCapsDesc: String,
  val featRedirectTitle: String,
  val featRedirectDesc: String,
  val walletEyebrow: String,
  val walletTitle: String,
  val walletSubtitle: String,
  val notifEyebrow: String,
  val notifTitle: String,
  val notifSubtitle: String,
  val notifAction: String,
  val notifAllowed: String,
  val notifNotNow: String,
  val notifDenied: String,
  val notifSettings: String,
  val notifReasonCapTitle: String,
  val notifReasonCapDesc: String,
  val notifReasonMilestoneTitle: String,
  val notifReasonMilestoneDesc: String,
  val notifReasonBillTitle: String,
  val notifReasonBillDesc: String,
  val importSetupEyebrow: String,
  val importSetupTitle: String,
  val importSetupSubtitle: String,
  val smsTitle: String,
  val smsBody: String,
  val smsAction: String,
  val smsDenied: String,
  val notifAccessTitle: String,
  val notifAccessBody: String,
  val notifAccessAction: String,
  val gmailTitle: String,
  val gmailBody: String,
  val gmailAction: String,
  val gmailFailed: String,
  val restrictedTitle: String,
  val restrictedBody: String,
  val restrictedAction: String,
  val readyEyebrow: String,
  val readyTitle: String,
  val readySubtitle: String,
  val readyCta: String,
  val summaryWalletLabel: String,
  val summaryWalletValue: String,
  val walletSet: Boolean,
  val summaryAlertsLabel: String,
  val summaryAlertsValue: String,
  val alertsSet: Boolean,
  val summaryTrackingLabel: String,
  val summaryTrackingValue: String,
  val trackingSet: Boolean,
  val summaryShortcutsLabel: String,
  val summaryShortcutsValue: String,
)

@Composable
internal fun rememberOnboardingCopy(
  state: OnboardingState,
  setupEnv: OnboardingSetupEnv,
): OnboardingCopy {
  val reminders = state.settings.reminders
  val anyAlertOn =
    reminders.capUsedUp || reminders.nearMilestone || reminders.feeWaiverAtRisk || reminders.billDue
  val alertsValue =
    when {
      setupEnv.notificationsAllowed && anyAlertOn -> stringResource(Res.string.onboard_summary_alerts_on)
      setupEnv.notificationsAllowed -> stringResource(Res.string.onboard_summary_alerts_allowed)
      else -> stringResource(Res.string.onboard_summary_alerts_off)
    }

  val smsName = stringResource(Res.string.onboard_summary_source_sms)
  val notifsName = stringResource(Res.string.onboard_summary_source_notifs)
  val gmailName = stringResource(Res.string.onboard_summary_source_gmail)
  val connectedSources = buildList {
    if (setupEnv.smsSupported && state.settings.tracking.sms && setupEnv.trackingStatus.smsGranted) add(smsName)
    if (setupEnv.trackingStatus.listenerOn) add(notifsName)
    if (state.settings.tracking.gmail) add(gmailName)
  }
  val trackingValue =
    if (connectedSources.isEmpty()) {
      stringResource(Res.string.onboard_summary_tracking_off)
    } else {
      stringResource(Res.string.onboard_summary_tracking_connected, connectedSources.joinToString(", "))
    }

  val hasCards = state.wallet.cards.isNotEmpty()

  return OnboardingCopy(
    featuresEyebrow = stringResource(Res.string.onboard_features_eyebrow),
    featuresTitle = stringResource(Res.string.onboard_features_title),
    featuresSubtitle = stringResource(Res.string.onboard_features_subtitle),
    featRankTitle = stringResource(Res.string.onboard_feat_rank_title),
    featRankDesc = stringResource(Res.string.onboard_feat_rank_desc),
    featCapsTitle = stringResource(Res.string.onboard_feat_caps_title),
    featCapsDesc = stringResource(Res.string.onboard_feat_caps_desc),
    featRedirectTitle = stringResource(Res.string.onboard_feat_redirect_title),
    featRedirectDesc = stringResource(Res.string.onboard_feat_redirect_desc),
    walletEyebrow = stringResource(Res.string.onboard_wallet_eyebrow),
    walletTitle = stringResource(Res.string.onboard_wallet_title),
    walletSubtitle = stringResource(Res.string.onboard_wallet_subtitle),
    notifEyebrow = stringResource(Res.string.onboard_notif_eyebrow),
    notifTitle = stringResource(Res.string.onboard_notif_title),
    notifSubtitle = stringResource(Res.string.onboard_notif_subtitle),
    notifAction = stringResource(Res.string.onboard_notif_action),
    notifAllowed = stringResource(Res.string.onboard_notif_allowed),
    notifNotNow = stringResource(Res.string.onboard_notif_not_now),
    notifDenied = stringResource(Res.string.onboard_notif_denied),
    notifSettings = stringResource(Res.string.onboard_notif_settings),
    notifReasonCapTitle = stringResource(Res.string.onboard_notif_reason_cap_title),
    notifReasonCapDesc = stringResource(Res.string.onboard_notif_reason_cap_desc),
    notifReasonMilestoneTitle = stringResource(Res.string.onboard_notif_reason_milestone_title),
    notifReasonMilestoneDesc = stringResource(Res.string.onboard_notif_reason_milestone_desc),
    notifReasonBillTitle = stringResource(Res.string.onboard_notif_reason_bill_title),
    notifReasonBillDesc = stringResource(Res.string.onboard_notif_reason_bill_desc),
    importSetupEyebrow = stringResource(Res.string.onboard_import_eyebrow),
    importSetupTitle = stringResource(Res.string.onboard_import_title),
    importSetupSubtitle = stringResource(Res.string.onboard_import_subtitle),
    smsTitle = stringResource(Res.string.onboard_import_sms_title),
    smsBody = stringResource(Res.string.onboard_import_sms_body),
    smsAction = stringResource(Res.string.onboard_import_sms_action),
    smsDenied = stringResource(Res.string.onboard_import_sms_denied),
    notifAccessTitle = stringResource(Res.string.onboard_import_notif_title),
    notifAccessBody = stringResource(Res.string.onboard_import_notif_body),
    notifAccessAction = stringResource(Res.string.onboard_import_notif_action),
    gmailTitle = stringResource(Res.string.onboard_import_gmail_title),
    gmailBody = stringResource(Res.string.onboard_import_gmail_body),
    gmailAction = stringResource(Res.string.onboard_import_gmail_action),
    gmailFailed = stringResource(Res.string.onboard_import_gmail_failed),
    restrictedTitle = stringResource(Res.string.onboard_import_restricted_title),
    restrictedBody = stringResource(Res.string.onboard_import_restricted_body),
    restrictedAction = stringResource(Res.string.onboard_import_restricted_action),
    readyEyebrow = stringResource(Res.string.onboard_ready_eyebrow),
    readyTitle =
      stringResource(
        if (hasCards) Res.string.onboard_ready_title else Res.string.onboard_ready_title_empty
      ),
    readySubtitle =
      stringResource(
        if (hasCards) Res.string.onboard_ready_subtitle else Res.string.onboard_ready_subtitle_empty
      ),
    readyCta = stringResource(Res.string.onboard_ready_cta),
    summaryWalletLabel = stringResource(Res.string.onboard_summary_wallet),
    summaryWalletValue =
      if (!hasCards) {
        stringResource(Res.string.onboard_summary_wallet_empty)
      } else {
        stringResource(
          Res.string.onboard_wallet_count,
          state.wallet.cards.size.toString(),
          state.wallet.apps.size.toString(),
        )
      },
    walletSet = hasCards,
    summaryAlertsLabel = stringResource(Res.string.onboard_summary_alerts),
    summaryAlertsValue = alertsValue,
    alertsSet = setupEnv.notificationsAllowed && anyAlertOn,
    summaryTrackingLabel = stringResource(Res.string.onboard_summary_tracking),
    summaryTrackingValue = trackingValue,
    trackingSet = connectedSources.isNotEmpty(),
    summaryShortcutsLabel = stringResource(Res.string.onboard_summary_shortcuts),
    summaryShortcutsValue = stringResource(Res.string.onboard_summary_shortcuts_value),
  )
}
