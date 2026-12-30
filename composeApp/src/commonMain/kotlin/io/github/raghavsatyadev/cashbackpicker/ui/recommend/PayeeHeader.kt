package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.resources.payee_based_on
import io.github.raghavsatyadev.cashbackpicker.resources.payee_change
import io.github.raghavsatyadev.cashbackpicker.resources.payee_done
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.animation.animateContentSize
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
 * Who is being paid, on one line: a shape-coded avatar (cookie for a shop, clover for a person), the
 * name, the VPA and what we took it for. "Change" opens the corrections; a weak guess shows the
 * shop/person switch straight away.
 */
@Composable
fun PayeeHeader(
  qr: UpiQr,
  guess: PayeeGuess,
  category: Category?,
  onKind: (kind: PayeeKind, noCredit: Boolean) -> Unit,
  modifier: Modifier = Modifier,
  categoryFromUser: Boolean = false,
  refusesCredit: Boolean = false,
  /** Non-default spending choices, so a closed header still shows them. */
  extras: List<String> = emptyList(),
  startOpen: Boolean = false,
  details: @Composable ColumnScope.() -> Unit = {},
) {
  val s = MaterialTheme.colorScheme
  val shop = guess.kind == PayeeKind.SHOP
  val weak = guess.confidence == Confidence.GUESS
  var open by rememberSaveable(qr.payeeVpa) { mutableStateOf(startOpen) }
  Column(modifier.animateContentSize(AppMotion.spatial()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      val shape = (if (shop) MaterialShapes.Cookie9Sided else MaterialShapes.Clover4Leaf).toShape()
      Box(
        Modifier.size(40.dp).background(if (shop) s.primaryContainer else s.tertiaryContainer, shape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          painterResource(if (shop) Res.drawable.ic_payments else Res.drawable.rounded_person_24),
          contentDescription = null,
          tint = if (shop) s.onPrimaryContainer else s.onTertiaryContainer,
          modifier = Modifier.size(20.dp),
        )
      }
      Column(Modifier.weight(1f)) {
        Text(
          qr.payeeName ?: qr.payeeVpa,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (qr.payeeName != null) {
          Text(
            qr.payeeVpa,
            style = MaterialTheme.typography.bodySmall,
            color = s.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
          )
        }
        Text(
          summary(guess, category, refusesCredit, extras),
          style = MaterialTheme.typography.labelMedium,
          color = if (weak) s.tertiary else s.primary,
        )
      }
      TextButton(onClick = { open = !open }, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(if (open) Res.string.payee_done else Res.string.payee_change))
      }
    }
    if (open || weak) {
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
    if (open) {
      val from = buildList {
        add(stringResource(guess.reason.label()))
        if (category != null && categoryFromUser) add(stringResource(Res.string.smart_category_yours))
      }
      Text(
        stringResource(Res.string.payee_based_on, from.joinToString(" · ")),
        style = MaterialTheme.typography.bodySmall,
        color = s.onSurfaceVariant,
      )
      details()
    }
  }
}

/** "Shop · Groceries · Wallet reload". Only a weak guess says so. */
@Composable
private fun summary(guess: PayeeGuess, category: Category?, refusesCredit: Boolean, extras: List<String>): String =
  buildList {
      if (guess.confidence == Confidence.GUESS) add(stringResource(guess.confidence.label()))
      add(
        stringResource(
          when {
            guess.kind == PayeeKind.PERSON -> Res.string.recommend_person
            refusesCredit -> Res.string.recommend_shop_no_credit
            else -> Res.string.recommend_shop
          }
        )
      )
      if (guess.kind == PayeeKind.SHOP && category != null) {
        add(stringResource(category.label()).replaceFirstChar { it.uppercase() })
      }
      addAll(extras)
    }
    .joinToString(" · ")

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

/** The amount as the biggest thing on the screen: plain text when the QR sets it, a field otherwise. */
@Composable
fun AmountField(
  text: String,
  fixed: Boolean,
  onChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = MaterialTheme.colorScheme
  val figure = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
  if (fixed) {
    Column(modifier.fillMaxWidth().padding(vertical = 4.dp)) {
      Text(text.toDoubleOrNull()?.let(::formatRupees) ?: "₹$text", style = figure)
      Text(
        stringResource(Res.string.recommend_amount_fixed),
        style = MaterialTheme.typography.bodySmall,
        color = s.onSurfaceVariant,
      )
    }
    return
  }
  TextField(
    value = text,
    onValueChange = onChange,
    modifier = modifier.fillMaxWidth(),
    label = { Text(stringResource(if (text.isEmpty()) Res.string.recommend_amount_hint else Res.string.recommend_amount)) },
    prefix = { Text("₹", style = figure) },
    singleLine = true,
    textStyle = figure,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    shape = MaterialTheme.shapes.large,
    colors =
      TextFieldDefaults.colors(
        focusedContainerColor = s.surfaceContainerHigh,
        unfocusedContainerColor = s.surfaceContainerHigh,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
      ),
  )
}
