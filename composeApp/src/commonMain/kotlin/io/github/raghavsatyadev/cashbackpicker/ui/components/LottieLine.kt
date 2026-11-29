package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A line of text led by a one-shot themed animation: a milestone, a waived fee, a failed hand-off. */
@Composable
fun LottieLine(
  path: String,
  text: String,
  modifier: Modifier = Modifier,
  size: Dp = 48.dp,
  style: TextStyle = MaterialTheme.typography.bodyMedium,
) {
  Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    ThemedLottie(path, Modifier.size(size), loop = false)
    Text(text, style = style, modifier = Modifier.weight(1f))
  }
}
