package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_check_filled
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_network
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_networks_pick
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The network(s) the user's card runs on, for cards the issuer offers on more than one. At least one
 * stays picked; a single-choice card swaps, a dual-network card toggles up to its limit.
 */
@Composable
internal fun NetworkPicker(card: CardProduct, owned: OwnedCard, onSelect: (List<String>) -> Unit) {
  val active = card.effectiveNetworks(owned)
  val selected = card.availableNetworks.filter { n -> active.any { it.equals(n, ignoreCase = true) } }
  val single = card.maxNetworks <= 1
  Column {
    Text(
      if (single) stringResource(Res.string.wallet_network)
      else stringResource(Res.string.wallet_networks_pick, card.maxNetworks.toString()),
      style = MaterialTheme.typography.bodyLarge,
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      card.availableNetworks.forEach { network ->
        val picked = network in selected
        EnergyChip(
          onClick = {
            when {
              single -> if (!picked) onSelect(listOf(network))
              !picked -> onSelect(selected + network)
              selected.size > 1 -> onSelect(selected - network)
            }
          },
          selected = picked,
          enabled = single || picked || selected.size < card.maxNetworks,
          leadingIcon =
            if (picked) {
              { Icon(painterResource(Res.drawable.ic_check_filled), null, Modifier.padding(start = 2.dp)) }
            } else null,
          label = { Text(network) },
        )
      }
    }
  }
}

private val sampleNetworkCard =
  CardProduct(
    id = "sample_dual",
    name = "Gold Rewards",
    issuer = "Sample Bank",
    network = "Mastercard",
    availableNetworks = listOf("Mastercard", "Amex", "RuPay"),
    maxNetworks = 2,
  )

@Preview(showBackground = true)
@Composable
private fun NetworkPickerLightPreview() {
  PreviewHost(dark = false) {
    NetworkPicker(sampleNetworkCard, OwnedCard("sample_dual", selectedNetworks = listOf("Mastercard", "Amex"))) {}
  }
}

@Preview(showBackground = true)
@Composable
private fun NetworkPickerDarkPreview() {
  PreviewHost(dark = true) {
    NetworkPicker(sampleNetworkCard.copy(maxNetworks = 1), OwnedCard("sample_dual")) {}
  }
}
