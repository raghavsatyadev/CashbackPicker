package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled

/** Scale a pressed card settles to: a small, tactile dip that never shifts its neighbours. */
const val CARD_PRESS_SCALE = 0.975f

/** Light specular edge colour: reads on dark faces against dark surfaces. */
private val RimLight = Color(0xFFF3F3F7)

/**
 * The one card surface every face shares: a soft ambient + spot shadow at [elevation], a clip to
 * the size tier's [corner], a specular top rim so dark cards separate from dark surfaces, and (with
 * [hairline]) a faint outline so white cards (Google Pay Flex) hold their edge on light surfaces.
 */
@Composable
fun Modifier.cardSurface(corner: Dp, elevation: Dp = 0.dp, hairline: Boolean = true): Modifier {
  val shape = RoundedCornerShape(corner)
  val outline = MaterialTheme.colorScheme.outlineVariant
  val shadow =
    if (elevation > 0.dp) {
      Modifier.graphicsLayer {
        shadowElevation = elevation.toPx()
        this.shape = shape
        clip = false
        ambientShadowColor = Color.Black
        spotShadowColor = Color.Black
      }
    } else {
      Modifier
    }
  return this.then(shadow).clip(shape).drawWithCache {
    val stroke = 1.dp.toPx()
    val inset = stroke / 2f
    val radius = (corner.toPx() - inset).coerceAtLeast(0f)
    val cornerRadius = CornerRadius(radius, radius)
    val rimSize = Size(size.width - stroke, size.height - stroke)
    val rim =
      Brush.verticalGradient(
        colors =
          listOf(RimLight.copy(alpha = 0.34f), RimLight.copy(alpha = 0.06f), Color.Transparent),
        startY = 0f,
        endY = size.height * 0.6f,
      )
    val hairlineColor = outline.copy(alpha = 0.55f)
    onDrawWithContent {
      drawContent()
      if (hairline) {
        drawRoundRect(
          color = hairlineColor,
          topLeft = Offset(inset, inset),
          size = rimSize,
          cornerRadius = cornerRadius,
          style = Stroke(stroke),
        )
      }
      drawRoundRect(
        brush = rim,
        topLeft = Offset(inset, inset),
        size = rimSize,
        cornerRadius = cornerRadius,
        style = Stroke(stroke),
      )
    }
  }
}

/**
 * The shared tactile press: a clickable card dips to [CARD_PRESS_SCALE] on the fast spatial spring
 * while [interaction] reports a press. Does nothing with animations off.
 */
@Composable
fun Modifier.cardPress(interaction: InteractionSource): Modifier {
  val pressed by interaction.collectIsPressedAsState()
  val enabled = LocalAnimationsEnabled.current
  val scale by
    animateFloatAsState(
      if (pressed && enabled) CARD_PRESS_SCALE else 1f,
      AppMotion.spatial(fast = true),
      label = "card-press",
    )
  return graphicsLayer {
    scaleX = scale
    scaleY = scale
  }
}
