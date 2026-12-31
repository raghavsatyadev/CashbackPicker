package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.missing_app_rate
import io.github.raghavsatyadev.cashbackpicker.resources.missing_app_rupees
import io.github.raghavsatyadev.cashbackpicker.resources.missing_app_title
import io.github.raghavsatyadev.cashbackpicker.resources.photo_qr_limit
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_channel_instore
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_channel_online
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_no_card_list
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_no_credit_note
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_no_merchant_code
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_no_options
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_person_guess_note
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_person_note
import io.github.raghavsatyadev.cashbackpicker.rules.CapAdvisor
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.rules.Recommendation
import io.github.raghavsatyadev.cashbackpicker.rules.SpendChannel
import io.github.raghavsatyadev.cashbackpicker.ui.components.SpendContextRow
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.spendContextLabelRes
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.upi.QrOrigin
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** UPI apps refuse a QR picked from photos above this many rupees. */
internal const val PHOTO_QR_LIMIT = 2000.0

@Composable
internal fun Note(text: String, modifier: Modifier = Modifier) {
  GlassPanel(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = MaterialTheme.shapes.large,
    modifier = modifier.fillMaxWidth(),
  ) {
    Text(
      text,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
    )
  }
}

/** Where and how the money is spent, inside the payee header's "Change". */
@Composable
internal fun SpendDetails(state: RecommendUiState, onEvent: (RecommendEvent) -> Unit) {
  if (state.recommendation?.guess?.kind != PayeeKind.SHOP) return
  SpendContextRow(
    contexts = state.availableContexts,
    selectedId = state.selectedContextId,
    onSelect = { onEvent(RecommendEvent.PickContext(it)) },
  )
  SpendChannelToggle(selected = state.channel, onSelect = { onEvent(RecommendEvent.SetChannel(it)) })
}

/** The spending choices that differ from a plain in-store payment. */
@Composable
internal fun RecommendUiState.spendExtras(): List<String> {
  if (recommendation?.guess?.kind != PayeeKind.SHOP) return emptyList()
  return buildList {
    availableContexts
      .firstOrNull { it.id == selectedContextId && !it.default }
      ?.let { add(stringResource(spendContextLabelRes(it))) }
    if (channel == SpendChannel.ONLINE) add(stringResource(Res.string.recommend_channel_online))
  }
}

/** Why the pick is what it is: below the pay button, so it never pushes it off the screen. */
@Composable
internal fun RecommendNotes(state: RecommendUiState, modifier: Modifier = Modifier) {
  val rec = state.recommendation ?: return
  val best = rec.options.firstOrNull()
  Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    CapAdvisor.advise(rec, state.amount)?.let { CapAdviceLine(it) }
    if (state.origin == QrOrigin.PHOTO && !state.reusePhoto) Note(stringResource(Res.string.photo_qr_limit))
    rec.betterMissing?.let { MissingAppNote(it, best) }
    // With nothing to rank, the plain pay card already says why.
    if (best != null && rec.creditNotAllowed) Note(stringResource(rec.personNote()))
    if (best != null && OptionWarning.NO_MERCHANT_CODE in best.warnings) {
      Note(stringResource(Res.string.recommend_no_merchant_code))
    }
    if (best != null && rec.shopRefusesCredit) Note(stringResource(Res.string.recommend_no_credit_note))
    state.lastTime?.let { LastTimeLine(it) }
  }
}

/** Without a merchant code "person" is only our guess, so the note doesn't state it as a fact. */
private fun Recommendation.personNote(): StringResource =
  if (guess.confidence == Confidence.GUESS) Res.string.recommend_person_guess_note else Res.string.recommend_person_note

/** The one line the plain pay card opens with when no reward applies. */
@Composable
internal fun Recommendation.noRewardReason(catalogMissing: Boolean): String? =
  when {
    options.isNotEmpty() -> null
    creditNotAllowed -> stringResource(personNote())
    catalogMissing -> stringResource(Res.string.recommend_no_card_list)
    shopRefusesCredit -> stringResource(Res.string.recommend_no_credit_note)
    betterMissing != null -> null
    else -> stringResource(Res.string.recommend_no_options)
  }

@Composable
internal fun SpendChannelToggle(selected: SpendChannel, onSelect: (SpendChannel) -> Unit) {
  val channels = SpendChannel.entries
  SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
    channels.forEachIndexed { index, ch ->
      SegmentedButton(
        selected = selected == ch,
        onClick = { onSelect(ch) },
        shape = SegmentedButtonDefaults.itemShape(index = index, count = channels.size),
      ) {
        Text(
          stringResource(
            when (ch) {
              SpendChannel.IN_STORE -> Res.string.recommend_channel_instore
              SpendChannel.ONLINE -> Res.string.recommend_channel_online
            }
          ),
          maxLines = 1,
        )
      }
    }
  }
}

/**
 * "supermoney isn't on this phone. Axis would earn ₹30 more through it." Explains why the pick
 * above isn't the highest-earning way, without asking for an install in the middle of a payment.
 */
@Composable
internal fun MissingAppNote(missing: PayOption, best: PayOption?, modifier: Modifier = Modifier) {
  val app = missing.appName ?: return
  val with = missing.cardName ?: app
  val reward = missing.rewardRupees
  GlassPanel(
    color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    shape = MaterialTheme.shapes.large,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(stringResource(Res.string.missing_app_title, app), style = MaterialTheme.typography.titleSmall)
      Text(
        if (reward != null) {
          stringResource(Res.string.missing_app_rupees, with, formatRupees(reward - (best?.rewardRupees ?: 0.0)))
        } else {
          stringResource(Res.string.missing_app_rate, with, formatRate(missing.ratePercent) + "%")
        },
        style = MaterialTheme.typography.bodySmall,
      )
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun RecommendNotesLightPreview() {
  PreviewHost(dark = false) { RecommendNotesSample() }
}

@Preview(showBackground = true)
@Composable
private fun RecommendNotesDarkPreview() {
  PreviewHost(dark = true) { RecommendNotesSample() }
}

/** The missing-app note with and without an amount, and the notes on the QR itself. */
@Composable
fun RecommendNotesSample() {
  val (top, next) = PreviewFixtures.sampleRecommendation.options
  val missing = top.copy(appName = "super.money", rewardRupees = 62.5, ratePercent = 5.0)
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    MissingAppNote(missing, next)
    MissingAppNote(missing.copy(rewardRupees = null), next)
    Note(stringResource(Res.string.photo_qr_limit))
    Note(stringResource(Res.string.recommend_no_merchant_code))
    Note(stringResource(Res.string.recommend_person_guess_note))
  }
}
