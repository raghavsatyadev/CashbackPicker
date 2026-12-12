package io.github.raghavsatyadev.cashbackpicker.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** WCAG 2.x minimum for body text. */
const val TextContrast = 4.5f

/** WCAG 2.x minimum for button boundaries, outlines and icons (non-text contrast). */
const val UiContrast = 3f

/** WCAG contrast ratio of [a] over [b]; a translucent [a] is blended onto [b] first. */
fun contrastRatio(a: Color, b: Color): Float {
  val la = a.compositeOver(b).luminance()
  val lb = b.luminance()
  return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/**
 * This colour, nudged toward black or white (whichever gets there first) until it reaches [min]
 * against every colour in [against]. Keeps the hue as long as possible; untouched if it passes.
 */
fun Color.atLeast(min: Float, against: List<Color>): Color {
  fun passes(c: Color) = against.all { contrastRatio(c, it) >= min }
  if (passes(this)) return this
  for (step in 1..20) {
    val t = step / 20f
    val darker = lerp(this, Color.Black, t)
    val lighter = lerp(this, Color.White, t)
    val d = passes(darker)
    val l = passes(lighter)
    if (d && l) {
      return if (against.minOf { contrastRatio(darker, it) } >= against.minOf { contrastRatio(lighter, it) })
        darker
      else lighter
    }
    if (d) return darker
    if (l) return lighter
  }
  return if (against.minOf { contrastRatio(Color.Black, it) } >= against.minOf { contrastRatio(Color.White, it) })
    Color.Black
  else Color.White
}

/**
 * Lifts every colour role that carries text, icons or control boundaries to the WCAG minimums on
 * the surfaces it is drawn on. Brand colours already pass and come back unchanged; this guards the
 * wallpaper ("Material You") schemes, whose tones we don't pick.
 */
internal fun ColorScheme.withContrastFloor(): ColorScheme {
  val surfaces =
    listOf(
      background,
      surface,
      surfaceContainerLowest,
      surfaceContainerLow,
      surfaceContainer,
      surfaceContainerHigh,
      surfaceContainerHighest,
    )
  val primary = primary.atLeast(TextContrast, surfaces)
  val secondary = secondary.atLeast(TextContrast, surfaces)
  val tertiary = tertiary.atLeast(TextContrast, surfaces)
  val error = error.atLeast(TextContrast, surfaces)
  return copy(
    primary = primary,
    onPrimary = onPrimary.atLeast(TextContrast, listOf(primary)),
    onPrimaryContainer = onPrimaryContainer.atLeast(TextContrast, listOf(primaryContainer)),
    secondary = secondary,
    onSecondary = onSecondary.atLeast(TextContrast, listOf(secondary)),
    onSecondaryContainer = onSecondaryContainer.atLeast(TextContrast, listOf(secondaryContainer)),
    tertiary = tertiary,
    onTertiary = onTertiary.atLeast(TextContrast, listOf(tertiary)),
    onTertiaryContainer = onTertiaryContainer.atLeast(TextContrast, listOf(tertiaryContainer)),
    error = error,
    onError = onError.atLeast(TextContrast, listOf(error)),
    onErrorContainer = onErrorContainer.atLeast(TextContrast, listOf(errorContainer)),
    onBackground = onBackground.atLeast(TextContrast, surfaces),
    onSurface = onSurface.atLeast(TextContrast, surfaces),
    onSurfaceVariant = onSurfaceVariant.atLeast(TextContrast, surfaces),
    outline = outline.atLeast(UiContrast, surfaces),
    inverseOnSurface = inverseOnSurface.atLeast(TextContrast, listOf(inverseSurface)),
    inversePrimary = inversePrimary.atLeast(TextContrast, listOf(inverseSurface)),
  )
}

/**
 * The 1dp edge a tonal or unselected control needs: a pale tonal fill on a pale surface is under
 * 1.5:1 in every Material scheme, so the outline carries the 3:1 boundary instead.
 */
@Composable
@ReadOnlyComposable
fun controlBorder(on: Color = Color.Unspecified): BorderStroke {
  val outline = MaterialTheme.colorScheme.outline
  return BorderStroke(1.dp, if (on.isSpecified) outline.atLeast(UiContrast, listOf(on)) else outline)
}

/** [this] faded to [alpha] over [bg], then lifted back to [min] if the fade went too far. */
fun Color.mutedOn(bg: Color, alpha: Float, min: Float = TextContrast): Color =
  copy(alpha = alpha).compositeOver(bg).atLeast(min, listOf(bg))

/** Concentric corner: the outer radius that hugs an inner [inner] radius set in by [padding]. */
fun concentric(inner: Dp, padding: Dp): RoundedCornerShape = RoundedCornerShape(inner + padding)

/** [androidx.compose.material3.FilterChip] edge: the default `outlineVariant` is ~1.4:1. */
@Composable
fun filterChipEdge(selected: Boolean): BorderStroke =
  androidx.compose.material3.FilterChipDefaults.filterChipBorder(
    enabled = true,
    selected = selected,
    borderColor = MaterialTheme.colorScheme.outline,
  )

/** [androidx.compose.material3.AssistChip] edge: the default `outlineVariant` is ~1.4:1. */
@Composable
fun assistChipEdge(): BorderStroke =
  androidx.compose.material3.AssistChipDefaults.assistChipBorder(
    enabled = true,
    borderColor = MaterialTheme.colorScheme.outline,
  )
