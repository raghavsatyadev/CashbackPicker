package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.resources.detail_open
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.appkit.components.IconTooltip
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_info_outline
import io.github.raghavsatyadev.cashbackpicker.resources.ic_open_in_new
import io.github.raghavsatyadev.cashbackpicker.resources.ic_star_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_warning_amber_filled
import io.github.raghavsatyadev.cashbackpicker.resources.option_any_app
import io.github.raghavsatyadev.cashbackpicker.resources.option_bank_via
import io.github.raghavsatyadev.cashbackpicker.resources.option_best
import io.github.raghavsatyadev.cashbackpicker.resources.option_card_via
import io.github.raghavsatyadev.cashbackpicker.resources.option_info
import io.github.raghavsatyadev.cashbackpicker.resources.option_mode_card
import io.github.raghavsatyadev.cashbackpicker.resources.option_mode_card_app
import io.github.raghavsatyadev.cashbackpicker.resources.option_mode_card_online
import io.github.raghavsatyadev.cashbackpicker.resources.option_mode_card_pos
import io.github.raghavsatyadev.cashbackpicker.resources.option_mode_handoff
import io.github.raghavsatyadev.cashbackpicker.resources.option_mode_photo
import io.github.raghavsatyadev.cashbackpicker.resources.option_mode_photo_bank
import io.github.raghavsatyadev.cashbackpicker.resources.option_mode_scan
import io.github.raghavsatyadev.cashbackpicker.resources.option_mode_scan_bank
import io.github.raghavsatyadev.cashbackpicker.resources.option_pay_card
import io.github.raghavsatyadev.cashbackpicker.resources.option_pay_in
import io.github.raghavsatyadev.cashbackpicker.resources.option_pay_photo
import io.github.raghavsatyadev.cashbackpicker.resources.option_pay_scan
import io.github.raghavsatyadev.cashbackpicker.resources.option_rate
import io.github.raghavsatyadev.cashbackpicker.resources.option_source
import io.github.raghavsatyadev.cashbackpicker.rules.Funding
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import io.github.raghavsatyadev.appkit.theme.ui.controlBorder
import io.github.raghavsatyadev.appkit.theme.ui.mutedOn
import androidx.compose.foundation.shape.RoundedCornerShape

/** The app's display name, or "any UPI app" for the system chooser. */
@Composable fun PayOption.appLabel(): String = appName ?: stringResource(Res.string.option_any_app)

@Composable
private fun PayOption.title(): String =
  when {
    mode.isCard && appName == null -> cardName.orEmpty()
    cardName != null -> stringResource(Res.string.option_card_via, cardName, appLabel())
    else -> stringResource(Res.string.option_bank_via, appLabel())
  }

@Composable
private fun PayOption.modeLine(reusePhoto: Boolean): String =
  when (mode) {
    PayMode.HANDOFF -> stringResource(Res.string.option_mode_handoff, appLabel())
    PayMode.SCAN ->
      stringResource(
        when {
          reusePhoto && cardName != null -> Res.string.option_mode_photo
          reusePhoto -> Res.string.option_mode_photo_bank
          cardName != null -> Res.string.option_mode_scan
          else -> Res.string.option_mode_scan_bank
        },
        appLabel(),
      )
    PayMode.CARD_POS ->
      if (appName != null) stringResource(Res.string.option_mode_card_app, appName)
      else stringResource(Res.string.option_mode_card_pos)
    PayMode.CARD_ONLINE ->
      if (appName != null) stringResource(Res.string.option_mode_card_app, appName)
      else stringResource(Res.string.option_mode_card_online)
    PayMode.CARD ->
      if (appName != null) stringResource(Res.string.option_mode_card_app, appName)
      else stringResource(Res.string.option_mode_card)
  }

/** What the pay button does: opens the app to scan the same code there, or hands it a link. */
@Composable
fun payLabel(app: String, mode: PayMode, reusePhoto: Boolean): String =
  stringResource(
    when {
      mode != PayMode.SCAN -> Res.string.option_pay_in
      reusePhoto -> Res.string.option_pay_photo
      else -> Res.string.option_pay_scan
    },
    app,
  )

/** The reward as the headline figure: rupees when the amount is known, the rate otherwise. */
@Composable
internal fun PayOption.headline(): String =
  (if (approx) "≈ " else "") +
    (rewardRupees?.let(::formatRupees)
      ?: stringResource(Res.string.option_rate, formatRate(ratePercent)))

/**
 * One way to pay. The top pick ([hero]) is a large primary-container card with its full card name,
 * the reward and a full-width pay button; the rest are compact tonal rows.
 */
@Composable
fun OptionCard(
  option: PayOption,
  hero: Boolean,
  onPay: () -> Unit,
  onSource: (String) -> Unit,
  modifier: Modifier = Modifier,
  /** Opens the card's details; the header is not tappable when null. */
  onCard: ((String) -> Unit)? = null,
  /** True on the one pick per screen whose card morphs into its details. */
  shareCardBounds: Boolean = false,
  /** The card's limit and earnings, above the pay button. */
  meter: (@Composable () -> Unit)? = null,
  /** True when the photo the QR came from can be picked again in the app. */
  reusePhoto: Boolean = false,
) {
  val s = MaterialTheme.colorScheme
  val sharedId = option.cardId.takeIf { shareCardBounds }
  // Concentric: card art (8dp) at the top, the pay button at the bottom (hero 56dp set 20dp in;
  // compact 40dp, 20dp in counting its touch-target slack).
  val shape =
    if (hero) RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 48.dp, bottomEnd = 48.dp)
    else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 40.dp, bottomEnd = 40.dp)
  Card(
    modifier =
      modifier
        .fillMaxWidth()
        .then(
          if (sharedId != null) {
            Modifier.sharedContainer(cardContainerKey(sharedId), corner = if (hero) 28.dp else 24.dp)
          } else {
            Modifier
          }
        )
        .opensCard(option.cardId, onCard, shape),
    shape = shape,
    colors =
      CardDefaults.cardColors(
        containerColor = if (hero) s.primaryContainer else s.surfaceContainer,
        contentColor = if (hero) s.onPrimaryContainer else s.onSurface,
      ),
  ) {
    Column(
      modifier = Modifier.padding(if (hero) 20.dp else 16.dp),
      verticalArrangement = Arrangement.spacedBy(if (hero) 10.dp else 6.dp),
    ) {
      if (hero) {
        BestPickLabel()
        HeroHeader(option, sharedId, reusePhoto)
      } else {
        CompactHeader(option, sharedId, reusePhoto)
        option.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
      }
      if (option.warnings.isNotEmpty()) WarningChips(option.warnings)
      MilestoneLine(option.next, option.milestoneBonus)
      meter?.invoke()
      Row(verticalAlignment = Alignment.CenterVertically) {
        val label =
          if (option.mode.isCard && option.appName == null) {
            stringResource(Res.string.option_pay_card)
          } else {
            payLabel(option.appLabel(), option.mode, reusePhoto)
          }
        if (hero) {
          Button(
            onClick = onPay,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.weight(1f).heightIn(min = ButtonDefaults.MediumContainerHeight),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
          ) {
            Text(
              label,
              style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
              textAlign = TextAlign.Center,
            )
          }
        } else {
          FilledTonalButton(
            onClick = onPay,
            border = controlBorder(),
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.weight(1f),
          ) {
            Text(label)
          }
        }
        option.sourceUrl?.let { SourceButton(it, onSource) }
      }
    }
  }
}

/** Makes a whole pick open its card; its own buttons and chips keep their clicks. */
@Composable
internal fun Modifier.opensCard(cardId: String?, onCard: ((String) -> Unit)?, shape: Shape): Modifier {
  if (cardId == null || onCard == null) return this
  val haptics = rememberAppHaptics()
  return clip(shape)
    .clickable(onClickLabel = stringResource(Res.string.detail_open), role = Role.Button) {
      haptics.tick()
      onCard(cardId)
    }
}

/** The art's half of the card morph; nothing unless this pick shares its card's bounds. */
@Composable
internal fun sharedArt(sharedId: String?, size: CardArtSize, portrait: Boolean): Modifier =
  if (sharedId == null) Modifier
  else Modifier.sharedCardArt(sharedId, corner = size.effectiveCorner(portrait))

/** Compact row: card art, the title and mode on the left, the reward on the right. */
@Composable
private fun CompactHeader(option: PayOption, sharedId: String?, reusePhoto: Boolean) {
  val s = MaterialTheme.colorScheme
  Row(verticalAlignment = Alignment.CenterVertically) {
    if (option.cardName != null && option.cardIssuer != null) {
      CardArt(
        option.cardName,
        option.cardIssuer,
        option.cardNetwork ?: "RuPay",
        option.cardArtColor,
        artAccentColor = option.cardArtAccentColor,
        artMotif = option.cardArtMotif,
        portrait = option.cardPortrait,
        kind = option.cardKind,
        size = CardArtSize.S,
        cardId = option.cardId,
        modifier = sharedArt(sharedId, CardArtSize.S, option.cardPortrait),
      )
      Spacer(Modifier.width(12.dp))
    }
    Column(Modifier.weight(1f)) {
      Text(
        option.title(),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        option.modeLine(reusePhoto),
        style = MaterialTheme.typography.bodyMedium,
        color = s.onSurfaceVariant,
      )
    }
    Spacer(Modifier.width(12.dp))
    Column(horizontalAlignment = Alignment.End) {
      Text(
        option.headline(),
        Modifier.spokenAs(rememberRupeeSpeech().speakIn(option.headline())),
        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Bold,
        color = s.onSurface,
      )
      if (option.rewardRupees != null) {
        Text(
          stringResource(Res.string.option_rate, formatRate(option.ratePercent)),
          style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        )
      }
    }
  }
}

/**
 * The best pick's header: the card art beside the card name (up to two lines, then an ellipsis so a
 * long variant name never pushes the reward off screen), then the reward. The caveat behind the
 * info icon expands in place.
 */
@Composable
private fun HeroHeader(option: PayOption, sharedId: String?, reusePhoto: Boolean) {
  val s = MaterialTheme.colorScheme
  var caveatOpen by rememberSaveable(option.key) { mutableStateOf(false) }
  Row(verticalAlignment = Alignment.Top) {
    if (option.cardName != null && option.cardIssuer != null) {
      CardArt(
        option.cardName,
        option.cardIssuer,
        option.cardNetwork ?: "RuPay",
        option.cardArtColor,
        artAccentColor = option.cardArtAccentColor,
        artMotif = option.cardArtMotif,
        portrait = option.cardPortrait,
        kind = option.cardKind,
        size = CardArtSize.M,
        sheen = true,
        cardId = option.cardId,
        modifier = sharedArt(sharedId, CardArtSize.M, option.cardPortrait),
      )
      Spacer(Modifier.width(14.dp))
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        option.title(),
        style = MaterialTheme.typography.titleMedium.copy(lineHeight = 22.sp),
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        option.modeLine(reusePhoto),
        style = MaterialTheme.typography.bodyMedium,
        color = s.onPrimaryContainer.mutedOn(s.primaryContainer, 0.8f),
      )
    }
  }
  Row(verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
      Text(
        option.headline(),
        Modifier.spokenAs(rememberRupeeSpeech().speakIn(option.headline())),
        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.Bold,
        // onPrimaryContainer: primary-on-primaryContainer misses AA (4.5:1) in some dynamic
        // schemes.
        color = s.onPrimaryContainer,
      )
      if (option.rewardRupees != null) {
        Text(
          stringResource(Res.string.option_rate, formatRate(option.ratePercent)),
          style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        )
      }
    }
    option.note?.let {
      val infoLabel = stringResource(Res.string.option_info)
      IconTooltip(infoLabel) {
        IconButton(onClick = { caveatOpen = !caveatOpen }) {
          Icon(painterResource(Res.drawable.ic_info_outline), infoLabel)
        }
      }
    }
  }
  if (caveatOpen)
    option.note?.let {
      Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.animateContentSize())
    }
}

@Composable
private fun SourceButton(url: String, onSource: (String) -> Unit) {
  val sourceLabel = stringResource(Res.string.option_source)
  IconTooltip(sourceLabel) {
    IconButton(onClick = { onSource(url) }) {
      Icon(painterResource(Res.drawable.ic_open_in_new), sourceLabel)
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun OptionCardLightPreview() {
  PreviewHost {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      val options = PreviewFixtures.sampleRecommendation.options
      OptionCard(options[0], hero = true, onPay = {}, onSource = {})
      OptionCard(options[1], hero = false, onPay = {}, onSource = {})
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun OptionCardDarkPreview() {
  PreviewHost(dark = true) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      val options = PreviewFixtures.sampleRecommendation.options
      OptionCard(options[0], hero = true, onPay = {}, onSource = {})
      OptionCard(options[1], hero = false, onPay = {}, onSource = {})
    }
  }
}

@Composable
private fun BestPickLabel() {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Icon(
      painterResource(Res.drawable.ic_star_filled),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.tertiary,
      modifier = Modifier.size(18.dp),
    )
    Text(
      stringResource(Res.string.option_best),
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
    )
  }
}

/** Small pills for what could stop the reward; serious ones use the error colours. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WarningChips(warnings: ImmutableList<OptionWarning>, modifier: Modifier = Modifier) {
  val s = MaterialTheme.colorScheme
  FlowRow(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    for (w in warnings) {
      Surface(
        shape = MaterialTheme.shapes.small,
        color = if (w.isSerious) s.errorContainer else s.secondaryContainer,
        contentColor = if (w.isSerious) s.onErrorContainer else s.onSecondaryContainer,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (w.isSerious) {
            Icon(painterResource(Res.drawable.ic_warning_amber_filled), null, Modifier.size(14.dp))
          }
          Text(stringResource(w.label()), style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}
