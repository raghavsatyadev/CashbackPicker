package io.github.raghavsatyadev.cashbackpicker.a2ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import io.github.raghavsatyadev.cashbackpicker.ui.components.sheen
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Provides the active signed A2UI bundle from the Room-backed catalogue to any screen. */
val LocalA2uiBundle = compositionLocalOf<A2uiCatalogBundle?> { null }

private val A2uiInk = Color(0xFFF3F3F7)

/**
 * Deterministic Compose renderer for a validated [A2uiCardFaceTemplate]. Renders only whitelisted
 * primitives: angled multi-stop gradient, motif vector overlay, typography slots, and tonal badges.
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
            CardMotif.SPLIT -> {
              drawPath(splitPath, color = stops.last().copy(alpha = 0.24f))
            }
            CardMotif.CLASSIC -> {
              drawCircle(
                color = A2uiInk.copy(alpha = 0.08f),
                radius = this.size.minDimension * 0.65f,
                center = Offset(this.size.width * 0.88f, this.size.height * 0.22f),
                style = Stroke(width = 1.5f),
              )
            }
          }
        }
      }
      .then(if (sheen) Modifier.sheen() else Modifier)
  ) {
    if (tiny) return@Box
    val pad = if (compact) 10.dp else 18.dp
    val topEndBadges = template.badges.filter { it.slot == A2uiBadgeSlot.TOP_END }
    val bottomStartBadges = template.badges.filter { it.slot == A2uiBadgeSlot.BOTTOM_START }
    val bottomEndBadges = template.badges.filter { it.slot == A2uiBadgeSlot.BOTTOM_END }

    Column(
      Modifier.fillMaxSize().padding(pad),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Text(
          issuer.uppercase(),
          color = A2uiInk.copy(alpha = 0.84f),
          fontSize = scaleFont(template.typography.issuerScale, compact, baseCompact = 8f, baseLarge = 11f),
          fontWeight = FontWeight.SemiBold,
          letterSpacing = 0.8.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (!compact && topEndBadges.isNotEmpty()) {
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            topEndBadges.forEach { A2uiBadgeChip(it) }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp)) {
        if (template.typography.showChip && !compact && kind != CardKind.BANK_ACCOUNT) {
          Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color(0xFFD8B86A).copy(alpha = 0.88f),
            modifier = Modifier.width(34.dp).height(24.dp),
          ) {}
        }
        Text(
          name,
          color = A2uiInk,
          fontSize = scaleFont(template.typography.nameScale, compact, baseCompact = 11f, baseLarge = 17f),
          fontWeight = FontWeight.Bold,
          maxLines = if (portrait) 2 else 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!compact && template.typography.showLast4 && !last4.isNullOrBlank()) {
          Text(
            "•••• $last4",
            color = A2uiInk.copy(alpha = 0.82f),
            fontSize = 12.sp,
            letterSpacing = 1.2.sp,
          )
        }
      }

      Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
      ) {
        if (!compact && bottomStartBadges.isNotEmpty()) {
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            bottomStartBadges.forEach { A2uiBadgeChip(it) }
          }
        } else {
          Spacer(Modifier.width(1.dp))
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (!compact && bottomEndBadges.isNotEmpty()) {
            bottomEndBadges.forEach { A2uiBadgeChip(it) }
          }
          Text(
            network,
            color = A2uiInk.copy(alpha = 0.92f),
            fontSize = scaleFont(template.typography.networkScale, compact, baseCompact = 8f, baseLarge = 12f),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
          )
        }
      }
    }
  }
}

private fun scaleFont(
  scale: A2uiTypographyScale,
  compact: Boolean,
  baseCompact: Float,
  baseLarge: Float,
) =
  (if (compact) baseCompact else baseLarge).let { base ->
    when (scale) {
      A2uiTypographyScale.COMPACT -> (base * 0.88f).sp
      A2uiTypographyScale.STANDARD -> base.sp
      A2uiTypographyScale.PROMINENT -> (base * 1.14f).sp
    }
  }

@Composable
private fun A2uiBadgeChip(badge: A2uiBadge) {
  val bg =
    when (badge.tone) {
      A2uiTone.PRIMARY -> Color(0xFF5E5B7D).copy(alpha = 0.88f)
      A2uiTone.SECONDARY -> Color(0xFF2B2A35).copy(alpha = 0.88f)
      A2uiTone.TERTIARY -> Color(0xFFE0A100).copy(alpha = 0.92f)
      A2uiTone.NEUTRAL -> Color(0xFF1B1B1F).copy(alpha = 0.72f)
    }
  val fg = if (badge.tone == A2uiTone.TERTIARY) Color(0xFF1B1B1F) else A2uiInk
  Surface(shape = RoundedCornerShape(999.dp), color = bg) {
    Text(
      badge.label,
      color = fg,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

private val sampleA2uiFace =
  A2uiCardFaceTemplate(
    orientation = A2uiOrientation.LANDSCAPE,
    gradientStops = listOf("#231942", "#5E5B7D", "#1B1B1F"),
    gradientAngleDeg = 135f,
    motif = CardMotif.PRISM,
    badges = listOf(A2uiBadge(A2uiBadgeSlot.TOP_END, "UPI 5%", A2uiTone.TERTIARY)),
    typography = A2uiTypographySlots(nameScale = A2uiTypographyScale.PROMINENT),
  )

@Preview(showBackground = true)
@Composable
private fun A2uiCardFaceLightPreview() {
  PreviewHost(dark = false) {
    Box(Modifier.padding(16.dp).width(320.dp)) {
      A2uiCardFaceContent(
        name = "Tata Neu Infinity RuPay",
        issuer = "HDFC Bank",
        network = "RuPay",
        template = sampleA2uiFace,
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
        name = "HSBC Live+ RuPay",
        issuer = "HSBC",
        network = "RuPay",
        template =
          sampleA2uiFace.copy(
            orientation = A2uiOrientation.PORTRAIT,
            gradientStops = listOf("#1B1B1F", "#7A2034"),
            motif = CardMotif.SPLIT,
            badges = listOf(A2uiBadge(A2uiBadgeSlot.TOP_END, "Portrait", A2uiTone.PRIMARY)),
          ),
        size = CardArtSize.L,
      )
    }
  }
}
