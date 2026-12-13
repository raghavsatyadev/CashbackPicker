package io.github.raghavsatyadev.cashbackpicker.a2ui

import androidx.compose.runtime.Immutable
import io.github.raghavsatyadev.cashbackpicker.rules.CardMotif
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val A2UI_SCHEMA_VERSION = 1

@Serializable
enum class A2uiOrientation {
  AUTO,
  LANDSCAPE,
  PORTRAIT,
}

@Serializable
enum class A2uiBadgeSlot {
  TOP_END,
  BOTTOM_START,
  BOTTOM_END,
}

@Serializable
enum class A2uiTone {
  PRIMARY,
  SECONDARY,
  TERTIARY,
  NEUTRAL,
}

@Serializable
enum class A2uiTypographyScale {
  COMPACT,
  STANDARD,
  PROMINENT,
}

@Immutable
@Serializable
data class A2uiBadge(
  val slot: A2uiBadgeSlot = A2uiBadgeSlot.TOP_END,
  val label: String,
  val tone: A2uiTone = A2uiTone.NEUTRAL,
)

@Immutable
@Serializable
data class A2uiTypographySlots(
  val issuerScale: A2uiTypographyScale = A2uiTypographyScale.STANDARD,
  val nameScale: A2uiTypographyScale = A2uiTypographyScale.STANDARD,
  val networkScale: A2uiTypographyScale = A2uiTypographyScale.STANDARD,
  val showChip: Boolean = true,
  val showLast4: Boolean = true,
)

/**
 * Bounded, server-driven card face layout signed inside the catalogue envelope. Only whitelisted
 * Compose primitives are permitted; invalid templates fall back to native `CardArt`.
 */
@Immutable
@Serializable
data class A2uiCardFaceTemplate(
  val schemaVersion: Int = A2UI_SCHEMA_VERSION,
  val orientation: A2uiOrientation = A2uiOrientation.AUTO,
  val gradientStops: List<String> = emptyList(),
  val gradientAngleDeg: Float = 135f,
  val motif: CardMotif = CardMotif.CLASSIC,
  val badges: List<A2uiBadge> = emptyList(),
  val typography: A2uiTypographySlots = A2uiTypographySlots(),
)

@Immutable
@Serializable
data class A2uiTierRow(
  val thresholdLabel: String,
  val rateLabel: String,
)

/** Whitelisted, non-executable card detail sections rendered deterministically in Compose. */
@Immutable
@Serializable
sealed interface A2uiDetailSection {
  @Immutable
  @Serializable
  @SerialName("rate_callout")
  data class RateCallout(
    val title: String,
    val rateText: String,
    val subtitle: String? = null,
    val tone: A2uiTone = A2uiTone.PRIMARY,
  ) : A2uiDetailSection

  @Immutable
  @Serializable
  @SerialName("cap_progress")
  data class CapProgress(
    val title: String,
    val capLabel: String,
    val periodLabel: String,
    val sharedHint: String? = null,
  ) : A2uiDetailSection

  @Immutable
  @Serializable
  @SerialName("tier_table")
  data class TierTable(
    val title: String,
    val rows: List<A2uiTierRow>,
    val retroactiveNote: String? = null,
  ) : A2uiDetailSection

  @Immutable
  @Serializable
  @SerialName("excluded_mcc_chips")
  data class ExcludedMccChips(
    val title: String,
    val categories: List<String> = emptyList(),
    val mccCount: Int = 0,
  ) : A2uiDetailSection

  @Immutable
  @Serializable
  @SerialName("terms_metadata")
  data class TermsMetadata(
    val sourceHost: String? = null,
    val checkedOn: String? = null,
    val verified: Boolean = false,
    val disclaimer: String? = null,
  ) : A2uiDetailSection
}

@Immutable
@Serializable
data class A2uiCardDetailTemplate(
  val schemaVersion: Int = A2UI_SCHEMA_VERSION,
  val sections: List<A2uiDetailSection> = emptyList(),
)

/** Signed A2UI templates keyed by `cardId` (or `"default"` for a catalogue-wide fallback). */
@Immutable
@Serializable
data class A2uiCatalogBundle(
  val schemaVersion: Int = A2UI_SCHEMA_VERSION,
  val cardFaces: Map<String, A2uiCardFaceTemplate> = emptyMap(),
  val cardDetails: Map<String, A2uiCardDetailTemplate> = emptyMap(),
)

/** Strict schema & safety validator: returns null on any violation so native Compose fallback runs. */
object A2uiValidator {
  private val HEX_COLOR = Regex("^#[0-9A-Fa-f]{6}$")
  private val HOST_ONLY = Regex("^[a-zA-Z0-9.-]{1,120}$")
  private val FORBIDDEN_TOKENS = listOf("http://", "https://", "javascript:", "data:", "<script", "</script")

  private fun isSafeText(text: String, maxLen: Int): Boolean {
    if (text.isBlank() || text.length > maxLen) return false
    if (text.any { it.code < 0x20 && it != '\n' }) return false
    val lower = text.lowercase()
    return FORBIDDEN_TOKENS.none { lower.contains(it) }
  }

  fun validateFace(template: A2uiCardFaceTemplate?): A2uiCardFaceTemplate? {
    if (template == null) return null
    if (template.schemaVersion != A2UI_SCHEMA_VERSION) return null
    if (template.gradientStops.size !in 2..4) return null
    if (!template.gradientStops.all { HEX_COLOR.matches(it) }) return null
    if (!template.gradientAngleDeg.isFinite() || template.gradientAngleDeg !in 0f..360f) return null
    if (template.badges.size > 3) return null
    if (template.badges.any { !isSafeText(it.label, 24) }) return null
    return template
  }

  fun validateDetail(template: A2uiCardDetailTemplate?): A2uiCardDetailTemplate? {
    if (template == null) return null
    if (template.schemaVersion != A2UI_SCHEMA_VERSION) return null
    if (template.sections.isEmpty() || template.sections.size > 12) return null
    val allValid =
      template.sections.all { section ->
        when (section) {
          is A2uiDetailSection.RateCallout ->
            isSafeText(section.title, 80) &&
              isSafeText(section.rateText, 24) &&
              (section.subtitle == null || isSafeText(section.subtitle, 160))
          is A2uiDetailSection.CapProgress ->
            isSafeText(section.title, 80) &&
              isSafeText(section.capLabel, 48) &&
              isSafeText(section.periodLabel, 48) &&
              (section.sharedHint == null || isSafeText(section.sharedHint, 140))
          is A2uiDetailSection.TierTable ->
            isSafeText(section.title, 80) &&
              section.rows.isNotEmpty() &&
              section.rows.size <= 8 &&
              section.rows.all { isSafeText(it.thresholdLabel, 48) && isSafeText(it.rateLabel, 24) } &&
              (section.retroactiveNote == null || isSafeText(section.retroactiveNote, 160))
          is A2uiDetailSection.ExcludedMccChips ->
            isSafeText(section.title, 80) &&
              section.categories.size <= 16 &&
              section.categories.all { isSafeText(it, 40) } &&
              section.mccCount in 0..500 &&
              (section.categories.isNotEmpty() || section.mccCount > 0)
          is A2uiDetailSection.TermsMetadata ->
            (section.sourceHost == null || HOST_ONLY.matches(section.sourceHost)) &&
              (section.checkedOn == null || isSafeText(section.checkedOn, 24)) &&
              (section.disclaimer == null || isSafeText(section.disclaimer, 240))
        }
      }
    return if (allValid) template else null
  }
}
