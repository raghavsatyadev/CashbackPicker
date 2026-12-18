@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.data.PaymentSource
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.track_manual_amount
import io.github.raghavsatyadev.cashbackpicker.resources.track_manual_body
import io.github.raghavsatyadev.cashbackpicker.resources.track_manual_note
import io.github.raghavsatyadev.cashbackpicker.resources.track_manual_save
import io.github.raghavsatyadev.cashbackpicker.resources.track_manual_title
import io.github.raghavsatyadev.cashbackpicker.resources.track_paid_elsewhere
import io.github.raghavsatyadev.cashbackpicker.resources.track_pending_body
import io.github.raghavsatyadev.cashbackpicker.resources.track_pending_review
import io.github.raghavsatyadev.cashbackpicker.resources.track_pending_title
import io.github.raghavsatyadev.cashbackpicker.resources.track_review_card
import io.github.raghavsatyadev.cashbackpicker.resources.track_source_email
import io.github.raghavsatyadev.cashbackpicker.resources.track_source_manual
import io.github.raghavsatyadev.cashbackpicker.resources.track_source_notification
import io.github.raghavsatyadev.cashbackpicker.resources.track_source_sms
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardImages
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import io.github.raghavsatyadev.appkit.theme.ui.controlBorder
import androidx.compose.foundation.shape.RoundedCornerShape

/** Home card: alerts waiting for review, plus the "Paid elsewhere" entry point. */
@Composable
internal fun TrackRow(pendingCount: Int, onReview: () -> Unit, onManual: () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    if (pendingCount > 0) {
      Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        // 40dp Review button (20dp radius), 20dp in counting its touch-target slack.
        shape = RoundedCornerShape(40.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            pluralStringResource(Res.plurals.track_pending_title, pendingCount, pendingCount.toString()),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(stringResource(Res.string.track_pending_body), style = MaterialTheme.typography.bodyMedium)
          Button(onClick = onReview, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(Res.string.track_pending_review))
          }
        }
      }
    }
    FilledTonalButton(
      border = controlBorder(),
      onClick = onManual,
      shapes = ButtonDefaults.shapes(),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(stringResource(Res.string.track_paid_elsewhere))
    }
  }
}

/** Manual entry for a card payment made outside the app. */
@Composable
internal fun ManualPaymentSheet(
  cards: ImmutableList<CardChoice>,
  onSave: (cardId: String, amount: Double, note: String?) -> Unit,
  onClose: () -> Unit,
) {
  val haptics = rememberAppHaptics()
  var picked by rememberSaveable { mutableStateOf(cards.singleOrNull()?.id) }
  var amount by rememberSaveable { mutableStateOf("") }
  var note by rememberSaveable { mutableStateOf("") }
  val value = amount.toDoubleOrNull()?.takeIf { it > 0 }
  ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Column(
      Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 16.dp).navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(stringResource(Res.string.track_manual_title), style = MaterialTheme.typography.headlineSmall)
      Text(
        stringResource(Res.string.track_manual_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      CardPicker(cards, picked, null) { picked = it }
      OutlinedTextField(
        value = amount,
        onValueChange = { raw -> amount = raw.filter { it.isDigit() || it == '.' }.take(10) },
        label = { Text(stringResource(Res.string.track_manual_amount)) },
        prefix = { Text("₹") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = note,
        onValueChange = { note = it.take(40) },
        label = { Text(stringResource(Res.string.track_manual_note)) },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      )
      Button(
        onClick = {
          val card = picked ?: return@Button
          haptics.confirm()
          onSave(card, value ?: return@Button, note)
        },
        enabled = picked != null && value != null,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
      ) {
        Text(stringResource(Res.string.track_manual_save))
      }
    }
  }
}

/**
 * The wallet's cards as a row of medium card art. The row bleeds to the sheet's edges and starts
 * at the sheet's margin, so the next card is cut off at the edge and shows there is more to scroll.
 * The picked card is outlined in primary.
 */
@Composable
fun CardPicker(cards: ImmutableList<CardChoice>, picked: String?, title: StringResource?, onPick: (String) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    title?.let { Text(stringResource(it), style = MaterialTheme.typography.titleSmall) }
    Row(
      Modifier.bleedHorizontally(SheetMargin).horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.Bottom,
    ) {
      Spacer(Modifier.width(SheetMargin - 12.dp))
      cards.forEach { c -> CardPickItem(c, selected = c.id == picked) { onPick(c.id) } }
      Spacer(Modifier.width(SheetMargin - 12.dp))
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun CardPickerLightPreview() {
  PreviewHost { CardPickerPreview() }
}

@Preview(showBackground = true)
@Composable
private fun CardPickerDarkPreview() {
  PreviewHost(dark = true) { CardPickerPreview() }
}

/** Five cards, the second picked, so the fourth peeks past the right edge. */
@Composable
private fun CardPickerPreview() {
  val cards =
    PreviewFixtures.cards.map { CardChoice(it.id, it.name, it.issuer, it.network, it.artColor, last4 = "4821") } +
      listOf(
        CardChoice("jupiter_edge_plus_csb", "Jupiter Edge+", "CSB Bank", "RuPay", "#23252C", last4 = "2175", portrait = true),
        CardChoice("sample-1", "Sample card 1", "Sample Bank", "RuPay", null, "9001"),
      )
  Column(Modifier.padding(horizontal = 24.dp).padding(vertical = 16.dp)) {
    CardPicker(cards.toImmutableList(), picked = cards[1].id, title = Res.string.track_review_card) {}
  }
}

/** One card in [CardPicker]: the card (ringed when picked) with its name centered cleanly below. */
@Composable
private fun CardPickItem(card: CardChoice, selected: Boolean, onPick: () -> Unit) {
  val haptics = rememberAppHaptics()
  val isPortrait = CardImages.effectivePortrait(card.id, card.portrait)
  val ringShape = RoundedCornerShape(CardArtSize.M.effectiveCorner(isPortrait) + 4.dp)
  val labelWidth = maxOf(CardArtSize.M.effectiveWidth(isPortrait) + 8.dp, 112.dp)
  val spec =
    if (LocalAnimationsEnabled.current) MaterialTheme.motionScheme.defaultSpatialSpec<Float>() else snap<Float>()
  val scale by animateFloatAsState(if (selected) 1f else 0.94f, spec, label = "card-pick-scale")
  val ring = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
  Column(
    Modifier
      .graphicsLayer { scaleX = scale; scaleY = scale }
      .clip(MaterialTheme.shapes.medium)
      .selectable(selected, role = Role.RadioButton) {
        haptics.tick()
        onPick()
      }
      .padding(vertical = 2.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      Modifier
        .border(2.dp, ring, ringShape)
        .padding(4.dp),
    ) {
      CardArt(
        card.name,
        card.issuer,
        card.network,
        card.artColor,
        artAccentColor = card.artAccentColor,
        artMotif = card.artMotif,
        portrait = card.portrait,
        size = CardArtSize.M,
        last4 = card.last4,
        cardId = card.id,
      )
    }
    Text(
      card.name,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
      color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.width(labelWidth).padding(top = 6.dp, start = 4.dp, end = 4.dp),
    )
  }
}

/** The sheet's horizontal margin, which the card row starts at and bleeds past. */
private val SheetMargin = 24.dp

/** Lays [this] out [by] wider on each side than its parent, so it reaches the parent's edges and beyond. */
private fun Modifier.bleedHorizontally(by: Dp): Modifier = layout { measurable, constraints ->
  val extra = by.roundToPx()
  val width = constraints.maxWidth + 2 * extra
  val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
  layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}

internal fun PaymentSource.label(): StringResource =
  when (this) {
    PaymentSource.SMS -> Res.string.track_source_sms
    PaymentSource.NOTIFICATION -> Res.string.track_source_notification
    PaymentSource.EMAIL -> Res.string.track_source_email
    PaymentSource.IN_APP,
    PaymentSource.MANUAL -> Res.string.track_source_manual
  }
