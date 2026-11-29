package io.github.raghavsatyadev.cashbackpicker.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable

/** The phone's wallpaper colour scheme (Android 12+), or null where there is none. */
@Composable expect fun wallpaperColorScheme(dark: Boolean): ColorScheme?

/** True when [wallpaperColorScheme] can return a scheme on this phone. */
expect val wallpaperColorsSupported: Boolean
