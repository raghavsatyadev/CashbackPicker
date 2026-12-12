package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_delete
import io.github.raghavsatyadev.cashbackpicker.resources.ic_edit
import io.github.raghavsatyadev.cashbackpicker.resources.ic_info_outline
import io.github.raghavsatyadev.cashbackpicker.resources.ic_settings_outline
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_action_details
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_action_edit
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_action_remove
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_manage_title
import io.github.raghavsatyadev.cashbackpicker.resources.wallet_quick_actions
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import io.github.raghavsatyadev.cashbackpicker.ui.theme.controlBorder
import androidx.compose.foundation.border

/** Delay share between each quick-action button's entrance. */
private const val ACTION_STAGGER = 0.12f

/** Share of the reveal each button takes to land. */
private const val ACTION_SPAN = 0.6f

@Immutable
private data class QuickAction(
  val label: StringResource,
  val icon: DrawableResource,
  val destructive: Boolean,
  val onClick: () -> Unit,
)

/**
 * The circular quick-action grid behind a swiped hero card: Card details, Edit card (custom cards)
 * or Manage wallet (catalogue cards), and Remove card. Each button springs in with a staggered
 * scale and fade that follows [progress] (the hero's 0..1 reveal), so it tracks the finger
 * mid-swipe. Buttons share each row's width and labels wrap to two lines, so nothing clips at 150%
 * font scale.
 */
@Composable
internal fun QuickActionGrid(
  custom: Boolean,
  progress: () -> Float,
  onDetails: () -> Unit,
  onEdit: () -> Unit,
  onRemove: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val actions =
    listOf(
      QuickAction(Res.string.wallet_action_details, Res.drawable.ic_info_outline, false, onDetails),
      if (custom) QuickAction(Res.string.wallet_action_edit, Res.drawable.ic_edit, false, onEdit)
      else
        QuickAction(
          Res.string.wallet_manage_title,
          Res.drawable.ic_settings_outline,
          false,
          onEdit,
        ),
      QuickAction(Res.string.wallet_action_remove, Res.drawable.ic_delete, true, onRemove),
    )
  val title = stringResource(Res.string.wallet_quick_actions)
  Column(
    modifier.semantics { paneTitle = title },
    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    actions.chunked(2).forEachIndexed { row, pair ->
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        pair.forEachIndexed { col, action ->
          QuickActionButton(
            action,
            index = row * 2 + col,
            progress = progress,
            modifier = Modifier.weight(1f),
          )
        }
        // A lone last button keeps its column width instead of stretching across the row.
        if (pair.size == 1) Spacer(Modifier.weight(1f))
      }
    }
  }
}

@Composable
private fun QuickActionButton(
  action: QuickAction,
  index: Int,
  progress: () -> Float,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val label = stringResource(action.label)
  Column(
    modifier.graphicsLayer {
      val t = ((progress() - index * ACTION_STAGGER) / ACTION_SPAN).coerceIn(0f, 1f)
      val s = 0.6f + 0.4f * t
      scaleX = s
      scaleY = s
      alpha = t
    },
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    FilledTonalIconButton(
      onClick = action.onClick,
      modifier = Modifier.size(52.dp).border(controlBorder(), CircleShape),
      shape = CircleShape,
      colors =
        if (action.destructive) {
          IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = colors.errorContainer,
            contentColor = colors.onErrorContainer,
          )
        } else {
          IconButtonDefaults.filledTonalIconButtonColors()
        },
    ) {
      Icon(painterResource(action.icon), contentDescription = label)
    }
    Spacer(Modifier.height(4.dp))
    Text(
      label,
      modifier = Modifier.clearAndSetSemantics {},
      style = MaterialTheme.typography.labelSmall,
      color = colors.onSurface,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun QuickActionGridLightPreview() {
  PreviewHost(dark = false) {
    Box(Modifier.padding(16.dp)) {
      QuickActionGrid(custom = false, progress = { 1f }, onDetails = {}, onEdit = {}, onRemove = {})
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun QuickActionGridDarkPreview() {
  PreviewHost(dark = true) {
    Box(Modifier.padding(16.dp)) {
      QuickActionGrid(custom = true, progress = { 1f }, onDetails = {}, onEdit = {}, onRemove = {})
    }
  }
}
