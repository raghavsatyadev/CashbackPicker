package io.github.raghavsatyadev.cashbackpicker.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

/** The app under test: the `benchmark` build passed in by the Gradle plugin. */
val targetPackage: String
  get() =
    InstrumentationRegistry.getArguments().getString("targetAppId")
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

/** The first-run intro is skippable at every step; a fresh benchmark install always opens on it. */
fun MacrobenchmarkScope.skipOnboardingIfShown() {
  if (device.wait(Until.hasObject(By.text("Skip")), 2_000)) onFresh(By.text("Skip")) { it.click() }
  device.waitForIdle()
}

/**
 * Taps a tab of the floating tab bar / rail by its label (the bar exposes it as the content
 * description).
 */
fun MacrobenchmarkScope.openTab(label: String) {
  val selector =
    if (device.wait(Until.hasObject(By.desc(label)), 3_000)) By.desc(label) else By.text(label)
  onFresh(selector) { it.click() }
  device.waitForIdle()
}

/**
 * Scrolls whatever list the screen has down and back up; falls back to raw swipes when none is
 * exposed.
 */
fun MacrobenchmarkScope.scrollScreen(repeats: Int = 2) {
  repeat(repeats) { scrollOnce(Direction.DOWN) }
  repeat(repeats) { scrollOnce(Direction.UP) }
}

private fun MacrobenchmarkScope.scrollOnce(direction: Direction) {
  val flung =
    onFresh(By.scrollable(true)) {
      it.setGestureMargin(device.displayWidth / 5)
      it.fling(direction)
    }
  if (!flung) {
    val x = device.displayWidth / 2
    val h = device.displayHeight
    val (from, to) = if (direction == Direction.DOWN) h * 3 / 4 to h / 4 else h / 4 to h * 3 / 4
    device.swipe(x, from, x, to, 20)
  }
  device.waitForIdle()
}

/**
 * Finds the object afresh for every try: a recomposition or screen transition between the find and
 * the gesture leaves a held UiObject2 stale. False when nothing matches.
 */
private fun MacrobenchmarkScope.onFresh(
  selector: BySelector,
  action: (UiObject2) -> Unit,
): Boolean {
  repeat(3) {
    val target = device.findObject(selector) ?: return false
    try {
      action(target)
      return true
    } catch (_: StaleObjectException) {
      device.waitForIdle()
    }
  }
  return false
}

/** CUJ 1: Home, then the Wallet tab, each scrolled (the two list screens people live in). */
fun MacrobenchmarkScope.homeAndWalletScrollJourney() {
  openTab("Home")
  scrollScreen()
  openTab("Wallet")
  scrollScreen()
}

/**
 * CUJ 2: Payments history, its sort / filter chips, then back to Home (the merchant/category list
 * path).
 */
fun MacrobenchmarkScope.paymentsFilterJourney() {
  openTab("Payments")
  scrollScreen()
  // Sort chip text is "Sort: <current>"; open its menu and pick the first other option, if any.
  if (onFresh(By.textStartsWith("Sort")) { it.click() }) {
    device.waitForIdle()
    device.pressBack()
    device.waitForIdle()
  }
  onFresh(By.clickable(true).checkable(true)) { it.click() }
  device.waitForIdle()
  openTab("Home")
}

/** CUJ 3: Insights (charts + card carousel), then Settings. */
fun MacrobenchmarkScope.insightsAndSettingsJourney() {
  openTab("Insights")
  scrollScreen()
  openTab("Settings")
  scrollScreen(repeats = 3)
  openTab("Home")
}
