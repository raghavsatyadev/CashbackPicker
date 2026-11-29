package io.github.raghavsatyadev.cashbackpicker.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Writes androidCMP/src/benchmark|release/generated/baselineProfiles via generateBaselineProfile. */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
  @get:Rule val rule = BaselineProfileRule()

  @Test
  fun generate() =
    rule.collect(packageName = targetPackage, includeInStartupProfile = true, maxIterations = 5, stableIterations = 3) {
      coldStart()
      swipeOnboarding()
    }
}
