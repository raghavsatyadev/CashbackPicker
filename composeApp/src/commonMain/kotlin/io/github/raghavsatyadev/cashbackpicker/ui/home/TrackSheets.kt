@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.track_manual_amount
import io.github.raghavsatyadev.cashbackpicker.resources.track_manual_body
import io.github.raghavsatyadev.cashbackpicker.resources.track_manual_note
import io.github.raghavsatyadev.cashbackpicker.resources.track_manual_save
import io.github.raghavsatyadev.cashbackpicker.resources.track_manual_title
import io.github.raghavsatyadev.cashbackpicker.resources.track_paid_elsewhere
import io.github.raghavsatyadev.cashbackpicker.resources.track_pending_body
import io.github.raghavsatyadev.cashbackpicker.resources.track_pending_review
import io.github.raghavsatyadev.cashbackpicker.resources.track_pending_title
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_alert
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_alert_from
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_card
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_confirm
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_dismiss
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_ending
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_learn
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_no_text
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_position
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_title
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_unknown_card
import io.github.raghavsatyadev.cashbackpicker.resources.track_source_email
import io.github.raghavsatyadev.cashbackpicker.resources.track_source_manual
import io.github.raghavsatyadev.cashbackpicker.resources.track_source_notification
import io.github.raghavsatyadev.cashbackpicker.resources.track_source_sms
import io.github.raghavsatyadev.cashbackpicker.track.PendingTxn
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.RupeeText
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Home card: alerts waiting for review, plus the "Paid elsewhere" entry point. */
@Composable
internal fun TrackRow(pendingCount: Int, onReview: () -> Unit, onManual: () -> Unit) {
  if (pendingCount > 0) {
    Surface(
      color = MaterialTheme.colorScheme.tertiaryContainer,
      shape = MaterialTheme.shapes.large,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          pluralStringResource(Res.plurals.track_pending_title, pendingCount, pendingCount.toString()),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(stringResource(Res.string.track_pending_body), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(onClick = onReview, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.track_pending_review)) }
          TextButton(
            onClick = onManual,
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
          ) {
            Text(stringResource(Res.string.track_paid_elsewhere))
          }
        }
      }
    }
  } else {
    FilledTonalButton(onClick = onManual, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth()) {
      Text(stringResource(Res.string.track_paid_elsewhere))
    }
  }
}

/** Steps through pending alerts one by one: pick the card, then log or dismiss. */
@Composable
internal fun ReviewSheet(
  pending: ImmutableList<PendingTxn>,
  cards: ImmutableList<CardChoice>,
  onConfirm: (pendingId: String, cardId: String) -> Unit,
  onDismissTxn: (pendingId: String) -> Unit,
  onClose: () -> Unit,
) {
  val first = pending.firstOrNull()
  if (first == null) {
    LaunchedEffect(Unit) { onClose() }
    return
  }
  val haptics = rememberAppHaptics()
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
      var picked by remember(txn.id) { mutableStateOf(txn.suggestedCardId ?: cards.singleOrNull()?.id) }
      Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(stringResource(Res.string.track_review_title), style = MaterialTheme.typography.headlineSmall)
        if (total > 1) {
          Text(
            stringResource(Res.string.track_review_position, "1", total.toString()),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        RupeeText(txn.amount, style = MaterialTheme.typography.displaySmall)
        Text(alertWhen(txn.atEpochMs, now), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
          listOfNotNull(txn.merchant ?: txn.vpa, stringResource(txn.source.label())).joinToString(" · "),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AlertTextBox(txn)
        Text(
          txn.last4?.let { stringResource(Res.string.track_review_ending, it) } ?: stringResource(Res.string.track_review_unknown_card),
          style = MaterialTheme.typography.bodyMedium,
        )
        CardPicker(cards, picked, Res.string.track_review_card) { picked = it }
        if (txn.last4 != null) {
          Text(
            stringResource(Res.string.track_review_learn),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          TextButton(
            onClick = {
              haptics.reject()
              onDismissTxn(txn.id)
            },
            shapes = ButtonDefaults.shapes(),
          ) {
            Text(stringResource(Res.string.track_review_dismiss))
          }
          Button(
            onClick = {
              haptics.confirm()
              picked?.let { onConfirm(txn.id, it) }
            },
            enabled = picked != null,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.weight(1f).height(ButtonDefaults.MediumContainerHeight),
          ) {
            Text(stringResource(Res.string.track_review_confirm))
          }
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
        txn.sender?.let { stringResource(Res.string.track_review_alert_from, it) } ?: stringResource(Res.string.track_review_alert),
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

/** Manual entry for a card payment made outside the app. */
@Composable
internal fun ManualPaymentSheet(
  cards: ImmutableList<CardChoice>,
  onSave: (cardId: String, amount: Double, note: String?) -> Unit,
  onClose: () -> Unit,
) {
  val haptics = rememberAppHaptics()
  var picked by rememberSaveable { mutableStateOf(cards.singleOrNull()?.id) }
  var amount by rememberSaveable { mutableStateOf("") }
  var note by rememberSaveable { mutableStateOf("") }
  val value = amount.toDoubleOrNull()?.takeIf { it > 0 }
  ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Column(
      Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(stringResource(Res.string.track_manual_title), style = MaterialTheme.typography.headlineSmall)
      Text(
        stringResource(Res.string.track_manual_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      CardPicker(cards, picked, null) { picked = it }
      OutlinedTextField(
        value = amount,
        onValueChange = { raw -> amount = raw.filter { it.isDigit() || it == '.' }.take(10) },
        label = { Text(stringResource(Res.string.track_manual_amount)) },
        prefix = { Text("₹") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = note,
        onValueChange = { note = it.take(40) },
        label = { Text(stringResource(Res.string.track_manual_note)) },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      )
      Button(
        onClick = {
          val card = picked ?: return@Button
          haptics.confirm()
          onSave(card, value ?: return@Button, note)
        },
        enabled = picked != null && value != null,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
      ) {
        Text(stringResource(Res.string.track_manual_save))
      }
    }
  }
}

/** Horizontal row of the wallet's cards; the picked one is outlined in primary. */
@Composable
private fun CardPicker(cards: ImmutableList<CardChoice>, picked: String?, title: StringResource?, onPick: (String) -> Unit) {
  val haptics = rememberAppHaptics()
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    title?.let { Text(stringResource(it), style = MaterialTheme.typography.titleSmall) }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      cards.forEach { c ->
        val on = c.id == picked
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
          border =
            if (on) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
          modifier =
            Modifier.selectable(on, role = Role.RadioButton) {
              haptics.tick()
              onPick(c.id)
            },
        ) {
          Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CardArt(c.name, c.issuer, c.network, c.artColor, width = 104.dp, last4 = c.last4, cardId = c.id)
            Text(c.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
          }
        }
      }
    }
  }
}

internal fun PaymentSource.label(): StringResource =
  when (this) {
    PaymentSource.SMS -> Res.string.track_source_sms
    PaymentSource.NOTIFICATION -> Res.string.track_source_notification
    PaymentSource.EMAIL -> Res.string.track_source_email
    PaymentSource.IN_APP,
    PaymentSource.MANUAL -> Res.string.track_source_manual
  }
