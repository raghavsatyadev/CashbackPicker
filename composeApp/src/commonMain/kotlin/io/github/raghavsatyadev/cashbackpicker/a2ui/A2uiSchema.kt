package io.github.raghavsatyadev.cashbackpicker.a2ui

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.rules.CardMotif
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val A2UI_SCHEMA_VERSION = 2

@Serializable
enum class A2uiOrientation {
  AUTO,
  LANDSCAPE,
  PORTRAIT,
}

@Serializable
enum class A2uiTone {
  PRIMARY,
  SECONDARY,
  TERTIARY,
  NEUTRAL,
  ON_CARD,
  ON_CARD_MUTED,
  ON_LIGHT_CARD,
  ON_LIGHT_CARD_MUTED,
}

@Serializable
enum class A2uiAlign {
  START,
  CENTER,
  END,
  SPACE_BETWEEN,
}

@Serializable
enum class A2uiTextRole {
  OVERLINE,
  CAPTION,
  BODY,
  TITLE,
  HEADLINE,
}

@Serializable
enum class A2uiFontWeight {
  NORMAL,
  MEDIUM,
  SEMIBOLD,
  BOLD,
}

/**
 * Fully dynamic, bounded, whitelisted Compose UI node tree signed inside the catalogue envelope.
 * Never permits arbitrary code, URLs, or scripts; invalid trees fall back to native composables.
 */
@Immutable
@Serializable
sealed interface A2uiNode {
  @Immutable
  @Serializable
  @SerialName("column")
  data class ColumnNode(
    val spacingDp: Int = 8,
    val paddingDp: Int = 0,
    val align: A2uiAlign = A2uiAlign.START,
    val fillHeight: Boolean = false,
    val children: List<A2uiNode> = emptyList(),
  ) : A2uiNode

  @Immutable
  @Serializable
  @SerialName("row")
  data class RowNode(
    val spacingDp: Int = 8,
    val paddingDp: Int = 0,
    val align: A2uiAlign = A2uiAlign.START,
    val children: List<A2uiNode> = emptyList(),
  ) : A2uiNode

  @Immutable
  @Serializable
  @SerialName("card")
  data class CardNode(
    val tone: A2uiTone = A2uiTone.NEUTRAL,
    val cornerDp: Int = 24,
    val paddingDp: Int = 16,
    val children: List<A2uiNode> = emptyList(),
  ) : A2uiNode

  @Immutable
  @Serializable
  @SerialName("text")
  data class TextNode(
    val text: String,
    val role: A2uiTextRole = A2uiTextRole.BODY,
    val tone: A2uiTone = A2uiTone.NEUTRAL,
    val weight: A2uiFontWeight = A2uiFontWeight.NORMAL,
    val maxLines: Int = 3,
    val tabular: Boolean = false,
    val uppercase: Boolean = false,
    val weightInRow: Float = 0f,
  ) : A2uiNode

  @Immutable
  @Serializable
  @SerialName("badge")
  data class BadgeNode(
    val label: String,
    val tone: A2uiTone = A2uiTone.TERTIARY,
    val hideCompact: Boolean = false,
  ) : A2uiNode

  @Immutable
  @Serializable
  @SerialName("chip_flow")
  data class ChipFlowNode(
    val chips: List<String>,
    val tone: A2uiTone = A2uiTone.NEUTRAL,
  ) : A2uiNode

  @Immutable
  @Serializable
  @SerialName("kv_row")
  data class KeyValueRowNode(
    val label: String,
    val value: String,
    val valueTone: A2uiTone = A2uiTone.PRIMARY,
  ) : A2uiNode

  @Immutable
  @Serializable
  @SerialName("progress")
  data class ProgressNode(
    val label: String,
    val valueLabel: String,
    val progress: Float,
  ) : A2uiNode

  @Immutable
  @Serializable
  @SerialName("emv_chip")
  data class EmvChipNode(val hideCompact: Boolean = true) : A2uiNode

  @Immutable
  @Serializable
  @SerialName("divider")
  data object DividerNode : A2uiNode

  @Immutable
  @Serializable
  @SerialName("spacer")
  data class SpacerNode(val sizeDp: Int = 8, val flex: Boolean = false) : A2uiNode
}

@Immutable
@Serializable
data class A2uiCardFaceTemplate(
  val schemaVersion: Int = A2UI_SCHEMA_VERSION,
  val orientation: A2uiOrientation = A2uiOrientation.AUTO,
  val overrideBundledArt: Boolean = false,
  val gradientStops: List<String> = emptyList(),
  val gradientAngleDeg: Float = 135f,
  val motif: CardMotif = CardMotif.CLASSIC,
  val root: A2uiNode,
)

@Immutable
@Serializable
data class A2uiCardDetailTemplate(
  val schemaVersion: Int = A2UI_SCHEMA_VERSION,
  val root: A2uiNode,
)

/** Signed A2UI v2 templates keyed by `cardId` (or `"default"` for a catalogue-wide fallback). */
@Immutable
@Serializable
data class A2uiCatalogBundle(
  val schemaVersion: Int = A2UI_SCHEMA_VERSION,
  val cardFaces: Map<String, A2uiCardFaceTemplate> = emptyMap(),
  val cardDetails: Map<String, A2uiCardDetailTemplate> = emptyMap(),
)

/** Strict recursive schema & safety validator; returns null on any violation so native fallback runs. */
object A2uiValidator {
  private const val MAX_DEPTH = 6
  private const val MAX_NODES = 64
  private val HEX_COLOR = Regex("^#[0-9A-Fa-f]{6}$")
  private val FORBIDDEN_TOKENS = listOf("http://", "https://", "javascript:", "data:", "<script", "</script")

  private fun isSafeText(text: String, maxLen: Int): Boolean {
    if (text.length > maxLen) return false
    if (text.any { it.code < 0x20 && it != '\n' }) return false
    val lower = text.lowercase()
    return FORBIDDEN_TOKENS.none { lower.contains(it) }
  }

  private fun validateTree(root: A2uiNode): Boolean {
    var count = 0
    fun walk(node: A2uiNode, depth: Int): Boolean {
      if (depth > MAX_DEPTH) return false
      count++
      if (count > MAX_NODES) return false
      return when (node) {
        is A2uiNode.ColumnNode ->
          node.spacingDp in 0..32 &&
            node.paddingDp in 0..32 &&
            node.children.size <= 24 &&
            node.children.all { walk(it, depth + 1) }
        is A2uiNode.RowNode ->
          node.spacingDp in 0..32 &&
            node.paddingDp in 0..32 &&
            node.children.size <= 12 &&
            node.children.all { walk(it, depth + 1) }
        is A2uiNode.CardNode ->
          node.cornerDp in 0..40 &&
            node.paddingDp in 0..32 &&
            node.children.size <= 20 &&
            node.children.all { walk(it, depth + 1) }
        is A2uiNode.TextNode ->
          isSafeText(node.text, 240) &&
            node.maxLines in 1..6 &&
            node.weightInRow.isFinite() &&
            node.weightInRow in 0f..4f
        is A2uiNode.BadgeNode -> node.label.isNotBlank() && isSafeText(node.label, 32)
        is A2uiNode.ChipFlowNode ->
          node.chips.isNotEmpty() &&
            node.chips.size <= 20 &&
            node.chips.all { it.isNotBlank() && isSafeText(it, 48) }
        is A2uiNode.KeyValueRowNode ->
          node.label.isNotBlank() &&
            isSafeText(node.label, 80) &&
            node.value.isNotBlank() &&
            isSafeText(node.value, 48)
        is A2uiNode.ProgressNode ->
          node.label.isNotBlank() &&
            isSafeText(node.label, 80) &&
            isSafeText(node.valueLabel, 48) &&
            node.progress.isFinite() &&
            node.progress in 0f..1f
        is A2uiNode.EmvChipNode -> true
        A2uiNode.DividerNode -> true
        is A2uiNode.SpacerNode -> node.sizeDp in 0..48
      }
    }
    return walk(root, 0)
  }

  fun validateFace(template: A2uiCardFaceTemplate?): A2uiCardFaceTemplate? {
    if (template == null) return null
    if (template.schemaVersion != A2UI_SCHEMA_VERSION) return null
    if (template.gradientStops.size !in 2..4) return null
    if (!template.gradientStops.all { HEX_COLOR.matches(it) }) return null
    if (!template.gradientAngleDeg.isFinite() || template.gradientAngleDeg !in 0f..360f) return null
    return if (validateTree(template.root)) template else null
  }

  fun validateDetail(template: A2uiCardDetailTemplate?): A2uiCardDetailTemplate? {
    if (template == null) return null
    if (template.schemaVersion != A2UI_SCHEMA_VERSION) return null
    return if (validateTree(template.root)) template else null
  }
}
