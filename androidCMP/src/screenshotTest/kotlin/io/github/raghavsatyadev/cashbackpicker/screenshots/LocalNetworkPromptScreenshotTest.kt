package io.github.raghavsatyadev.cashbackpicker.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.raghavsatyadev.cashbackpicker.devserver.LocalNetworkPromptContent

/** The debug local-network card before and after the permission is refused for good. */
@PreviewTest
@ComponentPreviews
@Composable
fun LocalNetworkPromptScreenshot() {
  ComponentHost {
    LocalNetworkPromptContent(permanentlyDenied = false, onGrant = {}, onOpenSettings = {}, onDismiss = {})
  }
}

@PreviewTest
@ComponentPreviews
@Composable
fun LocalNetworkPromptDeniedScreenshot() {
  ComponentHost {
    LocalNetworkPromptContent(permanentlyDenied = true, onGrant = {}, onOpenSettings = {}, onDismiss = {})
  }
}
