package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.list_detail_empty
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

/** Stateless two-pane layout (`maxWidth >= 840.dp`): list on the left, chosen card (or hint) on the right. */
@Composable
fun ListDetailPanes(
  list: @Composable () -> Unit,
  detailKey: Any?,
  detail: (@Composable () -> Unit)?,
) {
  val fade = AppMotion.effects<Float>()
  val slide = AppMotion.spatial<IntOffset>()
  Row(Modifier.fillMaxSize()) {
    Box(Modifier.weight(0.42f).fillMaxHeight()) { list() }
    Box(
      Modifier.width(1.dp)
        .fillMaxHeight()
        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    )
    AnimatedContent(
      targetState = detailKey,
      modifier = Modifier.weight(0.58f).fillMaxHeight(),
      transitionSpec = {
        (fadeIn(fade) + slideInHorizontally(slide) { it / 8 }) togetherWith ExitTransition.None
      },
      label = "detailPane",
    ) { key ->
      if (key != null && key == detailKey && detail != null) detail() else DetailHint()
    }
  }
}

@Composable
private fun DetailHint() {
  Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
    Text(
      stringResource(Res.string.list_detail_empty),
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Preview(showBackground = true, widthDp = 900, heightDp = 500)
@Composable
private fun ListDetailPanesLightPreview() {
  PreviewHost(dark = false) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
      ListDetailPanes(
        list = { Text("Wallet", Modifier.padding(24.dp)) },
        detailKey = "card",
        detail = { Text("Card detail", Modifier.padding(24.dp)) },
      )
    }
  }
}

@Preview(showBackground = true, widthDp = 900, heightDp = 500)
@Composable
private fun ListDetailPanesDarkEmptyPreview() {
  PreviewHost(dark = true) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
      ListDetailPanes(
        list = { Text("Wallet", Modifier.padding(24.dp)) },
        detailKey = null,
        detail = null,
      )
    }
  }
}
