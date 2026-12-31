@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import io.github.raghavsatyadev.cashbackpicker.platform.LocalTrackingAccess
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_allowed_body
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_allowed_title
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_check
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_later
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_open
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_page_body
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_page_title
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_step_1
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_step_2
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_step_3
import io.github.raghavsatyadev.cashbackpicker.resources.restricted_step_4
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.ThemedLottie
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.OnEnergy
import io.github.raghavsatyadev.appkit.energy.fill
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.stringResource

/**
 * Onboarding page shown only when Android's "restricted settings" block probably applies (sideloaded
 * on 13+). Re-checks on every resume: once notification access works it flips to the allowed state.
 */
@Composable
fun RestrictedPage() {
  val access = LocalTrackingAccess.current
  var allowed by remember { mutableStateOf(!access.restrictedLikely()) }
  LifecycleResumeEffect(access) {
    allowed = !access.restrictedLikely()
    onPauseOrDispose {}
  }
  RestrictedPageContent(allowed = allowed, onOpenAppInfo = access::openAppInfo, onCheck = access::openListenerSettings)
}

@Composable
fun RestrictedPageContent(
  allowed: Boolean,
  onOpenAppInfo: () -> Unit,
  onCheck: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = rememberAppHaptics()
  AnimatedContent(allowed, label = "restricted") { ok ->
    Column(
      modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
      ThemedLottie(if (ok) LottieFiles.CELEBRATE else LottieFiles.ONBOARD_SCAN, Modifier.size(200.dp), loop = !ok)
      Text(
        stringResource(if (ok) Res.string.restricted_allowed_title else Res.string.restricted_page_title),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
      )
      Text(
        stringResource(if (ok) Res.string.restricted_allowed_body else Res.string.restricted_page_body),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (!ok) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          listOf(Res.string.restricted_step_1, Res.string.restricted_step_2, Res.string.restricted_step_3, Res.string.restricted_step_4)
            .forEachIndexed { i, step -> Step(i + 1, stringResource(step)) }
        }
        // In step order: App info has no ⋮ menu until Android has blocked the switch once.
        EnergyButton(
          onClick = {
            haptics.tick()
            onCheck()
          },
        ) {
          Text(stringResource(Res.string.restricted_check))
        }
        EnergyGhostButton(onClick = onOpenAppInfo) { Text(stringResource(Res.string.restricted_open)) }
        Text(
          stringResource(Res.string.restricted_later),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun Step(n: Int, text: String) {
  Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier.size(32.dp).clip(CircleShape).background(Brush.linearGradient(EnergyHue.Emerald.fill())),
      contentAlignment = Alignment.Center,
    ) {
      Text(n.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = OnEnergy)
    }
    Text(text, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
  }
}

@Preview(showBackground = true)
@Composable
private fun RestrictedPageBlockedLightPreview() {
  PreviewHost(dark = false) { RestrictedPageContent(allowed = false, onOpenAppInfo = {}, onCheck = {}) }
}

@Preview(showBackground = true)
@Composable
private fun RestrictedPageBlockedDarkPreview() {
  PreviewHost(dark = true) { RestrictedPageContent(allowed = false, onOpenAppInfo = {}, onCheck = {}) }
}

@Preview(showBackground = true)
@Composable
private fun RestrictedPageAllowedPreview() {
  PreviewHost(dark = false) { RestrictedPageContent(allowed = true, onOpenAppInfo = {}, onCheck = {}) }
}
