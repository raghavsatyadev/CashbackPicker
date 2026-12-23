package io.github.raghavsatyadev.cashbackpicker.ui.insights

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_chevron_left
import io.github.raghavsatyadev.cashbackpicker.resources.ic_chevron_right
import io.github.raghavsatyadev.cashbackpicker.resources.insights_next
import io.github.raghavsatyadev.cashbackpicker.resources.insights_prev
import io.github.raghavsatyadev.cashbackpicker.resources.months
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import io.github.raghavsatyadev.appkit.theme.ui.controlBorder

/** "November 2026" from `2026-11`. */
@Composable
internal fun monthLabel(month: String): String {
  val names = stringArrayResource(Res.array.months)
  val parts = month.split('-')
  val m = parts.getOrNull(1)?.toIntOrNull() ?: return month
  return "${names.getOrNull(m - 1).orEmpty()} ${parts[0]}"
}

/**
 * Prev / month / Next as an M3 Expressive button group: the pressed button widens and its
 * neighbours give way, and each button's corners morph on press. The month label slides the way
 * the user moved.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MonthSwitcher(
  month: String,
  canGoBack: Boolean,
  canGoForward: Boolean,
  onPrev: () -> Unit,
  onNext: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberAppHaptics()
  val label = monthLabel(month)
  val prevText = stringResource(Res.string.insights_prev)
  val nextText = stringResource(Res.string.insights_next)
  val prevIcon = painterResource(Res.drawable.ic_chevron_left)
  val nextIcon = painterResource(Res.drawable.ic_chevron_right)
  ButtonGroup(
    overflowIndicator = { menu -> FilledIconButton(onClick = { menu.show() }) { Icon(nextIcon, null) } },
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = ButtonGroupDefaults.HorizontalArrangement,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    customItem(
      buttonGroupContent = {
        val source = remember { MutableInteractionSource() }
        IconTooltip(prevText, modifier = Modifier.animateWidth(source)) {
          FilledTonalButton(
            border = controlBorder(),
            onClick = {
              haptics.tick()
              onPrev()
            },
            enabled = canGoBack,
            shapes = ButtonDefaults.shapes(),
            interactionSource = source,
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Icon(prevIcon, prevText)
          }
        }
      },
      menuContent = { menu ->
        DropdownMenuItem(text = { Text(prevText) }, enabled = canGoBack, onClick = { onPrev(); menu.dismiss() })
      },
    )
    customItem(
      buttonGroupContent = {
        val source = remember { MutableInteractionSource() }
        FilledTonalButton(
          onClick = {},
          border = controlBorder(),
          shapes = ButtonDefaults.shapes(),
          interactionSource = source,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).animateWidth(source),
        ) {
          val slideSpec = AppMotion.spatial<androidx.compose.ui.unit.IntOffset>()
          val fadeSpec = AppMotion.effects<Float>()
          AnimatedContent(
            targetState = month to label,
            transitionSpec = {
              val forward = targetState.first > initialState.first
              val dir = if (forward) 1 else -1
              (slideInHorizontally(slideSpec) { it / 2 * dir } + fadeIn(fadeSpec))
                .togetherWith(slideOutHorizontally(slideSpec) { -it / 2 * dir } + fadeOut(fadeSpec))
            },
            label = "month-label",
          ) { (_, text) ->
            Text(
              text,
              style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
              // Large text puts the year on its own line.
              maxLines = 2,
            )
          }
        }
      },
      menuContent = { menu -> DropdownMenuItem(text = { Text(label) }, onClick = { menu.dismiss() }) },
    )
    customItem(
      buttonGroupContent = {
        val source = remember { MutableInteractionSource() }
        IconTooltip(nextText, modifier = Modifier.animateWidth(source)) {
          FilledTonalButton(
            border = controlBorder(),
            onClick = {
              haptics.tick()
              onNext()
            },
            enabled = canGoForward,
            shapes = ButtonDefaults.shapes(),
            interactionSource = source,
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Icon(nextIcon, nextText)
          }
        }
      },
      menuContent = { menu ->
        DropdownMenuItem(text = { Text(nextText) }, enabled = canGoForward, onClick = { onNext(); menu.dismiss() })
      },
    )
  }
}
