package io.github.raghavsatyadev.cashbackpicker.scan

import androidx.camera.core.Camera
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import kotlin.math.log2
import kotlin.math.pow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Glides the camera between zoom levels instead of jumping. It moves in doublings (log2), so 1x to
 * 2x looks as fast as 2x to 4x, and a new target on the way keeps the current speed.
 */
internal class SmoothZoom(private val scope: CoroutineScope) {
  private val level = Animatable(0f, visibilityThreshold = 0.001f)
  private var job: Job? = null

  /** The zoom being moved to, or null when still. */
  val target: Float?
    get() = if (level.isRunning) 2f.pow(level.targetValue) else null

  /** Zooms within what the camera can do. [stiffness] sets the speed. */
  fun moveTo(camera: Camera, ratio: Float, stiffness: Float): Boolean {
    val range = camera.cameraInfo.zoomState.value ?: return false
    val goal = log2(ratio.coerceIn(range.minZoomRatio, range.maxZoomRatio))
    job =
      scope.launch {
        // Pinching moves the camera without us, so start from where it really is.
        if (!level.isRunning) level.snapTo(log2(camera.cameraInfo.zoomState.value?.zoomRatio ?: range.zoomRatio))
        level.animateTo(goal, spring(Spring.DampingRatioNoBouncy, stiffness, 0.001f)) {
          camera.cameraControl.setZoomRatio(2f.pow(value).coerceIn(range.minZoomRatio, range.maxZoomRatio))
        }
      }
    return true
  }

  /** The user's fingers took over. */
  fun stop() {
    job?.cancel()
  }
}
