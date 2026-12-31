@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_close_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_search
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_clear
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_alert
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_alert_from
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_back
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_card
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_confirm
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_dismiss_single
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_ending
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_learn
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_learned_cleared
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_no_text
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_position
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_search_reasons
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_tag_hint
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_title
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_unknown_card
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_why_dismiss
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_app_rewards
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_atm_cash
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_balance_limit
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_bill_reminder
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_closed_card
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_debit_card
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_duplicate
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_failed
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_fastag
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_not_payment
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_other_bank
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_other_card
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_promo_spam
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_refund
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_upi_bank
import io.github.raghavsatyadev.cashbackpicker.resources.track_tag_wallet
import io.github.raghavsatyadev.cashbackpicker.track.DismissReason
import io.github.raghavsatyadev.cashbackpicker.track.DismissTag
import io.github.raghavsatyadev.cashbackpicker.track.PendingTxn
import io.github.raghavsatyadev.cashbackpicker.ui.components.RupeeText
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyButton
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Steps through pending alerts one by one: pick a card or tag why it shouldn't be logged. */
@Composable
internal fun ReviewSheet(
  pending: ImmutableList<PendingTxn>,
  cards: ImmutableList<CardChoice>,
  lastTrainedCleared: Int,
  onConfirm: (pendingId: String, cardId: String) -> Unit,
  onDismissTxn: (pendingId: String, tag: DismissTag) -> Unit,
  onClose: () -> Unit,
) {
  val first = pending.firstOrNull()
  if (first == null) {
    LaunchedEffect(Unit) { onClose() }
    return
  }
  val now = remember { Clock.System.now().toEpochMilliseconds() }
  val total = pending.size
  val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
  val enter = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
  val exit = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
  ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    AnimatedContent(
      targetState = first,
      contentKey = { it.id },
      transitionSpec = {
        (slideInHorizontally(slide) { it / 3 } + fadeIn(enter)) togetherWith fadeOut(exit) using SizeTransform(clip = false)
      },
      label = "review",
    ) { txn ->
      ReviewSheetBody(
        txn = txn,
        total = total,
        nowEpochMs = now,
        cards = cards,
        lastTrainedCleared = lastTrainedCleared,
        onConfirm = onConfirm,
        onDismissTxn = onDismissTxn,
      )
    }
  }
}

@Composable
fun ReviewSheetBody(
  txn: PendingTxn,
  total: Int,
  nowEpochMs: Long,
  cards: ImmutableList<CardChoice>,
  lastTrainedCleared: Int = 0,
  initialDismissReason: DismissReason? = null,
  onConfirm: (pendingId: String, cardId: String) -> Unit = { _, _ -> },
  onDismissTxn: (pendingId: String, tag: DismissTag) -> Unit = { _, _ -> },
) {
  val haptics = rememberAppHaptics()
  var picked by remember(txn.id) { mutableStateOf(txn.suggestedCardId ?: cards.singleOrNull()?.id) }
  var pickingReason by remember(txn.id) { mutableStateOf(initialDismissReason != null) }
  Column(
    Modifier.fillMaxWidth().navigationBarsPadding(),
  ) {
    Column(
      Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 8.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(stringResource(Res.string.track_review_title), style = MaterialTheme.typography.headlineSmall)
      if (total > 1) {
        Text(
          stringResource(Res.string.track_review_position, "1", total.toString()),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Column(
      Modifier.fillMaxWidth()
        .weight(1f, fill = false)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 4.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (lastTrainedCleared > 1) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = MaterialTheme.shapes.small,
        ) {
          Text(
            stringResource(Res.string.track_review_learned_cleared, lastTrainedCleared.toString()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        RupeeText(txn.amount, style = MaterialTheme.typography.displaySmall)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            listOfNotNull(alertWhen(txn.atEpochMs, nowEpochMs), txn.merchant ?: txn.vpa).joinToString(" · "),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = MaterialTheme.shapes.small,
          ) {
            Text(
              stringResource(txn.source.label()),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
        }
      }
      AlertTextBox(txn)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            stringResource(Res.string.track_review_card),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
          )
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = CircleShape,
          ) {
            Text(
              txn.last4?.let { stringResource(Res.string.track_review_ending, it) }
                ?: stringResource(Res.string.track_review_unknown_card),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
        CardPicker(cards, picked, title = null) { picked = it }
        if (txn.last4 != null) {
          Text(
            stringResource(Res.string.track_review_learn),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
    AnimatedContent(
      targetState = pickingReason,
      label = "review-actions",
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 12.dp, bottom = 16.dp),
    ) { showReasons ->
      if (!showReasons) {
        ReviewPrimaryActions(
          canConfirm = picked != null,
          onConfirm = {
            haptics.confirm()
            picked?.let { onConfirm(txn.id, it) }
          },
          onDismiss = {
            haptics.tick()
            pickingReason = true
          },
        )
      } else {
        DismissTagPicker(
          onBack = {
            haptics.tick()
            pickingReason = false
          },
          onPickTag = { tag ->
            haptics.reject()
            onDismissTxn(txn.id, tag)
          },
        )
      }
    }
  }
}

@Composable
private fun ReviewPrimaryActions(
  canConfirm: Boolean,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    EnergyButton(
      onClick = onConfirm,
      enabled = canConfirm,
      modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
    ) {
      Text(stringResource(Res.string.track_review_confirm))
    }
    OutlinedButton(
      onClick = onDismiss,
      shapes = ButtonDefaults.shapes(),
      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(stringResource(Res.string.track_review_dismiss_single), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun DismissTagPicker(
  onBack: () -> Unit,
  onPickTag: (DismissTag) -> Unit,
) {
  var search by rememberSaveable { mutableStateOf("") }
  val labeled = DismissTag.entries.map { it to stringResource(it.label()) }
  val q = search.trim()
  val filtered =
    if (q.isEmpty()) labeled else labeled.filter { (_, label) -> label.contains(q, ignoreCase = true) }
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
          stringResource(Res.string.track_review_why_dismiss),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
          Text(stringResource(Res.string.track_review_back))
        }
      }
      OutlinedTextField(
        value = search,
        onValueChange = { search = it },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text(stringResource(Res.string.track_review_search_reasons), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(painterResource(Res.drawable.ic_search), null) },
        trailingIcon =
          if (search.isEmpty()) null
          else {
            {
              IconButton(onClick = { search = "" }) {
                Icon(painterResource(Res.drawable.ic_close_filled), stringResource(Res.string.lookup_clear))
              }
            }
          },
      )
      Text(
        stringResource(Res.string.track_review_tag_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        filtered.forEach { (tag, label) ->
          val isFalse = tag.reason == DismissReason.FALSE_DETECTION
          AssistChip(
            onClick = { onPickTag(tag) },
            label = { Text(label) },
            colors =
              if (isFalse) {
                AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.error)
              } else {
                AssistChipDefaults.assistChipColors()
              },
            border =
              if (isFalse) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
              } else {
                AssistChipDefaults.assistChipBorder(enabled = true)
              },
          )
        }
      }
    }
  }
}

/** The alert as it arrived, so the user can tell what it was. */
@Composable
private fun AlertTextBox(txn: PendingTxn) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHighest,
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        txn.sender?.let { stringResource(Res.string.track_review_alert_from, it) }
          ?: stringResource(Res.string.track_review_alert),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        txn.text ?: stringResource(Res.string.track_review_no_text),
        style = MaterialTheme.typography.bodyMedium,
        color = if (txn.text == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

internal fun DismissTag.label(): StringResource =
  when (this) {
    DismissTag.NON_CARD_UPI_BANK -> Res.string.track_tag_upi_bank
    DismissTag.NON_CARD_DEBIT_CARD -> Res.string.track_tag_debit_card
    DismissTag.NON_CARD_FASTAG -> Res.string.track_tag_fastag
    DismissTag.NON_CARD_WALLET -> Res.string.track_tag_wallet
    DismissTag.NON_CARD_ATM_CASH -> Res.string.track_tag_atm_cash
    DismissTag.NON_CARD_OTHER_CARD -> Res.string.track_tag_other_card
    DismissTag.NON_CARD_OTHER -> Res.string.track_tag_other_bank
    DismissTag.FALSE_PROMO_SPAM -> Res.string.track_tag_promo_spam
    DismissTag.FALSE_APP_REWARDS -> Res.string.track_tag_app_rewards
    DismissTag.FALSE_BILL_REMINDER -> Res.string.track_tag_bill_reminder
    DismissTag.FALSE_BALANCE_LIMIT -> Res.string.track_tag_balance_limit
    DismissTag.FALSE_FAILED_DECLINED -> Res.string.track_tag_failed
    DismissTag.FALSE_REFUND_REVERSAL -> Res.string.track_tag_refund
    DismissTag.FALSE_DUPLICATE -> Res.string.track_tag_duplicate
    DismissTag.FALSE_CLOSED_CARD -> Res.string.track_tag_closed_card
    DismissTag.FALSE_NOT_PAYMENT -> Res.string.track_tag_not_payment
  }

@Preview(showBackground = true)
@Composable
private fun ReviewSheetPreviewLight() {
  PreviewHost(dark = false) { ReviewSheetPreviewContent(initialReason = null) }
}

@Preview(showBackground = true)
@Composable
private fun ReviewSheetTagPickerPreviewDark() {
  PreviewHost(dark = true) { ReviewSheetPreviewContent(initialReason = DismissReason.NOT_A_CARD) }
}

@Composable
private fun ReviewSheetPreviewContent(initialReason: DismissReason?) {
  val cards =
    PreviewFixtures.cards
      .map { CardChoice(it.id, it.name, it.issuer, it.network, it.artColor, last4 = "5914") }
      .toImmutableList()
  val sample =
    PendingTxn(
      id = "preview-1",
      atEpochMs = 1_797_354_260_000L,
      amount = 30.0,
      bank = "ICICI",
      merchant = "Palladium Ahmedabad",
      source = PaymentSource.SMS,
      confidence = 0.75,
      sender = "VM-ICICIT-S",
      text = "Rs.30 paid at Palladium Ahmedabad for GJ03KH9248 on 15-12-2026 22:34:20 with ICICI Bank FASTag. Bal Rs.945.",
    )
  ReviewSheetBody(
    txn = sample,
    total = 200,
    nowEpochMs = 1_797_400_800_000L,
    cards = cards,
    lastTrainedCleared = 12,
    initialDismissReason = initialReason,
  )
}
