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

/**
 * The first-run intro is skippable at every step; a fresh benchmark install always opens on it.
 * Fails when Home never follows, so a blocked run doesn't ship a profile without the main screens.
 */
fun MacrobenchmarkScope.skipOnboardingIfShown() {
  // The intro shows on the first launch, the logs prompt on the one after it.
  listOf("Skip", "Not now").forEach { label ->
    val button = By.text(label)
    if (device.wait(Until.hasObject(button), 4_000)) onFresh(button) { it.click() }
    device.waitForIdle()
  }
  check(device.wait(Until.hasObject(By.desc("Home")), 8_000)) { "Home never appeared" }
}

/**
 * Taps a tab of the floating tab bar / rail by its label (the bar exposes it as the content
 * description).
 */
fun MacrobenchmarkScope.openTab(label: String) {
  val tab = By.desc(label)
  check(device.wait(Until.hasObject(tab), 8_000) && onFresh(tab) { it.click() }) {
    "Tab not on screen: $label"
  }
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

/** Mirrors `WALLET_MANAGE_TAG` in the app's wallet dock; exposed as a resource id on Android. */
private const val WALLET_MANAGE_TAG = "wallet_manage_action"

/**
 * CUJ 1: Home scrolled, then the Wallet tab: page the card shelf, scroll its details, then open Manage wallet (the long add/remove list) and scroll it.
 */
fun MacrobenchmarkScope.homeAndWalletScrollJourney() {
  openTab("Home")
  scrollScreen()
  openTab("Wallet")
  swipeDeck()
  // The "+" action's test tag (any locale), else its English label; skipped if neither is found.
  val manage =
    By.res(WALLET_MANAGE_TAG).takeIf { device.hasObject(it) }
      ?: By.desc("Add or remove cards and apps")
  if (onFresh(manage) { it.click() }) {
    device.waitForIdle()
    scrollScreen()
    device.pressBack()
    device.waitForIdle()
  }
}

/**
 * Swipes the wallet shelf to the next card and back, then scrolls its details down and up (no-op
 * when the wallet is empty).
 */
private fun MacrobenchmarkScope.swipeDeck() {
  val h = device.displayHeight
  val w = device.displayWidth
  val heroY = h / 4
  device.swipe(w * 4 / 5, heroY, w / 5, heroY, 12)
  device.waitForIdle()
  device.swipe(w / 5, heroY, w * 4 / 5, heroY, 12)
  device.waitForIdle()
  device.swipe(w / 2, h * 3 / 5, w / 2, h / 5, 20)
  device.waitForIdle()
  device.swipe(w / 2, h / 5, w / 2, h * 4 / 5, 20)
  device.waitForIdle()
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

/** CUJ 3: Insights (charts + per-card analytics), then Settings (Home top-bar action on phone). */
fun MacrobenchmarkScope.insightsAndSettingsJourney() {
  openTab("Insights")
  scrollScreen()
  openTab("Home")
  openTab("Settings")
  scrollScreen(repeats = 3)
  if (!device.hasObject(By.desc("Home"))) {
    device.pressBack()
    device.waitForIdle()
  } else {
    openTab("Home")
  }
}
