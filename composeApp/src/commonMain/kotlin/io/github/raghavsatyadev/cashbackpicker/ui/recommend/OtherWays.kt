package io.github.raghavsatyadev.cashbackpicker.ui.recommend

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.theme.ui.filterChipEdge
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_open_in_new
import io.github.raghavsatyadev.cashbackpicker.resources.option_chip_card
import io.github.raghavsatyadev.cashbackpicker.resources.option_chip_card_app
import io.github.raghavsatyadev.cashbackpicker.resources.option_chip_card_online
import io.github.raghavsatyadev.cashbackpicker.resources.option_chip_card_pos
import io.github.raghavsatyadev.cashbackpicker.resources.option_chip_not_installed
import io.github.raghavsatyadev.cashbackpicker.resources.option_note_less
import io.github.raghavsatyadev.cashbackpicker.resources.option_note_more
import io.github.raghavsatyadev.cashbackpicker.resources.option_rate
import io.github.raghavsatyadev.cashbackpicker.resources.option_source
import io.github.raghavsatyadev.cashbackpicker.resources.other_bank_account
import io.github.raghavsatyadev.cashbackpicker.resources.other_missing_body
import io.github.raghavsatyadev.cashbackpicker.resources.other_missing_title
import io.github.raghavsatyadev.cashbackpicker.rules.OptionWarning
import io.github.raghavsatyadev.cashbackpicker.rules.PayApp
import io.github.raghavsatyadev.cashbackpicker.rules.PayMode
import io.github.raghavsatyadev.cashbackpicker.rules.PayOption
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.MilestoneLine
import io.github.raghavsatyadev.cashbackpicker.ui.components.WarningChips
import io.github.raghavsatyadev.cashbackpicker.ui.components.appLabel
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import io.github.raghavsatyadev.cashbackpicker.ui.components.headline
import io.github.raghavsatyadev.cashbackpicker.ui.components.opensCard
import io.github.raghavsatyadev.cashbackpicker.ui.components.rememberRupeeSpeech
import io.github.raghavsatyadev.cashbackpicker.ui.components.sharedArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.spokenAs
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val BANK_GROUP = "bank-account"

/** The "Other ways" options for one card (or the bank account), one row per card. */
data class CardGroup(val key: String, val options: List<PayOption>) {
  val first: PayOption
    get() = options.first()
}

/** Groups options by card, keeping the order the options arrive in. */
fun cardGroups(options: List<PayOption>): List<CardGroup> =
  options.groupBy { it.cardId ?: BANK_GROUP }.map { (key, group) -> CardGroup(key, group) }

/**
 * One card with every UPI app it pays through as small chips. Tapping a chip opens that app exactly
 * as the best pick's Pay button does.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardGroupCard(
  group: CardGroup,
  onPay: (PayOption) -> Unit,
  onSource: (String) -> Unit,
  modifier: Modifier = Modifier,
  onCard: ((String) -> Unit)? = null,
  shareCardBounds: Boolean = false,
  meter: (@Composable () -> Unit)? = null,
) {
  val s = MaterialTheme.colorScheme
  val first = group.first
  val sharedId = first.cardId.takeIf { shareCardBounds }
  val shape = MaterialTheme.shapes.large
  // Warnings that name one app (not installed) stay on its chip; the rest describe the card.
  val cardWarnings =
    group.options
      .flatMap { it.warnings }
      .filter { it != OptionWarning.NOT_INSTALLED }
      .distinct()
      .toPersistentList()
  GlassPanel(
    modifier =
      modifier
        .fillMaxWidth()
        .then(
          if (sharedId != null) Modifier.sharedContainer(cardContainerKey(sharedId)) else Modifier
        )
        .opensCard(first.cardId, onCard, shape),
    shape = shape,
    color = s.surfaceContainerLow,
    contentColor = s.onSurface,
  ) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      val cardName = first.cardName
      val bankLabel = stringResource(Res.string.other_bank_account)
      Row(verticalAlignment = Alignment.CenterVertically) {
        // Every row leads with artwork: the card's own, a drawn face when the issuer is unknown, or
        // a plain bank-account face, so no row opens on a blank tile.
        CardArt(
          name = cardName ?: bankLabel,
          issuer = first.cardIssuer ?: first.appName ?: "UPI",
          network = first.cardNetwork ?: if (cardName == null) "UPI" else "RuPay",
          artColor = first.cardArtColor,
          artAccentColor = first.cardArtAccentColor,
          artMotif = first.cardArtMotif,
          portrait = first.cardPortrait,
          kind = if (cardName == null) io.github.raghavsatyadev.cashbackpicker.rules.CardKind.BANK_ACCOUNT else first.cardKind,
          size = CardArtSize.S,
          cardId = first.cardId.takeIf { cardName != null },
          modifier = sharedArt(sharedId, CardArtSize.S, first.cardPortrait),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
          Text(
            cardName ?: bankLabel,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          first.note?.let { NoteText(it) }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
          Text(
            first.headline(),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.spokenAs(rememberRupeeSpeech().speakIn(first.headline())),
          )
          if (first.rewardRupees != null) {
            Text(
              stringResource(Res.string.option_rate, formatRate(first.ratePercent)),
              style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
              color = s.onSurfaceVariant,
            )
          }
        }
        first.sourceUrl?.let { url ->
          val sourceLabel = stringResource(Res.string.option_source)
          IconTooltip(sourceLabel) {
            IconButton(onClick = { onSource(url) }) {
              Icon(painterResource(Res.drawable.ic_open_in_new), sourceLabel)
            }
          }
        }
      }
      if (cardWarnings.isNotEmpty()) WarningChips(cardWarnings)
      MilestoneLine(first.next, first.milestoneBonus)
      meter?.invoke()
      FlowRow(
        // Chips already keep a 48dp touch height, so wrapped lines need no extra gap.
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        for (option in group.options) {
          FilterChip(
            selected = false,
            onClick = { onPay(option) },
            label = {
              // The big amount is the first app's; an app that earns something else says so itself.
              val earns = option.headline().takeIf { it != first.headline() }
              Text(listOfNotNull(option.chipLabel(), earns).joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            border = filterChipEdge(selected = false),
          )
        }
      }
    }
  }
}

/** A card's small print: two lines, with the rest one tap away. */
@Composable
private fun NoteText(note: String) {
  var expanded by rememberSaveable(note) { mutableStateOf(false) }
  var long by remember(note) { mutableStateOf(false) }
  val toggle = stringResource(if (expanded) Res.string.option_note_less else Res.string.option_note_more)
  Column(
    Modifier.fillMaxWidth()
      .clip(MaterialTheme.shapes.small)
      .clickable(enabled = long, onClickLabel = toggle) { expanded = !expanded }
      .animateContentSize()
  ) {
    Text(
      note,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = if (expanded) Int.MAX_VALUE else 1,
      overflow = TextOverflow.Ellipsis,
      onTextLayout = { if (!expanded) long = it.hasVisualOverflow },
    )
    if (long) {
      Text(
        toggle,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 2.dp),
      )
    }
  }
}

/** Ways through apps this phone doesn't have: always last, however much they earn. */
internal fun LazyListScope.missingWays(
  options: List<PayOption>,
  onGet: (PayOption) -> Unit,
  onSource: (String) -> Unit,
) {
  if (options.isEmpty()) return
  item(key = "missing-header") {
    Column(Modifier.animateItem().padding(top = 8.dp, start = 4.dp)) {
      Text(
        stringResource(Res.string.other_missing_title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        stringResource(Res.string.other_missing_body),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
  items(cardGroups(options), key = { "missing-${it.key}" }) { group ->
    CardGroupCard(group, onPay = onGet, onSource = onSource, modifier = Modifier.animateItem())
  }
}

/** The app's store page, or a store search when its package isn't known. */
internal fun storeUrl(app: PayApp?, name: String?): String {
  val pkg = app?.packages?.firstOrNull()
  if (pkg != null) return "https://play.google.com/store/apps/details?id=$pkg"
  return "https://play.google.com/store/search?c=apps&q=" + name.orEmpty().trim().replace(Regex("[^\\p{L}\\p{N}.]+"), "+")
}

@Composable
private fun PayOption.chipLabel(): String =
  when {
    mode == PayMode.CARD_POS && appName == null -> stringResource(Res.string.option_chip_card_pos)
    mode == PayMode.CARD_ONLINE && appName == null -> stringResource(Res.string.option_chip_card_online)
    mode == PayMode.CARD && appName == null -> stringResource(Res.string.option_chip_card)
    OptionWarning.NOT_INSTALLED in warnings ->
      stringResource(Res.string.option_chip_not_installed, appLabel())
    mode.isCard && appName != null ->
      stringResource(Res.string.option_chip_card_app, appName)
    else -> appLabel()
  }

@Preview(showBackground = true)
@Composable
private fun CardGroupCardLightPreview() {
  PreviewHost {
    OtherWaysPreviewList()
  }
}

@Preview(showBackground = true)
@Composable
private fun CardGroupCardDarkPreview() {
  PreviewHost(dark = true) {
    OtherWaysPreviewList()
  }
}

@Composable
private fun OtherWaysPreviewList() {
  Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    for (group in cardGroups(sampleOtherWays())) {
      CardGroupCard(group, onPay = {}, onSource = {})
    }
  }
}

/** Preview and screenshot fixture: one card through an app the phone doesn't have. */
internal fun sampleMissingWays(): ImmutableList<PayOption> =
  persistentListOf(
    PreviewFixtures.sampleRecommendation.options[1].copy(
      key = "missing",
      appName = "super.money",
      appPackage = null,
      warnings = persistentListOf(OptionWarning.NOT_INSTALLED),
      note =
        "The 3% is capped each statement cycle at the cashback this card earned on other spends, " +
          "but never below ₹100. With no other spends that is ₹100 a cycle.",
    ),
    PreviewFixtures.sampleRecommendation.options[1].copy(
      key = "missing-2",
      appName = "Google Pay",
      appPackage = null,
      rewardRupees = 2.5,
      ratePercent = 0.5,
      warnings = persistentListOf(OptionWarning.NOT_INSTALLED),
    ),
  )

/**
 * Preview and screenshot fixture: two cards, each paid through several apps (one not
 * installed).
 */
fun sampleOtherWays(): List<PayOption> {
  val kiwi = PreviewFixtures.sampleRecommendation.options[0]
  val neu = PreviewFixtures.sampleRecommendation.options[1]
  fun PayOption.via(app: String, mode: PayMode, vararg warnings: OptionWarning) =
    copy(
      key = "$key:$app",
      appName = app,
      appPackage = null,
      mode = mode,
      warnings = warnings.toList().toPersistentList(),
    )
  return listOf(
    kiwi.via("Google Pay", PayMode.HANDOFF, OptionWarning.NOT_INSTALLED),
    kiwi.via("PhonePe", PayMode.HANDOFF),
    kiwi.via("Paytm", PayMode.SCAN),
    neu.via("Google Pay", PayMode.HANDOFF),
    neu.via(
      "Amazon Pay",
      PayMode.HANDOFF,
      OptionWarning.NOT_INSTALLED,
      OptionWarning.SMALL_SHOP_LIMIT,
    ),
  )
}
