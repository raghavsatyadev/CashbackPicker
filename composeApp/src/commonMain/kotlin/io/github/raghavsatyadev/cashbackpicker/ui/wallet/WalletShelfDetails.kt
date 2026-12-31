package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsight
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.detail_via_card
import io.github.raghavsatyadev.cashbackpicker.resources.home_recent
import io.github.raghavsatyadev.cashbackpicker.resources.insights_cap_window
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_cycle
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_month
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_quarter
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_year
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_earned_month
import io.github.raghavsatyadev.cashbackpicker.resources.insights_no_cap
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_action_edit
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_manage_short
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_shelf_rules
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_view_details
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Fees
import io.github.raghavsatyadev.cashbackpicker.rules.PointValues
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.text
import io.github.raghavsatyadev.appkit.energy.EnergyBar
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.rewardNumerals
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardBadge
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

/** What the shelf's centred card has earned, what it pays on, and what it was last used for. */
@Composable
internal fun ShelfCardDetails(
  state: WalletUiState,
  card: WalletDeckCard,
  onCard: (String) -> Unit,
  onEditCard: (String) -> Unit,
  onManage: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val owned = state.wallet.cards.firstOrNull { it.cardId == card.id }
  val product =
    remember(state.ownedCards, owned, card.id) {
      state.ownedCards.firstOrNull { it.id == card.id }?.let {
        Fees.apply(PointValues.apply(it, owned), owned)
      }
    }
  Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
    ShelfSummaryCard(
      card = card,
      product = product,
      owned = owned,
      spent = state.yearSpend[card.id] ?: 0.0,
      insight = state.cardInsights[card.id],
      earned = state.earnedThisMonthByCard[card.id] ?: 0.0,
      onDetails = { onCard(card.id) },
      onEdit = { if (card.custom) onEditCard(card.id) else onManage() },
    )
    if (product != null) ShelfRules(product, owned, state)
    val recent = state.recentByCard[card.id]
    if (!recent.isNullOrEmpty()) ShelfRecent(recent, state.appNames)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShelfSummaryCard(
  card: WalletDeckCard,
  product: CardProduct?,
  owned: OwnedCard?,
  spent: Double,
  insight: CardInsight?,
  earned: Double,
  onDetails: () -> Unit,
  onEdit: () -> Unit,
) {
  val headline = product?.let { cardRateParts(it, spent, owned).first }
  GlassPanel {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          card.title,
          Modifier.weight(1f),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (headline != null) {
          Spacer(Modifier.width(8.dp))
          RatePill(headline, Modifier.sharedCardBadge(card.id))
        }
      }
      CardEarned(earned, insight)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        EnergyButton(onClick = onDetails) { Text(stringResource(Res.string.wallet_view_details)) }
        EnergySecondaryButton(onClick = onEdit) {
          Text(
            stringResource(
              if (card.custom) Res.string.wallet_action_edit else Res.string.wallet_manage_short
            )
          )
        }
      }
    }
  }
}

/** What the card has paid back this month, and how much of its cap that has used. Shared by the shelf and the detail page. */
@Composable
internal fun CardEarned(earned: Double, insight: CardInsight?, modifier: Modifier = Modifier) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Column {
      Text(
        stringResource(Res.string.wallet_earned_month),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(formatRupees(earned), style = rewardNumerals(48.sp))
    }
    ShelfLimit(insight)
  }
}

/** The monthly cap, or else the next milestone, as a bar. */
@Composable
private fun ShelfLimit(insight: CardInsight?) {
  if (insight == null) return
  val capTotal = insight.capTotal?.takeIf { it > 0.0 }
  val next = insight.next
  val label: String
  val fraction: Float?
  when {
    capTotal != null -> {
      val used = insight.capUsed ?: 0.0
      val window =
        stringResource(
          when (insight.capPeriod) {
            CapPeriod.MONTH -> Res.string.lookup_cap_month
            CapPeriod.STATEMENT_CYCLE -> Res.string.lookup_cap_cycle
            CapPeriod.QUARTER -> Res.string.lookup_cap_quarter
            CapPeriod.CARD_YEAR -> Res.string.lookup_cap_year
          }
        )
      label =
        stringResource(
          Res.string.insights_cap_window,
          formatRupees(used),
          formatRupees(capTotal, paise = false),
          window,
        )
      fraction = (used / capTotal).toFloat().coerceIn(0f, 1f)
    }
    next != null -> {
      label = next.text()
      fraction = insight.nextFraction
    }
    else -> {
      label = stringResource(Res.string.insights_no_cap)
      fraction = null
    }
  }
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
      label,
      style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (fraction != null) {
      EnergyBar({ fraction }, if (capTotal != null && fraction >= 1f) EnergyHue.Coral else EnergyHue.Gold)
    }
  }
}

@Composable
private fun ShelfRules(card: CardProduct, owned: OwnedCard?, state: WalletUiState) {
  val titles = ruleTitles(card, state.appNames, state.merchantNames)
  val networks = owned?.let { card.effectiveNetworks(it) }
  val active =
    card.upiRules.indices.filter { networks == null || card.upiRules[it].appliesToNetworks(networks) }
  if (active.isEmpty()) return
  ShelfSection(stringResource(Res.string.wallet_shelf_rules)) {
    active.forEach { i ->
      ShelfRow {
        Column(Modifier.weight(1f)) {
          Text(
            titles[i],
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
          )
          Text(
            viaLabel(card.upiRules[i], state.appNames),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun ShelfRecent(recent: List<LoggedPayment>, appNames: Map<String, String>) {
  ShelfSection(stringResource(Res.string.home_recent)) {
    recent.forEach { payment ->
      ShelfRow {
        Text(
          payment.payeeName?.takeIf { it.isNotBlank() }
            ?: payment.payeeVpa.ifBlank {
              appNames[payment.appId] ?: stringResource(Res.string.detail_via_card)
            },
          Modifier.weight(1f),
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
          Text(
            formatRupees(payment.amount),
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
          )
          if (payment.earned > 0.0) {
            Text(
              "+${formatRupees(payment.earned)}",
              style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
              color = MaterialTheme.colorScheme.tertiary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ShelfSection(title: String, rows: @Composable () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      title,
      Modifier.padding(start = 4.dp, bottom = 6.dp),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
    )
    GlassPanel { Column(Modifier.padding(vertical = 6.dp)) { rows() } }
  }
}

@Composable
private fun ShelfRow(
  content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
  Row(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
  )
}

@Composable
private fun ShelfDetailsPreviewBody() {
  ShelfCardDetails(
    state = sampleWalletState(),
    card = sampleDeckCards().first(),
    onCard = {},
    onEditCard = {},
    onManage = {},
    modifier = Modifier.padding(16.dp),
  )
}

@Preview(showBackground = true)
@Composable
private fun ShelfDetailsLightPreview() {
  PreviewHost(dark = false) { ShelfDetailsPreviewBody() }
}

@Preview(showBackground = true)
@Composable
private fun ShelfDetailsDarkPreview() {
  PreviewHost(dark = true) { ShelfDetailsPreviewBody() }
}
