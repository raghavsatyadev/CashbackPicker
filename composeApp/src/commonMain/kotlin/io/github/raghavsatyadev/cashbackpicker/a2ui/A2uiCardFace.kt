package io.github.raghavsatyadev.cashbackpicker.a2ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.cashbackpicker.rules.CardKind
import io.github.raghavsatyadev.cashbackpicker.rules.CardMotif
import io.github.raghavsatyadev.cashbackpicker.ui.components.ArtColors
import io.github.raghavsatyadev.cashbackpicker.ui.components.CARD_ASPECT
import io.github.raghavsatyadev.cashbackpicker.ui.components.CardArtSize
import io.github.raghavsatyadev.cashbackpicker.ui.components.PORTRAIT_CARD_ASPECT
import io.github.raghavsatyadev.cashbackpicker.ui.components.cardSurface
import io.github.raghavsatyadev.cashbackpicker.ui.components.compactNetworkLabel
import io.github.raghavsatyadev.cashbackpicker.ui.components.sheen
import io.github.raghavsatyadev.cashbackpicker.ui.components.shortIssuer
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Provides the active signed A2UI bundle from the Room-backed catalogue to any screen. */
val LocalA2uiBundle = compositionLocalOf<A2uiCatalogBundle?> { null }

private val A2uiInk = Color(0xFFF3F3F7)

/**
 * Fully dynamic Compose renderer for a validated [A2uiCardFaceTemplate]: draws the server-driven
 * angled gradient + motif surface and renders `template.root` via [RenderA2uiNode].
 */
@Composable
fun A2uiCardFaceContent(
  name: String,
  issuer: String,
  network: String,
  template: A2uiCardFaceTemplate,
  modifier: Modifier = Modifier,
  kind: CardKind = CardKind.CREDIT,
  portraitFallback: Boolean = false,
  size: CardArtSize = CardArtSize.M,
  sheen: Boolean = false,
  last4: String? = null,
  bordered: Boolean = true,
  shadowElevation: Dp = 0.dp,
  decorative: Boolean = false,
) {
  val portrait =
    when (template.orientation) {
      A2uiOrientation.PORTRAIT -> kind != CardKind.BANK_ACCOUNT
      A2uiOrientation.LANDSCAPE -> false
      A2uiOrientation.AUTO -> portraitFallback && kind != CardKind.BANK_ACCOUNT
    }
  val corner = size.effectiveCorner(portrait)
  val compact = size != CardArtSize.L
  val tiny = size == CardArtSize.XS
  val stops =
    remember(template.gradientStops, issuer) {
      template.gradientStops.map { hex -> Color(ArtColors.forCard(hex, issuer).toInt()) }
    }
  val angleRad = remember(template.gradientAngleDeg) { template.gradientAngleDeg * (PI / 180.0) }
  val renderContext =
    remember(compact, name, issuer, network, last4) {
      A2uiRenderContext(
        compact = compact,
        tokens =
          mapOf(
            "card.name" to name,
            "card.issuer" to issuer,
            "card.network" to network,
            "card.last4" to (last4?.takeIf { it.isNotBlank() }?.let { "•••• $it" } ?: ""),
          ),
      )
    }

  Box(
    modifier
      .aspectRatio(if (portrait) PORTRAIT_CARD_ASPECT else CARD_ASPECT)
      .then(if (decorative) Modifier else Modifier.semantics { contentDescription = name })
      .cardSurface(corner = corner, elevation = shadowElevation, hairline = bordered)
      .drawWithCache {
        val dx = (cos(angleRad) * this.size.width).toFloat()
        val dy = (sin(angleRad) * this.size.height).toFloat()
        val cx = this.size.width * 0.5f
        val cy = this.size.height * 0.5f
        val brush =
          Brush.linearGradient(
            colors = stops,
            start = Offset(cx - dx * 0.5f, cy - dy * 0.5f),
            end = Offset(cx + dx * 0.5f, cy + dy * 0.5f),
          )
        val splitPath =
          Path().apply {
            moveTo(this@drawWithCache.size.width * 0.52f, 0f)
            lineTo(this@drawWithCache.size.width, 0f)
            lineTo(this@drawWithCache.size.width, this@drawWithCache.size.height)
            lineTo(this@drawWithCache.size.width * 0.28f, this@drawWithCache.size.height)
            close()
          }
        onDrawBehind {
          drawRect(brush)
          when (template.motif) {
            CardMotif.PRISM -> {
              drawLine(
                color = A2uiInk.copy(alpha = 0.14f),
                start = Offset(this.size.width * 0.15f, 0f),
                end = Offset(this.size.width, this.size.height * 0.85f),
                strokeWidth = 2f,
              )
              drawLine(
                color = A2uiInk.copy(alpha = 0.09f),
                start = Offset(this.size.width * 0.45f, 0f),
                end = Offset(this.size.width, this.size.height * 0.55f),
                strokeWidth = 1.5f,
              )
            }
            CardMotif.METAL -> {
              val lines = if (compact) 6 else 12
              for (i in 1..lines) {
                val y = this.size.height * (i.toFloat() / (lines + 1))
                drawLine(
                  color = A2uiInk.copy(alpha = 0.06f),
                  start = Offset(0f, y),
                  end = Offset(this.size.width, y),
                  strokeWidth = 1f,
                )
              }
            }
            CardMotif.SPLIT -> drawPath(splitPath, color = stops.last().copy(alpha = 0.24f))
            CardMotif.CLASSIC ->
              drawCircle(
                color = A2uiInk.copy(alpha = 0.08f),
                radius = this.size.minDimension * 0.65f,
                center = Offset(this.size.width * 0.88f, this.size.height * 0.22f),
                style = Stroke(width = 1.5f),
              )
          }
        }
      }
      .then(if (sheen) Modifier.sheen() else Modifier)
  ) {
    if (tiny) return@Box
    if (size == CardArtSize.S) {
      val netBadge = remember(network, size, portrait) { compactNetworkLabel(network, size, portrait) }
      Text(
        shortIssuer(issuer),
        color = A2uiInk.copy(alpha = 0.96f),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.TopStart).padding(5.dp),
      )
      Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = A2uiInk.copy(alpha = 0.18f),
        contentColor = A2uiInk,
        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
      ) {
        Text(
          netBadge,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
      }
      return@Box
    }
    val pad = if (compact) 10.dp else 18.dp
    RenderA2uiNode(
      node = template.root,
      context = renderContext,
      modifier = Modifier.fillMaxSize().padding(pad),
    )
  }
}

private val sampleFaceRoot =
  A2uiNode.ColumnNode(
    align = A2uiAlign.SPACE_BETWEEN,
    fillHeight = true,
    children =
      listOf(
        A2uiNode.RowNode(
          align = A2uiAlign.SPACE_BETWEEN,
          children =
            listOf(
              A2uiNode.TextNode(
                text = "{{card.issuer}}",
                role = A2uiTextRole.OVERLINE,
                tone = A2uiTone.ON_CARD_MUTED,
                weight = A2uiFontWeight.SEMIBOLD,
                uppercase = true,
                maxLines = 1,
                weightInRow = 1f,
              ),
              A2uiNode.BadgeNode("Up to 10%", tone = A2uiTone.TERTIARY, hideCompact = true),
            ),
        ),
        A2uiNode.ColumnNode(
          spacingDp = 6,
          children =
            listOf(
              A2uiNode.EmvChipNode(hideCompact = true),
              A2uiNode.TextNode(
                text = "{{card.name}}",
                role = A2uiTextRole.TITLE,
                tone = A2uiTone.ON_CARD,
                weight = A2uiFontWeight.BOLD,
                maxLines = 1,
              ),
              A2uiNode.TextNode(
                text = "{{card.last4}}",
                role = A2uiTextRole.CAPTION,
                tone = A2uiTone.ON_CARD_MUTED,
                maxLines = 1,
              ),
            ),
        ),
        A2uiNode.RowNode(
          align = A2uiAlign.END,
          children =
            listOf(
              A2uiNode.TextNode(
                text = "{{card.network}}",
                role = A2uiTextRole.CAPTION,
                tone = A2uiTone.ON_CARD,
                weight = A2uiFontWeight.BOLD,
                maxLines = 1,
              )
            ),
        ),
      ),
  )

@Preview(showBackground = true)
@Composable
private fun A2uiCardFaceLightPreview() {
  PreviewHost(dark = false) {
    Box(Modifier.padding(16.dp).width(320.dp)) {
      A2uiCardFaceContent(
        name = "Swiggy BLCK HDFC Bank",
        issuer = "HDFC Bank",
        network = "Mastercard",
        template =
          A2uiCardFaceTemplate(
            orientation = A2uiOrientation.LANDSCAPE,
            gradientStops = listOf("#0B0B0D", "#18181D"),
            motif = CardMotif.METAL,
            root = sampleFaceRoot,
          ),
        size = CardArtSize.L,
        last4 = "4821",
      )
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun A2uiCardFaceDarkPreview() {
  PreviewHost(dark = true) {
    Box(Modifier.padding(16.dp).width(196.dp)) {
      A2uiCardFaceContent(
        name = "HSBC Live+",
        issuer = "HSBC",
        network = "Visa",
        template =
          A2uiCardFaceTemplate(
            orientation = A2uiOrientation.PORTRAIT,
            gradientStops = listOf("#1B1B1F", "#7A2034"),
            motif = CardMotif.SPLIT,
            root = sampleFaceRoot,
          ),
        size = CardArtSize.L,
      )
    }
  }
}
