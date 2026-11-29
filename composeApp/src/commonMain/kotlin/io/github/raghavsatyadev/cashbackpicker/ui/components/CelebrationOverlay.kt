package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.alexzhirkevich.compottie.dynamic.rememberLottieDynamicProperties
import io.github.alexzhirkevich.compottie.rememberLottieAnimatable
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.celebrate_earned
import io.github.raghavsatyadev.cashbackpicker.resources.celebrate_logged
import io.github.raghavsatyadev.cashbackpicker.resources.celebrate_title
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.animateCountUp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val CONFETTI_LAYERS = 12
private const val COIN_LAYERS = 4
private const val AUTO_DISMISS_MS = 4_000L

/**
 * Shown only after a payment is confirmed (UPI `SUCCESS` or the user's "I paid"). A badge lands
 * with a check mark, confetti and coins burst, the reward counts up and the phone gives a Confirm
 * tick. Tap anywhere or wait to close. With animations off: the finished frame and final figure.
 */
@Composable
fun CelebrationOverlay(earned: Double, via: String, onDismiss: () -> Unit) {
  val enabled = LocalAnimationsEnabled.current
  val haptics = LocalHapticFeedback.current
  val dismiss by rememberUpdatedState(onDismiss)
  val composition = rememberBundledLottie(LottieFiles.CELEBRATE)
  val lottie = rememberLottieAnimatable()
  val scrim = remember { Animatable(if (enabled) 0f else 1f) }
  val effects = AppMotion.effects<Float>()

  LaunchedEffect(Unit) {
    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    launch { scrim.animateTo(1f, effects) }
    delay(AUTO_DISMISS_MS)
    dismiss()
  }
  LaunchedEffect(composition, enabled) {
    val c = composition ?: return@LaunchedEffect
    if (enabled) lottie.animate(c, iterations = 1) else lottie.snapTo(c, progress = 1f)
  }

  val s = MaterialTheme.colorScheme
  val confetti = confettiColors()
  val props =
    rememberLottieDynamicProperties(s, confetti) {
      shapeLayer("badge") { fill("circle", "fill") { color { s.primary } } }
      shapeLayer("check") { stroke("mark", "stroke") { color { s.onPrimary } } }
      shapeLayer("ring") { stroke("ring", "stroke") { color { s.primary } } }
      repeat(COIN_LAYERS) { i ->
        shapeLayer("coin_$i") {
          fill("piece", "fill") { color { s.tertiary } }
          stroke("rim", "stroke") { color { s.onTertiaryContainer } }
        }
      }
      repeat(CONFETTI_LAYERS) { i ->
        shapeLayer("confetti_$i") {
          fill("piece", "fill") { color { confetti[i % confetti.size] } }
        }
      }
    }
  val painter =
    rememberLottiePainter(
      composition = composition,
      progress = { lottie.progress },
      dynamicProperties = props,
    )
  // Starts counting once the badge has landed (about a third of the way in).
  val counted by animateCountUp(earned, start = composition != null)

  Box(
    modifier =
      Modifier.fillMaxSize()
        .graphicsLayer { alpha = scrim.value }
        .background(s.scrim.copy(alpha = 0.55f))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
          dismiss()
        },
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.padding(24.dp)
          .background(s.surfaceContainerHigh, MaterialTheme.shapes.extraLarge)
          .padding(horizontal = 28.dp, vertical = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Image(painter = painter, contentDescription = null, modifier = Modifier.size(220.dp))
      Text(
        stringResource(Res.string.celebrate_title),
        style = MaterialTheme.typography.titleMedium,
        color = s.onSurfaceVariant,
      )
      Text(
        formatRupees(counted.toDouble()),
        Modifier.spokenAs(rememberRupeeSpeech().speak(earned)),
        style = MaterialTheme.typography.displayMedium,
        fontWeight = FontWeight.Bold,
        color = s.primary,
      )
      Text(
        stringResource(Res.string.celebrate_earned, via),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(8.dp))
      Text(
        stringResource(Res.string.celebrate_logged),
        style = MaterialTheme.typography.labelMedium,
        color = s.onSurfaceVariant,
      )
    }
  }
}
