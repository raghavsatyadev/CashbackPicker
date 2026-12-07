package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.animateCountUp
import kotlinx.coroutines.launch

/**
 * A rupee amount that counts up from zero, and with [swell] puffs its weight from 400 to 800 and
 * settles at bold: the money moment. The system Roboto is variable from Android 12, so the weight
 * animates smoothly there and steps on older phones. Shows the final value with animations off.
 */
@Composable
fun RupeeText(
  amount: Double,
  modifier: Modifier = Modifier,
  style: TextStyle = MaterialTheme.typography.headlineMedium,
  color: Color = Color.Unspecified,
  swell: Boolean = false,
  paise: Boolean = true,
) {
  val enabled = LocalAnimationsEnabled.current
  val spoken = rememberRupeeSpeech().speak(amount, paise)
  val shown by animateCountUp(amount)
  val weight = remember { Animatable(if (swell && enabled) 400f else 700f) }
  val spec = AppMotion.spatial<Float>()
  LaunchedEffect(amount, swell, enabled) {
    if (!swell || !enabled) return@LaunchedEffect weight.snapTo(700f)
    launch {
      weight.snapTo(400f)
      weight.animateTo(800f, tween(450))
      weight.animateTo(700f, spec)
    }
  }
  Text(
    formatRupees(shown.toDouble(), paise),
    modifier = modifier.spokenAs(spoken),
    style = style.copy(fontFeatureSettings = "tnum"),
    color = color,
    fontWeight = FontWeight(weight.value.toInt().coerceIn(1, 1000)),
  )
}


@Preview(showBackground = true)
@Composable
private fun RupeeTextLightPreview() {
  PreviewHost { RupeeText(612.5, Modifier.padding(16.dp)) }
}

@Preview(showBackground = true)
@Composable
private fun RupeeTextDarkPreview() {
  PreviewHost(dark = true) { RupeeText(24_650.0, Modifier.padding(16.dp), paise = false) }
}
