package io.github.raghavsatyadev.cashbackpicker.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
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

  /**
   * True when Compose resources has decoded the real bitmap (not the 1x1 loading placeholder).
   */
  fun isLoaded(intrinsic: Size): Boolean =
    intrinsic.isSpecified && intrinsic.width > 1f && intrinsic.height > 1f

  /**
   * Stable aspect ratio on frame 0 so cards never flash as 1:1 squares or jump between landscape
   * and portrait while WebP assets decode asynchronously.
   */
  fun resolvedAspect(cardId: String?, intrinsic: Size): Float =
    if (isLoaded(intrinsic)) intrinsic.width / intrinsic.height
    else KNOWN_ASPECTS[cardId] ?: CARD_ASPECT

  private val KNOWN_ASPECTS: Map<String, Float> =
    mapOf(
      "axis_supermoney_rupay" to (480f / 304f),
      "bob_eterna_rupay" to (480f / 304f),
      "gpay_flex_axis" to (198f / 317f),
      "hdfc_upi_rupay" to (480f / 304f),
      "icici_coral_rupay" to (198f / 317f),
      "idfc_first_digital_rupay" to (202f / 317f),
      "idfc_power_plus_rupay" to (480f / 304f),
      "jupiter_edge_plus_csb" to (199f / 317f),
      "phonepe_hdfc_ultimo" to (223f / 317f),
      "phonepe_hdfc_uno" to (198f / 317f),
      "phonepe_sbi_purple" to (193f / 317f),
      "phonepe_sbi_select_black" to (190f / 317f),
      "sbi_simplysave_upi_rupay" to (196f / 317f),
      "scapia_federal_rupay" to (200f / 317f),
      "tata_neu_infinity" to (200f / 317f),
      "tata_neu_plus_rupay" to (197f / 317f),
    )
}

/**
 * Real card art, upright like the physical card. The parent constrains width via [modifier]; a
 * landscape card has [CARD_ASPECT], a portrait card sits centred inside a square slot so both share
 * a long side. A [peekHeight] strip crops to the top of the card.
 */
@Composable
internal fun CardImage(
  image: DrawableResource,
  name: String,
  modifier: Modifier,
  sheen: Boolean,
  last4: String?,
  peekHeight: Dp?,
  cardId: String? = null,
  bordered: Boolean = true,
  shadowElevation: Dp = 0.dp,
) {
  val painter = painterResource(image)
  val shape = MaterialTheme.shapes.medium
  val s = MaterialTheme.colorScheme
  val outline = s.outlineVariant.copy(alpha = 0.6f)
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
  val intrinsic = painter.intrinsicSize
  val ready = CardImages.isLoaded(intrinsic)
  if (peekHeight != null) {
    Image(
      painter,
      contentDescription = name,
      contentScale = ContentScale.Crop,
      alignment = Alignment.TopCenter,
      modifier =
        modifier
          .height(peekHeight)
          .then(shadowMod)
          .clip(shape)
          .then(if (!ready) Modifier.background(s.surfaceContainerHighest) else Modifier)
          .then(borderMod),
    )
    return
  }
  val aspect = CardImages.resolvedAspect(cardId, intrinsic)
  val portrait = aspect < 1f
  // The printed art carries its own name and logos, so the user's last four sit under the card, not on it.
  val showLast4 = last4 != null
  Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
      Modifier.fillMaxWidth().aspectRatio(if (portrait) 1f else CARD_ASPECT),
      contentAlignment = Alignment.Center,
    ) {
      Image(
        painter,
        contentDescription = name,
        contentScale = ContentScale.FillBounds,
        modifier =
          (if (portrait) Modifier.fillMaxHeight() else Modifier.fillMaxWidth())
            .aspectRatio(aspect)
            .then(shadowMod)
            .clip(shape)
            .then(if (!ready) Modifier.background(s.surfaceContainerHighest) else Modifier)
            .then(borderMod)
            .then(if (sheen) Modifier.sheen() else Modifier),
      )
    }
    if (showLast4) {
      Text(
        "•••• $last4",
        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
        color = s.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
      )
    }
  }
}
