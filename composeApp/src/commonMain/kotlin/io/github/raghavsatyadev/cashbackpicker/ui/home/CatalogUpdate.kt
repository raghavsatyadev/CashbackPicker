package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_diff_added
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_diff_ok
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_diff_rate
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_diff_removed
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_diff_terms
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_diff_title
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_diff_versions
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_updated
import io.github.raghavsatyadev.cashbackpicker.resources.catalog_updated_see
import io.github.raghavsatyadev.cashbackpicker.resources.ic_close_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_trending_up
import io.github.raghavsatyadev.cashbackpicker.resources.import_close
import io.github.raghavsatyadev.cashbackpicker.rules.CatalogDiff
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyButton
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** "Rates updated: 3 cards changed" on Home after a newer catalogue was accepted. */
@Composable
internal fun CatalogBanner(diff: CatalogDiff, onOpen: () -> Unit, modifier: Modifier = Modifier) {
  val s = MaterialTheme.colorScheme
  val pop = remember { Animatable(0.6f) }
  val spring = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
  LaunchedEffect(diff) {
    pop.snapTo(0.6f)
    pop.animateTo(1f, spring)
  }
  GlassPanel(onClick = onOpen, shape = MaterialTheme.shapes.extraLarge, color = s.tertiaryContainer, modifier = modifier.fillMaxWidth()) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Icon(
        painterResource(Res.drawable.ic_trending_up),
        null,
        Modifier.size(28.dp).graphicsLayer {
          scaleX = pop.value
          scaleY = pop.value
        },
      )
      Column(Modifier.weight(1f)) {
        Text(
          pluralStringResource(Res.plurals.catalog_updated, diff.cardCount, diff.cardCount.toString()),
          style = MaterialTheme.typography.titleSmall,
        )
        Text(stringResource(Res.string.catalog_updated_see), style = MaterialTheme.typography.bodySmall)
      }
    }
  }
}

/** Card by card: what the new catalogue added, removed or re-rated. */
@Composable
internal fun CatalogDiffSheet(diff: CatalogDiff, onClose: () -> Unit) {
  val sheetState =
    rememberModalBottomSheetState(
      skipPartiallyExpanded = true,
      confirmValueChange = { it != SheetValue.Hidden },
    )
  val expanded = remember(diff) { mutableStateMapOf<String, Boolean>() }
  ModalBottomSheet(
    onDismissRequest = onClose,
    sheetState = sheetState,
    sheetGesturesEnabled = false,
    dragHandle = null,
  ) {
    Column(
      Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp).navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(stringResource(Res.string.catalog_diff_title), style = MaterialTheme.typography.headlineSmall)
          Text(
            stringResource(Res.string.catalog_diff_versions, diff.fromVersion.toString(), diff.toVersion.toString()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onClose) {
          Icon(painterResource(Res.drawable.ic_close_filled), stringResource(Res.string.import_close))
        }
      }
      LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f, fill = false)) {
        items(diff.added, key = { "add-$it" }) { Line(stringResource(Res.string.catalog_diff_added, it)) }
        items(diff.removed, key = { "rm-$it" }) { Line(stringResource(Res.string.catalog_diff_removed, it)) }
        items(diff.changed, key = { "ch-${it.cardId}" }) { c ->
          val hasDetails = c.details.isNotEmpty()
          val isExpanded = expanded[c.cardId] == true
          Surface(
            onClick = { if (hasDetails) expanded[c.cardId] = !isExpanded },
            enabled = hasDetails,
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().animateItem(),
          ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(c.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (hasDetails) {
                  Text(
                    if (isExpanded) "Hide" else "Details",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
              c.rates.forEach { r ->
                Text(
                  stringResource(
                    Res.string.catalog_diff_rate,
                    (r.ruleIndex + 1).toString(),
                    r.from?.let { formatRate(it) + "%" } ?: "–",
                    r.to?.let { formatRate(it) + "%" } ?: "–",
                  ),
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
              if (c.otherTerms && !isExpanded) {
                Text(
                  stringResource(Res.string.catalog_diff_terms),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              AnimatedVisibility(visible = isExpanded && hasDetails) {
                Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  c.details.forEach { line ->
                    Text(
                      "• $line",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }
      EnergyButton(onClick = onClose, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Text(stringResource(Res.string.catalog_diff_ok))
      }
    }
  }
}

@Composable
private fun Line(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium)
