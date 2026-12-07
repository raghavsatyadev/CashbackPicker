package io.github.raghavsatyadev.cashbackpicker.ui.insights

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.raghavsatyadev.cashbackpicker.insights.CardInsight
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.insights_all_reached
import io.github.raghavsatyadev.cashbackpicker.resources.insights_cap
import io.github.raghavsatyadev.cashbackpicker.resources.insights_card_details
import io.github.raghavsatyadev.cashbackpicker.resources.insights_days_left
import io.github.raghavsatyadev.cashbackpicker.resources.insights_no_cap
import io.github.raghavsatyadev.cashbackpicker.resources.insights_no_waiver
import io.github.raghavsatyadev.cashbackpicker.resources.insights_waiver
import io.github.raghavsatyadev.cashbackpicker.resources.insights_waiver_done
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArt
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.components.text
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.cardContainerKey
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedCardArt
import io.github.raghavsatyadev.cashbackpicker.ui.navigation.sharedContainer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.animateCountUp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Vertical peek exposed by each deeper stacked card behind the foreground stacked card. */
private val BACK_PEEK = 52.dp

/** Visible face height of the foreground card in the tapered deck. */
private val STACK_FRONT_HEIGHT = 112.dp

/** Extra height run underneath the next card so rounded corners overlap cleanly without gaps. */
private val STACK_TUCK = 24.dp

/**
 * Owned cards as a tactile wallet deck: the active hero card floats on top (tap it directly to open
 * card details, or swipe horizontally to cycle cards), its cap/waiver stats sit right beneath, and
 * remaining cards form a CRED-style tapered Z-index stack with soft elevation shadows, perspective
 * tilt, depth dimming, and spring physics.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CardCarousel(cards: List<CardInsight>, onCard: (String) -> Unit, modifier: Modifier = Modifier) {
  if (cards.isEmpty()) return
  val haptics = rememberAppHaptics()
  val enabled = LocalAnimationsEnabled.current
  var frontId by rememberSaveable { mutableStateOf(cards.first().cardId) }
  val frontIndex = cards.indexOfFirst { it.cardId == frontId }.takeIf { it >= 0 } ?: 0
  val front = cards[frontIndex]
  val rest = remember(cards, front.cardId) { cards.filter { it.cardId != front.cardId } }

  val springSlide: FiniteAnimationSpec<IntOffset> =
    remember(enabled) { if (enabled) spring(dampingRatio = 0.82f, stiffness = 360f) else snap() }
  val springScale: FiniteAnimationSpec<Float> =
    remember(enabled) { if (enabled) spring(dampingRatio = 0.82f, stiffness = 360f) else snap() }
  val fadeInSpec = AppMotion.effects<Float>()
  val fadeOutSpec = AppMotion.effects<Float>(fast = true)

  val cycleCard =
    remember(cards, frontIndex, haptics) {
      { delta: Int ->
        if (cards.size > 1) {
          val nextIdx = (frontIndex + delta).mod(cards.size)
          haptics.tick()
          frontId = cards[nextIdx].cardId
        }
      }
    }

  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    AnimatedContent(
      targetState = front,
      contentKey = { it.cardId },
      transitionSpec = {
        (slideInVertically(springSlide) { it / 4 } +
          scaleIn(springScale, initialScale = 0.93f) +
          fadeIn(fadeInSpec)) togetherWith
          fadeOut(fadeOutSpec) using SizeTransform(clip = false)
      },
      label = "wallet-front",
    ) { card ->
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HeroCardFace(
          card = card,
          canSwipe = cards.size > 1,
          onOpen = {
            haptics.tick()
            onCard(card.cardId)
          },
          onSwipe = cycleCard,
        )
        CardStats(card)
      }
    }
    if (rest.isNotEmpty()) {
      TaperedCardStack(
        cards = rest,
        onSelect = { id ->
          haptics.tick()
          frontId = id
        },
      )
    }
  }
}

/**
 * Floating hero card with soft elevation shadow, direct tap-to-details (`sharedContainer`), subtle
 * tactile press tilt, and horizontal swipe gesture to cycle through cards without fighting vertical
 * list scrolling.
 */
@Composable
private fun HeroCardFace(
  card: CardInsight,
  canSwipe: Boolean,
  onOpen: () -> Unit,
  onSwipe: (Int) -> Unit,
) {
  val enabled = LocalAnimationsEnabled.current
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val dragX = remember(card.cardId) { Animatable(0f) }
  val swipeThresholdPx = with(density) { 72.dp.toPx() }
  val latestOnSwipe by rememberUpdatedState(onSwipe)
  val settleSpec: FiniteAnimationSpec<Float> =
    remember(enabled) { if (enabled) spring(dampingRatio = 0.76f, stiffness = 360f) else snap() }
  val pressScale by
    animateFloatAsState(
      targetValue = if (pressed && enabled) 0.975f else 1f,
      animationSpec = AppMotion.spatial(fast = true),
      label = "hero-press-scale",
    )
  val pressTiltX by
    animateFloatAsState(
      targetValue = if (pressed && enabled) 2.5f else 0f,
      animationSpec = AppMotion.spatial(fast = true),
      label = "hero-press-tilt",
    )
  val detailsLabel = stringResource(Res.string.insights_card_details)

  val swipeMod =
    if (!canSwipe) Modifier
    else
      Modifier.pointerInput(card.cardId, enabled) {
        detectHorizontalDragGestures(
          onHorizontalDrag = { _, dragAmount ->
            if (!enabled) return@detectHorizontalDragGestures
            scope.launch { dragX.snapTo((dragX.value + dragAmount).coerceIn(-220f, 220f)) }
          },
          onDragCancel = {
            scope.launch { dragX.animateTo(0f, settleSpec) }
          },
          onDragEnd = {
            val offset = dragX.value
            if (offset <= -swipeThresholdPx) {
              latestOnSwipe(1)
            } else if (offset >= swipeThresholdPx) {
              latestOnSwipe(-1)
            }
            scope.launch { dragX.animateTo(0f, settleSpec) }
          },
        )
      }

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .sharedContainer(cardContainerKey(card.cardId))
        .then(swipeMod)
        .graphicsLayer {
          val x = dragX.value
          translationX = x * 0.42f
          scaleX = pressScale
          scaleY = pressScale
          rotationX = pressTiltX
          rotationY = (x / 28f).coerceIn(-10f, 10f)
          rotationZ = (x / 95f).coerceIn(-3f, 3f)
          cameraDistance = 14f * this.density
        }
        .clickable(
          interactionSource = interaction,
          indication = null,
          role = Role.Button,
          onClickLabel = detailsLabel,
          onClick = onOpen,
        )
  ) {
    CardArt(
      name = card.name,
      issuer = card.issuer,
      network = card.network,
      artColor = card.artColor,
      size = CardArtSize.L,
      sheen = true,
      last4 = card.last4,
      cardId = card.cardId,
      bordered = false,
      shadowElevation = 18.dp,
      modifier = Modifier.fillMaxWidth().sharedCardArt(card.cardId),
    )
  }
}

/**
 * CRED-style tapered card stack: deeper cards step progressively narrower (`scaleX`), lean subtly
 * back in 3D (`rotationX`), dim slightly for atmospheric depth, and each foreground card casts a
 * soft shadow + crisp top specular rim over the card directly behind it. All motion runs inside
 * `graphicsLayer` and cached brushes so scrolling and pressing stay locked at frame cadence.
 */
@Composable
private fun TaperedCardStack(cards: List<CardInsight>, onSelect: (String) -> Unit) {
  val enabled = LocalAnimationsEnabled.current
  val stackHeight = BACK_PEEK * (cards.size - 1) + STACK_FRONT_HEIGHT
  val shape = MaterialTheme.shapes.medium
  val dpSpring: FiniteAnimationSpec<Dp> =
    remember(enabled) { if (enabled) spring(dampingRatio = 0.80f, stiffness = 340f) else snap() }
  val floatSpring: FiniteAnimationSpec<Float> =
    remember(enabled) { if (enabled) spring(dampingRatio = 0.80f, stiffness = 340f) else snap() }

  Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(stackHeight)) {
    cards.forEachIndexed { i, card ->
      key(card.cardId) {
        val depthFromFront = cards.lastIndex - i
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()

        val targetY = BACK_PEEK * i + if (pressed && enabled) (-8).dp else 0.dp
        val targetScale = ((1f - depthFromFront * 0.055f).coerceAtLeast(0.78f)) + if (pressed && enabled) 0.015f else 0f
        val targetTiltX = -(depthFromFront * 2.5f).coerceAtMost(8f) + if (pressed && enabled) 2.5f else 0f
        val targetDim = (depthFromFront * 0.11f).coerceAtMost(0.30f)

        val y by animateDpAsState(targetY, dpSpring, label = "stack-y")
        val scale by animateFloatAsState(targetScale, floatSpring, label = "stack-scale")
        val tiltX by animateFloatAsState(targetTiltX, floatSpring, label = "stack-tilt")
        val dimAlpha by animateFloatAsState(targetDim, AppMotion.effects(), label = "stack-dim")
        val shadowDp = (18f - depthFromFront * 3.5f).coerceAtLeast(6f).dp
        val stripHeight = if (i == cards.lastIndex) STACK_FRONT_HEIGHT else BACK_PEEK + STACK_TUCK

        // Soft upward contact shadow cast onto the card directly behind this one (CRED deck depth).
        if (i > 0) {
          val behindScale = (1f - (depthFromFront + 1) * 0.055f).coerceAtLeast(0.78f)
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(28.dp)
                .zIndex(i - 0.1f)
                .graphicsLayer {
                  translationY = (y - 14.dp).toPx()
                  scaleX = behindScale
                  transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .drawWithCache {
                  val shadowBrush =
                    Brush.verticalGradient(
                      colors =
                        listOf(
                          Color.Transparent,
                          Color.Black.copy(alpha = 0.28f),
                          Color.Black.copy(alpha = 0.44f),
                        )
                    )
                  val cr = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                  val rectSize = Size(size.width, size.height)
                  onDrawBehind {
                    drawRoundRect(
                      brush = shadowBrush,
                      topLeft = Offset.Zero,
                      size = rectSize,
                      cornerRadius = cr,
                    )
                  }
                }
          )
        }

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .zIndex(i.toFloat())
              .graphicsLayer {
                translationY = y.toPx()
                scaleX = scale
                scaleY = scale
                rotationX = tiltX
                transformOrigin = TransformOrigin(0.5f, 0f)
                cameraDistance = 14f * density
                shadowElevation = shadowDp.toPx()
                this.shape = shape
                clip = true
                ambientShadowColor = Color.Black
                spotShadowColor = Color.Black
              }
              .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = card.name,
              ) {
                onSelect(card.cardId)
              }
              .drawWithCache {
                val cr = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                val rimStroke = Stroke(width = 1.dp.toPx())
                val rimBrush =
                  Brush.verticalGradient(
                    colors = listOf(Color(0xFFF3F3F7).copy(alpha = 0.22f), Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.45f,
                  )
                onDrawWithContent {
                  drawContent()
                  if (dimAlpha > 0.005f) {
                    drawRect(Color.Black.copy(alpha = dimAlpha))
                  }
                  // Subtle top specular rim so dark cards separate naturally over dark cards behind.
                  drawRoundRect(brush = rimBrush, cornerRadius = cr, style = rimStroke)
                }
              }
        ) {
          CardArt(
            name = card.name,
            issuer = card.issuer,
            network = card.network,
            artColor = card.artColor,
            size = CardArtSize.L,
            peekHeight = stripHeight,
            cardId = card.cardId,
            bordered = false,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }
  }
}

/** Cap, next milestone and fee waiver for the card at the front of the wallet. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CardStats(card: CardInsight) {
  val spatial = AppMotion.spatial<Float>()
  Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val capFraction =
          if (card.capTotal == null || card.capTotal <= 0.0) 0f
          else ((card.capUsed ?: 0.0) / card.capTotal).toFloat().coerceIn(0f, 1f)
        val cap by animateFloatAsState(capFraction, spatial, label = "cap-ring")
        val animatedCapUsed by animateCountUp(card.capUsed ?: 0.0, durationMs = 450)
        if (card.capTotal != null) {
          Box(contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(progress = { cap }, modifier = Modifier.size(44.dp))
            Text(
              "${(cap * 100f).roundToInt().coerceIn(0, 100)}%",
              style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
              textAlign = TextAlign.Center,
            )
          }
        }
        Text(
          if (card.capTotal == null) stringResource(Res.string.insights_no_cap)
          else stringResource(Res.string.insights_cap, formatRupees(animatedCapUsed.toDouble()), formatRupees(card.capTotal, paise = false)),
          style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.Medium,
        )
      }
      if (card.hasMilestones) {
        val next by animateFloatAsState(card.nextFraction, spatial, label = "next-milestone")
        LinearWavyProgressIndicator(progress = { next }, modifier = Modifier.fillMaxWidth())
        Text(
          card.next?.text() ?: stringResource(Res.string.insights_all_reached),
          style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      val w = card.feeWaiver
      Text(
        when {
          w == null -> stringResource(Res.string.insights_no_waiver)
          w.reached -> stringResource(Res.string.insights_waiver_done)
          else ->
            stringResource(Res.string.insights_waiver, formatRupees(w.spent, paise = false), formatRupees(w.target, paise = false)) +
              " · " + pluralStringResource(Res.plurals.insights_days_left, w.daysLeft, w.daysLeft.toString())
        },
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun CardCarouselLightPreview() {
  PreviewHost(dark = false) { CardCarouselPreviewBody() }
}

@Preview(showBackground = true)
@Composable
private fun CardCarouselDarkPreview() {
  PreviewHost(dark = true) { CardCarouselPreviewBody() }
}

@Composable
private fun CardCarouselPreviewBody() {
  val base = PreviewFixtures.sampleCardInsights
  val stack =
    base +
      base.last().copy(
        cardId = "sample-gold",
        name = "Gold Rewards",
        issuer = "Sample Bank",
        artColor = null,
        last4 = "1234",
      )
  Box(Modifier.padding(16.dp)) { CardCarousel(stack, onCard = {}) }
}
