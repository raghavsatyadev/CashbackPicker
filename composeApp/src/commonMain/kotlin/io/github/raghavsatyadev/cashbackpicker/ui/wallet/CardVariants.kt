package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.appkit.energy.EnergySegmentedRow
import io.github.raghavsatyadev.appkit.energy.EnergySwitch
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_variant
import io.github.raghavsatyadev.cashbackpicker.rules.CardGroup
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.VariantKind
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

/**
 * A catalogue card, or a card group shown as one tile: the group's name outside, its versions
 * picked inside. Receives only its own [group], [variants], [owned] record, and [yearSpend] so
 * edits to other cards or UPI apps never recompose this row.
 */
@Composable
internal fun GroupedCardRow(
  shown: CardProduct,
  group: CardGroup?,
  variants: List<CardProduct>,
  owned: OwnedCard?,
  yearSpend: Double,
  onEvent: (WalletEvent) -> Unit,
  onSource: (String) -> Unit,
  onDetails: (String) -> Unit = {},
  onEdit: (String) -> Unit = {},
) {
  var picked by rememberSaveable(shown.group ?: shown.id) { mutableStateOf(shown.id) }
  val currentId = owned?.cardId ?: picked
  val card = variants.firstOrNull { it.id == currentId } ?: shown
  val hasVariants = group != null && variants.size > 1
  CardRow(
    card = card,
    owned = owned,
    spent = yearSpend,
    onEvent = onEvent,
    onSource = onSource,
    onDetails = onDetails,
    onEdit = onEdit,
    title = group?.name ?: card.name,
    hasVariants = hasVariants,
    variants = {
      if (hasVariants) {
        VariantPicker(group.kind, variants, card.id) { to ->
          if (owned != null) onEvent(WalletEvent.SelectVariant(owned.cardId, to)) else picked = to
        }
      }
    },
  )
}

/** Segmented row for pick-one versions; a switch for a base card's paid add-on. */
@Composable
internal fun VariantPicker(kind: VariantKind, variants: List<CardProduct>, selectedId: String, onPick: (String) -> Unit) {
  val haptics = rememberAppHaptics()
  val pick = { id: String ->
    if (id != selectedId) {
      haptics.tick()
      onPick(id)
    }
  }
  if (kind == VariantKind.ADD_ON && variants.size == 2) {
    val (base, addOn) = variants
    val on = selectedId == addOn.id
    val s = MaterialTheme.colorScheme
    val bg by
      animateColorAsState(
        if (on) s.tertiaryContainer else s.surfaceContainerHigh,
        AppMotion.effects(fast = true),
        label = "addon-bg",
      )
    Surface(
      onClick = { pick(if (on) base.id else addOn.id) },
      shape = MaterialTheme.shapes.large,
      color = bg,
      modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
      Row(
        Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          addOn.variant ?: addOn.name,
          style = MaterialTheme.typography.titleSmall,
          modifier = Modifier.weight(1f),
        )
        EnergySwitch(checked = on, onCheckedChange = null)
      }
    }
    return
  }
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      stringResource(Res.string.wallet_variant),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val selectedIndex = variants.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    EnergySegmentedRow(
      options = variants.map { it.variant ?: it.name },
      selectedIndex = selectedIndex,
      onSelect = { index -> variants.getOrNull(index)?.let { pick(it.id) } },
    )
  }
}

private val previewTiers =
  listOf(
    CardProduct(id = "neu_plus", name = "Tata Neu Plus", issuer = "HDFC Bank", group = "neu", variant = "Plus"),
    CardProduct(id = "neu_inf", name = "Tata Neu Infinity", issuer = "HDFC Bank", group = "neu", variant = "Infinity"),
  )

private val previewAddOn =
  listOf(
    CardProduct(id = "kiwi", name = "Kiwi", issuer = "YES Bank", group = "kiwi", variant = "Standard"),
    CardProduct(id = "kiwi_neon", name = "Kiwi with Neon", issuer = "YES Bank", group = "kiwi", variant = "Neon membership"),
  )

@Preview(showBackground = true)
@Composable
private fun VariantPickerLightPreview() {
  PreviewHost(dark = false) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      VariantPicker(VariantKind.ONE_OF, previewTiers, "neu_inf") {}
      VariantPicker(VariantKind.ADD_ON, previewAddOn, "kiwi") {}
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun VariantPickerDarkPreview() {
  PreviewHost(dark = true) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      VariantPicker(VariantKind.ONE_OF, previewTiers, "neu_plus") {}
      VariantPicker(VariantKind.ADD_ON, previewAddOn, "kiwi_neon") {}
    }
  }
}
