package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.OwnedCard
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.custom_badge
import io.github.raghavsatyadev.cashbackpicker.resources.custom_edit
import io.github.raghavsatyadev.cashbackpicker.resources.detail_open
import io.github.raghavsatyadev.cashbackpicker.resources.ic_edit
import io.github.raghavsatyadev.cashbackpicker.resources.ic_info_outline
import io.github.raghavsatyadev.cashbackpicker.resources.ic_open_in_new
import io.github.raghavsatyadev.cashbackpicker.resources.option_source
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_auto_rate
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_auto_rate_up_to
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_bank_rate
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_credit_limit
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_credit_limit_hint
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_due_day
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_installed
import io.github.raghavsatyadev.cashbackpicker.ui.components.IconTooltip
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_own_rate
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_people_too
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_statement_day
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_unverified
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_use_item
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_verified
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Fees
import io.github.raghavsatyadev.cashbackpicker.rules.Milestones
import io.github.raghavsatyadev.cashbackpicker.rules.PayApp
import io.github.raghavsatyadev.cashbackpicker.rules.Source
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A catalog card. Cards with known rules show the rate worked out from them (and yearly progress
 * when owned); only cards without rules ask for the user's own rate.
 */
@Composable
internal fun CardRow(
  card: CardProduct,
  owned: OwnedCard?,
  spent: Double,
  onEvent: (WalletEvent) -> Unit,
  onSource: (String) -> Unit,
  onDetails: (String) -> Unit = {},
  onEdit: (String) -> Unit = {},
  title: String = card.name,
  variants: @Composable () -> Unit = {},
) {
  val badge = if (card.custom) stringResource(Res.string.custom_badge) else null
  ToggleTile(
    title = title,
    subtitle = listOfNotNull(card.issuer, badge, rateSummary(card, spent)).joinToString(" · "),
    checked = owned != null,
    onToggle = { onEvent(WalletEvent.ToggleCard(card.id)) },
    source = card.source,
    onSource = onSource,
    onDetails = { onDetails(card.id) },
    leading = {
      CardArt(
        card.name,
        card.issuer,
        card.network,
        card.artColor,
        size = CardArtSize.S,
        sheen = owned != null,
        cardId = card.id,
      )
    },
  ) {
    variants()
    if (card.custom) {
      TextButton(onClick = { onEdit(card.id) }) {
        Icon(painterResource(Res.drawable.ic_edit), null, Modifier.padding(end = 8.dp))
        Text(stringResource(Res.string.custom_edit))
      }
    }
    if (owned == null) return@ToggleTile
    if (card.upiRules.isEmpty()) {
      RateField(Res.string.wallet_own_rate, owned.userRatePercent) { onEvent(WalletEvent.CardRate(card.id, it)) }
    }
    if (card.milestones.isNotEmpty() || card.upiRules.any { it.tiers.isNotEmpty() }) {
      CardProgressPanel(Fees.apply(card, owned), owned, spent, onEvent)
    }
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
}

/** "2% back on UPI · up to 5%": the everyday rate at this year's spend, and the best any rule pays. */
@Composable
private fun rateSummary(card: CardProduct, spent: Double): String? {
  if (card.upiRules.isEmpty()) return null
  val general = card.upiRules.filter { it.categories.isEmpty() }.maxOfOrNull { Milestones.tierRate(it, spent) }
  val top = card.upiRules.maxOf { r -> maxOf(r.ratePercent, r.tiers.maxOfOrNull { it.ratePercent } ?: 0.0) }
  val base = general ?: card.upiRules.minOf { it.ratePercent }
  val line = stringResource(Res.string.wallet_auto_rate, formatRate(base))
  return if (top > base) line + " · " + stringResource(Res.string.wallet_auto_rate_up_to, formatRate(top)) else line
}

@Composable
internal fun AppRow(
  app: PayApp,
  owned: Boolean,
  installed: Boolean,
  bankRate: Double?,
  peopleToo: Boolean,
  onEvent: (WalletEvent) -> Unit,
  onSource: (String) -> Unit,
) {
  ToggleTile(
    title = app.name,
    subtitle = if (installed) stringResource(Res.string.wallet_installed) else "",
    checked = owned,
    onToggle = { onEvent(WalletEvent.ToggleApp(app.id)) },
    source = app.offers.firstNotNullOfOrNull { it.source },
    onSource = onSource,
  ) {
    if (owned) {
      RateField(Res.string.wallet_bank_rate, bankRate) { onEvent(WalletEvent.AppRate(app.id, it, peopleToo)) }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
          checked = peopleToo,
          onCheckedChange = { onEvent(WalletEvent.AppRate(app.id, bankRate, it)) },
        )
        Text(stringResource(Res.string.wallet_people_too), style = MaterialTheme.typography.bodyMedium)
      }
    }
  }
}

@Composable
private fun ToggleTile(
  title: String,
  subtitle: String,
  checked: Boolean,
  onToggle: () -> Unit,
  source: Source?,
  onSource: (String) -> Unit,
  onDetails: (() -> Unit)? = null,
  leading: (@Composable () -> Unit)? = null,
  extra: @Composable () -> Unit,
) {
  val s = MaterialTheme.colorScheme
  Surface(
    onClick = onToggle,
    shape = if (checked) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.large,
    color = if (checked) s.secondaryContainer else s.surfaceContainerLow,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
          Text(title, style = MaterialTheme.typography.titleMedium)
          if (subtitle.isNotEmpty()) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
          }
        }
        if (onDetails != null) {
          val detailsLabel = stringResource(Res.string.detail_open)
          IconTooltip(detailsLabel) {
            IconButton(onClick = onDetails) {
              Icon(painterResource(Res.drawable.ic_info_outline), detailsLabel)
            }
          }
        }
        val switchLabel = stringResource(Res.string.wallet_use_item, title)
        Switch(
          checked = checked,
          onCheckedChange = { onToggle() },
          modifier = Modifier.semantics { contentDescription = switchLabel },
        )
      }
      if (source != null) SourceLine(source, onSource)
      extra()
    }
  }
}

@Composable
private fun SourceLine(source: Source, onSource: (String) -> Unit) {
  val s = MaterialTheme.colorScheme
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Surface(
      shape = MaterialTheme.shapes.small,
      color = if (source.verified) s.primaryContainer else s.tertiaryContainer,
    ) {
      Text(
        stringResource(if (source.verified) Res.string.wallet_verified else Res.string.wallet_unverified),
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      )
    }
    Text(source.checkedOn, style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
    val sourceLabel = stringResource(Res.string.option_source)
    IconTooltip(sourceLabel) {
      IconButton(onClick = { onSource(source.url) }) {
        Icon(painterResource(Res.drawable.ic_open_in_new), sourceLabel)
      }
    }
  }
}

/** Keeps its own text so "1." can be typed; sends the parsed rate (or null when cleared). */
@Composable
internal fun RateField(label: StringResource, rate: Double?, onRate: (Double?) -> Unit) {
  var text by rememberSaveable { mutableStateOf(rate?.let(::formatRate).orEmpty()) }
  OutlinedTextField(
    value = text,
    onValueChange = { raw ->
      val clean = raw.filter { it.isDigit() || it == '.' }.take(5)
      text = clean
      onRate(clean.toDoubleOrNull()?.takeIf { it in 0.0..100.0 })
    },
    label = { Text(stringResource(label)) },
    suffix = { Text("%") },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth(),
  )
}

/** Whole rupees; sends null when cleared. */
@Composable
internal fun AmountField(
  label: StringResource,
  amount: Double?,
  rupees: Boolean = true,
  modifier: Modifier = Modifier.fillMaxWidth(),
  supporting: StringResource? = null,
  onAmount: (Double?) -> Unit,
) {
  var text by rememberSaveable { mutableStateOf(amount?.toLong()?.toString().orEmpty()) }
  OutlinedTextField(
    value = text,
    onValueChange = { raw ->
      val clean = raw.filter { it.isDigit() }.take(8)
      text = clean
      onAmount(clean.toDoubleOrNull())
    },
    label = { Text(stringResource(label)) },
    prefix = if (rupees) ({ Text("₹") }) else null,
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    shape = MaterialTheme.shapes.medium,
    supportingText = if (supporting == null) null else ({ Text(stringResource(supporting)) }),
    modifier = modifier,
  )
}
