@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import io.github.raghavsatyadev.appkit.motion.flyTarget
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.animateCountUp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.appkit.motion.animationsEnabled
import io.github.raghavsatyadev.appkit.theme.ui.controlBorder
import io.github.raghavsatyadev.cashbackpicker.lookup.LookupCardResult
import io.github.raghavsatyadev.cashbackpicker.merchant.Category
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.home_best_for
import io.github.raghavsatyadev.cashbackpicker.resources.home_log_spend
import io.github.raghavsatyadev.cashbackpicker.resources.home_more_cards
import io.github.raghavsatyadev.cashbackpicker.resources.home_no_reward_category
import io.github.raghavsatyadev.cashbackpicker.resources.home_pending_compact
import io.github.raghavsatyadev.cashbackpicker.resources.home_review_action
import io.github.raghavsatyadev.cashbackpicker.resources.home_see_all_cards
import io.github.raghavsatyadev.cashbackpicker.resources.home_this_month_compact
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_cycle
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_used
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_month
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_quarter
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_reached
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_year
import io.github.raghavsatyadev.cashbackpicker.resources.option_best
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.RateBadge
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Frequent everyday spend categories surfaced directly on Home for 1-tap best-card checks. */
internal val HOME_QUICK_CATEGORIES =
  listOf(
    Category.DINING,
    Category.GROCERY,
    Category.SHOPPING,
    Category.FUEL,
    Category.TRAVEL,
    Category.UTILITIES,
  )

@Composable
internal fun HomeCategoryChips(
  selected: Category,
  onSelect: (Category) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberAppHaptics()
  Row(
    modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    HOME_QUICK_CATEGORIES.forEach { category ->
      FilterChip(
        selected = category == selected,
        onClick = {
          haptics.tick()
          onSelect(category)
        },
        label = { Text(stringResource(category.label()).replaceFirstChar { it.uppercase() }) },
      )
    }
  }
}

/**
 * Hero "#1 Best Card" recommendation card for the active quick category on Home.
 * Answers "Which card should I pay with right now?" in a single glance.
 */
@Composable
internal fun HomeBestCardHero(
  category: Category,
  topPick: LookupCardResult?,
  runnerUpCount: Int,
  onCard: (String) -> Unit,
  onCompareAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = MaterialTheme.colorScheme
  val categoryName = stringResource(category.label())

  if (topPick == null) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = s.surfaceContainerLow,
      border = BorderStroke(1.dp, s.outlineVariant.copy(alpha = 0.5f)),
      modifier = modifier.fillMaxWidth(),
    ) {
      Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(Res.string.home_no_reward_category, categoryName),
          style = MaterialTheme.typography.bodyLarge,
          color = s.onSurfaceVariant,
        )
        TextButton(onClick = onCompareAll, shapes = ButtonDefaults.shapes()) {
          Text(stringResource(Res.string.home_see_all_cards))
        }
      }
    }
    return
  }

  val card = topPick.card
  val option = topPick.option
  val motionOn = animationsEnabled()
  val shimmerPhase =
    if (motionOn) {
      rememberInfiniteTransition(label = "winnerCardGlow")
        .animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Reverse),
          label = "winnerShimmer",
        )
        .value
    } else 0.5f

  AnimatedContent(
    targetState = category to card.id,
    transitionSpec = {
      (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(240))) togetherWith
        (fadeOut(tween(160)) + scaleOut(targetScale = 0.98f, animationSpec = tween(160)))
    },
    label = "winningCardReveal",
    modifier = modifier.fillMaxWidth(),
  ) { _ ->
    Surface(
      onClick = { onCard(card.id) },
      shape = RoundedCornerShape(28.dp),
      color = s.primaryContainer,
      border = BorderStroke(1.5.dp, s.tertiary.copy(alpha = 0.45f)),
      modifier =
        Modifier.fillMaxWidth().sharedContainer(cardContainerKey(card.id), corner = 28.dp).drawWithContent {
          drawContent()
          val x = size.width * shimmerPhase
          val radius = CornerRadius(28.dp.toPx(), 28.dp.toPx())
          drawRoundRect(
            brush =
              Brush.linearGradient(
                colors = listOf(Color.Transparent, s.tertiary.copy(alpha = 0.55f), Color.Transparent),
                start = Offset(x - size.width * 0.4f, 0f),
                end = Offset(x + size.width * 0.4f, size.height),
              ),
            cornerRadius = radius,
            style = Stroke(width = 2.dp.toPx()),
          )
        },
    ) {
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = s.tertiary,
          contentColor = s.onTertiary,
        ) {
          Text(
            text = stringResource(Res.string.option_best),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
        Text(
          text = stringResource(Res.string.home_best_for, categoryName),
          style = MaterialTheme.typography.labelLarge,
          color = s.onPrimaryContainer.copy(alpha = 0.85f),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        RateBadge(topPick.ratePercent, size = 44.dp)
      }

      // Without a cap bar, a logged spend's coin lands on the card itself.
      val coinTarget = Modifier.flyTarget(homeCardTarget(card.id), pulseScale = 0.03f)
      Row(
        modifier = (if (topPick.cap == null) coinTarget else Modifier).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        CardArt(
          name = card.name,
          issuer = card.issuer,
          network = option.cardNetwork ?: card.network,
          artColor = card.artColor,
          artAccentColor = card.artAccentColor,
          artMotif = card.artMotif,
          portrait = card.portrait,
          kind = card.kind,
          size = CardArtSize.M,
          last4 = topPick.owned.displayLast4,
          cardId = card.id,
          a2uiFace = topPick.face,
          decorative = true,
          modifier =
            Modifier.sharedCardArt(card.id, corner = CardArtSize.M.effectiveCorner(card.portrait)),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = topPick.owned.nickname ?: card.name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = s.onPrimaryContainer,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = listOfNotNull(option.cardNetwork, option.appName).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = s.onPrimaryContainer.copy(alpha = 0.78f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      topPick.cap?.let { cap ->
        val used = (cap.limit - cap.remaining).coerceIn(0.0, cap.limit)
        val progress by
          animateFloatAsState(
            if (cap.limit > 0.0) (used / cap.limit).toFloat().coerceIn(0f, 1f) else 1f,
            AppMotion.spatial(),
          )
        val window =
          stringResource(
            when (cap.window) {
              CapPeriod.MONTH -> Res.string.lookup_cap_month
              CapPeriod.STATEMENT_CYCLE -> Res.string.lookup_cap_cycle
              CapPeriod.QUARTER -> Res.string.lookup_cap_quarter
              CapPeriod.CARD_YEAR -> Res.string.lookup_cap_year
            }
          )
        Column(coinTarget, verticalArrangement = Arrangement.spacedBy(4.dp)) {
          LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
            color = if (cap.reached) s.error else s.tertiary,
            trackColor = s.onPrimaryContainer.copy(alpha = 0.14f),
            gapSize = 0.dp,
            drawStopIndicator = {},
          )
          Text(
            text =
              if (cap.reached) stringResource(Res.string.lookup_cap_reached)
              else stringResource(Res.string.lookup_cap_used, formatRupees(used), formatRupees(cap.limit), window),
            style = MaterialTheme.typography.labelMedium,
            color = s.onPrimaryContainer.copy(alpha = 0.82f),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (runnerUpCount > 0) {
          Text(
            text = pluralStringResource(Res.plurals.home_more_cards, runnerUpCount, runnerUpCount.toString()),
            style = MaterialTheme.typography.labelLarge,
            color = s.onPrimaryContainer.copy(alpha = 0.8f),
          )
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onCompareAll, shapes = ButtonDefaults.shapes()) {
          Text(
            text = stringResource(Res.string.home_see_all_cards),
            color = s.onPrimaryContainer,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
  }
}

/** Compact single-row monthly earnings summary + manual spend trigger tucked neatly below the hero. */
@Composable
internal fun HomeCompactStrip(
  earnedThisMonth: Double,
  hasCards: Boolean,
  onInsights: () -> Unit,
  onManual: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = MaterialTheme.colorScheme
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Surface(
      onClick = onInsights,
      shape = RoundedCornerShape(999.dp),
      color = s.surfaceContainerLow,
      border = controlBorder(),
      modifier =
        Modifier.weight(1f).heightIn(min = 48.dp).flyTarget(HOME_EARNED_TARGET, pulseScale = 0.04f),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val shownEarned by animateCountUp(earnedThisMonth)
        Text(
          text =
            stringResource(Res.string.home_this_month_compact, formatRupees(shownEarned.toDouble())),
          style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.SemiBold,
          color = s.onSurface,
        )
      }
    }
    if (hasCards) {
      FilledTonalButton(
        onClick = onManual,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(stringResource(Res.string.home_log_spend))
      }
    }
  }
}

/** Compact actionable banner shown only when unreviewed bank alerts are waiting. */
@Composable
internal fun HomePendingBanner(
  pendingCount: Int,
  onReview: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = MaterialTheme.colorScheme
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = s.tertiaryContainer,
    contentColor = s.onTertiaryContainer,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = pluralStringResource(Res.plurals.home_pending_compact, pendingCount, pendingCount.toString()),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = onReview, shapes = ButtonDefaults.shapes()) {
        Text(
          text = stringResource(Res.string.home_review_action),
          color = s.onTertiaryContainer,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Preview(name = "Home hero light", showBackground = true)
@Composable
private fun HomeBestCardHeroLightPreview() {
  PreviewHost(dark = false) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      HomeCategoryChips(selected = Category.DINING, onSelect = {})
      HomeBestCardHero(
        category = Category.DINING,
        topPick = sampleHomeState().topPick,
        runnerUpCount = 2,
        onCard = {},
        onCompareAll = {},
      )
      HomeCompactStrip(earnedThisMonth = 612.5, hasCards = true, onInsights = {}, onManual = {})
    }
  }
}

@Preview(name = "Home hero dark", showBackground = true)
@Composable
private fun HomeBestCardHeroDarkPreview() {
  PreviewHost(dark = true) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      HomeBestCardHero(
        category = Category.DINING,
        topPick = sampleHomeState().topPick,
        runnerUpCount = 2,
        onCard = {},
        onCompareAll = {},
      )
      HomePendingBanner(pendingCount = 2, onReview = {})
    }
  }
}
