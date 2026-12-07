package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.allDrawableResources
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * Real card art bundled as `drawable/card_<catalogId>.webp`, every file a horizontal ISO-7810 face
 * at 1200 x 756 ([CARD_ASPECT]). A card without a file keeps the drawn face. Add a file with the
 * catalogue id as its name to give a card its art; no code change needed.
 */
object CardImages {
  fun forId(cardId: String?): DrawableResource? = cardId?.let {
    Res.allDrawableResources["card_$it"]
  }

  /** True when Compose resources has decoded the real bitmap (not the 1x1 loading placeholder). */
  fun isLoaded(intrinsic: Size): Boolean =
    intrinsic.isSpecified && intrinsic.width > 1f && intrinsic.height > 1f
}

/**
 * Real card art as a clean horizontal face at [CARD_ASPECT]: the bank logo and brand read across
 * the top edge, uncropped. [corner] follows the size tier; [cardSurface] adds the shared shadow and
 * rim. [decorative] drops the image label when a parent node already describes the card.
 */
@Composable
internal fun CardImage(
  image: DrawableResource,
  name: String,
  modifier: Modifier,
  corner: Dp,
  sheen: Boolean,
  last4: String?,
  bordered: Boolean = true,
  shadowElevation: Dp = 0.dp,
  decorative: Boolean = false,
) {
  val painter = painterResource(image)
  val ready = CardImages.isLoaded(painter.intrinsicSize)
  val s = MaterialTheme.colorScheme
  Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Image(
      painter,
      contentDescription = if (decorative) null else name,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(CARD_ASPECT)
          .cardSurface(corner = corner, elevation = shadowElevation, hairline = bordered)
          .then(if (!ready) Modifier.background(s.surfaceContainerHighest) else Modifier)
          .then(if (sheen) Modifier.sheen() else Modifier),
    )
    // The printed art carries its own name and logos, so the user's last four sit under the card.
    if (last4 != null) {
      Text(
        "•••• $last4",
        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
        color = s.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
      )
    }
  }
}
