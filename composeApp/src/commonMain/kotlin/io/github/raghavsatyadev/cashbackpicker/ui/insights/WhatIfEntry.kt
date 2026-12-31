package io.github.raghavsatyadev.cashbackpicker.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.HalftoneSparkleSurface
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_entry_body
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_entry_title
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.WHAT_IF_CONTAINER_KEY
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.WHAT_IF_CORNER
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import org.jetbrains.compose.resources.stringResource

/** Insights card that opens the What-if replay, lit by the Borealis halftone diamond-sparkle matrix. */
@Composable
fun WhatIfEntry(onClick: () -> Unit, modifier: Modifier = Modifier) {
  val haptics = rememberAppHaptics()
  val dark = isDarkEnergy
  val shape = MaterialTheme.shapes.extraLarge
  GlassPanel(
    onClick = {
      haptics.tick()
      onClick()
    },
    shape = shape,
    hue = EnergyHue.Cobalt,
    glow = { 0.55f },
    modifier =
      modifier.fillMaxWidth().sharedContainer(WHAT_IF_CONTAINER_KEY, corner = WHAT_IF_CORNER),
  ) {
    Box(Modifier.fillMaxWidth()) {
      HalftoneSparkleSurface(
        modifier =
          Modifier.matchParentSize().graphicsLayer {
            alpha = if (dark) 0.42f else 0.30f
          },
        shape = shape,
      )
      Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          stringResource(Res.string.whatif_entry_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          stringResource(Res.string.whatif_entry_body),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
