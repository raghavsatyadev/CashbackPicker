package io.github.raghavsatyadev.cashbackpicker.ui.insights

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.cashbackpicker.insights.Insights
import io.github.raghavsatyadev.cashbackpicker.insights.MonthSummary
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.insights_earned
import io.github.raghavsatyadev.cashbackpicker.resources.insights_hit_rate
import io.github.raghavsatyadev.cashbackpicker.resources.insights_missed
import io.github.raghavsatyadev.cashbackpicker.resources.insights_missing_body
import io.github.raghavsatyadev.cashbackpicker.resources.insights_missing_title
import io.github.raghavsatyadev.cashbackpicker.resources.insights_no_rating
import io.github.raghavsatyadev.cashbackpicker.resources.insights_payments
import io.github.raghavsatyadev.cashbackpicker.resources.insights_streak
import io.github.raghavsatyadev.cashbackpicker.resources.insights_streak_next
import io.github.raghavsatyadev.cashbackpicker.resources.insights_streak_none
import io.github.raghavsatyadev.cashbackpicker.resources.insights_streak_title
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.ThemedLottie
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.rememberRupeeSpeech
import io.github.raghavsatyadev.cashbackpicker.ui.components.spokenAs
import io.github.raghavsatyadev.appkit.energy.AuroraShape
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.aurora
import io.github.raghavsatyadev.appkit.energy.fill
import io.github.raghavsatyadev.appkit.energy.rememberEnergyTime
import io.github.raghavsatyadev.appkit.energy.rewardNumerals
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.animateCountUp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Earned counts up while a gold light rises behind it, and both settle together. Missed and hit rate sit below it, rolling smoothly when months change.
 */
@Composable
internal fun MonthSummaryCard(summary: MonthSummary, modifier: Modifier = Modifier) {
  val counted by animateCountUp(summary.earned)
  val animatedSpent by animateCountUp(summary.spent)
  val animatedMissed by animateCountUp(summary.missed)
  val animatedHitRate by
    animateFloatAsState(
      targetValue = (summary.hitRate ?: 0.0).toFloat(),
      animationSpec = AppMotion.effects(),
      label = "hit-rate",
    )
  val spoken = rememberRupeeSpeech().speak(summary.earned)
  val progress =
    if (summary.earned <= 0.0) 1f else (counted / summary.earned.toFloat()).coerceIn(0f, 1f)
  val time = rememberEnergyTime(summary)
  GlassPanel(
    hue = EnergyHue.Gold,
    glow = { progress },
    shape = RoundedCornerShape(36.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      Modifier.aurora({ EnergyHue.Gold }, AuroraShape.ARC, time, lift = 0.95f, gain = { progress }).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(stringResource(Res.string.insights_earned), style = MaterialTheme.typography.titleSmall)
      Text(
        formatRupees(counted.toDouble()),
        style = rewardNumerals(60.sp),
        maxLines = 1,
        softWrap = false,
        modifier =
          Modifier.spokenAs(spoken),
      )
      Text(
        pluralStringResource(
          Res.plurals.insights_payments,
          summary.count,
          summary.count.toString(),
          formatRupees(animatedSpent.toDouble(), paise = false),
        ),
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
      )
      Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Stat(
          stringResource(Res.string.insights_missed),
          formatRupees(animatedMissed.toDouble()),
          Modifier.weight(1f).fillMaxHeight(),
        )
        Stat(
          stringResource(Res.string.insights_hit_rate),
          if (summary.hitRate != null) "${(animatedHitRate * 100f).roundToInt().coerceIn(0, 100)}%"
          else stringResource(Res.string.insights_no_rating),
          Modifier.weight(1f).fillMaxHeight(),
          isNumber = summary.hitRate != null,
        )
      }
    }
  }
}

/** Cashback that needed apps this phone didn't have, with their names. */
@Composable
internal fun MissingAppsCard(extra: Double, apps: List<String>, modifier: Modifier = Modifier) {
  GlassPanel(
    color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    shape = MaterialTheme.shapes.extraLarge,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        stringResource(Res.string.insights_missing_title, formatRupees(extra)),
        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        stringResource(Res.string.insights_missing_body, apps.joinToString(", ")),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier, isNumber: Boolean = true) {
  val s = MaterialTheme.colorScheme
  GlassPanel(
    color = s.surfaceContainerHigh,
    contentColor = s.onSurface,
    shape = MaterialTheme.shapes.large,
    modifier = modifier,
  ) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(label, style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant)
      Text(
        value,
        style =
          if (isNumber) MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum")
          else MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = s.onSurface,
        maxLines = if (isNumber) 1 else 2,
      )
    }
  }
}

private const val STREAK_CELEBRATE_MS = 2_000L

/** The flame flickers while there is a streak, and pops once when it reaches a milestone. */
@Composable
private fun StreakFlame(streak: Int, celebrate: Int?, onCelebrated: (Int) -> Unit) {
  val motion = LocalAnimationsEnabled.current
  val pop = remember { Animatable(1f) }
  val popSpec = AppMotion.spatial<Float>()
  val currentOnCelebrated by rememberUpdatedState(onCelebrated)
  LaunchedEffect(celebrate) {
    if (celebrate == null) return@LaunchedEffect
    if (motion) {
      pop.animateTo(1.18f, popSpec)
      pop.animateTo(1f, popSpec)
    }
    delay(STREAK_CELEBRATE_MS)
    currentOnCelebrated(celebrate)
  }
  Box(
    Modifier.size(72.dp).graphicsLayer {
      scaleX = pop.value
      scaleY = pop.value
    },
    contentAlignment = Alignment.Center,
  ) {
    ThemedLottie(LottieFiles.STREAK, Modifier.size(72.dp), play = streak > 0)
  }
}

/**
 * The best-pick streak, with a living flame while there is one. [celebrate] is the milestone (5, 10,
 * 25 or 50) just reached.
 */
@Composable
internal fun StreakCard(
  streak: Int,
  celebrate: Int?,
  onCelebrated: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  // A longer streak burns brighter.
  val heat = if (streak == 0) 0f else 0.55f + 0.45f * (streak / 25f).coerceAtMost(1f)
  GlassPanel(
    hue = EnergyHue.Amber,
    glow = { heat },
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = MaterialTheme.shapes.extraLarge,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      Modifier.padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      StreakFlame(streak, celebrate, onCelebrated)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          stringResource(Res.string.insights_streak_title),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          if (streak == 0) stringResource(Res.string.insights_streak_none)
          else pluralStringResource(Res.plurals.insights_streak, streak, streak.toString()),
          style =
            if (streak == 0) MaterialTheme.typography.bodyMedium
            else MaterialTheme.typography.titleLarge,
          fontWeight = if (streak == 0) null else FontWeight.SemiBold,
        )
        Insights.STREAK_MILESTONES.firstOrNull { it > streak }
          ?.let {
            Text(
              stringResource(Res.string.insights_streak_next, it.toString()),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
      }
    }
  }
}
