package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_payments
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_amount
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_amount_fixed
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_amount_hint
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_person
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_shop
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_shop_no_credit
import io.github.raghavsatyadev.cashbackpicker.resources.rounded_person_24
import io.github.raghavsatyadev.cashbackpicker.resources.smart_category_yours
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.upi.UpiQr
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import io.github.raghavsatyadev.appkit.theme.ui.controlBorder

/**
 * Who is being paid: a shape-coded avatar (cookie for a shop, clover for a person), the name and
 * VPA, how sure the guess is, and a switch (shop, shop that
 * refuses credit cards on UPI, person) that saves a per-VPA correction.
 */
@Composable
fun PayeeHeader(
  qr: UpiQr,
  guess: PayeeGuess,
  category: Category?,
  categoryFromUser: Boolean = false,
  refusesCredit: Boolean = false,
  onKind: (kind: PayeeKind, noCredit: Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = MaterialTheme.colorScheme
  val shop = guess.kind == PayeeKind.SHOP
  Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      val shape = (if (shop) MaterialShapes.Cookie9Sided else MaterialShapes.Clover4Leaf).toShape()
      Box(
        Modifier.size(56.dp).background(if (shop) s.primaryContainer else s.tertiaryContainer, shape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painterResource(if (shop) Res.drawable.ic_payments else Res.drawable.rounded_person_24),
          contentDescription = null,
          tint = if (shop) s.onPrimaryContainer else s.onTertiaryContainer,
        )
      }
      Column(Modifier.weight(1f)) {
        Text(
          qr.payeeName ?: qr.payeeVpa,
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(qr.payeeVpa, style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
      }
    }
    ConfidencePill(guess, category, categoryFromUser)
    // Compact and left-aligned: it sets the payee type, it is not a headline control.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
      KindButton(Res.string.recommend_shop, shop && !refusesCredit, ButtonGroupDefaults.connectedLeadingButtonShapes()) {
        onKind(PayeeKind.SHOP, false)
      }
      KindButton(
        Res.string.recommend_shop_no_credit,
        shop && refusesCredit,
        ButtonGroupDefaults.connectedMiddleButtonShapes(),
      ) {
        onKind(PayeeKind.SHOP, true)
      }
      KindButton(Res.string.recommend_person, !shop, ButtonGroupDefaults.connectedTrailingButtonShapes()) {
        onKind(PayeeKind.PERSON, false)
      }
    }
  }
}

@Composable
private fun KindButton(label: StringResource, checked: Boolean, shapes: ToggleButtonShapes, onClick: () -> Unit) {
  ToggleButton(
    checked = checked,
    onCheckedChange = { onClick() },
    border = if (checked) null else controlBorder(),
    shapes = shapes,
    modifier = Modifier.heightIn(min = 36.dp),
    contentPadding = PaddingValues(horizontal = 14.dp),
  ) {
    Text(stringResource(label), style = MaterialTheme.typography.labelLarge, maxLines = 1)
  }
}

@Composable
private fun ConfidencePill(guess: PayeeGuess, category: Category?, fromUser: Boolean) {
  val s = MaterialTheme.colorScheme
  val weak = guess.confidence == Confidence.GUESS
  // Plain words: "Best guess · dining · merchant code on the QR". Only a weak guess says so.
  val parts = buildList {
    if (weak) add(stringResource(guess.confidence.label()))
    category?.let { add(stringResource(it.label())) }
    add(stringResource(guess.reason.label()))
    if (category != null && fromUser) add(stringResource(Res.string.smart_category_yours))
  }
  Surface(
    shape = MaterialTheme.shapes.small,
    color = if (weak) s.tertiaryContainer else s.surfaceContainerHigh,
    contentColor = if (weak) s.onTertiaryContainer else s.onSurfaceVariant,
  ) {
    Text(
      parts.joinToString(" · "),
      style = MaterialTheme.typography.labelMedium,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      maxLines = 2,
    )
  }
}

@Composable
fun AmountField(
  text: String,
  fixed: Boolean,
  onChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedTextField(
    value = text,
    onValueChange = onChange,
    readOnly = fixed,
    modifier = modifier.fillMaxWidth(),
    label = { Text(stringResource(Res.string.recommend_amount)) },
    prefix = { Text("₹") },
    supportingText = {
      Text(
        stringResource(
          if (fixed) Res.string.recommend_amount_fixed else Res.string.recommend_amount_hint
        )
      )
    },
    singleLine = true,
    textStyle = MaterialTheme.typography.headlineSmall,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    shape = MaterialTheme.shapes.large,
  )
}
