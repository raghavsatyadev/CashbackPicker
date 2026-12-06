package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_variant
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.VariantKind
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import org.jetbrains.compose.resources.stringResource

/**
 * A catalogue card, or a card group shown as one tile: the group's name outside, its versions
 * picked inside. Switching versions of an owned card keeps its settings; before the card is
 * owned the pick only chooses which version the switch will add.
 */
@Composable
internal fun GroupedCardRow(
  shown: CardProduct,
  catalog: Catalog,
  wallet: Wallet,
  spent: (String) -> Double,
  onEvent: (WalletEvent) -> Unit,
  onSource: (String) -> Unit,
  onDetails: (String) -> Unit = {},
  onEdit: (String) -> Unit = {},
) {
  val group = catalog.group(shown.group)
  val variants = catalog.variantsOf(shown)
  val owned = variants.firstNotNullOfOrNull { v -> wallet.cards.firstOrNull { it.cardId == v.id } }
  var picked by rememberSaveable(shown.group ?: shown.id) { mutableStateOf(shown.id) }
  val currentId = owned?.cardId ?: picked
  val card = variants.firstOrNull { it.id == currentId } ?: shown
  val hasVariants = group != null && variants.size > 1
  CardRow(
    card = card,
    owned = owned,
    spent = spent(card.id),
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

/** Connected toggle buttons for pick-one versions; a switch for a base card's paid add-on. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    Surface(
      onClick = { pick(if (on) base.id else addOn.id) },
      shape = MaterialTheme.shapes.large,
      color = if (on) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(addOn.variant ?: addOn.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = { pick(if (it) addOn.id else base.id) })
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
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
      variants.forEachIndexed { i, v ->
        ToggleButton(
          checked = v.id == selectedId,
          onCheckedChange = { pick(v.id) },
          shapes =
            when (i) {
              0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
              variants.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
              else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            },
          modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
        ) {
          Text(v.variant ?: v.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }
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
