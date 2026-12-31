package io.github.raghavsatyadev.cashbackpicker.ui.history

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyBar
import io.github.raghavsatyadev.appkit.energy.EnergyBlob
import io.github.raghavsatyadev.appkit.energy.EnergyCheckbox
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_error_outline_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_star_filled
import io.github.raghavsatyadev.cashbackpicker.resources.import_ai_cashback_badge
import io.github.raghavsatyadev.cashbackpicker.resources.import_card_auto
import io.github.raghavsatyadev.cashbackpicker.resources.import_card_fill
import io.github.raghavsatyadev.cashbackpicker.resources.import_card_label
import io.github.raghavsatyadev.cashbackpicker.resources.import_clear_all
import io.github.raghavsatyadev.cashbackpicker.resources.import_cycle_cashback_detail
import io.github.raghavsatyadev.cashbackpicker.resources.import_cycle_cashback_title
import io.github.raghavsatyadev.cashbackpicker.resources.import_date_unknown
import io.github.raghavsatyadev.cashbackpicker.resources.import_downloading_ocr
import io.github.raghavsatyadev.cashbackpicker.resources.import_downloading_ocr_pct
import io.github.raghavsatyadev.cashbackpicker.resources.import_earned_change
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_encrypted
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_image_ocr
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_ocr_download
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_scanned_pdf
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_too_large
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_unreadable
import io.github.raghavsatyadev.cashbackpicker.resources.import_err_unsupported
import io.github.raghavsatyadev.cashbackpicker.resources.import_new_cashback
import io.github.raghavsatyadev.cashbackpicker.resources.import_new_estimated
import io.github.raghavsatyadev.cashbackpicker.resources.import_payee_change
import io.github.raghavsatyadev.cashbackpicker.resources.import_payee_new
import io.github.raghavsatyadev.cashbackpicker.resources.import_reading
import io.github.raghavsatyadev.cashbackpicker.resources.import_reading_progress
import io.github.raghavsatyadev.cashbackpicker.resources.import_retry
import io.github.raghavsatyadev.cashbackpicker.resources.import_select_all
import io.github.raghavsatyadev.cashbackpicker.resources.import_unnamed_payee
import io.github.raghavsatyadev.cashbackpicker.track.CycleCashbackPlan
import io.github.raghavsatyadev.cashbackpicker.track.ReconcileMatch
import io.github.raghavsatyadev.cashbackpicker.track.StatementReadFailure
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CardSelectorRow(
  cards: ImmutableList<ImportCardOption>,
  selectedCardId: String?,
  enabled: Boolean,
  onSelectCard: (String?) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      stringResource(Res.string.import_card_label),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
      Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      EnergyChip(
        selected = selectedCardId == null,
        onClick = { onSelectCard(null) },
        enabled = enabled,
        label = { Text(stringResource(Res.string.import_card_auto)) },
      )
      cards.forEach { card ->
        EnergyChip(
          selected = selectedCardId == card.id,
          onClick = { onSelectCard(card.id) },
          enabled = enabled,
          label = { Text(card.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        )
      }
    }
  }
}

@Composable
internal fun ImportProgressBlock(state: StatementImportUiState) {
  val variant = MaterialTheme.colorScheme.onSurfaceVariant
  if (state.downloadingOcrModel) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      val pct = state.ocrDownloadPercent
      if (pct != null) {
        EnergyBar(progress = { pct / 100f }, hue = EnergyHue.Emerald, modifier = Modifier.fillMaxWidth())
        Text(
          stringResource(Res.string.import_downloading_ocr_pct, pct.toString()),
          style = MaterialTheme.typography.bodySmall,
          color = variant,
        )
      } else {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          EnergyBlob(size = 24.dp, hue = EnergyHue.Emerald)
          Text(
            stringResource(Res.string.import_downloading_ocr),
            style = MaterialTheme.typography.bodySmall,
            color = variant,
          )
        }
      }
    }
  } else if (state.reading) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      if (state.readingTotal > 1) {
        val fraction = (state.readingCompleted.toFloat() / state.readingTotal.toFloat()).coerceIn(0f, 1f)
        EnergyBar(progress = { fraction }, hue = EnergyHue.Emerald, modifier = Modifier.fillMaxWidth())
        val currentIndex = (state.readingCompleted + 1).coerceAtMost(state.readingTotal)
        Text(
          stringResource(Res.string.import_reading_progress, currentIndex.toString(), state.readingTotal.toString()),
          style = MaterialTheme.typography.bodySmall,
          color = variant,
        )
      } else {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          EnergyBlob(size = 24.dp, hue = EnergyHue.Emerald)
          Text(
            stringResource(Res.string.import_reading),
            style = MaterialTheme.typography.bodySmall,
            color = variant,
          )
        }
      }
    }
  }
}

@Composable
internal fun ImportFailureBanner(
  reason: StatementReadFailure,
  canRetry: Boolean,
  onRetry: () -> Unit,
) {
  val s = MaterialTheme.colorScheme
  Surface(
    color = s.errorContainer,
    contentColor = s.onErrorContainer,
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Icon(
          painterResource(Res.drawable.ic_error_outline_filled),
          contentDescription = null,
          Modifier.size(20.dp),
        )
        Text(stringResource(reason.messageRes()), style = MaterialTheme.typography.bodyMedium)
      }
      if (reason == StatementReadFailure.OCR_MODEL_UNAVAILABLE && canRetry) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          EnergyGhostButton(onClick = onRetry) {
            Text(stringResource(Res.string.import_retry))
          }
        }
      }
    }
  }
}

@Composable
internal fun ImportSectionHeader(
  title: String,
  allSelected: Boolean,
  onToggleAll: () -> Unit,
) {
  Row(
    Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      title,
      style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
      color = MaterialTheme.colorScheme.primary,
      fontWeight = FontWeight.SemiBold,
    )
    EnergyGhostButton(onClick = onToggleAll) {
      Text(stringResource(if (allSelected) Res.string.import_clear_all else Res.string.import_select_all))
    }
  }
}

@Composable
internal fun ReconcileMatchRow(
  match: ReconcileMatch,
  cardNames: Map<String, String>,
  checked: Boolean,
  onToggle: () -> Unit,
) {
  val s = MaterialTheme.colorScheme
  val shape = MaterialTheme.shapes.large
  Surface(
    color = if (checked) s.secondaryContainer.copy(alpha = 0.65f) else s.surfaceContainerLow,
    shape = shape,
    modifier =
      Modifier.fillMaxWidth()
        .clip(shape)
        .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
  ) {
    Row(
      Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      EnergyCheckbox(checked = checked, onCheckedChange = null)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          "${IndiaTime.dayLabel(match.payment.atEpochMs)} · ${formatRupees(match.payment.amount)}",
          style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.SemiBold,
        )
        val existingPayee = match.payment.payeeName?.takeIf { it.isNotBlank() }
        if (match.proposedPayee != null) {
          val label =
            if (existingPayee != null) {
              stringResource(Res.string.import_payee_change, existingPayee, match.proposedPayee)
            } else {
              stringResource(Res.string.import_payee_new, match.proposedPayee)
            }
          Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = s.primary,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        } else {
          Text(
            existingPayee ?: match.payment.payeeVpa.ifBlank { stringResource(Res.string.import_unnamed_payee) },
            style = MaterialTheme.typography.bodySmall,
            color = s.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        match.proposedEarned?.let { nextEarned ->
          Text(
            stringResource(
              Res.string.import_earned_change,
              "+" + formatRupees(match.payment.earned),
              "+" + formatRupees(nextEarned),
            ),
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = s.tertiary,
            fontWeight = FontWeight.SemiBold,
          )
        }
        match.proposedCardId?.let { cid ->
          Text(
            stringResource(Res.string.import_card_fill, cardNames[cid] ?: cid),
            style = MaterialTheme.typography.labelMedium,
            color = s.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
internal fun NewImportedPaymentRow(
  item: ImportNewPayment,
  selectedCardLabel: String?,
  checked: Boolean,
  onToggle: () -> Unit,
) {
  val s = MaterialTheme.colorScheme
  val shape = MaterialTheme.shapes.large
  val dateText =
    item.txn.dateEpochMs?.let(IndiaTime::dayLabel)
      ?: stringResource(Res.string.import_date_unknown)
  val payeeText =
    item.txn.merchant?.takeIf { it.isNotBlank() }
      ?: stringResource(Res.string.import_unnamed_payee)

  Surface(
    color = if (checked) s.secondaryContainer.copy(alpha = 0.65f) else s.surfaceContainerLow,
    shape = shape,
    modifier =
      Modifier.fillMaxWidth()
        .clip(shape)
        .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
  ) {
    Row(
      Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      EnergyCheckbox(checked = checked, onCheckedChange = null)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          "$dateText · ${formatRupees(item.txn.amount)}",
          style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          payeeText,
          style = MaterialTheme.typography.bodyMedium,
          color = s.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (selectedCardLabel != null) {
            Text(
              selectedCardLabel,
              style = MaterialTheme.typography.labelMedium,
              color = s.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
          }
          if (item.displayEarned > 0.0) {
            val cbLabel =
              if (item.isEstimated) {
                stringResource(Res.string.import_new_estimated, formatRupees(item.displayEarned))
              } else {
                stringResource(Res.string.import_new_cashback, formatRupees(item.displayEarned))
              }
            Text(
              cbLabel,
              style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
              color = s.tertiary,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun CycleCashbackCard(plan: CycleCashbackPlan) {
  val s = MaterialTheme.colorScheme
  Surface(
    color = s.tertiaryContainer,
    contentColor = s.onTertiaryContainer,
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        stringResource(Res.string.import_cycle_cashback_title, formatRupees(plan.actualCashback)),
        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        stringResource(
          Res.string.import_cycle_cashback_detail,
          plan.updates.size.toString(),
          formatRupees(plan.previousTotal),
          formatRupees(plan.actualCashback),
        ),
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
      )
    }
  }
}

@Composable
internal fun AiCashbackBadge(count: Int) {
  val s = MaterialTheme.colorScheme
  Surface(
    color = s.tertiaryContainer,
    contentColor = s.onTertiaryContainer,
    shape = MaterialTheme.shapes.small,
  ) {
    Row(
      Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(painterResource(Res.drawable.ic_star_filled), contentDescription = null, Modifier.size(14.dp))
      Text(
        stringResource(Res.string.import_ai_cashback_badge, count.toString()),
        style = MaterialTheme.typography.labelMedium,
      )
    }
  }
}

internal fun StatementReadFailure.messageRes(): StringResource =
  when (this) {
    StatementReadFailure.ENCRYPTED_PDF -> Res.string.import_err_encrypted
    StatementReadFailure.SCANNED_OR_EMPTY_PDF -> Res.string.import_err_scanned_pdf
    StatementReadFailure.IMAGE_OCR_UNAVAILABLE -> Res.string.import_err_image_ocr
    StatementReadFailure.OCR_MODEL_UNAVAILABLE -> Res.string.import_err_ocr_download
    StatementReadFailure.TOO_LARGE -> Res.string.import_err_too_large
    StatementReadFailure.UNSUPPORTED_TYPE -> Res.string.import_err_unsupported
    StatementReadFailure.UNREADABLE -> Res.string.import_err_unreadable
  }
