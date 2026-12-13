package io.github.raghavsatyadev.cashbackpicker.a2ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost

/**
 * Fully dynamic Compose renderer for a validated [A2uiCardDetailTemplate]: walks `template.root`
 * using [RenderA2uiNode].
 */
@Composable
fun A2uiCardDetailContent(
  template: A2uiCardDetailTemplate,
  modifier: Modifier = Modifier,
  context: A2uiRenderContext = A2uiRenderContext(),
) {
  RenderA2uiNode(
    node = template.root,
    context = context,
    modifier = modifier.fillMaxWidth(),
  )
}

private val sampleA2uiDetail =
  A2uiCardDetailTemplate(
    root =
      A2uiNode.ColumnNode(
        spacingDp = 12,
        children =
          listOf(
            A2uiNode.CardNode(
              tone = A2uiTone.TERTIARY,
              children =
                listOf(
                  A2uiNode.RowNode(
                    align = A2uiAlign.SPACE_BETWEEN,
                    children =
                      listOf(
                        A2uiNode.TextNode(
                          "Swiggy Food, Instamart & Dineout",
                          role = A2uiTextRole.TITLE,
                          weight = A2uiFontWeight.SEMIBOLD,
                          weightInRow = 1f,
                        ),
                        A2uiNode.TextNode(
                          "10%",
                          role = A2uiTextRole.HEADLINE,
                          weight = A2uiFontWeight.BOLD,
                          tabular = true,
                        ),
                      ),
                  ),
                  A2uiNode.TextNode("Min spend ₹249 · capped at ₹1,500 per cycle", role = A2uiTextRole.CAPTION),
                ),
            ),
            A2uiNode.CardNode(
              tone = A2uiTone.NEUTRAL,
              children =
                listOf(
                  A2uiNode.TextNode("Reward Caps", role = A2uiTextRole.TITLE, weight = A2uiFontWeight.SEMIBOLD),
                  A2uiNode.KeyValueRowNode("Swiggy 10%", "₹1,500 / cycle"),
                  A2uiNode.DividerNode,
                  A2uiNode.KeyValueRowNode("Online 5%", "₹1,500 / cycle"),
                  A2uiNode.DividerNode,
                  A2uiNode.KeyValueRowNode("Other 1%", "₹500 / cycle"),
                ),
            ),
            A2uiNode.ChipFlowNode(listOf("Fuel", "Rent", "Wallet load", "Insurance")),
          ),
      )
  )

@Preview(showBackground = true)
@Composable
private fun A2uiCardDetailLightPreview() {
  PreviewHost(dark = false) {
    Column(Modifier.padding(16.dp)) { A2uiCardDetailContent(sampleA2uiDetail) }
  }
}

@Preview(showBackground = true)
@Composable
private fun A2uiCardDetailDarkPreview() {
  PreviewHost(dark = true) {
    Column(Modifier.padding(16.dp)) { A2uiCardDetailContent(sampleA2uiDetail) }
  }
}
