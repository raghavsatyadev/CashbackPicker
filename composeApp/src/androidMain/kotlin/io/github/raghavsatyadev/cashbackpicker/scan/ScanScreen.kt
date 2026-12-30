package io.github.raghavsatyadev.cashbackpicker.scan

import android.content.Context
import android.content.pm.PackageManager
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.Camera2Config
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.CameraXConfig
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.TorchState
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ExperimentalCameraProviderConfiguration
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.raghavsatyadev.appkit.components.LocalHapticsOn
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.home_pick_image
import io.github.raghavsatyadev.cashbackpicker.resources.ic_close_filled
import io.github.raghavsatyadev.cashbackpicker.resources.ic_flash_off
import io.github.raghavsatyadev.cashbackpicker.resources.ic_flash_on
import io.github.raghavsatyadev.cashbackpicker.resources.import_close
import io.github.raghavsatyadev.cashbackpicker.resources.rounded_image_24
import io.github.raghavsatyadev.cashbackpicker.resources.scanner_hint
import io.github.raghavsatyadev.cashbackpicker.resources.scanner_light_off
import io.github.raghavsatyadev.cashbackpicker.resources.scanner_light_on
import io.github.raghavsatyadev.cashbackpicker.resources.scanner_zoom_level
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import java.util.concurrent.Executors
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Torch control mode: Auto turns the light on in dim scenes; On/Off are manual overrides. */
enum class TorchMode { AUTO, ON, OFF }

/** The camera's own controls, as the screen shows them. */
data class ScanControls(
  val zoom: Float = 1f,
  val maxZoom: Float = 1f,
  /** Null when the camera has no light. */
  val lightOn: Boolean? = null,
  val torchMode: TorchMode = TorchMode.AUTO,
)

/** Runs the camera and the QR reader for [ScanContent], and ends with exactly one outcome. */
@Composable
internal fun ScanScreen(onOutcome: (ScanOutcome) -> Unit) {
  val context = LocalContext.current
  val owner = LocalLifecycleOwner.current
  val haptics = LocalHapticFeedback.current
  val hapticsOn = LocalHapticsOn.current
  val outcome by rememberUpdatedState(onOutcome)
  var request by remember { mutableStateOf<SurfaceRequest?>(null) }
  var camera by remember { mutableStateOf<Camera?>(null) }
  var controls by remember { mutableStateOf(ScanControls()) }
  var autoZoom by remember { mutableStateOf(true) }
  var torchMode by remember { mutableStateOf(TorchMode.AUTO) }
  var streaming by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val zoom = remember(scope) { SmoothZoom(scope) }

  LaunchedEffect(owner) {
    try {
      runCamera(
        context = context.applicationContext,
        bind = { provider, selector, useCases ->
          provider.bindToLifecycle(owner, selector, *useCases).also { camera = it }
        },
        onRequest = { request = it },
        onZoom = { ratio -> autoZoom && camera?.let { zoom.moveTo(it, ratio, AUTO_ZOOM_STIFFNESS) } == true },
        onLowLight = {
          if (torchMode == TorchMode.AUTO && camera?.cameraInfo?.hasFlashUnit() == true) {
            camera?.cameraControl?.enableTorch(true)
          }
        },
        onText = {
          if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
          outcome(ScanOutcome.Text(it))
        },
      )
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      outcome(ScanOutcome.CameraFailed)
    }
  }
  DisposableEffect(camera, owner) {
    val info = camera?.cameraInfo
    if (info != null) {
      val hasLight = info.hasFlashUnit()
      info.zoomState.observe(owner) { controls = controls.copy(zoom = it.zoomRatio, maxZoom = it.maxZoomRatio) }
      info.torchState.observe(owner) { state ->
        controls = controls.copy(lightOn = (state == TorchState.ON).takeIf { hasLight })
      }
      info.cameraState.observe(owner) { state ->
        if (state.error?.type == CameraState.ErrorType.CRITICAL) outcome(ScanOutcome.CameraFailed)
      }
    }
    onDispose {
      info?.zoomState?.removeObservers(owner)
      info?.torchState?.removeObservers(owner)
      info?.cameraState?.removeObservers(owner)
    }
  }
  // Nothing read for a while: a dense code is often too fine at 1x, and moving closer can be nearer
  // than the lens focuses. A big code may not fit at 2x, so go back and forth. Every zoom change
  // restarts the wait, and it stops once the user zooms.
  LaunchedEffect(streaming, controls.zoom) {
    if (!streaming) return@LaunchedEffect
    delay(AUTO_ZOOM_WAIT_MS)
    if (autoZoom) camera?.let { zoom.moveTo(it, if (controls.zoom > 1f) 1f else AUTO_ZOOM, AUTO_ZOOM_STIFFNESS) }
  }

  ScanContent(
    // Shows the level being moved to, so a tapped zoom button lights up at once.
    controls = controls.copy(zoom = zoom.target ?: controls.zoom, torchMode = torchMode),
    onClose = { onOutcome(ScanOutcome.Cancelled) },
    onPickPhoto = { onOutcome(ScanOutcome.PickPhoto) },
    onCycleTorch = {
      val next =
        when (torchMode) {
          TorchMode.AUTO -> if (controls.lightOn == true) TorchMode.OFF else TorchMode.ON
          TorchMode.ON -> TorchMode.OFF
          TorchMode.OFF -> TorchMode.AUTO
        }
      torchMode = next
      camera?.cameraControl?.enableTorch(next == TorchMode.ON)
    },
    onZoom = {
      autoZoom = false
      camera?.let { bound -> zoom.moveTo(bound, it, Spring.StiffnessLow) }
    },
    viewfinder = { modifier ->
      request?.let { current ->
        CameraXViewfinder(
          surfaceRequest = current,
          modifier = modifier,
          isTapToFocusEnabled = true,
          isPinchToZoomEnabled = true,
          onZoomRatioChanged = {
            autoZoom = false
            zoom.stop()
          },
          onStreamStateChanged = { streaming = it == CameraPreview.STREAM_STATE_STREAMING },
        )
      }
    },
  )
}

/** Binds preview and QR reading until cancelled, then lets the camera go. */
private suspend fun runCamera(
  context: Context,
  bind: (ProcessCameraProvider, CameraSelector, Array<UseCase>) -> Camera,
  onRequest: (SurfaceRequest) -> Unit,
  onZoom: (Float) -> Boolean,
  onLowLight: () -> Unit,
  onText: (String) -> Unit,
) {
  val selector = scanCamera(context)
  configureCameraX(selector)
  val provider = ProcessCameraProvider.awaitInstance(context)
  // CameraX analyses 640x480 unless asked: too coarse for a 200-character bank QR. 16:9 is named
  // because the default 4:3 preference would win over the size.
  val resolution =
    ResolutionSelector.Builder()
      .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
      .setResolutionStrategy(
        ResolutionStrategy(Size(1920, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
      )
      .build()
  val preview = CameraPreview.Builder().setResolutionSelector(resolution).build()
  preview.setSurfaceProvider(onRequest)
  val analysis =
    ImageAnalysis.Builder()
      .setResolutionSelector(resolution)
      .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
      .build()
  val executor = Executors.newSingleThreadExecutor()
  var analyzer: QrAnalyzer? = null
  try {
    val camera = bind(provider, selector, arrayOf(preview, analysis))
    val maxZoom = camera.cameraInfo.zoomState.value?.maxZoomRatio ?: 1f
    analyzer = QrAnalyzer(maxZoom.coerceAtLeast(1f), onZoom, onLowLight, onText).also { analysis.setAnalyzer(executor, it) }
    awaitCancellation()
  } finally {
    analysis.clearAnalyzer()
    provider.unbind(preview, analysis)
    analyzer?.close()
    executor.shutdown()
  }
}

/** The back camera, or the front one on devices without it. */
private fun scanCamera(context: Context): CameraSelector =
  if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA)) CameraSelector.DEFAULT_BACK_CAMERA
  else CameraSelector.DEFAULT_FRONT_CAMERA

private var cameraXConfigured = false

/**
 * Tells CameraX to look only at the camera we use. It opens faster, and a missing or broken second
 * camera no longer holds the scanner up for seconds. CameraX takes this once per process.
 */
@OptIn(ExperimentalCameraProviderConfiguration::class)
private fun configureCameraX(selector: CameraSelector) {
  if (cameraXConfigured) return
  cameraXConfigured = true
  ProcessCameraProvider.configureInstance(
    CameraXConfig.Builder.fromConfig(Camera2Config.defaultConfig()).setAvailableCamerasLimiter(selector).build()
  )
}

private const val AUTO_ZOOM_WAIT_MS = 2_500L
private const val AUTO_ZOOM = 2f
/** About a second from 1x to 2x: calm enough to keep aiming, and frames stay sharp. */
private const val AUTO_ZOOM_STIFFNESS = Spring.StiffnessVeryLow
private val ZoomSteps = listOf(1f, 2f, 4f)

/** The scanner screen without a camera: [viewfinder] fills the picture area. */
@Composable
fun ScanContent(
  controls: ScanControls,
  onClose: () -> Unit,
  onPickPhoto: () -> Unit,
  onCycleTorch: () -> Unit,
  onZoom: (Float) -> Unit,
  viewfinder: @Composable (Modifier) -> Unit,
) {
  BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
    if (maxWidth > maxHeight) {
      Row(Modifier.fillMaxSize()) {
        Picture(controls, onClose, onCycleTorch, viewfinder, WindowInsetsSides.Start + WindowInsetsSides.Vertical, Modifier.weight(1f).fillMaxHeight())
        Panel(controls, onPickPhoto, onZoom, WindowInsetsSides.End + WindowInsetsSides.Vertical, Modifier.width(300.dp).fillMaxHeight())
      }
    } else {
      Column(Modifier.fillMaxSize()) {
        Picture(controls, onClose, onCycleTorch, viewfinder, WindowInsetsSides.Top + WindowInsetsSides.Horizontal, Modifier.weight(1f).fillMaxWidth())
        Panel(controls, onPickPhoto, onZoom, WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal, Modifier.fillMaxWidth())
      }
    }
  }
}

@Composable
private fun Picture(
  controls: ScanControls,
  onClose: () -> Unit,
  onCycleTorch: () -> Unit,
  viewfinder: @Composable (Modifier) -> Unit,
  insets: WindowInsetsSides,
  modifier: Modifier,
) {
  Box(modifier) {
    viewfinder(Modifier.fillMaxSize())
    // Keeps the status bar icons readable on a bright picture.
    Box(
      Modifier.fillMaxWidth()
        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
        .windowInsetsPadding(WindowInsets.safeDrawing.only(insets))
        .padding(8.dp)
    ) {
      FilledTonalIconButton(onClick = onClose, Modifier.align(Alignment.TopStart).sizeIn(48.dp, 48.dp)) {
        Icon(painterResource(Res.drawable.ic_close_filled), stringResource(Res.string.import_close))
      }
      controls.lightOn?.let { on ->
        val label =
          when (controls.torchMode) {
            TorchMode.AUTO -> "Auto"
            TorchMode.ON -> "On"
            TorchMode.OFF -> "Off"
          }
        FilledTonalButton(
          onClick = onCycleTorch,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier.align(Alignment.TopEnd).sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        ) {
          Icon(
            painterResource(if (on) Res.drawable.ic_flash_on else Res.drawable.ic_flash_off),
            contentDescription = stringResource(if (on) Res.string.scanner_light_off else Res.string.scanner_light_on),
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(label, style = MaterialTheme.typography.labelLarge)
        }
      }
    }
    Box(
      Modifier.align(Alignment.Center)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(insets))
        .padding(48.dp)
        .sizeIn(maxWidth = 320.dp, maxHeight = 320.dp)
        .aspectRatio(1f)
        .border(3.dp, Color.White, RoundedCornerShape(28.dp))
    )
  }
}

@Composable
private fun Panel(
  controls: ScanControls,
  onPickPhoto: () -> Unit,
  onZoom: (Float) -> Unit,
  insets: WindowInsetsSides,
  modifier: Modifier,
) {
  Surface(modifier, color = MaterialTheme.colorScheme.surface) {
    Column(
      Modifier.verticalScroll(rememberScrollState())
        .windowInsetsPadding(WindowInsets.safeDrawing.only(insets))
        .padding(horizontal = 24.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        stringResource(Res.string.scanner_hint),
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
      )
      val steps = ZoomSteps.filter { it <= controls.maxZoom }
      if (steps.size > 1) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          val current = steps.lastOrNull { it <= controls.zoom + 0.05f }
          steps.forEach { step ->
            FilterChip(
              selected = step == current,
              onClick = { onZoom(step) },
              label = { Text(stringResource(Res.string.scanner_zoom_level, step.toInt().toString())) },
            )
          }
        }
      }
      OutlinedButton(onClick = onPickPhoto) {
        Icon(painterResource(Res.drawable.rounded_image_24), null, Modifier.padding(end = 8.dp))
        Text(stringResource(Res.string.home_pick_image))
      }
    }
  }
}

/** A stand-in picture for previews and screenshot tests. */
@Composable
fun ScanContentSample(controls: ScanControls) {
  ScanContent(controls, onClose = {}, onPickPhoto = {}, onCycleTorch = {}, onZoom = {}) { modifier ->
    Box(modifier.background(Color(0xFF5B6560)))
  }
}

@Preview(name = "Light off", widthDp = 412, heightDp = 915)
@Composable
private fun ScanPreview() {
  PreviewHost { ScanContentSample(ScanControls(zoom = 1f, maxZoom = 10f, lightOn = false)) }
}

@Preview(name = "Dark, zoomed, light on", widthDp = 412, heightDp = 915)
@Composable
private fun ScanZoomedPreview() {
  PreviewHost(dark = true) { ScanContentSample(ScanControls(zoom = 2f, maxZoom = 10f, lightOn = true)) }
}

@Preview(name = "No light, no zoom, landscape", widthDp = 915, heightDp = 412)
@Composable
private fun ScanPlainPreview() {
  PreviewHost(dark = true) { ScanContentSample(ScanControls()) }
}
