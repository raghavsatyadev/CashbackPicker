@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package io.github.raghavsatyadev.cashbackpicker.ui.history

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.appkit.theme.ui.assistChipEdge
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.common_cancel
import io.github.raghavsatyadev.cashbackpicker.resources.history_edit_card
import io.github.raghavsatyadev.cashbackpicker.resources.history_edit_card_none
import io.github.raghavsatyadev.cashbackpicker.resources.history_edit_earned
import io.github.raghavsatyadev.cashbackpicker.resources.history_edit_no_cashback
import io.github.raghavsatyadev.cashbackpicker.resources.history_edit_not_a_card
import io.github.raghavsatyadev.cashbackpicker.resources.history_edit_payee
import io.github.raghavsatyadev.cashbackpicker.resources.history_edit_save
import io.github.raghavsatyadev.cashbackpicker.resources.history_edit_title
import io.github.raghavsatyadev.cashbackpicker.resources.history_missing_app
import io.github.raghavsatyadev.cashbackpicker.resources.history_source_email
import io.github.raghavsatyadev.cashbackpicker.resources.history_source_in_app
import io.github.raghavsatyadev.cashbackpicker.resources.history_source_manual
import io.github.raghavsatyadev.cashbackpicker.resources.history_source_notification
import io.github.raghavsatyadev.cashbackpicker.resources.history_source_sms
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.refundLabel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyButton
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.roundToLong
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Bottom sheet for editing a logged payment's payee name, cashback earned, and attached card. */
@Composable
internal fun PaymentEditSheet(
  payment: LoggedPayment,
  names: Map<String, String>,
  onSave: (LoggedPayment) -> Unit,
  onDismiss: () -> Unit,
  cards: List<ImportCardOption> = emptyList(),
  onDelete: (() -> Unit)? = null,
) {
  var payee by rememberSaveable(payment.id) { mutableStateOf(payment.payeeName.orEmpty()) }
  var earned by rememberSaveable(payment.id) { mutableStateOf(formatEditableRupees(payment.earned)) }
  var selectedCardId by rememberSaveable(payment.id) { mutableStateOf(payment.cardId) }
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    PaymentEditSheetContent(
      payment = payment,
      names = names,
      payee = payee,
      earned = earned,
      cards = cards,
      selectedCardId = selectedCardId,
      onPayeeChange = { payee = it.take(80) },
      onEarnedChange = { earned = sanitizeEarnedInput(it) },
      onCardChange = { selectedCardId = it },
      onSave = {
        val parsedEarned = parseEarnedRupees(earned) ?: return@PaymentEditSheetContent
        val cleanPayee = payee.trim().takeIf { it.isNotEmpty() }
        onSave(payment.copy(payeeName = cleanPayee, earned = parsedEarned, cardId = selectedCardId))
      },
      onDelete = onDelete,
      onCancel = onDismiss,
    )
  }
}

/** Stateless form inside [PaymentEditSheet], exposed for light/dark previews. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaymentEditSheetContent(
  payment: LoggedPayment,
  names: Map<String, String>,
  payee: String,
  earned: String,
  onPayeeChange: (String) -> Unit,
  onEarnedChange: (String) -> Unit,
  onSave: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
  cards: List<ImportCardOption> = emptyList(),
  selectedCardId: String? = payment.cardId,
  onCardChange: (String?) -> Unit = {},
  onDelete: (() -> Unit)? = null,
) {
  val s = MaterialTheme.colorScheme
  val haptics = rememberAppHaptics()
  val parsedEarned = parseEarnedRupees(earned)
  val via =
    listOfNotNull(payment.cardId?.let { names[it] ?: it }, payment.appId?.let { names[it] ?: it })
      .joinToString(" · ")
  val meta =
    listOfNotNull(
      formatRupees(payment.amount),
      refundLabel(payment),
      IndiaTime.dayLabel(payment.atEpochMs),
      via.takeIf { it.isNotEmpty() },
    ).joinToString(" · ")

  Column(
    modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .imePadding()
      .padding(horizontal = 24.dp)
      .padding(bottom = 16.dp)
      .navigationBarsPadding(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(stringResource(Res.string.history_edit_title), style = MaterialTheme.typography.headlineSmall)
    Text(
      meta,
      style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
      color = s.onSurfaceVariant,
    )
    SourceBadge(payment.source)
    payment.missingAppExtra?.let { extra ->
      val app = payment.missingAppId.orEmpty()
      Text(
        stringResource(Res.string.history_missing_app, names[app] ?: app, formatRupees(extra)),
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        color = s.onSecondaryContainer,
        modifier =
          Modifier.fillMaxWidth().background(s.secondaryContainer, MaterialTheme.shapes.large).padding(16.dp),
      )
    }
    OutlinedTextField(
      value = payee,
      onValueChange = onPayeeChange,
      label = { Text(stringResource(Res.string.history_edit_payee)) },
      placeholder = payment.payeeVpa.takeIf { it.isNotBlank() }?.let { vpa -> { Text(vpa) } },
      singleLine = true,
      keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = earned,
      onValueChange = onEarnedChange,
      label = { Text(stringResource(Res.string.history_edit_earned)) },
      prefix = { Text("₹") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth(),
    )
    AssistChip(
      onClick = {
        haptics.tick()
        onEarnedChange("0")
      },
      label = { Text(stringResource(Res.string.history_edit_no_cashback)) },
      border = assistChipEdge(),
    )
    if (cards.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          stringResource(Res.string.history_edit_card),
          style = MaterialTheme.typography.labelLarge,
          color = s.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FilterChip(
            selected = selectedCardId == null,
            onClick = {
              haptics.tick()
              onCardChange(null)
            },
            label = { Text(stringResource(Res.string.history_edit_card_none)) },
          )
          cards.forEach { card ->
            FilterChip(
              selected = selectedCardId == card.id,
              onClick = {
                haptics.tick()
                onCardChange(card.id)
              },
              label = { Text(card.label) },
            )
          }
        }
      }
    }
    Row(
      Modifier.fillMaxWidth().padding(top = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TextButton(
        onClick = onCancel,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(stringResource(Res.string.common_cancel))
      }
      EnergyButton(
        onClick = {
          haptics.confirm()
          onSave()
        },
        enabled = parsedEarned != null,
        modifier = Modifier.weight(1f).heightIn(min = ButtonDefaults.MediumContainerHeight),
      ) {
        Text(stringResource(Res.string.history_edit_save))
      }
    }
    if (onDelete != null) {
      TextButton(
        onClick = {
          haptics.reject()
          onDelete()
        },
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Text(stringResource(Res.string.history_edit_not_a_card), color = s.error)
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun PaymentEditSheetLightPreview() {
  val sample =
    LoggedPayment(
      id = "preview-sms",
      atEpochMs = 1_796_303_400_000L,
      month = "2026-12",
      payeeName = "Swiggy",
      amount = 849.0,
      earned = 12.74,
      funding = Funding.RUPAY_CREDIT,
      cardId = PreviewFixtures.kiwiCard.id,
      source = PaymentSource.SMS,
    )
  PreviewHost(dark = false) {
    PaymentEditSheetContent(
      payment = sample,
      names = PreviewFixtures.sampleNames,
      payee = sample.payeeName.orEmpty(),
      earned = formatEditableRupees(sample.earned),
      onPayeeChange = {},
      onEarnedChange = {},
      onSave = {},
      onCancel = {},
    )
  }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PaymentEditSheetDarkPreview() {
  val sample =
    PreviewFixtures.samplePayments
      .first()
      .copy(missingAppId = PreviewFixtures.phonePeApp.id, missingAppReward = 62.5)
  PreviewHost(dark = true) {
    PaymentEditSheetContent(
      payment = sample,
      names = PreviewFixtures.sampleNames,
      payee = sample.payeeName.orEmpty(),
      earned = formatEditableRupees(sample.earned),
      onPayeeChange = {},
      onEarnedChange = {},
      onSave = {},
      onCancel = {},
    )
  }
}

@Composable
private fun SourceBadge(source: PaymentSource) {
  val s = MaterialTheme.colorScheme
  val isInApp = source == PaymentSource.IN_APP
  Surface(
    color = if (isInApp) s.secondaryContainer else s.surfaceContainerHighest,
    shape = CircleShape,
  ) {
    Text(
      stringResource(source.editCaption()),
      style = MaterialTheme.typography.labelMedium,
      color = if (isInApp) s.onSecondaryContainer else s.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
  }
}

private fun PaymentSource.editCaption(): StringResource =
  when (this) {
    PaymentSource.IN_APP -> Res.string.history_source_in_app
    PaymentSource.SMS -> Res.string.history_source_sms
    PaymentSource.NOTIFICATION -> Res.string.history_source_notification
    PaymentSource.EMAIL -> Res.string.history_source_email
    PaymentSource.MANUAL -> Res.string.history_source_manual
  }

private fun sanitizeEarnedInput(raw: String): String {
  var seenDot = false
  val out = StringBuilder(raw.length)
  for (ch in raw) {
    if (ch.isDigit()) out.append(ch)
    else if (ch == '.' && !seenDot) {
      seenDot = true
      out.append(ch)
    }
  }
  return out.toString().take(10)
}

private fun formatEditableRupees(value: Double): String {
  val totalPaise = (value * 100.0).roundToLong()
  if (totalPaise <= 0L) return "0"
  val rupees = totalPaise / 100
  val paise = (totalPaise % 100).toInt()
  return when {
    paise == 0 -> rupees.toString()
    paise % 10 == 0 -> "$rupees.${paise / 10}"
    else -> "$rupees.${paise.toString().padStart(2, '0')}"
  }
}

private fun parseEarnedRupees(raw: String): Double? {
  val trimmed = raw.trim()
  if (trimmed.isEmpty() || trimmed == ".") return null
  val value = trimmed.toDoubleOrNull() ?: return null
  if (!value.isFinite() || value < 0.0) return null
  return (value * 100.0).roundToLong() / 100.0
}
