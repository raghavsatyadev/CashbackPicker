package io.github.raghavsatyadev.cashbackpicker.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.data.LoggedPayment
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_cat_bag
import io.github.raghavsatyadev.cashbackpicker.resources.ic_cat_bolt
import io.github.raghavsatyadev.cashbackpicker.resources.ic_cat_food
import io.github.raghavsatyadev.cashbackpicker.resources.ic_cat_fuel
import io.github.raghavsatyadev.cashbackpicker.resources.ic_cat_grocery
import io.github.raghavsatyadev.cashbackpicker.resources.ic_cat_health
import io.github.raghavsatyadev.cashbackpicker.resources.ic_cat_travel
import io.github.raghavsatyadev.cashbackpicker.resources.ic_payments
import io.github.raghavsatyadev.cashbackpicker.resources.option_any_app
import io.github.raghavsatyadev.cashbackpicker.resources.payment_fallback_payee
import io.github.raghavsatyadev.cashbackpicker.resources.payment_refunded_full
import io.github.raghavsatyadev.cashbackpicker.resources.payment_refunded_part
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energy
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Card and app names by id, for "card · app" lines. Shared by Home and History. */
fun Catalog.paymentNames(): Map<String, String> =
  cards.associate { it.id to it.name } + apps.associate { it.id to it.name }

/**
 * One payment, the same in Home "Recent" and History: category icon, payee, `dd-MM-yyyy · amount`,
 * the card and app used, and the reward on the right. Rows are read as one item by TalkBack.
 */
@Composable
fun PaymentRow(
  p: LoggedPayment,
  names: Map<String, String>,
  modifier: Modifier = Modifier,
  container: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
  val via =
    listOfNotNull(p.cardId?.let { names[it] ?: it }, p.appId?.let { names[it] ?: it })
      .ifEmpty { listOf(stringResource(Res.string.option_any_app)) }
      .joinToString(" · ")
  val headline =
    p.payeeName?.takeIf { it.isNotBlank() }
      ?: p.payeeVpa.takeIf { it.isNotBlank() }
      ?: stringResource(Res.string.payment_fallback_payee)
  val speech = rememberRupeeSpeech()
  Row(
    modifier = modifier.fillMaxWidth().background(container).padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    CategoryIcon(p.category)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(headline, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(
        listOfNotNull(IndiaTime.dayLabel(p.atEpochMs), formatRupees(p.amount), refundLabel(p)).joinToString(" · ") + "\n$via",
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 3,
      )
    }
    Text(
      "+" + formatRupees(p.earned),
      Modifier.spokenAs("+" + speech.speak(p.earned)),
      style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
      color = if (isDarkEnergy) EnergyHue.Gold.core else EnergyHue.Gold.ink,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

/** "Refunded" or "₹200 refunded"; null for a payment with no refund. */
@Composable
internal fun refundLabel(p: LoggedPayment): String? =
  when {
    p.isFullyRefunded -> stringResource(Res.string.payment_refunded_full)
    p.refunded > 0.0 -> stringResource(Res.string.payment_refunded_part, formatRupees(p.refunded))
    else -> null
  }

/** The category as a small round icon; a generic payment icon when the payee has no category. */
@Composable
private fun CategoryIcon(category: Category?) {
  // The same hue as this kind of spend has on Home, so a list can be read by colour.
  val hue = category?.energy()
  val dark = isDarkEnergy
  Box(
    Modifier.size(40.dp).clip(CircleShape)
      .background(hue?.core?.copy(alpha = if (dark) 0.18f else 0.14f) ?: MaterialTheme.colorScheme.surfaceContainerHighest),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painterResource(category.iconRes()),
      contentDescription = null,
      modifier = Modifier.size(20.dp),
      tint = hue?.let { if (dark) it.mid else it.ink } ?: MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

internal fun Category?.iconRes() =
  when (this) {
    Category.FUEL -> Res.drawable.ic_cat_fuel
    Category.TRAVEL -> Res.drawable.ic_cat_travel
    Category.GROCERY -> Res.drawable.ic_cat_grocery
    Category.DINING -> Res.drawable.ic_cat_food
    Category.HEALTH -> Res.drawable.ic_cat_health
    Category.UTILITIES, Category.TELECOM -> Res.drawable.ic_cat_bolt
    Category.SHOPPING, Category.JEWELLERY, Category.ELECTRONICS, Category.ENTERTAINMENT, Category.SERVICES ->
      Res.drawable.ic_cat_bag
    else -> Res.drawable.ic_payments
  }

@Preview(showBackground = true)
@Composable
private fun PaymentRowLightPreview() {
  PreviewHost(dark = false) { PaymentRowSamples() }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PaymentRowDarkPreview() {
  PreviewHost(dark = true) { PaymentRowSamples() }
}

@Composable
private fun PaymentRowSamples() {
  Column {
    PreviewFixtures.samplePayments.forEach { PaymentRow(it, PreviewFixtures.sampleNames) }
    PreviewFixtures.refundedPayments.forEach { PaymentRow(it, PreviewFixtures.sampleNames) }
  }
}
