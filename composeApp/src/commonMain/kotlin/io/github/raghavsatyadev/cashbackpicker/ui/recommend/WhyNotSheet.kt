package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_help_outline
import io.github.raghavsatyadev.cashbackpicker.resources.why_app_credit
import io.github.raghavsatyadev.cashbackpicker.resources.why_cap
import io.github.raghavsatyadev.cashbackpicker.resources.why_debit_upi
import io.github.raghavsatyadev.cashbackpicker.resources.why_empty
import io.github.raghavsatyadev.cashbackpicker.resources.why_excluded
import io.github.raghavsatyadev.cashbackpicker.resources.why_excluded_unknown
import io.github.raghavsatyadev.cashbackpicker.resources.why_lower
import io.github.raghavsatyadev.cashbackpicker.resources.why_minimum
import io.github.raghavsatyadev.cashbackpicker.resources.why_no_rate
import io.github.raghavsatyadev.cashbackpicker.resources.why_scan_only
import io.github.raghavsatyadev.cashbackpicker.resources.why_not_installed
import io.github.raghavsatyadev.cashbackpicker.resources.why_not_rupay
import io.github.raghavsatyadev.cashbackpicker.resources.why_open
import io.github.raghavsatyadev.cashbackpicker.resources.why_person
import io.github.raghavsatyadev.cashbackpicker.resources.why_shop_no_credit
import io.github.raghavsatyadev.cashbackpicker.resources.why_title
import io.github.raghavsatyadev.cashbackpicker.rules.LossReason
import io.github.raghavsatyadev.cashbackpicker.rules.WhyNotItem
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.theme.staggerIn
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WhyNotButton(onClick: () -> Unit) {
  TextButton(
    onClick = onClick,
    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 6.dp),
  ) {
    Icon(painterResource(Res.drawable.ic_help_outline), null, Modifier.size(16.dp))
    Text(stringResource(Res.string.why_open), Modifier.padding(start = 6.dp), maxLines = 1)
  }
}

/** Each other owned card and app with the one reason it lost to the pick. */
@Composable
internal fun WhyNotSheet(items: List<WhyNotItem>, onDismiss: () -> Unit) {
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(stringResource(Res.string.why_title), style = MaterialTheme.typography.headlineSmall)
      if (items.isEmpty()) Text(stringResource(Res.string.why_empty))
      LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 16.dp)) {
        itemsIndexed(items, key = { _, it -> it.cardId ?: ("app-" + it.name) }) { i, item ->
          WhyRow(item, Modifier.staggerIn(i))
        }
      }
    }
  }
}

@Composable
private fun WhyRow(item: WhyNotItem, modifier: Modifier) {
  val s = MaterialTheme.colorScheme
  Surface(shape = MaterialTheme.shapes.large, color = s.surfaceContainerHigh, modifier = modifier.fillMaxWidth()) {
    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(item.name, style = MaterialTheme.typography.titleSmall)
        Text(reasonText(item), style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
      }
    }
  }
}

@Composable
private fun reasonText(item: WhyNotItem): String =
  when (item.reason) {
    LossReason.NOT_RUPAY_UPI -> stringResource(Res.string.why_not_rupay, item.network ?: "Card")
    LossReason.DEBIT_NO_UPI -> stringResource(Res.string.why_debit_upi)
    LossReason.PERSON_NO_CREDIT -> stringResource(Res.string.why_person)
    LossReason.SHOP_NO_CREDIT -> stringResource(Res.string.why_shop_no_credit)
    LossReason.EXCLUDED_CATEGORY ->
      item.category?.let { stringResource(Res.string.why_excluded, stringResource(it.label())) }
        ?: stringResource(Res.string.why_excluded_unknown)
    LossReason.BELOW_MINIMUM -> stringResource(Res.string.why_minimum, formatRupees(item.minAmount ?: 0.0, paise = false))
    LossReason.CAP_USED -> stringResource(Res.string.why_cap)
    LossReason.APP_NO_CREDIT -> stringResource(Res.string.why_app_credit)
    LossReason.NOT_INSTALLED -> stringResource(Res.string.why_not_installed, item.appName.orEmpty())
    LossReason.SCAN_ONLY -> stringResource(Res.string.why_scan_only)
    LossReason.NO_UPI_RATE -> stringResource(Res.string.why_no_rate)
    LossReason.LOWER_REWARD ->
      stringResource(
        Res.string.why_lower,
        formatRupees(item.rewardRupees ?: 0.0),
        formatRate(item.ratePercent ?: 0.0) + "%",
      )
  }
