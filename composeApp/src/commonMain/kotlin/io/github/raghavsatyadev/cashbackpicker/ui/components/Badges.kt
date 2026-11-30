package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost

/** The reward rate in a cookie: "3%". Each identity gets its own shape (cookie = rate). */
@Composable
fun RateBadge(ratePercent: Double, modifier: Modifier = Modifier, size: Dp = 52.dp) {
  val s = MaterialTheme.colorScheme
  Box(
    modifier.size(size).clip(MaterialShapes.Cookie9Sided.toShape()).background(s.tertiaryContainer),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      formatRate(ratePercent) + "%",
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
      color = s.onTertiaryContainer,
    )
  }
}

/** A reached milestone in a sun shape (sun = milestone), with a short label such as "₹5k". */
@Composable
fun MilestoneBadge(label: String, reached: Boolean, modifier: Modifier = Modifier, size: Dp = 44.dp) {
  val s = MaterialTheme.colorScheme
  Box(
    modifier
      .size(size)
      .clip(MaterialShapes.Sunny.toShape())
      .background(if (reached) s.tertiary else s.surfaceContainerHighest),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      label,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      color = if (reached) s.onTertiary else s.onSurfaceVariant,
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun BadgesLightPreview() {
  PreviewHost {
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      RateBadge(3.0)
      RateBadge(1.5)
      MilestoneBadge("₹50k", reached = true)
      MilestoneBadge("₹1.5L", reached = false)
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun BadgesDarkPreview() {
  PreviewHost(dark = true) {
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      RateBadge(5.0)
      MilestoneBadge("₹5k", reached = true)
      MilestoneBadge("₹1L", reached = false)
    }
  }
}
