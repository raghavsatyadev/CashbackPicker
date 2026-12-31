package io.github.raghavsatyadev.cashbackpicker.a2ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyBar
import io.github.raghavsatyadev.appkit.energy.EnergyDivider
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost

private val CardInk = Color(0xFFF3F3F7)
private val LightCardInk = Color(0xFF11140E)

/** Runtime template values substituted into `{{token}}` placeholders inside dynamic A2UI text nodes. */
@Immutable
data class A2uiRenderContext(
  val compact: Boolean = false,
  val tokens: Map<String, String> = emptyMap(),
) {
  fun resolve(raw: String): String {
    if (!raw.contains("{{")) return raw
    var out = raw
    tokens.forEach { (k, v) -> out = out.replace("{{$k}}", v) }
    return out
  }
}

/** Deterministic Compose renderer for a validated dynamic [A2uiNode] tree. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RenderA2uiNode(
  node: A2uiNode,
  context: A2uiRenderContext = A2uiRenderContext(),
  modifier: Modifier = Modifier,
) {
  val s = MaterialTheme.colorScheme
  when (node) {
    is A2uiNode.ColumnNode -> {
      val vArr =
        if (node.align == A2uiAlign.SPACE_BETWEEN) Arrangement.SpaceBetween
        else Arrangement.spacedBy((if (context.compact) (node.spacingDp * 0.6f).toInt() else node.spacingDp).dp)
      val hAlign =
        when (node.align) {
          A2uiAlign.CENTER -> Alignment.CenterHorizontally
          A2uiAlign.END -> Alignment.End
          else -> Alignment.Start
        }
      Column(
        modifier =
          modifier
            .fillMaxWidth()
            .then(if (node.fillHeight) Modifier.fillMaxHeight() else Modifier)
            .padding(node.paddingDp.dp),
        verticalArrangement = vArr,
        horizontalAlignment = hAlign,
      ) {
        node.children.forEach { child ->
          if (child is A2uiNode.SpacerNode && child.flex) {
            Spacer(Modifier.weight(1f))
          } else {
            RenderA2uiNode(child, context)
          }
        }
      }
    }

    is A2uiNode.RowNode -> {
      val hArr =
        when (node.align) {
          A2uiAlign.SPACE_BETWEEN -> Arrangement.SpaceBetween
          A2uiAlign.CENTER -> Arrangement.spacedBy(node.spacingDp.dp, Alignment.CenterHorizontally)
          A2uiAlign.END -> Arrangement.spacedBy(node.spacingDp.dp, Alignment.End)
          A2uiAlign.START -> Arrangement.spacedBy(node.spacingDp.dp)
        }
      Row(
        modifier = modifier.fillMaxWidth().padding(node.paddingDp.dp),
        horizontalArrangement = hArr,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        node.children.forEach { child ->
          val childMod =
            when {
              child is A2uiNode.SpacerNode && child.flex -> Modifier.weight(1f)
              child is A2uiNode.TextNode && child.weightInRow > 0f -> Modifier.weight(child.weightInRow)
              else -> Modifier
            }
          RenderA2uiNode(child, context, childMod)
        }
      }
    }

    is A2uiNode.CardNode -> {
      val (hue, container) =
        when (node.tone) {
          A2uiTone.PRIMARY -> EnergyHue.Emerald to s.surfaceContainerLow
          A2uiTone.SECONDARY -> EnergyHue.Cobalt to s.surfaceContainerLow
          A2uiTone.TERTIARY -> EnergyHue.Gold to s.surfaceContainerLow
          A2uiTone.NEUTRAL -> null to s.surfaceContainerLow
          A2uiTone.ON_CARD, A2uiTone.ON_CARD_MUTED -> null to Color(0xFF1B1B1F).copy(alpha = 0.72f)
          A2uiTone.ON_LIGHT_CARD, A2uiTone.ON_LIGHT_CARD_MUTED -> null to Color(0xFF11140E).copy(alpha = 0.10f)
        }
      GlassPanel(
        shape = RoundedCornerShape(node.cornerDp.dp),
        color = container,
        hue = hue,
        glow = { if (hue != null) 0.55f else 0f },
        modifier = modifier.fillMaxWidth(),
      ) {
        Column(Modifier.padding(node.paddingDp.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          node.children.forEach { child -> RenderA2uiNode(child, context) }
        }
      }
    }

    is A2uiNode.TextNode -> {
      val resolved = context.resolve(node.text).let { if (node.uppercase) it.uppercase() else it }
      if (resolved.isBlank()) return
      val baseStyle =
        when (node.role) {
          A2uiTextRole.OVERLINE ->
            if (context.compact) MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp)
            else MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp)
          A2uiTextRole.CAPTION -> MaterialTheme.typography.bodySmall
          A2uiTextRole.BODY -> MaterialTheme.typography.bodyMedium
          A2uiTextRole.TITLE ->
            if (context.compact) MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp)
            else MaterialTheme.typography.titleMedium
          A2uiTextRole.HEADLINE ->
            if (context.compact) MaterialTheme.typography.titleSmall
            else MaterialTheme.typography.headlineSmall
        }
      val style =
        baseStyle.copy(
          fontWeight =
            when (node.weight) {
              A2uiFontWeight.NORMAL -> FontWeight.Normal
              A2uiFontWeight.MEDIUM -> FontWeight.Medium
              A2uiFontWeight.SEMIBOLD -> FontWeight.SemiBold
              A2uiFontWeight.BOLD -> FontWeight.Bold
            },
          fontFeatureSettings = if (node.tabular) "tnum" else null,
        )
      val color =
        when (node.tone) {
          A2uiTone.PRIMARY -> s.primary
          A2uiTone.SECONDARY -> s.secondary
          A2uiTone.TERTIARY -> s.tertiary
          A2uiTone.NEUTRAL -> s.onSurface
          A2uiTone.ON_CARD -> CardInk
          A2uiTone.ON_CARD_MUTED -> CardInk.copy(alpha = 0.82f)
          A2uiTone.ON_LIGHT_CARD -> LightCardInk
          A2uiTone.ON_LIGHT_CARD_MUTED -> LightCardInk.copy(alpha = 0.78f)
        }
      Text(
        text = resolved,
        style = style,
        color = color,
        maxLines = node.maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
      )
    }

    is A2uiNode.BadgeNode -> {
      if (node.hideCompact && context.compact) return
      val resolved = context.resolve(node.label)
      if (resolved.isBlank()) return
      when (node.tone) {
        A2uiTone.ON_CARD, A2uiTone.ON_CARD_MUTED -> {
          Box(
            modifier = modifier.clip(RoundedCornerShape(999.dp)).background(Color(0xFF1B1B1F).copy(alpha = 0.72f))
              .padding(horizontal = 8.dp, vertical = 3.dp)
          ) {
            Text(resolved, color = CardInk, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
          }
        }
        A2uiTone.ON_LIGHT_CARD, A2uiTone.ON_LIGHT_CARD_MUTED -> {
          Box(
            modifier = modifier.clip(RoundedCornerShape(999.dp)).background(Color(0xFF11140E).copy(alpha = 0.14f))
              .padding(horizontal = 8.dp, vertical = 3.dp)
          ) {
            Text(resolved, color = LightCardInk, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
          }
        }
        else -> {
          val badgeHue =
            when (node.tone) {
              A2uiTone.PRIMARY -> EnergyHue.Emerald
              A2uiTone.SECONDARY -> EnergyHue.Cobalt
              A2uiTone.TERTIARY -> EnergyHue.Gold
              else -> null
            }
          EnergyBadge(hue = badgeHue, filled = node.tone == A2uiTone.TERTIARY, modifier = modifier) {
            Text(resolved, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
          }
        }
      }
    }

    is A2uiNode.ChipFlowNode -> {
      FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        node.chips.forEach { chip ->
          EnergyBadge {
            Text(context.resolve(chip), style = MaterialTheme.typography.labelMedium)
          }
        }
      }
    }

    is A2uiNode.KeyValueRowNode -> {
      val valueColor =
        when (node.valueTone) {
          A2uiTone.PRIMARY -> s.primary
          A2uiTone.TERTIARY -> s.tertiary
          A2uiTone.SECONDARY -> s.secondary
          else -> s.onSurface
        }
      Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          context.resolve(node.label),
          style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
          color = s.onSurfaceVariant,
          modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Text(
          context.resolve(node.value),
          style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.SemiBold,
          color = valueColor,
        )
      }
    }

    is A2uiNode.ProgressNode -> {
      Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(context.resolve(node.label), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
          Text(
            context.resolve(node.valueLabel),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = s.primary,
          )
        }
        EnergyBar(progress = { node.progress.coerceIn(0f, 1f) }, hue = EnergyHue.Emerald, modifier = Modifier.fillMaxWidth())
      }
    }

    is A2uiNode.EmvChipNode -> {
      if (node.hideCompact && context.compact) return
      Box(
        modifier = modifier.width(34.dp).height(24.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFD8B86A).copy(alpha = 0.88f))
      )
    }

    A2uiNode.DividerNode -> EnergyDivider(modifier = modifier)

    is A2uiNode.SpacerNode -> Spacer(modifier.height(node.sizeDp.dp).width(node.sizeDp.dp))
  }
}

private val sampleDynamicNode =
  A2uiNode.CardNode(
    tone = A2uiTone.NEUTRAL,
    children =
      listOf(
        A2uiNode.RowNode(
          align = A2uiAlign.SPACE_BETWEEN,
          children =
            listOf(
              A2uiNode.TextNode("Swiggy Spends", role = A2uiTextRole.TITLE, weight = A2uiFontWeight.SEMIBOLD, weightInRow = 1f),
              A2uiNode.BadgeNode("10% back", tone = A2uiTone.TERTIARY),
            ),
        ),
        A2uiNode.KeyValueRowNode("Cap per cycle", "₹1,500", valueTone = A2uiTone.PRIMARY),
        A2uiNode.DividerNode,
        A2uiNode.ChipFlowNode(listOf("Fuel", "Rent", "Wallet load")),
      ),
  )

@Preview(showBackground = true)
@Composable
private fun A2uiNodeRendererLightPreview() {
  PreviewHost(dark = false) {
    Column(Modifier.padding(16.dp)) { RenderA2uiNode(sampleDynamicNode) }
  }
}

@Preview(showBackground = true)
@Composable
private fun A2uiNodeRendererDarkPreview() {
  PreviewHost(dark = true) {
    Column(Modifier.padding(16.dp)) { RenderA2uiNode(sampleDynamicNode) }
  }
}
