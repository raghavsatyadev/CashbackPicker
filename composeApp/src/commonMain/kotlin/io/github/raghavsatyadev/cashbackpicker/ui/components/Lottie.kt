package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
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
import io.github.raghavsatyadev.cashbackpicker.resources.home_scan
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import org.jetbrains.compose.resources.stringResource

/** Paths of the generated animations (see `tools/lottie/gen.py`). */
object LottieFiles {
  const val CELEBRATE = "files/lottie/celebrate.json"
  const val SCAN_HERO = "files/lottie/scan_hero.json"
  const val ONBOARD_WALLET = "files/lottie/onboard_wallet.json"
  const val ONBOARD_SCAN = "files/lottie/onboard_scan.json"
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
 * animations off, [play] false or before composition hydration it holds the pose at [restProgress].
 */
@Composable
fun ThemedLottie(
  path: String,
  modifier: Modifier = Modifier,
  loop: Boolean = true,
  contentDescription: String? = null,
  play: Boolean = true,
  restProgress: Float = if (loop) 0.5f else 1f,
  onEnd: () -> Unit = {},
) {
  if (LocalInspectionMode.current) {
    StaticEmblemBadge(modifier)
    return
  }
  val composition = rememberBundledLottie(path)
  if (composition == null) {
    StaticEmblemBadge(modifier)
    return
  }
  val enabled = LocalAnimationsEnabled.current
  val animatable = rememberLottieAnimatable()
  var resumed by remember { mutableStateOf(true) }
  LifecycleResumeEffect(Unit) {
    resumed = true
    onPauseOrDispose { resumed = false }
  }
  LaunchedEffect(composition, enabled, resumed, loop, play, restProgress) {
    when {
      !enabled || !play -> {
        animatable.snapTo(composition, progress = restProgress)
        if (!enabled && !loop) onEnd()
      }
      !resumed -> Unit
      loop ->
        animatable.animate(
          composition,
          iterations = Compottie.IterateForever,
          continueFromPreviousAnimate = true,
        )
      animatable.progress < 1f -> {
        animatable.animate(composition, continueFromPreviousAnimate = true)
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
      progress = {
        val p = animatable.progress
        if (!enabled || !play || (p <= 0.01f && !animatable.isPlaying)) restProgress else p
      },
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
 * The looping scan illustration on Home, backed by an M3 Expressive `Cookie9Sided` / `Sunny` tonal
 * halo so frame-0, reduced-motion, and static screenshot previews always show a complete QR emblem
 * instead of an empty box.
 */
@Composable
fun ScanHero(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
  val inspection = LocalInspectionMode.current
  val composition = if (inspection) null else rememberBundledLottie(LottieFiles.SCAN_HERO)
  val enabled = LocalAnimationsEnabled.current
  val haptics = rememberAppHaptics()
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (onClick != null && pressed && enabled) 0.93f else 1f,
      animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
      label = "scan-hero-press",
    )
  val haloShape = MaterialShapes.Cookie9Sided.toShape()
  val scanLabel = stringResource(Res.string.home_scan)
  val interactive =
    if (onClick == null) Modifier
    else
      Modifier.graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(haloShape)
        .clickable(
          interactionSource = interaction,
          indication = ripple(),
          role = Role.Button,
          onClickLabel = scanLabel,
        ) {
          haptics.tick()
          onClick()
        }

  Box(modifier = modifier.then(interactive), contentAlignment = Alignment.Center) {
    ScanHeroHalo(showStaticEmblem = inspection || composition == null)
    if (composition != null) {
      val animatable = rememberLottieAnimatable()
      var resumed by remember { mutableStateOf(true) }
      LifecycleResumeEffect(Unit) {
        resumed = true
        onPauseOrDispose { resumed = false }
      }
      LaunchedEffect(composition, enabled, resumed) {
        when {
          !enabled -> animatable.snapTo(composition, progress = STATIC_HERO_PROGRESS)
          resumed ->
            animatable.animate(
              composition,
              iterations = Compottie.IterateForever,
              continueFromPreviousAnimate = true,
            )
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
          progress = {
            val p = animatable.progress
            if (!enabled || (p <= 0.01f && !animatable.isPlaying)) STATIC_HERO_PROGRESS else p
          },
          dynamicProperties = props,
        )
      Image(
        painter = painter,
        contentDescription = null,
        modifier = Modifier.fillMaxSize(0.76f),
      )
    }
  }
}

private const val STATIC_HERO_PROGRESS = 0.42f

@Composable
private fun ScanHeroHalo(showStaticEmblem: Boolean) {
  val s = MaterialTheme.colorScheme
  Box(
    modifier =
      Modifier.fillMaxSize(0.92f)
        .clip(MaterialShapes.Cookie9Sided.toShape())
        .background(s.primaryContainer.copy(alpha = 0.48f)),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize(0.74f)
          .clip(MaterialShapes.Sunny.toShape())
          .background(s.secondaryContainer.copy(alpha = 0.62f)),
      contentAlignment = Alignment.Center,
    ) {
      if (showStaticEmblem) {
        StaticQrEmblem(
          primary = s.primary,
          accent = s.tertiary,
          ink = s.onPrimaryContainer,
          modifier = Modifier.fillMaxSize(0.66f),
        )
      }
    }
  }
}

@Composable
private fun StaticQrEmblem(
  primary: Color,
  accent: Color,
  ink: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val strokeW = (w * 0.055f).coerceAtLeast(2.5f)
    val bracketLen = w * 0.22f
    val inset = strokeW / 2f

    // Four rounded viewfinder corner brackets
    drawBracket(Offset(inset, inset), bracketLen, 1f, 1f, primary, strokeW)
    drawBracket(Offset(w - inset, inset), bracketLen, -1f, 1f, primary, strokeW)
    drawBracket(Offset(inset, h - inset), bracketLen, 1f, -1f, primary, strokeW)
    drawBracket(Offset(w - inset, h - inset), bracketLen, -1f, -1f, primary, strokeW)

    // Three QR finder eyes (top-left, top-right, bottom-left) + marigold data dots
    val pad = w * 0.17f
    val eye = w * 0.24f
    drawFinderEye(Offset(pad, pad), eye, accent, strokeW * 0.72f)
    drawFinderEye(Offset(w - pad - eye, pad), eye, accent, strokeW * 0.72f)
    drawFinderEye(Offset(pad, h - pad - eye), eye, accent, strokeW * 0.72f)

    // Bottom-right data matrix modules
    val dot = w * 0.075f
    val gap = w * 0.105f
    val bx = w - pad - eye
    val by = h - pad - eye
    val coords = listOf(0 to 0, 1 to 0, 0 to 1, 2 to 1, 1 to 2, 2 to 2)
    coords.forEachIndexed { idx, (cx, cy) ->
      drawRoundRect(
        color = if (idx % 2 == 0) accent else ink.copy(alpha = 0.75f),
        topLeft = Offset(bx + cx * gap, by + cy * gap),
        size = Size(dot, dot),
        cornerRadius = CornerRadius(dot * 0.35f, dot * 0.35f),
      )
    }

    // Mid-frame scan beam + soft glow
    val beamY = h * 0.48f
    drawRect(
      brush =
        Brush.verticalGradient(
          colors = listOf(Color.Transparent, primary.copy(alpha = 0.24f), Color.Transparent),
          startY = beamY - h * 0.12f,
          endY = beamY + h * 0.12f,
        ),
      topLeft = Offset(w * 0.08f, beamY - h * 0.12f),
      size = Size(w * 0.84f, h * 0.24f),
    )
    drawLine(
      color = primary,
      start = Offset(w * 0.07f, beamY),
      end = Offset(w * 0.93f, beamY),
      strokeWidth = strokeW * 0.75f,
      cap = StrokeCap.Round,
    )
  }
}

private fun DrawScope.drawBracket(
  corner: Offset,
  len: Float,
  dx: Float,
  dy: Float,
  color: Color,
  strokeWidth: Float,
) {
  drawLine(
    color = color,
    start = corner,
    end = Offset(corner.x + dx * len, corner.y),
    strokeWidth = strokeWidth,
    cap = StrokeCap.Round,
  )
  drawLine(
    color = color,
    start = corner,
    end = Offset(corner.x, corner.y + dy * len),
    strokeWidth = strokeWidth,
    cap = StrokeCap.Round,
  )
}

private fun DrawScope.drawFinderEye(
  topLeft: Offset,
  eyeSize: Float,
  color: Color,
  strokeWidth: Float,
) {
  val r = eyeSize * 0.26f
  drawRoundRect(
    color = color,
    topLeft = topLeft,
    size = Size(eyeSize, eyeSize),
    cornerRadius = CornerRadius(r, r),
    style = Stroke(width = strokeWidth),
  )
  val inner = eyeSize * 0.42f
  val offset = (eyeSize - inner) / 2f
  drawRoundRect(
    color = color,
    topLeft = Offset(topLeft.x + offset, topLeft.y + offset),
    size = Size(inner, inner),
    cornerRadius = CornerRadius(inner * 0.3f, inner * 0.3f),
  )
}

@Composable
private fun StaticEmblemBadge(modifier: Modifier = Modifier) {
  val s = MaterialTheme.colorScheme
  Box(
    modifier =
      modifier
        .clip(MaterialShapes.Cookie9Sided.toShape())
        .background(s.secondaryContainer.copy(alpha = 0.72f)),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize(0.54f)
          .clip(MaterialShapes.Sunny.toShape())
          .background(s.tertiaryContainer)
    )
  }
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
