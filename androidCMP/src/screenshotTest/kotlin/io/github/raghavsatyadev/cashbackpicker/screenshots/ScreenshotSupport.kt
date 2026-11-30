package io.github.raghavsatyadev.cashbackpicker.screenshots

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost

/** A component in light and dark, each at font scale 1.0 and 1.5. */
@Preview(name = "light", showBackground = true, widthDp = 412)
@Preview(name = "dark", showBackground = true, widthDp = 412, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "light-font150", showBackground = true, widthDp = 412, fontScale = 1.5f)
@Preview(
  name = "dark-font150",
  showBackground = true,
  widthDp = 412,
  fontScale = 1.5f,
  uiMode = Configuration.UI_MODE_NIGHT_YES,
)
annotation class ComponentPreviews

/** A whole screen on a phone in light and dark, each at font scale 1.0 and 1.5. */
@Preview(name = "light", showBackground = true, widthDp = 412, heightDp = 915)
@Preview(
  name = "dark",
  showBackground = true,
  widthDp = 412,
  heightDp = 915,
  uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Preview(name = "light-font150", showBackground = true, widthDp = 412, heightDp = 915, fontScale = 1.5f)
@Preview(
  name = "dark-font150",
  showBackground = true,
  widthDp = 412,
  heightDp = 915,
  fontScale = 1.5f,
  uiMode = Configuration.UI_MODE_NIGHT_YES,
)
annotation class ScreenPreviews

/** The app theme in the preview's day/night mode (animations and haptics off), with padding. */
@Composable
fun ComponentHost(content: @Composable () -> Unit) {
  PreviewHost(dark = isSystemInDarkTheme()) { Box(Modifier.padding(16.dp)) { content() } }
}

/** The app theme in the preview's day/night mode, edge to edge. */
@Composable
fun ScreenHost(content: @Composable () -> Unit) {
  PreviewHost(dark = isSystemInDarkTheme(), content = content)
}
