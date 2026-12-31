package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.merchant.MerchantEntry
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.detail_any_app
import io.github.raghavsatyadev.cashbackpicker.resources.detail_any_upi_or_card
import io.github.raghavsatyadev.cashbackpicker.resources.detail_block
import io.github.raghavsatyadev.cashbackpicker.resources.detail_cap_limit_set
import io.github.raghavsatyadev.cashbackpicker.resources.detail_cap_limit_unset
import io.github.raghavsatyadev.cashbackpicker.resources.detail_cap_matches
import io.github.raghavsatyadev.cashbackpicker.resources.detail_cap_multiplier
import io.github.raghavsatyadev.cashbackpicker.resources.detail_cap_shared
import io.github.raghavsatyadev.cashbackpicker.resources.detail_cap_window
import io.github.raghavsatyadev.cashbackpicker.resources.detail_card_online_only
import io.github.raghavsatyadev.cashbackpicker.resources.detail_card_only
import io.github.raghavsatyadev.cashbackpicker.resources.detail_card_pos_only
import io.github.raghavsatyadev.cashbackpicker.resources.detail_handoff_only
import io.github.raghavsatyadev.cashbackpicker.resources.detail_mcc_count
import io.github.raghavsatyadev.cashbackpicker.resources.detail_min
import io.github.raghavsatyadev.cashbackpicker.resources.detail_report
import io.github.raghavsatyadev.cashbackpicker.resources.detail_rule_all_spends
import io.github.raghavsatyadev.cashbackpicker.resources.detail_rule_card_general
import io.github.raghavsatyadev.cashbackpicker.resources.detail_rule_card_online_general
import io.github.raghavsatyadev.cashbackpicker.resources.detail_rule_card_pos_general
import io.github.raghavsatyadev.cashbackpicker.resources.detail_rule_else
import io.github.raghavsatyadev.cashbackpicker.resources.detail_rule_general
import io.github.raghavsatyadev.cashbackpicker.resources.detail_rule_merchants
import io.github.raghavsatyadev.cashbackpicker.resources.detail_scan_only
import io.github.raghavsatyadev.cashbackpicker.resources.detail_tier
import io.github.raghavsatyadev.cashbackpicker.resources.detail_tier_retro
import io.github.raghavsatyadev.cashbackpicker.resources.detail_via
import io.github.raghavsatyadev.cashbackpicker.resources.detail_via_card
import io.github.raghavsatyadev.cashbackpicker.resources.detail_via_card_online
import io.github.raghavsatyadev.cashbackpicker.resources.detail_via_card_pos
import io.github.raghavsatyadev.cashbackpicker.resources.detail_window_month
import io.github.raghavsatyadev.cashbackpicker.resources.detail_window_quarter
import io.github.raghavsatyadev.cashbackpicker.resources.detail_window_statement
import io.github.raghavsatyadev.cashbackpicker.resources.detail_window_year
import io.github.raghavsatyadev.cashbackpicker.resources.ic_error_outline_filled
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.RewardRule
import io.github.raghavsatyadev.cashbackpicker.rules.Trust
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Each rule's name, by what it covers: its partner brands, its categories, its merchant codes, or "everything else"
 * (or "all UPI shop payments" when no rule is narrower), then its rate. Two rules with the same
 * name are told apart by the app they pay through.
 */
@Composable
internal fun ruleTitles(
  card: CardProduct,
  appNames: Map<String, String>,
  merchantNames: Map<String, String> = emptyMap(),
): List<String> {
  val anySpecific = card.upiRules.any { it.categories.isNotEmpty() || it.mccs.isNotEmpty() }
  // "Everything else" would undersell a rule that covers all online spends (BoB Eterna 5X).
  val onlineHasSpecific =
    card.upiRules.any {
      (it.categories.isNotEmpty() || it.mccs.isNotEmpty()) && it.matchesMode(PayMode.CARD_ONLINE)
    }
  val names =
    card.upiRules.map { r ->
      // Null unless every partner has a name, so a partial list never hides one.
      val partners = r.merchantIds.mapNotNull { merchantNames[it] }.takeIf { it.isNotEmpty() && it.size == r.merchantIds.size }
      when {
        partners != null -> partners.joinToString(", ")
        r.categories.isNotEmpty() -> r.categories.map { stringResource(it.label()).replaceFirstChar { c -> c.uppercase() } }.joinToString(", ")
        r.mccs.isNotEmpty() -> stringResource(Res.string.detail_rule_merchants)
        r.modes == listOf(PayMode.CARD_ONLINE) && !onlineHasSpecific ->
          stringResource(Res.string.detail_rule_card_online_general)
        anySpecific -> stringResource(Res.string.detail_rule_else)
        r.modes == listOf(PayMode.CARD_ONLINE) -> stringResource(Res.string.detail_rule_card_online_general)
        r.modes == listOf(PayMode.CARD_POS) -> stringResource(Res.string.detail_rule_card_pos_general)
        r.modes.all { it.isCard } -> stringResource(Res.string.detail_rule_card_general)
        r.modes.any { it.isCard } -> stringResource(Res.string.detail_rule_all_spends)
        else -> stringResource(Res.string.detail_rule_general)
      }
    }
  val counts = names.groupingBy { it }.eachCount()
  return card.upiRules.mapIndexed { i, r ->
    val name =
      if ((counts[names[i]] ?: 0) > 1) names[i] + " · " + viaLabel(r, appNames) else names[i]
    name + " · " + formatRate(r.ratePercent) + "%"
  }
}

/** A readable name per catalogue brand: its first phrase in title case. */
internal fun merchantNames(merchants: List<MerchantEntry>): Map<String, String> =
  merchants.associate { m ->
    val phrase = m.names.firstOrNull() ?: m.id.replace('_', ' ')
    m.id to phrase.split(' ').joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
  }

/** The app a rule pays through, or "any UPI app". */
@Composable
internal fun viaLabel(rule: RewardRule, appNames: Map<String, String>): String =
  when {
    rule.viaApps.isNotEmpty() -> rule.viaApps.joinToString(", ") { appNames[it] ?: it }
    rule.modes == listOf(PayMode.CARD_ONLINE) -> stringResource(Res.string.detail_via_card_online)
    rule.modes == listOf(PayMode.CARD_POS) -> stringResource(Res.string.detail_via_card_pos)
    rule.modes.all { it.isCard } -> stringResource(Res.string.detail_via_card)
    rule.modes.any { it.isCard } -> stringResource(Res.string.detail_any_upi_or_card)
    else -> stringResource(Res.string.detail_any_app)
  }

/** One reward rule: its name and rate, where it applies, its limits, and how sure the catalogue is of it. */
@Composable
internal fun RuleSection(
  index: Int,
  rule: RewardRule,
  title: String,
  card: CardProduct,
  owned: OwnedCard?,
  appNames: Map<String, String>,
  onSource: (String) -> Unit,
  onReport: (Int) -> Unit,
) {
  val s = MaterialTheme.colorScheme
  GlassPanel(shape = MaterialTheme.shapes.extraLarge, color = s.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
    Column(
      Modifier.animateContentSize(AppMotion.effects()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(title, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
      if (rule.networks.isNotEmpty()) NetworkBadge(rule.networks)
      Text(
        if (rule.viaApps.isEmpty()) viaLabel(rule, appNames)
        else stringResource(Res.string.detail_via, viaLabel(rule, appNames)),
        style = MaterialTheme.typography.bodyMedium,
        color = s.onSurfaceVariant,
      )
      if (rule.modes.size == 1) {
        val modeRes =
          when (rule.modes.single()) {
            PayMode.SCAN -> Res.string.detail_scan_only
            PayMode.HANDOFF -> Res.string.detail_handoff_only
            PayMode.CARD -> Res.string.detail_card_only
            PayMode.CARD_ONLINE -> Res.string.detail_card_online_only
            PayMode.CARD_POS -> Res.string.detail_card_pos_only
          }
        Fact(stringResource(modeRes))
      } else if (rule.modes.all { it.isCard }) {
        Fact(stringResource(Res.string.detail_card_only))
      }
      rule.minAmount?.let { Fact(stringResource(Res.string.detail_min, formatRupees(it, paise = false))) }
      rule.blockRupees?.let { Fact(stringResource(Res.string.detail_block, formatRupees(it, paise = false))) }
      if (rule.mccs.isNotEmpty()) Fact(stringResource(Res.string.detail_mcc_count, rule.mccs.size))
      CapFacts(rule, card, owned)
      rule.tiers.forEach { t ->
        Fact(stringResource(Res.string.detail_tier, formatRupees(t.fromSpend, paise = false), formatRate(t.ratePercent) + "%"))
      }
      if (rule.tiersRetroactive) Fact(stringResource(Res.string.detail_tier_retro))
      rule.note?.let { Fact(it) }
      TrustRow(Trust.of(rule, card), onSource)
      TextButton(onClick = { onReport(index) }, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(painterResource(Res.drawable.ic_error_outline_filled), null, Modifier.padding(end = 4.dp))
        Text(stringResource(Res.string.detail_report))
      }
    }
  }
}

/** The only networks this rate is paid on. */
@Composable
private fun NetworkBadge(networks: List<String>) {
  val s = MaterialTheme.colorScheme
  Surface(shape = MaterialTheme.shapes.small, color = s.secondaryContainer, contentColor = s.onSecondaryContainer) {
    Text(
      networks.joinToString(" / "),
      style = MaterialTheme.typography.labelMedium,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
    )
  }
}

/** The rule's caps, each with its window. A cap shared with another rule says so. */
@Composable
private fun CapFacts(rule: RewardRule, card: CardProduct, owned: OwnedCard?) {
  val window = stringResource(windowRes(card.capPeriod))
  rule.monthlyCap?.let { cap ->
    val amount = formatRupees(cap, paise = false)
    if (rule.capMatchesOtherCashback) Fact(stringResource(Res.string.detail_cap_matches, window, amount))
    else Fact(stringResource(Res.string.detail_cap_window, amount, window))
  }
  rule.capMultiplierOfOtherCashback?.let { mult ->
    Fact(stringResource(Res.string.detail_cap_multiplier, formatRate(mult), window))
  }
  rule.monthlyCapPercentOfLimit?.let { pct ->
    val percent = formatRate(pct) + "%"
    val limit = owned?.creditLimit?.takeIf { it > 0.0 }
    if (limit == null) Fact(stringResource(Res.string.detail_cap_limit_unset, percent, window))
    else
      Fact(
        stringResource(
          Res.string.detail_cap_limit_set,
          formatRupees(limit * pct / 100.0, paise = false),
          window,
          formatRate(pct),
        )
      )
  }
  if (rule.capGroup != null && card.upiRules.count { it.capGroup == rule.capGroup } > 1) {
    Fact(stringResource(Res.string.detail_cap_shared))
  }
}

private fun windowRes(period: CapPeriod): StringResource =
  when (period) {
    CapPeriod.MONTH -> Res.string.detail_window_month
    CapPeriod.STATEMENT_CYCLE -> Res.string.detail_window_statement
    CapPeriod.QUARTER -> Res.string.detail_window_quarter
    CapPeriod.CARD_YEAR -> Res.string.detail_window_year
  }

@Composable
internal fun Fact(text: String) {
  Text("• $text", style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
}
