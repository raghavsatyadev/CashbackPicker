package io.github.raghavsatyadev.cashbackpicker.ui.insights

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_chevron_left
import io.github.raghavsatyadev.cashbackpicker.resources.ic_chevron_right
import io.github.raghavsatyadev.cashbackpicker.resources.insights_next
import io.github.raghavsatyadev.cashbackpicker.resources.insights_prev
import io.github.raghavsatyadev.cashbackpicker.resources.months
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** "November 2026" from `2026-11`. */
@Composable
internal fun monthLabel(month: String): String {
  val names = stringArrayResource(Res.array.months)
  val parts = month.split('-')
  val m = parts.getOrNull(1)?.toIntOrNull() ?: return month
  return "${names.getOrNull(m - 1).orEmpty()} ${parts[0]}"
}

/**
 * Prev / month / Next row: circular smoked-glass orb buttons flanking a frosted month capsule.
 * The month label slides the way the user moved.
 */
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
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconTooltip(prevText) {
      EnergyIconButton(
        onClick = {
          haptics.tick()
          onPrev()
        },
        enabled = canGoBack,
        size = 48.dp,
      ) {
        Icon(prevIcon, prevText)
      }
    }
    GlassPanel(
      shape = CircleShape,
      modifier = Modifier.weight(1f).heightIn(min = 48.dp),
    ) {
      Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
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
    }
    IconTooltip(nextText) {
      EnergyIconButton(
        onClick = {
          haptics.tick()
          onNext()
        },
        enabled = canGoForward,
        size = 48.dp,
      ) {
        Icon(nextIcon, nextText)
      }
    }
  }
}
