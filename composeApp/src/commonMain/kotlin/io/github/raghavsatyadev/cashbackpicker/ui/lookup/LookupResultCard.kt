package io.github.raghavsatyadev.cashbackpicker.ui.lookup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.lookup.CapStatus
import io.github.raghavsatyadev.cashbackpicker.lookup.LookupCardResult
import io.github.raghavsatyadev.cashbackpicker.lookup.MilestoneBoost
import io.github.raghavsatyadev.cashbackpicker.lookup.RedemptionBreakdown
import io.github.raghavsatyadev.cashbackpicker.lookup.coveredSpend
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_best_value
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_bonus
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_bonus_plain
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_boost
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_cycle
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_fallback
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_month
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_over
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_quarter
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_reached
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_used
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cap_year
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cash_value
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_cashback
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_fee_waiver
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_points_earned
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_points_generic
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_points_rate
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_redemption_less
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_redemption_more
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_tier
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_unlocks_now
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_unverified
import io.github.raghavsatyadev.cashbackpicker.resources.lookup_your_value
import io.github.raghavsatyadev.cashbackpicker.rules.CapPeriod
import io.github.raghavsatyadev.cashbackpicker.rules.MilestoneKind
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.RateBadge
import io.github.raghavsatyadev.cashbackpicker.ui.components.RupeeText
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import kotlin.math.roundToLong
import org.jetbrains.compose.resources.stringResource

/** One owned card at this merchant: reward, live cap, what the reward is worth and its extras. */
@Composable
internal fun LookupResultCard(result: LookupCardResult, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val s = MaterialTheme.colorScheme
  val card = result.card
  val option = result.option
  GlassPanel(modifier.fillMaxWidth(), onClick = onClick) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CardArt(
          name = card.name,
          issuer = card.issuer,
          network = option.cardNetwork ?: card.network,
          artColor = card.artColor,
          artAccentColor = card.artAccentColor,
          artMotif = card.artMotif,
          portrait = card.portrait,
          kind = card.kind,
          size = CardArtSize.S,
          last4 = result.owned.displayLast4,
          cardId = card.id,
          a2uiFace = result.face,
          decorative = true,
        )
        Column(Modifier.weight(1f)) {
          Text(result.owned.nickname ?: card.name, style = MaterialTheme.typography.titleMedium)
          Text(
            listOfNotNull(option.cardNetwork, option.appName).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = s.onSurfaceVariant,
          )
          result.rewardRupees?.let { RupeeText(it, style = MaterialTheme.typography.titleLarge) }
        }
        RateBadge(result.ratePercent)
      }
      result.cap?.let { CapLine(it) }
      result.coveredSpend?.let { covers ->
        val left = formatRupees(option.capLeft ?: 0.0)
        Pill(
          stringResource(Res.string.lookup_cap_over, left, formatRupees(covers, paise = false)),
          s.errorContainer,
          s.onErrorContainer,
        )
      }
      Redemption(result.redemption)
      result.milestone?.let { MilestoneLine(it) }
      val warnings = option.warnings.filter { it !in SAID_ELSEWHERE }
      if (warnings.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          warnings.forEach { Pill(stringResource(it.label()), s.surfaceContainerHighest, s.onSurfaceVariant) }
        }
      }
      result.perks.forEach { perk ->
        val title =
          if (perk.verified) perk.title else "${perk.title} · ${stringResource(Res.string.lookup_unverified)}"
        Note(title, perk.detail, s.tertiaryContainer, s.onTertiaryContainer)
      }
      result.voucher?.let { Note(it.title, it.detail, s.secondaryContainer, s.onSecondaryContainer) }
    }
  }
}

/** Cap state has its own lines above; the user picked the kind of shop. */
private val SAID_ELSEWHERE =
  setOf(OptionWarning.CAP_REACHED, OptionWarning.CAP_PARTIAL, OptionWarning.UNKNOWN_CATEGORY)

@Composable
private fun CapLine(cap: CapStatus) {
  val s = MaterialTheme.colorScheme
  if (cap.reached) {
    val fallback = cap.fallbackRatePercent ?: 0.0
    Pill(
      if (fallback > 0.0) stringResource(Res.string.lookup_cap_fallback, formatRate(fallback))
      else stringResource(Res.string.lookup_cap_reached),
      s.errorContainer,
      s.onErrorContainer,
    )
    return
  }
  val window =
    stringResource(
      when (cap.window) {
        CapPeriod.MONTH -> Res.string.lookup_cap_month
        CapPeriod.STATEMENT_CYCLE -> Res.string.lookup_cap_cycle
        CapPeriod.QUARTER -> Res.string.lookup_cap_quarter
        CapPeriod.CARD_YEAR -> Res.string.lookup_cap_year
      }
    )
  val used = (cap.limit - cap.remaining).coerceIn(0.0, cap.limit)
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    LinearProgressIndicator(
      progress = { if (cap.limit > 0.0) (used / cap.limit).toFloat().coerceIn(0f, 1f) else 0f },
      modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
      gapSize = 0.dp,
      drawStopIndicator = {},
    )
    Text(
      stringResource(
        Res.string.lookup_cap_used,
        formatRupees(used, paise = false),
        formatRupees(cap.limit, paise = false),
        window,
      ),
      style = MaterialTheme.typography.bodySmall,
      color = s.onSurfaceVariant,
    )
  }
}

@Composable
private fun Redemption(r: RedemptionBreakdown) {
  val style = MaterialTheme.typography.bodyMedium
  val value = r.pointValue
  if (!r.isPoints || value == null) {
    Text(stringResource(Res.string.lookup_cashback), style = style)
    return
  }
  val programme = r.programme ?: stringResource(Res.string.lookup_points_generic)
  Column {
    Text(
      r.points?.let {
        stringResource(Res.string.lookup_points_earned, it.roundToLong().toString(), programme, formatRate(value))
      } ?: stringResource(Res.string.lookup_points_rate, programme, formatRate(value)),
      style = style,
    )
    if (r.userValue) Text(stringResource(Res.string.lookup_your_value), style = MaterialTheme.typography.bodySmall)
    if (r.cashPerPoint == null && r.bestPerPoint == null && r.terms == null) return@Column
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = !open }, modifier = Modifier.heightIn(min = 48.dp)) {
      Text(stringResource(if (open) Res.string.lookup_redemption_less else Res.string.lookup_redemption_more))
    }
    if (open) {
      r.cashPerPoint?.let { Text(stringResource(Res.string.lookup_cash_value, formatRate(it)), style = style) }
      r.bestPerPoint?.let {
        Text(stringResource(Res.string.lookup_best_value, formatRate(it), r.bestUse.orEmpty()), style = style)
      }
      r.terms?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
  }
}

@Composable
private fun MilestoneLine(m: MilestoneBoost) {
  val s = MaterialTheme.colorScheme
  val left = formatRupees(m.spendLeft, paise = false)
  val text =
    when {
      m.unlockedByThis -> stringResource(Res.string.lookup_unlocks_now)
      m.ratePercent != null -> stringResource(Res.string.lookup_tier, left, formatRate(m.ratePercent))
      m.kind == MilestoneKind.FEE_WAIVER -> stringResource(Res.string.lookup_fee_waiver, left)
      m.valueRupees != null ->
        stringResource(Res.string.lookup_bonus, left, formatRupees(m.valueRupees, paise = false))
      else -> stringResource(Res.string.lookup_bonus_plain, left)
    }
  val boost = m.boostPercent?.let { stringResource(Res.string.lookup_boost, formatRate(it)) }
  Pill(listOfNotNull(text, boost).joinToString(" · "), s.primaryContainer, s.onPrimaryContainer)
}

@Composable
private fun Pill(text: String, color: Color, content: Color) {
  Surface(color = color, contentColor = content, shape = MaterialTheme.shapes.large) {
    Text(text, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
  }
}

@Composable
private fun Note(title: String, detail: String, color: Color, content: Color) {
  Surface(color = color, contentColor = content, shape = MaterialTheme.shapes.medium) {
    Column(Modifier.fillMaxWidth().padding(12.dp)) {
      Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
      Text(detail, style = MaterialTheme.typography.bodySmall)
    }
  }
}
