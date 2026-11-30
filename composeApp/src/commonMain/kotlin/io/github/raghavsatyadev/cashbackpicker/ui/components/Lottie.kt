package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.alexzhirkevich.compottie.Compottie
import io.github.alexzhirkevich.compottie.LottieComposition
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.dynamic.rememberLottieDynamicProperties
import io.github.alexzhirkevich.compottie.rememberLottieAnimatable
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost

/** Paths of the generated animations (see `tools/lottie/gen.py`). */
object LottieFiles {
  const val CELEBRATE = "files/lottie/celebrate.json"
  const val SCAN_HERO = "files/lottie/scan_hero.json"
  const val ONBOARD_WALLET = "files/lottie/onboard_wallet.json"
  const val ONBOARD_SCAN = "files/lottie/onboard_scan.json"
  const val ONBOARD_REDIRECT = "files/lottie/onboard_redirect.json"
  const val THINKING = "files/lottie/thinking.json"
  const val MILESTONE_UNLOCKED = "files/lottie/milestone_unlocked.json"
  const val CAP_REACHED = "files/lottie/cap_reached.json"
  const val FEE_WAIVED = "files/lottie/fee_waived.json"
  const val EMPTY_WALLET = "files/lottie/empty_wallet.json"
  const val EMPTY_HISTORY = "files/lottie/empty_history.json"
  const val SCANNER_UNAVAILABLE = "files/lottie/scanner_unavailable.json"
  const val HANDOFF_FAILED = "files/lottie/handoff_failed.json"
  const val STREAK = "files/lottie/streak.json"
}

/** Colour roles a themed animation's layers are named after (see `tools/lottie/scenes.py`). */
private val LottieRoles = listOf("primary", "reward", "surface", "outline", "onprimary", "error")

/**
 * Plays a bundled animation from `tools/lottie/scenes.py`, recoloured from the scheme by layer
 * role. [loop] animations pause while the app is in the background; one-shots call [onEnd]. With
 * animations off it shows the last frame (a still that makes sense on its own).
 */
@Composable
fun ThemedLottie(
  path: String,
  modifier: Modifier = Modifier,
  loop: Boolean = true,
  contentDescription: String? = null,
  onEnd: () -> Unit = {},
) {
  if (LocalInspectionMode.current) {
    Box(modifier.clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)))
    return
  }
  val composition = rememberBundledLottie(path)
  val enabled = LocalAnimationsEnabled.current
  val animatable = rememberLottieAnimatable()
  var resumed by remember { mutableStateOf(true) }
  LifecycleResumeEffect(Unit) {
    resumed = true
    onPauseOrDispose { resumed = false }
  }
  LaunchedEffect(composition, enabled, resumed) {
    val c = composition ?: return@LaunchedEffect
    when {
      !enabled -> {
        animatable.snapTo(c, progress = if (loop) 0.5f else 1f)
        if (!loop) onEnd()
      }
      !resumed -> Unit
      loop -> animatable.animate(c, iterations = Compottie.IterateForever, continueFromPreviousAnimate = true)
      animatable.progress < 1f -> {
        animatable.animate(c, continueFromPreviousAnimate = true)
        onEnd()
      }
    }
  }
  val s = MaterialTheme.colorScheme
  val roleColors =
    listOf(s.primary, s.tertiary, s.secondaryContainer, s.outlineVariant, s.onPrimary, s.error)
  val props =
    rememberLottieDynamicProperties(roleColors) {
      LottieRoles.forEachIndexed { i, role ->
        val color = roleColors[i]
        shapeLayer(role) {
          fill("g", "fill") { color { color } }
          stroke("g", "stroke") { color { color } }
        }
      }
    }
  val painter =
    rememberLottiePainter(
      composition = composition,
      progress = { animatable.progress },
      dynamicProperties = props,
    )
  Image(painter = painter, contentDescription = contentDescription, modifier = modifier)
}

/** Loads a bundled Lottie file; null until it has loaded. */
@Composable
fun rememberBundledLottie(path: String): LottieComposition? =
  rememberLottieComposition(path) {
      LottieCompositionSpec.JsonString(Res.readBytes(path).decodeToString())
    }
    .value

/**
 * The looping scan illustration on Home, recoloured from the scheme. With animations off it rests
 * on a still frame with the scan line mid-way.
 */
@Composable
fun ScanHero(modifier: Modifier = Modifier) {
  if (LocalInspectionMode.current) {
    Box(modifier.clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)))
    return
  }
  val composition = rememberBundledLottie(LottieFiles.SCAN_HERO)
  val enabled = LocalAnimationsEnabled.current
  val animatable = rememberLottieAnimatable()
  // Stops looping while the app is in the background, then picks up where it left off.
  var resumed by remember { mutableStateOf(true) }
  LifecycleResumeEffect(Unit) {
    resumed = true
    onPauseOrDispose { resumed = false }
  }
  LaunchedEffect(composition, enabled, resumed) {
    val c = composition ?: return@LaunchedEffect
    when {
      !enabled -> animatable.snapTo(c, progress = 0.25f)
      resumed -> animatable.animate(c, iterations = Compottie.IterateForever, continueFromPreviousAnimate = true)
    }
  }
  val primary = MaterialTheme.colorScheme.primary
  val accent = MaterialTheme.colorScheme.tertiary
  val props =
    rememberLottieDynamicProperties(primary, accent) {
      shapeLayer("line") { fill("line", "fill") { color { primary } } }
      shapeLayer("frame") { stroke("corners", "stroke") { color { primary } } }
      shapeLayer("dots") {
        fill("code", "module", "fill") { color { accent } }
        fill("code", "finder", "fill") { color { accent } }
        stroke("code", "finder", "stroke") { color { accent } }
      }
    }
  val painter =
    rememberLottiePainter(
      composition = composition,
      progress = { animatable.progress },
      dynamicProperties = props,
    )
  Image(painter = painter, contentDescription = null, modifier = modifier)
}


@Preview(showBackground = true)
@Composable
private fun ScanHeroLightPreview() {
  PreviewHost { ScanHero(Modifier.padding(16.dp).size(200.dp)) }
}

@Preview(showBackground = true)
@Composable
private fun ScanHeroDarkPreview() {
  PreviewHost(dark = true) { ScanHero(Modifier.padding(16.dp).size(200.dp)) }
}

/** Confetti colours, cycled over the twelve `confetti_i` layers. */
@Composable
internal fun confettiColors(): List<Color> {
  val s = MaterialTheme.colorScheme
  return listOf(s.primary, s.tertiary, s.secondary, s.tertiaryContainer)
}
