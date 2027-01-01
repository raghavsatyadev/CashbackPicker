package io.github.raghavsatyadev.cashbackpicker.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.ExitTransition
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.list_detail_empty
import io.github.raghavsatyadev.cashbackpicker.ui.components.LocalShowBack
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import org.jetbrains.compose.resources.stringResource

private const val PANE_ROLE = "cashback.pane"
private const val ROLE_LIST = "list"
private const val ROLE_DETAIL = "detail"

/** Entry metadata: a list that opens cards beside itself on wide windows. */
val listPane: Map<String, Any> = mapOf(PANE_ROLE to ROLE_LIST)

/** Entry metadata: a card that can sit beside its list. */
val detailPane: Map<String, Any> = mapOf(PANE_ROLE to ROLE_DETAIL)

/**
 * On wide windows a list (Wallet, What-if) and the card it opened share the screen. A list on its
 * own gets an empty detail pane so the layout doesn't jump when a card opens.
 */
class ListDetailStrategy(private val wide: Boolean) : SceneStrategy<NavKey> {
  override fun SceneStrategyScope<NavKey>.calculateScene(entries: List<NavEntry<NavKey>>): Scene<NavKey>? {
    if (!wide) return null
    val last = entries.last()
    return when {
      last.metadata[PANE_ROLE] == ROLE_LIST -> ListDetailScene(last, null, entries.dropLast(1))
      last.metadata[PANE_ROLE] == ROLE_DETAIL && entries.size >= 2 -> {
        val list = entries[entries.lastIndex - 1]
        if (list.metadata[PANE_ROLE] == ROLE_LIST) ListDetailScene(list, last, entries.dropLast(1)) else null
      }
      else -> null
    }
  }
}

/** Keyed on the list, so picking another card swaps the detail pane without a full transition. */
private class ListDetailScene(
  val list: NavEntry<NavKey>,
  val detail: NavEntry<NavKey>?,
  override val previousEntries: List<NavEntry<NavKey>>,
) : Scene<NavKey> {
  override val key: Any = list.contentKey
  override val entries: List<NavEntry<NavKey>> = listOfNotNull(list, detail)
  override val content: @Composable () -> Unit = {
    ListDetailPanes(
      list = { list.Content() },
      detailKey = detail?.contentKey,
      detail = detail?.let { d -> { CompositionLocalProvider(LocalShowBack provides false) { d.Content() } } },
    )
  }

  override fun equals(other: Any?): Boolean =
    other is ListDetailScene && list == other.list && detail == other.detail && previousEntries == other.previousEntries

  override fun hashCode(): Int = (list.hashCode() * 31 + detail.hashCode()) * 31 + previousEntries.hashCode()
}

/** Stateless two-pane layout: list on the left, the chosen card (or a hint) on the right. */
@Composable
fun ListDetailPanes(list: @Composable () -> Unit, detailKey: Any?, detail: (@Composable () -> Unit)?) {
  val fade = AppMotion.effects<Float>()
  val slide = AppMotion.spatial<IntOffset>()
  Row(Modifier.fillMaxSize()) {
    Box(Modifier.weight(0.42f).fillMaxHeight()) { list() }
    Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)))
    AnimatedContent(
      targetState = detailKey,
      modifier = Modifier.weight(0.58f).fillMaxHeight(),
      transitionSpec = {
        // The old card is already off the back stack, so it leaves at once and the new one slides in.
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
      ListDetailPanes(list = { Text("Wallet", Modifier.padding(24.dp)) }, detailKey = null, detail = null)
    }
  }
}
