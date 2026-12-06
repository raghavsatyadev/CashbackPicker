package io.github.raghavsatyadev.cashbackpicker.data

import kotlinx.serialization.Serializable

/** Light, dark, or whatever the phone uses. */
@Serializable
enum class ThemeMode {
  SYSTEM,
  LIGHT,
  DARK;

  /** Whether this mode shows dark colours, given the phone's own setting. */
  fun isDark(systemDark: Boolean) =
    when (this) {
      SYSTEM -> systemDark
      LIGHT -> false
      DARK -> true
    }
}
