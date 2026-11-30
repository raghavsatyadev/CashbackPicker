package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost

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


@Preview(showBackground = true)
@Composable
private fun LottieLineLightPreview() {
  PreviewHost { LottieLine(LottieFiles.MILESTONE_UNLOCKED, "Every milestone reached this year", Modifier.padding(16.dp)) }
}

@Preview(showBackground = true)
@Composable
private fun LottieLineDarkPreview() {
  PreviewHost(dark = true) {
    LottieLine(LottieFiles.HANDOFF_FAILED, "Kiwi didn't open. Try another app.", Modifier.padding(16.dp), size = 56.dp)
  }
}
