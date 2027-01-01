package io.github.raghavsatyadev.cashbackpicker.devserver

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.BuildConfig
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost

/**
 * Debug builds on Android 17 emulators: asks for ACCESS_LOCAL_NETWORK before the app talks to the
 * host alias. Release and physical-phone builds render nothing. Only the stateless content below
 * draws anything; this shell holds the permission state.
 */
@Composable
fun LocalNetworkPrompt(modifier: Modifier = Modifier) {
  val needed = BuildConfig.DEBUG && DevServerHost.needsLocalNetwork() && Build.VERSION.SDK_INT >= DevServerHost.LOCAL_NETWORK_SDK
  if (!needed) return
  val context = LocalContext.current
  val activity = context as? Activity
  var granted by remember { mutableStateOf(isGranted(context)) }
  var asked by rememberSaveable { mutableStateOf(false) }
  var dismissed by rememberSaveable { mutableStateOf(false) }
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  // Returning from the system settings screen re-checks the permission.
  DisposableEffect(lifecycle) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) granted = isGranted(context)
    }
    lifecycle.addObserver(observer)
    onDispose { lifecycle.removeObserver(observer) }
  }
  val launcher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
      granted = result || isGranted(context)
      asked = true
    }
  if (granted || dismissed) return
  LocalNetworkPromptContent(
    permanentlyDenied =
      asked && activity != null && !activity.shouldShowRequestPermissionRationale(DevServerHost.LOCAL_NETWORK_PERMISSION),
    onGrant = { launcher.launch(DevServerHost.LOCAL_NETWORK_PERMISSION) },
    onOpenSettings = { openAppSettings(context) },
    onDismiss = { dismissed = true },
    modifier = modifier,
  )
}

private fun isGranted(context: Context) =
  context.checkSelfPermission(DevServerHost.LOCAL_NETWORK_PERMISSION) == PackageManager.PERMISSION_GRANTED

private fun openAppSettings(context: Context) {
  context.startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  )
}

/** Debug-only card: why the local servers need the permission, and the buttons to fix it. */
@Composable
fun LocalNetworkPromptContent(
  permanentlyDenied: Boolean,
  onGrant: () -> Unit,
  onOpenSettings: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  GlassPanel(
    modifier = modifier.padding(16.dp).fillMaxWidth(),
    shape = MaterialTheme.shapes.extraLarge,
    hue = EnergyHue.Cobalt,
    glow = { 0.65f },
  ) {
    Column(Modifier.padding(16.dp)) {
      Text("Debug: local network access", style = MaterialTheme.typography.titleMedium)
      Spacer(Modifier.height(6.dp))
      Text(
        "Debug builds read the catalogue and the Gmail mock from this computer. Android 17 needs local network access for that. Without it those requests fail.",
        style = MaterialTheme.typography.bodyMedium,
      )
      Spacer(Modifier.height(12.dp))
      Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        EnergyGhostButton(onClick = onDismiss, hue = EnergyHue.Cobalt) { Text("Not now") }
        if (permanentlyDenied) {
          EnergyButton(onClick = onOpenSettings, hue = EnergyHue.Cobalt) { Text("Open settings") }
        } else {
          EnergyButton(onClick = onGrant, hue = EnergyHue.Cobalt) { Text("Grant") }
        }
      }
    }
  }
}

@Preview(name = "light", showBackground = true, widthDp = 412)
@Composable
private fun LocalNetworkPromptLightPreview() {
  PreviewHost {
    LocalNetworkPromptContent(permanentlyDenied = false, onGrant = {}, onOpenSettings = {}, onDismiss = {})
  }
}

@Preview(name = "dark", showBackground = true, widthDp = 412, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LocalNetworkPromptDarkPreview() {
  PreviewHost(dark = true) {
    LocalNetworkPromptContent(permanentlyDenied = true, onGrant = {}, onOpenSettings = {}, onDismiss = {})
  }
}
