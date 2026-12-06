package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.allDrawableResources
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * Real card art bundled as `drawable/card_<catalogId>.webp`. A card without a file keeps the drawn
 * face. Add a file with the catalogue id as its name to give a card its art; no code change needed.
 */
object CardImages {
  fun forId(cardId: String?): DrawableResource? = cardId?.let { Res.allDrawableResources["card_$it"] }
}

/**
 * Real card art, upright like the physical card. The slot is [width] wide; a landscape card is
 * [width] × [width]/[CARD_ASPECT], a portrait card is [width] tall and centred, so both share a long
 * side. A [peekHeight] strip crops to the top of the card.
 */
@Composable
internal fun CardImage(
  image: DrawableResource,
  name: String,
  modifier: Modifier,
  width: Dp,
  sheen: Boolean,
  last4: String?,
  peekHeight: Dp?,
  bordered: Boolean = true,
  shadowElevation: Dp = 0.dp,
) {
  val painter = painterResource(image)
  val shape = MaterialTheme.shapes.medium
  val outline = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
  val borderMod = if (bordered) Modifier.border(1.dp, outline, shape) else Modifier
  val shadowMod =
    if (shadowElevation > 0.dp) {
      Modifier.graphicsLayer {
        this.shadowElevation = shadowElevation.toPx()
        this.shape = shape
        clip = false
        ambientShadowColor = Color.Black
        spotShadowColor = Color.Black
      }
    } else {
      Modifier
    }
  if (peekHeight != null) {
    Image(
      painter,
      contentDescription = name,
      contentScale = ContentScale.Crop,
      alignment = Alignment.TopCenter,
      modifier = modifier.width(width).height(peekHeight).then(shadowMod).clip(shape).then(borderMod),
    )
    return
  }
  val intrinsic = painter.intrinsicSize
  val aspect = if (intrinsic.height > 0f) intrinsic.width / intrinsic.height else CARD_ASPECT
  val portrait = aspect < 1f
  // The printed art carries its own name and logos, so the user's last four sit under the card, not on it.
  val showLast4 = last4 != null
  Column(modifier.width(width), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
      Modifier.width(width).height(if (portrait) width else width / CARD_ASPECT),
      contentAlignment = Alignment.Center,
    ) {
      Image(
        painter,
        contentDescription = name,
        contentScale = ContentScale.FillBounds,
        modifier =
          (if (portrait) Modifier.height(width) else Modifier.width(width))
            .aspectRatio(aspect)
            .then(shadowMod)
            .clip(shape)
            .then(borderMod)
            .then(if (sheen) Modifier.sheen() else Modifier),
      )
    }
    if (showLast4) {
      Text(
        "•••• $last4",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
      )
    }
  }
}
