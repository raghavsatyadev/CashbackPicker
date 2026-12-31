package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.home_pick_image
import io.github.raghavsatyadev.cashbackpicker.resources.home_scan
import io.github.raghavsatyadev.cashbackpicker.resources.ic_qr_code_scanner_filled
import io.github.raghavsatyadev.cashbackpicker.resources.rounded_image_24
import io.github.raghavsatyadev.cashbackpicker.ui.components.iconRes
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyIcon
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyKey
import io.github.raghavsatyadev.cashbackpicker.ui.energy.PanelGap
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energy
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Frequent everyday spend categories surfaced directly on Home for 1-tap best-card checks. */
internal val HOME_QUICK_CATEGORIES =
  listOf(
    Category.DINING,
    Category.GROCERY,
    Category.SHOPPING,
    Category.FUEL,
    Category.TRAVEL,
    Category.UTILITIES,
  )

/** Scan QR is the one thing to press, so it alone is filled. From photo is its quiet neighbour. */
@Composable
internal fun ScanActions(onScan: () -> Unit, onPickImage: () -> Unit) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PanelGap)) {
    EnergyKey(onScan, Modifier.weight(1.5f).heightIn(min = 60.dp), on = true) {
      Icon(painterResource(Res.drawable.ic_qr_code_scanner_filled), null, Modifier.size(24.dp))
      Text(
        stringResource(Res.string.home_scan),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 10.dp),
      )
    }
    EnergyKey(onPickImage, Modifier.weight(1f).heightIn(min = 60.dp)) {
      Icon(painterResource(Res.drawable.rounded_image_24), null, Modifier.padding(start = 12.dp).size(20.dp))
      Text(
        stringResource(Res.string.home_pick_image),
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.weight(1f, fill = false).padding(start = 8.dp, end = 12.dp),
      )
    }
  }
}

/** The kinds of spend. Each has its own hue, which its icon carries and the chosen key fills with. */
@Composable
internal fun HomeCategoryKeys(
  selected: Category,
  onSelect: (Category) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberAppHaptics()
  Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(PanelGap)) {
    HOME_QUICK_CATEGORIES.chunked(3).forEach { keys ->
      Row(horizontalArrangement = Arrangement.spacedBy(PanelGap)) {
        keys.forEach { category ->
          val on = category == selected
          EnergyKey(
            onClick = {
              haptics.tick()
              onSelect(category)
            },
            modifier = Modifier.weight(1f).heightIn(min = 60.dp).semantics { this.selected = on },
            on = on,
            hue = category.energy(),
            shape = RoundedCornerShape(22.dp),
            role = Role.Tab,
          ) {
            Column(
              Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              EnergyIcon(painterResource(category.iconRes()), category.energy(), on)
              Text(
                stringResource(category.label()).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HomeKeysSamples() {
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(PanelGap)) {
    ScanActions({}, {})
    HomeCategoryKeys(Category.GROCERY, {})
  }
}

@Preview
@Composable
private fun HomeKeysLightPreview() {
  PreviewHost(dark = false) { HomeKeysSamples() }
}

@Preview
@Composable
private fun HomeKeysDarkPreview() {
  PreviewHost(dark = true) { HomeKeysSamples() }
}
