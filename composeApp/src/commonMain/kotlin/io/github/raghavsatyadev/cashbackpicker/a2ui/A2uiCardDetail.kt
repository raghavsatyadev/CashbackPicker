package io.github.raghavsatyadev.cashbackpicker.a2ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost

/**
 * Deterministic Compose renderer for a validated [A2uiCardDetailTemplate]. Renders only whitelisted
 * static sections (rate callouts, cap summaries, tier tables, excluded MCC chips, T&C metadata).
 */
@Composable
fun A2uiCardDetailContent(
  template: A2uiCardDetailTemplate,
  modifier: Modifier = Modifier,
) {
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    template.sections.forEach { section ->
      when (section) {
        is A2uiDetailSection.RateCallout -> A2uiRateCalloutCard(section)
        is A2uiDetailSection.CapProgress -> A2uiCapProgressCard(section)
        is A2uiDetailSection.TierTable -> A2uiTierTableCard(section)
        is A2uiDetailSection.ExcludedMccChips -> A2uiExcludedChipsCard(section)
        is A2uiDetailSection.TermsMetadata -> A2uiTermsMetadataCard(section)
      }
    }
  }
}

@Composable
private fun A2uiRateCalloutCard(section: A2uiDetailSection.RateCallout) {
  val s = MaterialTheme.colorScheme
  val (container, accent) =
    when (section.tone) {
      A2uiTone.PRIMARY -> s.primaryContainer to s.onPrimaryContainer
      A2uiTone.SECONDARY -> s.secondaryContainer to s.onSecondaryContainer
      A2uiTone.TERTIARY -> s.tertiaryContainer to s.onTertiaryContainer
      A2uiTone.NEUTRAL -> s.surfaceContainerLow to s.onSurface
    }
  Surface(shape = MaterialTheme.shapes.extraLarge, color = container, modifier = Modifier.fillMaxWidth()) {
    Row(
      Modifier.padding(16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(section.title, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.SemiBold)
        section.subtitle?.let {
          Text(it, style = MaterialTheme.typography.bodySmall, color = accent.copy(alpha = 0.84f))
        }
      }
      Text(
        section.rateText,
        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
        color = accent,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun A2uiCapProgressCard(section: A2uiDetailSection.CapProgress) {
  val s = MaterialTheme.colorScheme
  Surface(shape = MaterialTheme.shapes.extraLarge, color = s.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
          section.capLabel,
          style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.SemiBold,
          color = s.primary,
        )
        Text(section.periodLabel, style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
      }
      section.sharedHint?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
      }
    }
  }
}

@Composable
private fun A2uiTierTableCard(section: A2uiDetailSection.TierTable) {
  val s = MaterialTheme.colorScheme
  Surface(shape = MaterialTheme.shapes.extraLarge, color = s.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      section.rows.forEachIndexed { idx, row ->
        if (idx > 0) HorizontalDivider(color = s.outlineVariant.copy(alpha = 0.5f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(row.thresholdLabel, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
          Text(
            row.rateLabel,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = s.tertiary,
          )
        }
      }
      section.retroactiveNote?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun A2uiExcludedChipsCard(section: A2uiDetailSection.ExcludedMccChips) {
  val s = MaterialTheme.colorScheme
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      section.categories.forEach { label ->
        Surface(shape = MaterialTheme.shapes.small, color = s.surfaceContainerHigh) {
          Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = s.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
      }
      if (section.mccCount > 0) {
        Surface(shape = MaterialTheme.shapes.small, color = s.surfaceContainerHigh) {
          Text(
            "${section.mccCount} excluded MCCs",
            style = MaterialTheme.typography.labelLarge,
            color = s.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun A2uiTermsMetadataCard(section: A2uiDetailSection.TermsMetadata) {
  val s = MaterialTheme.colorScheme
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Surface(
        shape = MaterialTheme.shapes.small,
        color = if (section.verified) s.primaryContainer else s.tertiaryContainer,
      ) {
        Text(
          if (section.verified) "Verified T&C" else "Unverified",
          style = MaterialTheme.typography.labelMedium,
          color = if (section.verified) s.onPrimaryContainer else s.onTertiaryContainer,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
      section.checkedOn?.let { date ->
        Surface(shape = MaterialTheme.shapes.small, color = s.surfaceContainerHighest) {
          Text(
            "Checked $date",
            style = MaterialTheme.typography.labelMedium,
            color = s.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }
      section.sourceHost?.let { host ->
        Surface(shape = MaterialTheme.shapes.small, color = s.surfaceContainerHighest) {
          Text(
            host,
            style = MaterialTheme.typography.labelMedium,
            color = s.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }
    }
    section.disclaimer?.let {
      Text(it, style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant)
    }
  }
}

private val sampleA2uiDetail =
  A2uiCardDetailTemplate(
    sections =
      listOf(
        A2uiDetailSection.RateCallout(
          title = "Scan & Pay UPI via Tata Neu",
          rateText = "1.5%",
          subtitle = "NeuCoins credited on eligible merchant UPI spends",
          tone = A2uiTone.TERTIARY,
        ),
        A2uiDetailSection.CapProgress(
          title = "Monthly UPI Cap",
          capLabel = "₹500 / month",
          periodLabel = "Calendar month",
          sharedHint = "Shared across Tata Neu UPI rules",
        ),
        A2uiDetailSection.TierTable(
          title = "Annual Spend Tiers",
          rows =
            listOf(
              A2uiTierRow("Up to ₹50,000", "2%"),
              A2uiTierRow("₹50,000+", "3%"),
              A2uiTierRow("₹1,50,000+", "5%"),
            ),
          retroactiveNote = "Higher tier tops up prior eligible spends for the year.",
        ),
        A2uiDetailSection.ExcludedMccChips(
          title = "Excluded Categories",
          categories = listOf("Fuel", "Rent", "Wallet load"),
          mccCount = 14,
        ),
        A2uiDetailSection.TermsMetadata(
          sourceHost = "hdfcbank.com",
          checkedOn = "2026-12-05",
          verified = true,
          disclaimer = "Signed server layout; verify issuer MITC before large spends.",
        ),
      )
  )

@Preview(showBackground = true)
@Composable
private fun A2uiCardDetailLightPreview() {
  PreviewHost(dark = false) {
    Column(Modifier.padding(16.dp)) { A2uiCardDetailContent(sampleA2uiDetail) }
  }
}

@Preview(showBackground = true)
@Composable
private fun A2uiCardDetailDarkPreview() {
  PreviewHost(dark = true) {
    Column(Modifier.padding(16.dp)) { A2uiCardDetailContent(sampleA2uiDetail) }
  }
}
