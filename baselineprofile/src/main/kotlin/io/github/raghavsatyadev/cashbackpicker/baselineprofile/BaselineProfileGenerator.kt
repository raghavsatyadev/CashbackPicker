package io.github.raghavsatyadev.cashbackpicker.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Writes androidCMP/src/<variant>/generated/baselineProfiles via generateBaselineProfile.
 * One startup profile (cold start, intro) plus three critical user journeys. Nothing here pays or
 * needs a wallet: every journey only navigates and scrolls.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
  @get:Rule val rule = BaselineProfileRule()

  /** Startup profile: cold start, the Lottie onboarding pages, then the skip into Home. */
  @Test
  fun startup() =
    rule.collect(packageName = targetPackage, includeInStartupProfile = true, maxIterations = 5, stableIterations = 3) {
      coldStart()
      swipeOnboarding()
      skipOnboardingIfShown()
    }

  @Test
  fun homeAndWalletScroll() = journey { homeAndWalletScrollJourney() }

  @Test
  fun paymentsFilter() = journey { paymentsFilterJourney() }

  @Test
  fun insightsAndSettings() = journey { insightsAndSettingsJourney() }

  private fun journey(block: MacrobenchmarkScope.() -> Unit) =
    rule.collect(packageName = targetPackage, includeInStartupProfile = false, maxIterations = 5, stableIterations = 3) {
      coldStart()
      skipOnboardingIfShown()
      block()
    }
}
