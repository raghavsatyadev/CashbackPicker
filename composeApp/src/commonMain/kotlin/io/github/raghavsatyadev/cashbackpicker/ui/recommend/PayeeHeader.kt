package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySegmentedRow
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.merchant.Confidence
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeGuess
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_payments
import io.github.raghavsatyadev.cashbackpicker.resources.payee_based_on
import io.github.raghavsatyadev.cashbackpicker.resources.payee_change
import io.github.raghavsatyadev.cashbackpicker.resources.payee_done
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_amount
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_amount_fixed
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_amount_hint
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_person
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_shop
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_shop_no_credit
import io.github.raghavsatyadev.cashbackpicker.resources.rounded_person_24
import io.github.raghavsatyadev.cashbackpicker.resources.smart_category_yours
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.upi.UpiQr
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Who is being paid, on one line: a glowing circular hue-coded avatar (Emerald for a shop, Violet
 * for a person), the name, the VPA and what we took it for. "Change" opens the corrections; a weak
 * guess shows the shop/person switch straight away.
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
  val dark = isDarkEnergy
  val badgeHue = if (shop) EnergyHue.Emerald else EnergyHue.Violet
  val avatarInk = if (dark) badgeHue.darkInk else badgeHue.ink
  Column(modifier.animateContentSize(AppMotion.spatial()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    GlassPanel(
      shape = RoundedCornerShape(24.dp),
      hue = badgeHue,
      glow = { 0.55f },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          Modifier.size(42.dp)
            .drawBehind {
              val r = size.minDimension * 0.85f
              drawCircle(
                Brush.radialGradient(listOf(badgeHue.core.copy(alpha = if (dark) 0.28f else 0.16f), Color.Transparent), center, r),
                radius = r,
              )
            }
            .clip(CircleShape)
            .background(badgeHue.core.copy(alpha = if (dark) 0.18f else 0.12f), CircleShape)
            .border(1.dp, avatarInk.copy(alpha = 0.45f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painterResource(if (shop) Res.drawable.ic_payments else Res.drawable.rounded_person_24),
            contentDescription = null,
            tint = avatarInk,
            modifier = Modifier.size(20.dp),
          )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
          EnergyBadge(
            hue = if (weak) EnergyHue.Gold else badgeHue,
            modifier = Modifier.padding(top = 2.dp),
          ) {
            Text(
              summary(guess, category, refusesCredit, extras),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        EnergyGhostButton(onClick = { open = !open }) {
          Text(stringResource(if (open) Res.string.payee_done else Res.string.payee_change))
        }
      }
    }
    if (open || weak) {
      val kindOptions =
        listOf(
          stringResource(Res.string.recommend_shop),
          stringResource(Res.string.recommend_shop_no_credit),
          stringResource(Res.string.recommend_person),
        )
      val selectedKind =
        when {
          !shop -> 2
          refusesCredit -> 1
          else -> 0
        }
      EnergySegmentedRow(
        options = kindOptions,
        selectedIndex = selectedKind,
        onSelect = { index ->
          when (index) {
            0 -> onKind(PayeeKind.SHOP, false)
            1 -> onKind(PayeeKind.SHOP, true)
            else -> onKind(PayeeKind.PERSON, false)
          }
        },
      )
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
  EnergyTextField(
    value = text,
    onValueChange = onChange,
    modifier = modifier.fillMaxWidth(),
    label = stringResource(if (text.isEmpty()) Res.string.recommend_amount_hint else Res.string.recommend_amount),
    placeholder = "0",
    prefix = "₹",
    singleLine = true,
    textStyle = figure,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
  )
}
