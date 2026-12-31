package io.github.raghavsatyadev.cashbackpicker.ui.insights

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.components.rememberRupeeSpeech
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.barColors
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energy
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energyBar
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.energy.isDarkEnergy
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import org.jetbrains.compose.resources.stringResource

private val ROW_HEIGHT = 28.dp
private val ROW_GAP = 10.dp
private val BAR_HEIGHT = 8.dp

/**
 * Earned per category as horizontal bars on one Canvas. One series, so one hue (gold,
 * the colour of cashback) and no legend. Each bar is a tube of light with a soft halo. Category names
 * and values use text colours, not the bar colour; every bar carries its value, so no tooltip is
 * needed. Screen readers get the whole table as one description.
 */
@Composable
internal fun CategoryChart(rows: List<Pair<Category, Double>>, modifier: Modifier = Modifier) {
  if (rows.isEmpty()) return
  val names = rows.map { (c, _) -> stringResource(c.label()).replaceFirstChar { it.uppercase() } }
  val values = rows.map { (_, v) -> formatRupees(v) }
  val speech = rememberRupeeSpeech()
  val max = rows.maxOf { it.second }.coerceAtLeast(0.01)
  val measurer = rememberTextMeasurer()
  val scheme = MaterialTheme.colorScheme
  val labelStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface)
  val valueStyle = MaterialTheme.typography.labelLarge.copy(color = scheme.onSurfaceVariant, fontFeatureSettings = "tnum")
  val dark = isDarkEnergy
  val bars = remember(rows, dark) { rows.map { (c, _) -> barColors(c.energy(), dark) } }
  val track = scheme.surfaceContainerHighest
  val animate = LocalAnimationsEnabled.current
  // Start full when motion is off so the first frame (and screenshot goldens) shows the real bars.
  val grow = remember(rows) { Animatable(if (animate) 0f else 1f) }
  val growSpec = AppMotion.spatial<Float>()
  LaunchedEffect(rows, animate) { if (animate) grow.animateTo(1f, growSpec) else grow.snapTo(1f) }
  val description = names.zip(values).joinToString(", ") { (n, v) -> "$n ${speech.speakIn(v)}" }
  // Grows with the font scale so enlarged labels keep their own row.
  val rowHeight = maxOf(ROW_HEIGHT, with(LocalDensity.current) { labelStyle.lineHeight.toDp() + 8.dp })
  val height = rowHeight * rows.size + ROW_GAP * (rows.size - 1)
  GlassPanel(modifier.fillMaxWidth()) {
  Canvas(Modifier.padding(18.dp).fillMaxWidth().height(height).semantics { contentDescription = description }) {
    val rowH = rowHeight.toPx()
    val gap = ROW_GAP.toPx()
    val barH = BAR_HEIGHT.toPx()
    val labelW = (size.width * 0.32f)
    val labels = names.map {
      measurer.measure(it, labelStyle, overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = labelW.toInt()))
    }
    val valueTexts = values.map { measurer.measure(it, valueStyle, maxLines = 1) }
    val valueW = valueTexts.maxOf { it.size.width }.toFloat()
    val barStart = labelW + 12.dp.toPx()
    val barSpace = (size.width - barStart - valueW - 8.dp.toPx()).coerceAtLeast(1f)
    rows.forEachIndexed { i, (_, v) ->
      val top = i * (rowH + gap)
      val mid = top + rowH / 2
      drawText(labels[i], topLeft = Offset(0f, mid - labels[i].size.height / 2f))
      val barTop = mid - barH / 2
      energyBar(barStart, barTop, barSpace, barH, (v / max).toFloat() * grow.value, bars[i], track)
      drawText(valueTexts[i], topLeft = Offset(size.width - valueTexts[i].size.width, mid - valueTexts[i].size.height / 2f))
    }
  }
}
}

