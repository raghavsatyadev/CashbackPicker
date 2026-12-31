@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_payments_filled
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_amount
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_amount_fixed
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_swipe_action
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_swipe_body
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_swipe_pick_card
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_swipe_save
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_swipe_title
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyButton
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.home.CardChoice
import io.github.raghavsatyadev.cashbackpicker.ui.home.CardPicker
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * One-tap entry on RecommendScreen when the user scanned a QR but decides to pay by physical card
 * swipe instead, avoiding re-entering merchant, category, or amount later.
 */
@Composable
fun CardSwipeQuickAction(onClick: () -> Unit, modifier: Modifier = Modifier) {
  val haptics = rememberAppHaptics()
  TextButton(
    onClick = {
      haptics.tick()
      onClick()
    },
    shapes = ButtonDefaults.shapes(),
    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    modifier = modifier,
  ) {
    Icon(painterResource(Res.drawable.ic_payments_filled), contentDescription = null, modifier = Modifier.size(16.dp))
    Spacer(Modifier.width(6.dp))
    Text(stringResource(Res.string.recommend_swipe_action), maxLines = 1)
  }
}

/** Bottom sheet pre-filled with the scanned QR's payee & amount to log a swipe on any owned card. */
@Composable
fun CardSwipeLogSheet(
  payeeLabel: String,
  category: Category?,
  cards: ImmutableList<CardChoice>,
  defaultCardId: String?,
  initialAmountText: String,
  amountFixed: Boolean,
  onLog: (cardId: String, amount: Double) -> Unit,
  onClose: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onClose,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    CardSwipeLogSheetContent(
      payeeLabel = payeeLabel,
      category = category,
      cards = cards,
      defaultCardId = defaultCardId,
      initialAmountText = initialAmountText,
      amountFixed = amountFixed,
      onLog = onLog,
    )
  }
}

@Composable
internal fun CardSwipeLogSheetContent(
  payeeLabel: String,
  category: Category?,
  cards: ImmutableList<CardChoice>,
  defaultCardId: String?,
  initialAmountText: String,
  amountFixed: Boolean,
  onLog: (cardId: String, amount: Double) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberAppHaptics()
  var picked by rememberSaveable { mutableStateOf(defaultCardId ?: cards.firstOrNull()?.id) }
  var amountText by rememberSaveable { mutableStateOf(initialAmountText) }
  val amount = amountText.toDoubleOrNull()?.takeIf { it > 0 }
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp)
        .padding(bottom = 16.dp)
        .navigationBarsPadding(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(stringResource(Res.string.recommend_swipe_title), style = MaterialTheme.typography.headlineSmall)
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      shape = MaterialTheme.shapes.large,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          payeeLabel,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        category?.let { cat ->
          Text(
            stringResource(cat.label()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
    Text(
      stringResource(Res.string.recommend_swipe_body),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    CardPicker(cards, picked, Res.string.recommend_swipe_pick_card) { picked = it }
    OutlinedTextField(
      value = amountText,
      onValueChange = { raw -> if (!amountFixed) amountText = raw.filter { it.isDigit() || it == '.' }.take(10) },
      readOnly = amountFixed,
      label = {
        Text(
          stringResource(if (amountFixed) Res.string.recommend_amount_fixed else Res.string.recommend_amount)
        )
      },
      prefix = { Text("₹") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth(),
    )
    if (!amountFixed) {
      AmountPresetRow(amount, onPick = { amountText = it.toLong().toString() })
    }
    EnergyButton(
      onClick = {
        val card = picked ?: return@EnergyButton
        val value = amount ?: return@EnergyButton
        haptics.confirm()
        onLog(card, value)
      },
      enabled = picked != null && amount != null,
      modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
    ) {
      Text(stringResource(Res.string.recommend_swipe_save))
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun CardSwipeLogSheetLightPreview() {
  PreviewHost(dark = false) { CardSwipePreviewBody() }
}

@Preview(showBackground = true)
@Composable
private fun CardSwipeLogSheetDarkPreview() {
  PreviewHost(dark = true) { CardSwipePreviewBody() }
}

@Composable
private fun CardSwipePreviewBody() {
  val cards =
    PreviewFixtures.cards.map { CardChoice(it.id, it.name, it.issuer, it.network, it.artColor, last4 = "4821") }
      .toImmutableList()
  CardSwipeLogSheetContent(
    payeeLabel = "Chai Point",
    category = Category.DINING,
    cards = cards,
    defaultCardId = cards.firstOrNull()?.id,
    initialAmountText = "1250",
    amountFixed = false,
    onLog = { _, _ -> },
  )
}
