package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.detail_all_categories
import io.github.raghavsatyadev.cashbackpicker.resources.detail_any_app
import io.github.raghavsatyadev.cashbackpicker.resources.detail_cap_month
import io.github.raghavsatyadev.cashbackpicker.resources.detail_cap_percent
import io.github.raghavsatyadev.cashbackpicker.resources.detail_cap_statement
import io.github.raghavsatyadev.cashbackpicker.resources.detail_checked
import io.github.raghavsatyadev.cashbackpicker.resources.detail_handoff_only
import io.github.raghavsatyadev.cashbackpicker.resources.detail_min
import io.github.raghavsatyadev.cashbackpicker.resources.detail_not_checked
import io.github.raghavsatyadev.cashbackpicker.resources.detail_only
import io.github.raghavsatyadev.cashbackpicker.resources.detail_point_value
import io.github.raghavsatyadev.cashbackpicker.resources.detail_point_value_hint
import io.github.raghavsatyadev.cashbackpicker.resources.detail_report
import io.github.raghavsatyadev.cashbackpicker.resources.detail_rule
import io.github.raghavsatyadev.cashbackpicker.resources.detail_scan_only
import io.github.raghavsatyadev.cashbackpicker.resources.detail_tier
import io.github.raghavsatyadev.cashbackpicker.resources.detail_tier_retro
import io.github.raghavsatyadev.cashbackpicker.resources.detail_via
import io.github.raghavsatyadev.cashbackpicker.resources.ic_check_circle_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_error_outline_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_open_in_new
import io.github.raghavsatyadev.cashbackpicker.resources.ic_warning_amber_filled
import io.github.raghavsatyadev.cashbackpicker.resources.option_source
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_unverified
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_verified
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.RewardRule
import io.github.raghavsatyadev.cashbackpicker.rules.RuleTrust
import io.github.raghavsatyadev.cashbackpicker.rules.Trust
import io.github.raghavsatyadev.cashbackpicker.ui.components.RateBadge
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** One UPI rule: its rate, where it applies, its limits, and how sure the catalogue is of it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RuleSection(
  index: Int,
  rule: RewardRule,
  card: CardProduct,
  appNames: Map<String, String>,
  onSource: (String) -> Unit,
  onReport: (Int) -> Unit,
) {
  val s = MaterialTheme.colorScheme
  Surface(shape = MaterialTheme.shapes.extraLarge, color = s.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
    Column(
      Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RateBadge(rule.ratePercent)
        Column(Modifier.weight(1f)) {
          Text(stringResource(Res.string.detail_rule, (index + 1).toString()), style = MaterialTheme.typography.titleMedium)
          val apps = rule.viaApps.map { appNames[it] ?: it }
          Text(
            if (apps.isEmpty()) stringResource(Res.string.detail_any_app)
            else stringResource(Res.string.detail_via, apps.joinToString(", ")),
            style = MaterialTheme.typography.bodyMedium,
            color = s.onSurfaceVariant,
          )
        }
      }
      rule.modes.singleOrNull()?.let { mode ->
        Fact(stringResource(if (mode == PayMode.SCAN) Res.string.detail_scan_only else Res.string.detail_handoff_only))
      }
      Fact(
        if (rule.categories.isEmpty()) stringResource(Res.string.detail_all_categories)
        else stringResource(Res.string.detail_only, rule.categories.map { stringResource(it.label()) }.joinToString(", "))
      )
      rule.minAmount?.let { Fact(stringResource(Res.string.detail_min, formatRupees(it, paise = false))) }
      rule.monthlyCap?.let {
        val res = if (card.capPeriod == CapPeriod.MONTH) Res.string.detail_cap_month else Res.string.detail_cap_statement
        Fact(stringResource(res, formatRupees(it, paise = false)))
      }
      rule.monthlyCapPercentOfLimit?.let { Fact(stringResource(Res.string.detail_cap_percent, formatRate(it) + "%")) }
      rule.tiers.forEach { t ->
        Fact(stringResource(Res.string.detail_tier, formatRupees(t.fromSpend, paise = false), formatRate(t.ratePercent) + "%"))
      }
      if (rule.tiersRetroactive) Fact(stringResource(Res.string.detail_tier_retro))
      rule.note?.let { Fact(it) }
      TrustRow(Trust.of(rule, card), onSource)
      TextButton(onClick = { onReport(index) }) {
        Icon(painterResource(Res.drawable.ic_error_outline_filled), null, Modifier.size(18.dp))
        Text(stringResource(Res.string.detail_report), Modifier.padding(start = 6.dp))
      }
    }
  }
}

@Composable
private fun Fact(text: String) {
  Text("• $text", style = MaterialTheme.typography.bodyMedium)
}

/** Verified/Unverified, "Checked YYYY-MM" and a chip that opens the bank's page. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrustRow(trust: RuleTrust, onSource: (String) -> Unit) {
  val s = MaterialTheme.colorScheme
  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    TrustPill(
      text = stringResource(if (trust.verified) Res.string.wallet_verified else Res.string.wallet_unverified),
      icon = if (trust.verified) Res.drawable.ic_check_circle_filled else Res.drawable.ic_warning_amber_filled,
      container = if (trust.verified) s.primaryContainer else s.tertiaryContainer,
      content = if (trust.verified) s.onPrimaryContainer else s.onTertiaryContainer,
    )
    TrustPill(
      text =
        trust.checkedMonth?.let { stringResource(Res.string.detail_checked, it) }
          ?: stringResource(Res.string.detail_not_checked),
      icon = null,
      container = s.surfaceContainerHighest,
      content = s.onSurfaceVariant,
    )
    trust.sourceUrl?.let { url ->
      AssistChip(
        onClick = { onSource(url) },
        label = { Text(stringResource(Res.string.option_source) + " · " + host(url)) },
        trailingIcon = { Icon(painterResource(Res.drawable.ic_open_in_new), null, Modifier.size(16.dp)) },
      )
    }
  }
}

@Composable
private fun TrustPill(
  text: String,
  icon: org.jetbrains.compose.resources.DrawableResource?,
  container: Color,
  content: Color,
) {
  Surface(shape = MaterialTheme.shapes.small, color = container, contentColor = content) {
    Row(
      Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      icon?.let { Icon(painterResource(it), null, Modifier.size(14.dp)) }
      Text(text, style = MaterialTheme.typography.labelMedium)
    }
  }
}

/** `https://www.idfcfirstbank.com/x` → `idfcfirstbank.com`. */
internal fun host(url: String): String =
  url.substringAfter("://").substringBefore('/').removePrefix("www.")

/** The user's rupee value per point; null clears it back to the catalogue's. */
@Composable
internal fun PointValueField(catalogValue: Double, current: Double?, onValue: (Double?) -> Unit) {
  var text by rememberSaveable { mutableStateOf(current?.let(::formatRate).orEmpty()) }
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    OutlinedTextField(
      value = text,
      onValueChange = { raw ->
        val clean = raw.filter { it.isDigit() || it == '.' }.take(6)
        text = clean
        onValue(clean.toDoubleOrNull()?.takeIf { it > 0.0 && it <= 100.0 })
      },
      label = { Text(stringResource(Res.string.detail_point_value)) },
      placeholder = { Text(formatRate(catalogValue)) },
      prefix = { Text("₹") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth(),
    )
    Text(
      stringResource(Res.string.detail_point_value_hint, "₹" + formatRate(catalogValue)),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
