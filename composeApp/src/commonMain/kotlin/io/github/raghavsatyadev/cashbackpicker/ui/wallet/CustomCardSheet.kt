package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.theme.ui.controlBorder
import io.github.raghavsatyadev.cashbackpicker.data.appJson
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.custom_add_body
import io.github.raghavsatyadev.cashbackpicker.resources.custom_add_button
import io.github.raghavsatyadev.cashbackpicker.resources.custom_add_title
import io.github.raghavsatyadev.cashbackpicker.resources.custom_bank
import io.github.raghavsatyadev.cashbackpicker.resources.custom_bonus_cap
import io.github.raghavsatyadev.cashbackpicker.resources.custom_bonus_rate
import io.github.raghavsatyadev.cashbackpicker.resources.custom_bonus_title
import io.github.raghavsatyadev.cashbackpicker.resources.custom_cap
import io.github.raghavsatyadev.cashbackpicker.resources.custom_cap_period
import io.github.raghavsatyadev.cashbackpicker.resources.custom_debit_tier
import io.github.raghavsatyadev.cashbackpicker.resources.custom_delete
import io.github.raghavsatyadev.cashbackpicker.resources.custom_delete_account
import io.github.raghavsatyadev.cashbackpicker.resources.custom_edit_title
import io.github.raghavsatyadev.cashbackpicker.resources.custom_excluded
import io.github.raghavsatyadev.cashbackpicker.resources.custom_fee
import io.github.raghavsatyadev.cashbackpicker.resources.custom_form
import io.github.raghavsatyadev.cashbackpicker.resources.custom_form_physical
import io.github.raghavsatyadev.cashbackpicker.resources.custom_form_virtual
import io.github.raghavsatyadev.cashbackpicker.resources.custom_kind
import io.github.raghavsatyadev.cashbackpicker.resources.custom_kind_credit
import io.github.raghavsatyadev.cashbackpicker.resources.custom_kind_debit
import io.github.raghavsatyadev.cashbackpicker.resources.custom_name
import io.github.raghavsatyadev.cashbackpicker.resources.custom_network
import io.github.raghavsatyadev.cashbackpicker.resources.custom_new_title
import io.github.raghavsatyadev.cashbackpicker.resources.custom_orientation
import io.github.raghavsatyadev.cashbackpicker.resources.custom_orientation_landscape
import io.github.raghavsatyadev.cashbackpicker.resources.custom_orientation_portrait
import io.github.raghavsatyadev.cashbackpicker.resources.custom_period_cycle
import io.github.raghavsatyadev.cashbackpicker.resources.custom_period_month
import io.github.raghavsatyadev.cashbackpicker.resources.custom_period_quarter
import io.github.raghavsatyadev.cashbackpicker.resources.custom_period_year
import io.github.raghavsatyadev.cashbackpicker.resources.custom_rate
import io.github.raghavsatyadev.cashbackpicker.resources.custom_rate_hint
import io.github.raghavsatyadev.cashbackpicker.resources.custom_rupay_hint
import io.github.raghavsatyadev.cashbackpicker.resources.custom_save
import io.github.raghavsatyadev.cashbackpicker.resources.custom_save_account
import io.github.raghavsatyadev.cashbackpicker.resources.ic_credit_card_add
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyButton
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.filter.ToggleChip
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.time.Clock
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** "Card not listed?" tile at the end of a card list; opens [CustomCardSheet]. */
@Composable
internal fun AddCardTile(onAdd: () -> Unit, modifier: Modifier = Modifier) {
  Surface(
    onClick = onAdd,
    // 48dp tonal button (24dp radius) set 16dp in.
    shape = RoundedCornerShape(40.dp),
    color = MaterialTheme.colorScheme.tertiaryContainer,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(stringResource(Res.string.custom_add_title), style = MaterialTheme.typography.titleMedium)
      Text(
        stringResource(Res.string.custom_add_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
      )
      FilledTonalButton(border = controlBorder(), onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(painterResource(Res.drawable.ic_credit_card_add), null, Modifier.padding(end = 8.dp))
        Text(stringResource(Res.string.custom_add_button))
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun AddCardTilePreview() {
  PreviewHost(dark = false) { AddCardTile(onAdd = {}) }
}

@Preview(showBackground = true)
@Composable
private fun AddCardTileDarkPreview() {
  PreviewHost(dark = true) { AddCardTile(onAdd = {}) }
}

private val DraftSaver =
  Saver<CustomCardDraft, String>(
    save = { appJson.encodeToString(CustomCardDraft.serializer(), it) },
    restore = { appJson.decodeFromString(CustomCardDraft.serializer(), it) },
  )

/**
 * Bottom sheet to add or edit a card the catalogue doesn't list. [initial] null adds a new card.
 * [banks] are known issuer names offered as one-tap picks, so bank alerts still match the card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CustomCardSheet(
  initial: CardProduct?,
  banks: List<String>,
  onEvent: (WalletEvent) -> Unit,
  onDismiss: () -> Unit,
) {
  var draft by
    rememberSaveable(initial?.id, stateSaver = DraftSaver) {
      mutableStateOf(initial?.let(CustomCardDraft::from) ?: CustomCardDraft())
    }
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    CustomCardForm(
      draft = draft,
      banks = banks,
      onDraft = { draft = it },
      onSave = {
        draft.toCard("custom_${Clock.System.now().toEpochMilliseconds()}")?.let { onEvent(WalletEvent.SaveCustomCard(it)) }
        onDismiss()
      },
      onDelete =
        initial?.let { card ->
          {
            onEvent(WalletEvent.DeleteCustomCard(card.id))
            onDismiss()
          }
        },
    )
  }
}

/** The form itself, stateless so it previews without a sheet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomCardForm(
  draft: CustomCardDraft,
  banks: List<String>,
  onDraft: (CustomCardDraft) -> Unit,
  onSave: () -> Unit,
  onDelete: (() -> Unit)?,
) {
  val s = MaterialTheme.colorScheme
  Column(
    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 20.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      stringResource(if (draft.id == null) Res.string.custom_new_title else Res.string.custom_edit_title),
      style = MaterialTheme.typography.headlineSmall,
    )
    Text(stringResource(Res.string.custom_rupay_hint), style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
    Text(stringResource(Res.string.custom_kind), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      ToggleChip(draft.kind == CardKind.CREDIT, stringResource(Res.string.custom_kind_credit)) {
        onDraft(draft.copy(kind = CardKind.CREDIT))
      }
      ToggleChip(draft.kind == CardKind.DEBIT, stringResource(Res.string.custom_kind_debit)) {
        onDraft(draft.copy(kind = CardKind.DEBIT))
      }
    }
    FormText(Res.string.custom_name, draft.name, words = true) { onDraft(draft.copy(name = it)) }
    FormText(Res.string.custom_bank, draft.bank, words = true) { onDraft(draft.copy(bank = it)) }
    val suggestions = banks.filter { draft.bank.isBlank() || (it.contains(draft.bank.trim(), true) && it != draft.bank) }.take(8)
    if (suggestions.isNotEmpty()) {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        suggestions.forEach { b -> ToggleChip(false, b) { onDraft(draft.copy(bank = b)) } }
      }
    }
    if (draft.kind == CardKind.DEBIT) {
      Text(stringResource(Res.string.custom_debit_tier), style = MaterialTheme.typography.titleSmall)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CustomCardDraft.debitTiers.forEach { tier ->
          val shortTier = tier.substringBefore(" /")
          val selected = draft.name.contains(shortTier, ignoreCase = true)
          ToggleChip(selected, tier) {
            val nextNet = if (tier.contains("Select") && !draft.network.contains("RuPay")) "RuPay Select" else draft.network
            val nextName =
              if (draft.name.isBlank()) {
                listOfNotNull(draft.bank.takeIf { it.isNotBlank() }, shortTier, "debit card").joinToString(" ")
              } else draft.name
            onDraft(draft.copy(name = nextName, network = nextNet))
          }
        }
      }
    }
    if (draft.kind != CardKind.BANK_ACCOUNT) {
      Text(stringResource(Res.string.custom_network), style = MaterialTheme.typography.titleSmall)
      val netChoices =
        if (draft.kind == CardKind.DEBIT) CustomCardDraft.debitNetworks else CustomCardDraft.networks
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        netChoices.forEach { net ->
          ToggleChip(draft.network == net, net) { onDraft(draft.copy(network = net)) }
        }
      }
      Text(stringResource(Res.string.custom_form), style = MaterialTheme.typography.titleSmall)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ToggleChip(!draft.virtualOnly, stringResource(Res.string.custom_form_physical)) {
          onDraft(draft.copy(virtualOnly = false))
        }
        ToggleChip(draft.virtualOnly, stringResource(Res.string.custom_form_virtual)) {
          onDraft(draft.copy(virtualOnly = true))
        }
      }
      Text(stringResource(Res.string.custom_orientation), style = MaterialTheme.typography.titleSmall)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ToggleChip(!draft.portrait, stringResource(Res.string.custom_orientation_landscape)) {
          onDraft(draft.copy(portrait = false))
        }
        ToggleChip(draft.portrait, stringResource(Res.string.custom_orientation_portrait)) {
          onDraft(draft.copy(portrait = true))
        }
      }
    }
    FormNumber(Res.string.custom_rate, draft.rate, suffix = "%", decimal = true) { onDraft(draft.copy(rate = it)) }
    Text(stringResource(Res.string.custom_rate_hint), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
    FormNumber(Res.string.custom_cap, draft.cap, prefix = "₹") { onDraft(draft.copy(cap = it)) }

    Text(stringResource(Res.string.custom_bonus_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
    CategoryChips(draft.bonusCategories) { onDraft(draft.copy(bonusCategories = it)) }
    if (draft.bonusCategories.isNotEmpty()) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FormNumber(Res.string.custom_bonus_rate, draft.bonusRate, suffix = "%", decimal = true, modifier = Modifier.weight(1f)) {
          onDraft(draft.copy(bonusRate = it))
        }
        FormNumber(Res.string.custom_bonus_cap, draft.bonusCap, prefix = "₹", modifier = Modifier.weight(1f)) {
          onDraft(draft.copy(bonusCap = it))
        }
      }
    }
    if (draft.cap.isNotBlank() || draft.bonusCap.isNotBlank()) {
      Text(stringResource(Res.string.custom_cap_period), style = MaterialTheme.typography.titleSmall)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CapPeriod.entries.forEach { p -> ToggleChip(draft.capPeriod == p, stringResource(p.label())) { onDraft(draft.copy(capPeriod = p)) } }
      }
    }

    if (draft.kind != CardKind.BANK_ACCOUNT) {
      Text(stringResource(Res.string.custom_excluded), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
      CategoryChips(draft.excluded) { onDraft(draft.copy(excluded = it)) }
      FormNumber(Res.string.custom_fee, draft.annualFee, prefix = "₹") { onDraft(draft.copy(annualFee = it)) }
    }

    Row(
      Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val isAccount = draft.kind == CardKind.BANK_ACCOUNT
      if (onDelete != null) {
        TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) {
          Text(
            stringResource(if (isAccount) Res.string.custom_delete_account else Res.string.custom_delete),
            color = s.error,
          )
        }
      }
      EnergyButton(onClick = onSave, enabled = draft.canSave, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(if (isAccount) Res.string.custom_save_account else Res.string.custom_save))
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun CustomCardFormNewPreview() {
  PreviewHost(dark = false) {
    CustomCardForm(CustomCardDraft(), listOf("HDFC Bank", "SBI Card", "Axis Bank", "ICICI Bank"), {}, {}, null)
  }
}

@Preview(showBackground = true)
@Composable
private fun CustomCardFormEditDarkPreview() {
  PreviewHost(dark = true) {
    CustomCardForm(
      CustomCardDraft(
        id = "custom_1",
        name = "SBI SimplySAVE RuPay",
        bank = "SBI Card",
        rate = "0.25",
        bonusRate = "2.5",
        bonusCap = "500",
        bonusCategories = setOf(Category.DINING, Category.GROCERY, Category.ENTERTAINMENT),
        excluded = setOf(Category.FUEL, Category.RENT),
        annualFee = "499",
      ),
      emptyList(),
      {},
      {},
      {},
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChips(selected: Set<Category>, onChange: (Set<Category>) -> Unit) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    CustomCardDraft.pickable.forEach { c ->
      ToggleChip(c in selected, stringResource(c.label())) { onChange(if (c in selected) selected - c else selected + c) }
    }
  }
}

@Composable
private fun FormText(label: StringResource, value: String, words: Boolean = false, onChange: (String) -> Unit) {
  OutlinedTextField(
    value = value,
    onValueChange = { onChange(it.take(60)) },
    label = { Text(stringResource(label)) },
    singleLine = true,
    keyboardOptions = KeyboardOptions(capitalization = if (words) KeyboardCapitalization.Words else KeyboardCapitalization.None),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth(),
  )
}

@Composable
private fun FormNumber(
  label: StringResource,
  value: String,
  prefix: String? = null,
  suffix: String? = null,
  decimal: Boolean = false,
  modifier: Modifier = Modifier.fillMaxWidth(),
  onChange: (String) -> Unit,
) {
  OutlinedTextField(
    value = value,
    onValueChange = { raw -> onChange(raw.filter { it.isDigit() || (decimal && it == '.') }.take(if (decimal) 5 else 8)) },
    label = { Text(stringResource(label)) },
    prefix = prefix?.let { { Text(it) } },
    suffix = suffix?.let { { Text(it) } },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
    shape = MaterialTheme.shapes.medium,
    modifier = modifier,
  )
}

private fun CapPeriod.label(): StringResource =
  when (this) {
    CapPeriod.MONTH -> Res.string.custom_period_month
    CapPeriod.STATEMENT_CYCLE -> Res.string.custom_period_cycle
    CapPeriod.QUARTER -> Res.string.custom_period_quarter
    CapPeriod.CARD_YEAR -> Res.string.custom_period_year
  }
