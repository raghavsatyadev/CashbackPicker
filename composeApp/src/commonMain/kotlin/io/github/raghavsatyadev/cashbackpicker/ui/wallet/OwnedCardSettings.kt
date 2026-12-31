package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.detail_remove
import io.github.raghavsatyadev.cashbackpicker.resources.detail_your_bank_account
import io.github.raghavsatyadev.cashbackpicker.resources.detail_your_card
import io.github.raghavsatyadev.cashbackpicker.resources.detail_your_debit_card
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_credit_limit
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_credit_limit_hint
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_due_day
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_lifetime_free
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_lifetime_free_hint
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_own_rate
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_statement_day
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Fees
import io.github.raghavsatyadev.cashbackpicker.rules.VariantKind
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.recommend.AmountField
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewWalletFixtures
import org.jetbrains.compose.resources.stringResource

/**
 * Everything the user sets on a card they own: which version, lifetime free, statement and due
 * days, the credit limit (only for limit-based caps), their own rate, this year's progress, and
 * removal. [card] is the catalogue card; progress and fees read it through [Fees].
 */
@Composable
internal fun OwnedCardSettings(
  card: CardProduct,
  owned: OwnedCard,
  spent: Double,
  variants: List<CardProduct>,
  variantKind: VariantKind,
  onEvent: (WalletEvent) -> Unit,
  hasStatementPassword: Boolean = false,
  onImportStatements: (() -> Unit)? = null,
  onManagePdfPassword: (() -> Unit)? = null,
) {
  val s = MaterialTheme.colorScheme
  GlassPanel(shape = MaterialTheme.shapes.extraLarge, color = s.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      val headingRes =
        when (card.kind) {
          CardKind.CREDIT -> Res.string.detail_your_card
          CardKind.DEBIT -> Res.string.detail_your_debit_card
          CardKind.BANK_ACCOUNT -> Res.string.detail_your_bank_account
        }
      Text(stringResource(headingRes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      if (variants.size > 1) {
        VariantPicker(variantKind, variants, owned.cardId) { onEvent(WalletEvent.SelectVariant(owned.cardId, it)) }
      }
      if (card.availableNetworks.size > 1) {
        NetworkPicker(card, owned) { onEvent(WalletEvent.SelectNetworks(owned.cardId, it)) }
      }
      if (card.annualFee != null) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 52.dp)
              .clip(MaterialTheme.shapes.medium)
              .toggleable(value = owned.lifetimeFree, role = Role.Switch) {
                onEvent(WalletEvent.LifetimeFree(owned.cardId, it))
              }
              .padding(vertical = 4.dp),
        ) {
          Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.wallet_lifetime_free), style = MaterialTheme.typography.bodyLarge)
            Text(
              stringResource(Res.string.wallet_lifetime_free_hint),
              style = MaterialTheme.typography.bodySmall,
              color = s.onSurfaceVariant,
            )
          }
          Switch(checked = owned.lifetimeFree, onCheckedChange = null)
        }
      }
      if (card.milestones.isNotEmpty() || card.upiRules.any { it.tiers.isNotEmpty() }) {
        CardProgressPanel(Fees.apply(card, owned), owned, spent, onEvent)
      }
      if (card.kind == CardKind.CREDIT) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AmountField(Res.string.wallet_statement_day, owned.statementDay?.toDouble(), rupees = false, Modifier.weight(1f)) {
            onEvent(WalletEvent.StatementDay(card.id, it?.toInt()?.takeIf { d -> d in 1..28 }))
          }
          AmountField(Res.string.wallet_due_day, owned.dueDay?.toDouble(), rupees = false, Modifier.weight(1f)) {
            onEvent(WalletEvent.DueDay(card.id, it?.toInt()?.takeIf { d -> d in 1..28 }))
          }
        }
        if (card.upiRules.any { it.monthlyCapPercentOfLimit != null }) {
          AmountField(Res.string.wallet_credit_limit, owned.creditLimit, supporting = Res.string.wallet_credit_limit_hint) {
            onEvent(WalletEvent.CreditLimit(card.id, it))
          }
        }
      }
      if (card.upiRules.isEmpty()) {
        RateField(Res.string.wallet_own_rate, owned.userRatePercent) { onEvent(WalletEvent.CardRate(card.id, it)) }
      }
      if (
        (card.kind == CardKind.CREDIT || card.kind == CardKind.DEBIT) &&
          onImportStatements != null &&
          onManagePdfPassword != null
      ) {
        CardStatementActionsRow(
          hasSavedPassword = hasStatementPassword,
          onImportStatements = onImportStatements,
          onManagePdfPassword = onManagePdfPassword,
        )
      }
      TextButton(
        onClick = { onEvent(WalletEvent.ToggleCard(owned.cardId)) },
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(stringResource(Res.string.detail_remove), color = s.error)
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun OwnedCardSettingsLightPreview() {
  PreviewHost(dark = false) {
    OwnedCardSettings(
      card = PreviewWalletFixtures.multiRuleCard,
      owned = PreviewWalletFixtures.multiRuleOwnedLifetimeFree,
      spent = 142_000.0,
      variants = emptyList(),
      variantKind = VariantKind.ONE_OF,
      onEvent = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun OwnedCardSettingsDarkPreview() {
  PreviewHost(dark = true) {
    OwnedCardSettings(
      card = PreviewWalletFixtures.multiRuleCard,
      owned = PreviewWalletFixtures.multiRuleOwnedFee,
      spent = 142_000.0,
      variants = emptyList(),
      variantKind = VariantKind.ONE_OF,
      onEvent = {},
    )
  }
}
