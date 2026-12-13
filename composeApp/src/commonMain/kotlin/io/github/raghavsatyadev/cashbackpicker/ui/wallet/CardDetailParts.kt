package io.github.raghavsatyadev.cashbackpicker.ui.wallet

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
import io.github.raghavsatyadev.cashbackpicker.resources.back
import io.github.raghavsatyadev.cashbackpicker.resources.detail_checked
import io.github.raghavsatyadev.cashbackpicker.resources.detail_not_checked
import io.github.raghavsatyadev.cashbackpicker.resources.detail_point_value
import io.github.raghavsatyadev.cashbackpicker.resources.detail_point_value_hint
import io.github.raghavsatyadev.cashbackpicker.resources.ic_check_circle_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_open_in_new
import io.github.raghavsatyadev.cashbackpicker.resources.ic_warning_amber_filled
import io.github.raghavsatyadev.cashbackpicker.resources.option_source
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_unverified
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_verified
import io.github.raghavsatyadev.cashbackpicker.rules.RuleTrust
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import io.github.raghavsatyadev.cashbackpicker.ui.theme.assistChipEdge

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
        border = assistChipEdge(),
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
