package io.github.raghavsatyadev.cashbackpicker.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_entry_body
import io.github.raghavsatyadev.cashbackpicker.resources.whatif_entry_title
import io.github.raghavsatyadev.cashbackpicker.ui.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.energy.fill
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.WHAT_IF_CONTAINER_KEY
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.WHAT_IF_CORNER
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import org.jetbrains.compose.resources.stringResource

/** Insights card that opens the What-if replay. */
@Composable
fun WhatIfEntry(onClick: () -> Unit, modifier: Modifier = Modifier) {
  val haptics = rememberAppHaptics()
  GlassPanel(
    onClick = {
      haptics.tick()
      onClick()
    },
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    modifier =
      modifier.fillMaxWidth().sharedContainer(WHAT_IF_CONTAINER_KEY, corner = WHAT_IF_CORNER),
  ) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        stringResource(Res.string.whatif_entry_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        stringResource(Res.string.whatif_entry_body),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
}
