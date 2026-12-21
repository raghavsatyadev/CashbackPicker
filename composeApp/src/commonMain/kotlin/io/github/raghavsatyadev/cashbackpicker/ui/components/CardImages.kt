package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.allDrawableResources
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * Real card art bundled as `drawable/card_<catalogId>.webp`, every file an ISO-7810 face at
 * 1200 x 756 ([CARD_ASPECT]) or 756 x 1200 ([PORTRAIT_CARD_ASPECT]) for [portraitIds]. A card
 * without a file keeps the drawn face.
 */
object CardImages {
  private val portraitIds = setOf("jupiter_edge_plus_csb")

  fun forId(cardId: String?): DrawableResource? = cardId?.let {
    Res.allDrawableResources["card_$it"]
  }

  /** True when the bundled card image for [cardId] is printed vertically (756 x 1200). */
  fun isPortrait(cardId: String?): Boolean = cardId != null && cardId in portraitIds

  /** Effective portrait orientation for a card, accounting for bundled image orientation. */
  fun effectivePortrait(cardId: String?, catalogPortrait: Boolean): Boolean =
    if (forId(cardId) != null) isPortrait(cardId) else catalogPortrait

  /** True when Compose resources has decoded the real bitmap (not the 1x1 loading placeholder). */
  fun isLoaded(intrinsic: Size): Boolean =
    intrinsic.isSpecified && intrinsic.width > 1f && intrinsic.height > 1f
}

/**
 * Real card art as a clean ISO-7810 face at [CARD_ASPECT] (or [PORTRAIT_CARD_ASPECT] when
 * [portrait] is true). [corner] follows the size tier; [cardSurface] adds the shared shadow and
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
  portrait: Boolean = false,
  bordered: Boolean = true,
  shadowElevation: Dp = 0.dp,
  decorative: Boolean = false,
  network: String? = null,
  overlayLabels: Boolean = false,
) {
  val painter = painterResource(image)
  val ready = CardImages.isLoaded(painter.intrinsicSize)
  val s = MaterialTheme.colorScheme
  Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
      Modifier.fillMaxWidth()
        .aspectRatio(if (portrait) PORTRAIT_CARD_ASPECT else CARD_ASPECT)
        .cardSurface(corner = corner, elevation = shadowElevation, hairline = bordered)
        .then(if (!ready) Modifier.background(s.surfaceContainerHighest) else Modifier)
        .then(if (sheen) Modifier.sheen() else Modifier)
    ) {
      Image(
        painter,
        contentDescription = if (decorative) null else name,
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize(),
      )
      if (overlayLabels) {
        Box(
          Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(
              Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.60f), Color.Black.copy(alpha = 0.84f))
              )
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
          Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                name,
                color = Color(0xFFF5F5F7),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (!last4.isNullOrBlank()) {
                Text(
                  "•••• $last4",
                  color = Color(0xFFF5F5F7).copy(alpha = 0.88f),
                  style =
                    MaterialTheme.typography.labelLarge.copy(
                      fontFeatureSettings = "tnum",
                      letterSpacing = 1.2.sp,
                    ),
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                )
              }
            }
            if (!network.isNullOrBlank()) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.White.copy(alpha = 0.22f),
                contentColor = Color(0xFFF5F5F7),
                modifier = Modifier.padding(start = 8.dp),
              ) {
                Text(
                  network,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
          }
        }
      }
    }
    // Without overlayLabels, printed art carries its own name/logos so last four sit under the card.
    if (last4 != null && !overlayLabels) {
      Text(
        "•••• $last4",
        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
        color = s.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
      )
    }
  }
}
