@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.appkit.motion.flyTarget
import io.github.raghavsatyadev.cashbackpicker.lookup.CapStatus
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
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_month
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_quarter
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_reached
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_used
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_year
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.energy.AuroraShape
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyBar
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyHue
import io.github.raghavsatyadev.cashbackpicker.ui.energy.EnergyKey
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.PanelGap
import io.github.raghavsatyadev.cashbackpicker.ui.energy.aurora
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energy
import io.github.raghavsatyadev.cashbackpicker.ui.energy.energyNumerals
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.energy.rememberEnergyTime
import io.github.raghavsatyadev.cashbackpicker.ui.energy.rememberGlidingHue
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.animateCountUp
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The best card for the chosen kind of spend. A planet of light
 * rises behind it in the hue of that kind of spend, and the reward is the one big figure.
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
    GlassPanel(modifier.fillMaxWidth(), shape = HeroShape) {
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
  // The kind of spend sets the hue: the key above, this card and its light all turn together.
  val hue = category.energy()
  val gliding = rememberGlidingHue(hue)
  val time = rememberEnergyTime(card.id, category)

  GlassPanel(
    onClick = { onCard(card.id) },
    shape = HeroShape,
    hue = hue,
    modifier = modifier.fillMaxWidth().sharedContainer(cardContainerKey(card.id), corner = HeroCorner),
  ) {
    AnimatedContent(
      targetState = topPick to categoryName,
      // The same card with fresh figures stays put; only a different card swaps the content.
      contentKey = { (pick, name) -> pick.card.id to name },
      transitionSpec = {
        (fadeIn(tween(260, delayMillis = 70)) + slideInVertically(tween(320)) { it / 14 }) togetherWith
          fadeOut(tween(110)) using
          SizeTransform(clip = false)
      },
      modifier = Modifier.aurora(gliding, AuroraShape.ARC, time, lift = 0.86f),
      label = "best-card",
    ) { (pick, name) ->
      HeroBody(pick, name, runnerUpCount, onCompareAll)
    }
  }
}

private val HeroCorner = 32.dp
private val HeroShape = RoundedCornerShape(HeroCorner)

@Composable
private fun HeroBody(
  pick: LookupCardResult,
  categoryName: String,
  runnerUpCount: Int,
  onCompareAll: () -> Unit,
) {
  val s = MaterialTheme.colorScheme
  val card = pick.card
  // Without a cap bar, a logged spend's coin lands on the card itself.
  val coinTarget = Modifier.flyTarget(homeCardTarget(card.id), pulseScale = 0.03f)
  Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(
          text = stringResource(Res.string.home_best_for, categoryName),
          style = MaterialTheme.typography.titleSmall,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (runnerUpCount > 0) {
          Text(
            text = pluralStringResource(Res.plurals.home_more_cards, runnerUpCount, runnerUpCount.toString()),
            style = MaterialTheme.typography.labelMedium,
            color = s.onSurfaceVariant,
          )
        }
      }
      // Its text lines up with the card edge below.
      TextButton(
        onClick = onCompareAll,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.offset(x = 12.dp),
      ) {
        Text(stringResource(Res.string.home_see_all_cards), fontWeight = FontWeight.SemiBold)
      }
    }
    Row(
      modifier = (if (pick.cap == null) coinTarget else Modifier).fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      CardArt(
        name = card.name,
        issuer = card.issuer,
        network = pick.option.cardNetwork ?: card.network,
        artColor = card.artColor,
        artAccentColor = card.artAccentColor,
        artMotif = card.artMotif,
        portrait = card.portrait,
        kind = card.kind,
        size = CardArtSize.M,
        last4 = pick.owned.displayLast4,
        cardId = card.id,
        a2uiFace = pick.face,
        decorative = true,
        modifier =
          Modifier.sharedCardArt(card.id, corner = CardArtSize.M.effectiveCorner(card.portrait)),
      )
      BasicText(
        text = formatRate(pick.ratePercent) + "%",
        style = energyNumerals(76.sp).copy(color = s.onSurface),
        maxLines = 1,
        softWrap = false,
        // Shrinks to the space beside the card, so 12.5% or a large text size still fits.
        autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 72.sp, stepSize = 2.sp),
        modifier = Modifier.weight(1f),
      )
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = pick.owned.nickname ?: card.name,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = listOfNotNull(pick.option.cardNetwork, pick.option.appName).joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        color = s.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
    pick.cap?.let { CapTube(it, coinTarget) }
  }
}

/** How much of the card's limit is used: gold while there is room, coral once it is reached. */
@Composable
private fun CapTube(cap: CapStatus, modifier: Modifier = Modifier) {
  val used = (cap.limit - cap.remaining).coerceIn(0.0, cap.limit)
  val progress =
    animateFloatAsState(
      if (cap.limit > 0.0) (used / cap.limit).toFloat().coerceIn(0f, 1f) else 1f,
      AppMotion.effects(),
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
  Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    EnergyBar({ progress.value }, if (cap.reached) EnergyHue.Coral else EnergyHue.Gold)
    Text(
      text =
        if (cap.reached) stringResource(Res.string.lookup_cap_reached)
        else stringResource(Res.string.lookup_cap_used, formatRupees(used), formatRupees(cap.limit), window),
      style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
      color = if (cap.reached) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/** The month's cashback, glowing gold once there is any, beside the key that logs a spend by hand. */
@Composable
internal fun HomeCompactStrip(
  earnedThisMonth: Double,
  hasCards: Boolean,
  onInsights: () -> Unit,
  onManual: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = MaterialTheme.colorScheme
  val shownEarned by animateCountUp(earnedThisMonth)
  Row(
    modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(PanelGap),
  ) {
    GlassPanel(
      onClick = onInsights,
      shape = RoundedCornerShape(24.dp),
      hue = EnergyHue.Gold,
      glow = { (shownEarned / 200f).coerceIn(0f, 1f) * 0.8f },
      modifier =
        Modifier.weight(1.5f).heightIn(min = 60.dp).fillMaxHeight().flyTarget(HOME_EARNED_TARGET, pulseScale = 0.04f),
    ) {
      Box(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
        Text(
          text =
            stringResource(Res.string.home_this_month_compact, formatRupees(shownEarned.toDouble())),
          style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
          color = s.onSurface,
        )
      }
    }
    if (hasCards) {
      EnergyKey(onManual, shape = RoundedCornerShape(24.dp), modifier = Modifier.weight(1f).heightIn(min = 60.dp).fillMaxHeight()) {
        Text(
          stringResource(Res.string.home_log_spend),
          style = MaterialTheme.typography.labelLarge,
          modifier = Modifier.padding(horizontal = 8.dp),
        )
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
  GlassPanel(
    shape = RoundedCornerShape(24.dp),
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
      HomeCategoryKeys(selected = Category.DINING, onSelect = {})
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
