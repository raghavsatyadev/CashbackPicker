package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import androidx.compose.runtime.Composable
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_caps_alert_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_caps_alert_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_caps_bill_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_caps_bill_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_caps_enable
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_caps_eyebrow
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_caps_milestone_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_caps_milestone_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_caps_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_caps_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_checkout_camera_action
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_checkout_camera_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_checkout_camera_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_checkout_eyebrow
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_checkout_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_checkout_tile_action
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_checkout_tile_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_checkout_tile_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_checkout_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_checkout_widget_action
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_checkout_widget_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_checkout_widget_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_demo_bullet_1
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_demo_bullet_2
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_demo_bullet_3
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_demo_eyebrow
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_demo_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_demo_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_demo_video_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_demo_video_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_goal_caps_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_goal_caps_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_goal_checkout_badge
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_goal_checkout_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_goal_checkout_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_goal_eyebrow
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_goal_import_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_goal_import_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_goal_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_goal_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_eyebrow
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_gmail_action
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_gmail_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_gmail_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_notif_action
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_notif_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_notif_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_restricted_action
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_restricted_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_restricted_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_sms_action
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_sms_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_sms_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_import_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ready_cta
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ready_eyebrow
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ready_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ready_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_caps_active
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_checkout_active
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_feature
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_goal
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_import_active
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_wallet
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_summary_wallet_empty
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_wallet_count
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_wallet_eyebrow
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_wallet_subtitle
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_wallet_title
import org.jetbrains.compose.resources.stringResource

/** Resolved localized strings for the adaptive CashbackPicker onboarding graph. */
internal data class OnboardingCopy(
  val goalEyebrow: String,
  val goalTitle: String,
  val goalSubtitle: String,
  val checkoutOptTitle: String,
  val checkoutOptBody: String,
  val checkoutBadge: String,
  val capsOptTitle: String,
  val capsOptBody: String,
  val importOptTitle: String,
  val importOptBody: String,
  val walletEyebrow: String,
  val walletTitle: String,
  val walletSubtitle: String,
  val checkoutSetupEyebrow: String,
  val checkoutSetupTitle: String,
  val checkoutSetupSubtitle: String,
  val cameraTitle: String,
  val cameraBody: String,
  val cameraAction: String,
  val tileTitle: String,
  val tileBody: String,
  val tileAction: String,
  val widgetTitle: String,
  val widgetBody: String,
  val widgetAction: String,
  val capsSetupEyebrow: String,
  val capsSetupTitle: String,
  val capsSetupSubtitle: String,
  val capAlertTitle: String,
  val capAlertBody: String,
  val milestoneTitle: String,
  val milestoneBody: String,
  val billTitle: String,
  val billBody: String,
  val capsEnableLabel: String,
  val importSetupEyebrow: String,
  val importSetupTitle: String,
  val importSetupSubtitle: String,
  val gmailTitle: String,
  val gmailBody: String,
  val gmailAction: String,
  val notifTitle: String,
  val notifBody: String,
  val notifAction: String,
  val smsTitle: String,
  val smsBody: String,
  val smsAction: String,
  val restrictedTitle: String,
  val restrictedBody: String,
  val restrictedAction: String,
  val demoEyebrow: String,
  val demoTitle: String,
  val demoSubtitle: String,
  val demoVideoTitle: String,
  val demoVideoSubtitle: String,
  val demoBullets: List<String>,
  val readyEyebrow: String,
  val readyTitle: String,
  val readySubtitle: String,
  val readyCta: String,
  val summaryGoalLabel: String,
  val summaryWalletLabel: String,
  val summaryWalletValue: String,
  val summaryFeatureLabel: String,
  val summaryCheckoutActive: String,
  val summaryCapsActive: String,
  val summaryImportActive: String,
)

@Composable
internal fun rememberOnboardingCopy(state: OnboardingState): OnboardingCopy =
  OnboardingCopy(
    goalEyebrow = stringResource(Res.string.onboard_goal_eyebrow),
    goalTitle = stringResource(Res.string.onboard_goal_title),
    goalSubtitle = stringResource(Res.string.onboard_goal_subtitle),
    checkoutOptTitle = stringResource(Res.string.onboard_goal_checkout_title),
    checkoutOptBody = stringResource(Res.string.onboard_goal_checkout_body),
    checkoutBadge = stringResource(Res.string.onboard_goal_checkout_badge),
    capsOptTitle = stringResource(Res.string.onboard_goal_caps_title),
    capsOptBody = stringResource(Res.string.onboard_goal_caps_body),
    importOptTitle = stringResource(Res.string.onboard_goal_import_title),
    importOptBody = stringResource(Res.string.onboard_goal_import_body),
    walletEyebrow = stringResource(Res.string.onboard_wallet_eyebrow),
    walletTitle = stringResource(Res.string.onboard_wallet_title),
    walletSubtitle = stringResource(Res.string.onboard_wallet_subtitle),
    checkoutSetupEyebrow = stringResource(Res.string.onboard_checkout_eyebrow),
    checkoutSetupTitle = stringResource(Res.string.onboard_checkout_title),
    checkoutSetupSubtitle = stringResource(Res.string.onboard_checkout_subtitle),
    cameraTitle = stringResource(Res.string.onboard_checkout_camera_title),
    cameraBody = stringResource(Res.string.onboard_checkout_camera_body),
    cameraAction = stringResource(Res.string.onboard_checkout_camera_action),
    tileTitle = stringResource(Res.string.onboard_checkout_tile_title),
    tileBody = stringResource(Res.string.onboard_checkout_tile_body),
    tileAction = stringResource(Res.string.onboard_checkout_tile_action),
    widgetTitle = stringResource(Res.string.onboard_checkout_widget_title),
    widgetBody = stringResource(Res.string.onboard_checkout_widget_body),
    widgetAction = stringResource(Res.string.onboard_checkout_widget_action),
    capsSetupEyebrow = stringResource(Res.string.onboard_caps_eyebrow),
    capsSetupTitle = stringResource(Res.string.onboard_caps_title),
    capsSetupSubtitle = stringResource(Res.string.onboard_caps_subtitle),
    capAlertTitle = stringResource(Res.string.onboard_caps_alert_title),
    capAlertBody = stringResource(Res.string.onboard_caps_alert_body),
    milestoneTitle = stringResource(Res.string.onboard_caps_milestone_title),
    milestoneBody = stringResource(Res.string.onboard_caps_milestone_body),
    billTitle = stringResource(Res.string.onboard_caps_bill_title),
    billBody = stringResource(Res.string.onboard_caps_bill_body),
    capsEnableLabel = stringResource(Res.string.onboard_caps_enable),
    importSetupEyebrow = stringResource(Res.string.onboard_import_eyebrow),
    importSetupTitle = stringResource(Res.string.onboard_import_title),
    importSetupSubtitle = stringResource(Res.string.onboard_import_subtitle),
    gmailTitle = stringResource(Res.string.onboard_import_gmail_title),
    gmailBody = stringResource(Res.string.onboard_import_gmail_body),
    gmailAction = stringResource(Res.string.onboard_import_gmail_action),
    notifTitle = stringResource(Res.string.onboard_import_notif_title),
    notifBody = stringResource(Res.string.onboard_import_notif_body),
    notifAction = stringResource(Res.string.onboard_import_notif_action),
    smsTitle = stringResource(Res.string.onboard_import_sms_title),
    smsBody = stringResource(Res.string.onboard_import_sms_body),
    smsAction = stringResource(Res.string.onboard_import_sms_action),
    restrictedTitle = stringResource(Res.string.onboard_import_restricted_title),
    restrictedBody = stringResource(Res.string.onboard_import_restricted_body),
    restrictedAction = stringResource(Res.string.onboard_import_restricted_action),
    demoEyebrow = stringResource(Res.string.onboard_demo_eyebrow),
    demoTitle = stringResource(Res.string.onboard_demo_title),
    demoSubtitle = stringResource(Res.string.onboard_demo_subtitle),
    demoVideoTitle = stringResource(Res.string.onboard_demo_video_title),
    demoVideoSubtitle = stringResource(Res.string.onboard_demo_video_subtitle),
    demoBullets =
      listOf(
        stringResource(Res.string.onboard_demo_bullet_1),
        stringResource(Res.string.onboard_demo_bullet_2),
        stringResource(Res.string.onboard_demo_bullet_3),
      ),
    readyEyebrow = stringResource(Res.string.onboard_ready_eyebrow),
    readyTitle = stringResource(Res.string.onboard_ready_title),
    readySubtitle = stringResource(Res.string.onboard_ready_subtitle),
    readyCta = stringResource(Res.string.onboard_ready_cta),
    summaryGoalLabel = stringResource(Res.string.onboard_summary_goal),
    summaryWalletLabel = stringResource(Res.string.onboard_summary_wallet),
    summaryWalletValue =
      if (state.wallet.cards.isEmpty() && state.wallet.apps.isEmpty()) {
        stringResource(Res.string.onboard_summary_wallet_empty)
      } else {
        stringResource(
          Res.string.onboard_wallet_count,
          state.wallet.cards.size.toString(),
          state.wallet.apps.size.toString(),
        )
      },
    summaryFeatureLabel = stringResource(Res.string.onboard_summary_feature),
    summaryCheckoutActive = stringResource(Res.string.onboard_summary_checkout_active),
    summaryCapsActive = stringResource(Res.string.onboard_summary_caps_active),
    summaryImportActive = stringResource(Res.string.onboard_summary_import_active),
  )
