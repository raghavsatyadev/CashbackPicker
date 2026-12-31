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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import io.github.raghavsatyadev.cashbackpicker.resources.home_no_reward_category
import io.github.raghavsatyadev.cashbackpicker.resources.home_pending_compact
import io.github.raghavsatyadev.cashbackpicker.resources.home_review_action
import io.github.raghavsatyadev.cashbackpicker.resources.home_see_all_cards
import io.github.raghavsatyadev.cashbackpicker.resources.home_this_month_compact
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_cycle
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_month
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_quarter
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_reached
import io.github.raghavsatyadev.cashbackpicker.resources.home_cap_used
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
  onCard: (String) -> Unit,
  onCompareAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val categoryName = stringResource(category.label())
  // The kind of spend sets the hue: the key above, this card and its light all turn together.
  val hue = category.energy()
  val gliding = rememberGlidingHue(hue)
  val cardId = topPick?.card?.id
  val time = rememberEnergyTime(cardId, category)
  val container = if (cardId != null) Modifier.sharedContainer(cardContainerKey(cardId), corner = HeroCorner) else Modifier

  GlassPanel(
    onClick = { if (cardId != null) onCard(cardId) else onCompareAll() },
    shape = HeroShape,
    hue = hue,
    glow = { if (cardId != null) 1f else 0.4f },
    modifier = modifier.fillMaxWidth().then(container),
  ) {
    Column(Modifier.aurora(gliding, AuroraShape.ARC, time, lift = 0.86f, gain = { if (cardId != null) 1f else 0.4f }).padding(bottom = 20.dp)) {
      HeroHeader(categoryName, onCompareAll)
      AnimatedContent(
        targetState = topPick to categoryName,
        // The same card with fresh figures stays put; only a different card swaps the content.
        contentKey = { (pick, name) -> pick?.card?.id to name },
        transitionSpec = {
          (fadeIn(tween(260, delayMillis = 70)) + slideInVertically(tween(320)) { it / 14 }) togetherWith
            fadeOut(tween(110)) using
            SizeTransform(clip = false)
        },
        label = "best-card",
      ) { (pick, name) ->
        if (pick != null) HeroBody(pick) else HeroNothing(name)
      }
    }
  }
}

private val HeroCorner = 32.dp
private val HeroShape = RoundedCornerShape(HeroCorner)
private val HeroPadding = 20.dp

/** Holds an upright and a lying card alike, so choosing another kind of spend never moves the page. */
private val ArtSlotHeight = 124.dp

/** The question on the left and the way to every other card on the right, on one line of text. */
@Composable
private fun HeroHeader(categoryName: String, onCompareAll: () -> Unit) {
  Row(Modifier.fillMaxWidth().padding(start = HeroPadding, end = HeroPadding - 12.dp, top = 8.dp, bottom = 4.dp)) {
    Text(
      text = stringResource(Res.string.home_best_for, categoryName),
      style = MaterialTheme.typography.titleSmall,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f).alignByBaseline(),
    )
    // The button's own side padding hangs over the edge, so its text ends where the card below ends.
    TextButton(
      onClick = onCompareAll,
      shapes = ButtonDefaults.shapes(),
      contentPadding = PaddingValues(horizontal = 12.dp),
      modifier = Modifier.alignByBaseline(),
    ) {
      Text(
        stringResource(Res.string.home_see_all_cards),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

/** No card earns here: the same places and the same height as [HeroBody], with the reason in words. */
@Composable
private fun HeroNothing(categoryName: String) {
  Column(Modifier.padding(horizontal = HeroPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Box(Modifier.fillMaxWidth().heightIn(min = ArtSlotHeight), contentAlignment = Alignment.CenterStart) {
      Text(
        text = stringResource(Res.string.home_no_reward_category, categoryName),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    HeroNames("", "")
    CapSlot(null)
  }
}

@Composable
private fun HeroBody(pick: LookupCardResult) {
  val s = MaterialTheme.colorScheme
  val card = pick.card
  // Without a cap bar, a logged spend's coin lands on the card itself.
  val coinTarget = Modifier.flyTarget(homeCardTarget(card.id), pulseScale = 0.03f)
  Column(Modifier.padding(horizontal = HeroPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(
      modifier = (if (pick.cap == null) coinTarget else Modifier).fillMaxWidth().height(ArtSlotHeight),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // The figure keeps its place on the left; the card, whichever way it stands, keeps to the right.
      BasicText(
        text = formatRate(pick.ratePercent) + "%",
        style = energyNumerals(76.sp).copy(color = s.onSurface),
        maxLines = 1,
        softWrap = false,
        // Shrinks to the space beside the card, so 12.5% or a large text size still fits.
        autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 72.sp, stepSize = 2.sp),
        modifier = Modifier.weight(1f),
      )
      Box(Modifier.width(CardArtSize.M.width), contentAlignment = Alignment.CenterEnd) {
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
          modifier = Modifier.sharedCardArt(card.id, corner = CardArtSize.M.effectiveCorner(card.portrait)),
        )
      }
    }
    HeroNames(
      name = pick.owned.nickname ?: card.name,
      details = listOfNotNull(pick.option.cardNetwork, pick.option.appName).joinToString(" · "),
    )
    CapSlot(pick.cap, coinTarget)
  }
}

@Composable
private fun HeroNames(name: String, details: String) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = name,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = details,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/** The cap meter, or as much empty space for a card without one. */
@Composable
private fun CapSlot(cap: CapStatus?, modifier: Modifier = Modifier) {
  if (cap != null) {
    CapTube(cap, modifier)
  } else {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Spacer(Modifier.height(10.dp))
      Text("", style = MaterialTheme.typography.labelMedium)
    }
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
  Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    EnergyBar({ progress.value }, if (cap.reached) EnergyHue.Coral else EnergyHue.Gold)
    Text(
      text =
        if (cap.reached) stringResource(Res.string.lookup_cap_reached)
        else stringResource(Res.string.home_cap_used, formatRupees(used), formatRupees(cap.limit), window),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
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
        onCard = {},
        onCompareAll = {},
      )
      HomePendingBanner(pendingCount = 2, onReview = {})
    }
  }
}
