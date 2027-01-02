package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantContext
import io.github.raghavsatyadev.cashbackpicker.merchant.SpendPurpose
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_aws
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_bus
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_dining
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_direct
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_education
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_electronics
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_emi_store
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_entertainment
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_financial
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_flights
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_gift_voucher
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_government
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_grocery
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_hotels
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_insurance
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_prompt
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_recharge
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_rent
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_rentals
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_train
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_travel
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_utilities
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_wallet_load
import io.github.raghavsatyadev.cashbackpicker.resources.spend_context_wallet_note
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Maps a [MerchantContext] to a localized chip label resource. */
fun spendContextLabelRes(context: MerchantContext): StringResource =
  when (context.id) {
    "flights" -> Res.string.spend_context_flights
    "hotels" -> Res.string.spend_context_hotels
    "train" -> Res.string.spend_context_train
    "bus" -> Res.string.spend_context_bus
    "rentals" -> Res.string.spend_context_rentals
    "aws" -> Res.string.spend_context_aws
    "insurance" -> Res.string.spend_context_insurance
    "emi_store" -> Res.string.spend_context_emi_store
    "financial" -> Res.string.spend_context_financial
    else ->
      when (context.purpose) {
        SpendPurpose.DIRECT -> Res.string.spend_context_direct
        SpendPurpose.WALLET_LOAD -> Res.string.spend_context_wallet_load
        SpendPurpose.GIFT_VOUCHER -> Res.string.spend_context_gift_voucher
        SpendPurpose.GROCERY -> Res.string.spend_context_grocery
        SpendPurpose.UTILITIES -> Res.string.spend_context_utilities
        SpendPurpose.RECHARGE -> Res.string.spend_context_recharge
        SpendPurpose.TRAVEL -> Res.string.spend_context_travel
        SpendPurpose.RENT -> Res.string.spend_context_rent
        SpendPurpose.EDUCATION -> Res.string.spend_context_education
        SpendPurpose.DINING -> Res.string.spend_context_dining
        SpendPurpose.ELECTRONICS -> Res.string.spend_context_electronics
        SpendPurpose.GOVERNMENT -> Res.string.spend_context_government
        SpendPurpose.ENTERTAINMENT -> Res.string.spend_context_entertainment
      }
  }

/**
 * Chip row shown only for brands with more than one spend context (e.g. direct purchase vs wallet
 * reload). Never shown when a real QR MCC already decides the category.
 */
@Composable
fun SpendContextRow(
  contexts: ImmutableList<MerchantContext>,
  selectedId: String?,
  onSelect: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (contexts.size <= 1) return
  val active = contexts.firstOrNull { it.id == selectedId } ?: contexts.firstOrNull { it.default } ?: contexts.first()
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
      stringResource(Res.string.spend_context_prompt),
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      contexts.forEach { ctx ->
        EnergyChip(
          selected = ctx.id == active.id,
          onClick = { onSelect(ctx.id) },
          label = { Text(stringResource(spendContextLabelRes(ctx))) },
        )
      }
    }
    if (active.purpose == SpendPurpose.WALLET_LOAD) {
      Text(
        stringResource(Res.string.spend_context_wallet_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

private val previewContexts =
  persistentListOf(
    MerchantContext("direct", SpendPurpose.DIRECT, Category.SHOPPING, "5399", default = true),
    MerchantContext("wallet_load", SpendPurpose.WALLET_LOAD, Category.FINANCIAL, "6540"),
    MerchantContext("gift_voucher", SpendPurpose.GIFT_VOUCHER, Category.SHOPPING, "5947"),
    MerchantContext("grocery", SpendPurpose.GROCERY, Category.GROCERY, "5411"),
  )

@Preview(showBackground = true)
@Composable
private fun SpendContextRowLightPreview() {
  PreviewHost(dark = false) {
    SpendContextRow(contexts = previewContexts, selectedId = "wallet_load", onSelect = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun SpendContextRowDarkPreview() {
  PreviewHost(dark = true) {
    SpendContextRow(contexts = previewContexts, selectedId = "direct", onSelect = {})
  }
}
