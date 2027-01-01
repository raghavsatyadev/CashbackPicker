package io.github.raghavsatyadev.cashbackpicker.ui.whatif

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyDivider
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySheet
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.cashbackpicker.data.IndiaTime
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.ic_close_filled
import io.github.raghavsatyadev.cashbackpicker.resources.import_close
import io.github.raghavsatyadev.cashbackpicker.resources.payment_fallback_payee
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_breakdown_already
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_breakdown_on_card
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_breakdown_view_card
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_row_fee
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_row_free
import io.github.raghavsatyadev.cashbackpicker.smart.WhatIfCard
import io.github.raghavsatyadev.cashbackpicker.smart.WhatIfTxn
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/**
 * Full-width glass sheet showing every simulated transaction for one [WhatIfCard]: what it would
 * earn on this card vs what it already earned, ordered by biggest gain first.
 */
@Composable
internal fun WhatIfBreakdownSheet(
  card: WhatIfCard,
  actualTotal: Double,
  onOpenCard: () -> Unit,
  onDismiss: () -> Unit,
) {
  val s = MaterialTheme.colorScheme
  val dark = isDarkEnergy
  val netGain = card.net - actualTotal
  EnergySheet(onDismissRequest = onDismiss, hue = EnergyHue.Gold) {
    Column(
      Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 4.dp, bottom = 18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        CardArt(
          card.name,
          card.issuer,
          card.network,
          card.artColor,
          artAccentColor = card.artAccentColor,
          artMotif = card.artMotif,
          portrait = card.portrait,
          size = CardArtSize.XS,
          cardId = card.cardId,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            card.name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val fee = card.annualFee
          Text(
            if (fee == null || fee <= 0.0) stringResource(Res.string.whatif_row_free)
            else stringResource(Res.string.whatif_row_fee, formatRupees(card.feeForPeriod), formatRupees(fee, paise = false)),
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = s.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        EnergyIconButton(onClick = onDismiss, size = 38.dp) {
          Icon(
            painterResource(Res.drawable.ic_close_filled),
            contentDescription = stringResource(Res.string.import_close),
            modifier = Modifier.size(18.dp),
          )
        }
      }

      Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        BreakdownStat(
          label = stringResource(Res.string.whatif_breakdown_on_card),
          value = formatRupees(card.wouldEarn),
          sub = "Net ${formatRupees(card.net)}",
          accent = EnergyHue.Gold,
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        BreakdownStat(
          label = stringResource(Res.string.whatif_breakdown_already),
          value = formatRupees(actualTotal),
          sub =
            if (netGain >= 0.005) "+${formatRupees(netGain)} net"
            else if (netGain <= -0.005) "−${formatRupees(abs(netGain))} net"
            else "Same net",
          accent = if (netGain >= 0.005) EnergyHue.Emerald else null,
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
      }

      EnergyDivider(Modifier.padding(horizontal = 16.dp))

      LazyColumn(
        Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 380.dp),
      ) {
        items(card.transactions, key = { it.paymentId }) { txn ->
          WhatIfTxnRow(txn, dark)
        }
      }

      EnergyDivider(Modifier.padding(horizontal = 16.dp))

      EnergyButton(
        onClick = onOpenCard,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      ) {
        Text(stringResource(Res.string.whatif_breakdown_view_card))
      }
    }
  }
}

@Composable
private fun BreakdownStat(
  label: String,
  value: String,
  sub: String,
  accent: EnergyHue?,
  modifier: Modifier = Modifier,
) {
  val s = MaterialTheme.colorScheme
  val dark = isDarkEnergy
  GlassPanel(
    shape = MaterialTheme.shapes.large,
    color = s.surfaceContainer,
    modifier = modifier,
  ) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(label, style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant)
      Text(
        value,
        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
        fontWeight = FontWeight.SemiBold,
        color = accent?.let { if (dark) it.core else it.ink } ?: s.onSurface,
        maxLines = 1,
      )
      Text(
        sub,
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
        color = s.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun WhatIfTxnRow(txn: WhatIfTxn, dark: Boolean) {
  val s = MaterialTheme.colorScheme
  val payee = txn.payee.ifBlank { stringResource(Res.string.payment_fallback_payee) }
  val meta =
    listOfNotNull(
        IndiaTime.dayLabel(txn.atEpochMs),
        formatRupees(txn.amount),
        txn.actualCardName,
      )
      .joinToString(" · ")
  Row(
    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        payee,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        meta,
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
        color = s.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          formatRupees(txn.wouldEarn),
          style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.SemiBold,
          color = if (txn.wouldEarn > 0.0) (if (dark) EnergyHue.Gold.core else EnergyHue.Gold.ink) else s.onSurfaceVariant,
        )
        if (abs(txn.delta) >= 0.01) {
          val positive = txn.delta > 0.0
          val hue = if (positive) EnergyHue.Emerald else EnergyHue.Coral
          val deltaText = (if (positive) "+" else "−") + formatRupees(abs(txn.delta))
          Box(
            Modifier.clip(CircleShape)
              .background(hue.core.copy(alpha = if (dark) 0.18f else 0.14f))
              .border(1.dp, hue.core.copy(alpha = 0.4f), CircleShape)
          ) {
            Text(
              deltaText,
              style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
              fontWeight = FontWeight.SemiBold,
              color = if (dark) hue.darkInk else hue.ink,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
        }
      }
      Text(
        "${stringResource(Res.string.whatif_breakdown_already)}: ${formatRupees(txn.actualEarned)}",
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
        color = s.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}
