package io.github.raghavsatyadev.cashbackpicker.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

/** The app under test: the `benchmark` build passed in by the Gradle plugin. */
val targetPackage: String
  get() = InstrumentationRegistry.getArguments().getString("targetAppId")
    ?: error("targetAppId missing; run through the baselineprofile Gradle tasks")

/** Cold start to the first frame of whatever the app opens on (onboarding on a fresh install). */
fun MacrobenchmarkScope.coldStart() {
  pressHome()
  startActivityAndWait()
  device.wait(Until.hasObject(By.pkg(packageName).depth(0)), 5_000)
  device.waitForIdle()
}

/**
 * Swipes through the onboarding pager and back: each page is a Lottie scene, so this is the
 * Lottie-heavy path. Never reaches anything that pays.
 */
fun MacrobenchmarkScope.swipeOnboarding(pages: Int = 4) {
  val w = device.displayWidth
  val y = device.displayHeight / 2
  repeat(pages) {
    device.swipe(w * 4 / 5, y, w / 5, y, 20)
    device.waitForIdle()
  }
  repeat(pages) {
    device.swipe(w / 5, y, w * 4 / 5, y, 20)
    device.waitForIdle()
  }
}
