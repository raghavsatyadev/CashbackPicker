// Baseline Profile + macrobenchmarks for :androidCMP's `benchmark` build type (Phase 9).
// Generate: ANDROID_SERIAL=<emulator> ./gradlew :androidCMP:generateBaselineProfile
// Measure:  ANDROID_SERIAL=<emulator> ./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
plugins {
  alias(libs.plugins.android.test)
  alias(libs.plugins.baselineprofile)
}

kotlin { jvmToolchain(21) }

android {
  namespace = "${libs.versions.nameSpace.get()}.baselineprofile"
  compileSdk {
    version =
      release(libs.versions.compileSdk.get().toInt()) {
        minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
      }
  }
  buildToolsVersion = libs.versions.buildTools.get()

  defaultConfig {
    minSdk = 28
    targetSdk = libs.versions.targetSdk.get().toInt()
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  targetProjectPath = ":androidCMP"

  flavorDimensions += "isPlayStoreVersion"
  productFlavors {
    create("Prod") { dimension = "isPlayStoreVersion" }
    create("Dev") { dimension = "isPlayStoreVersion" }
  }
}

// Uses whatever device ANDROID_SERIAL points at; no managed devices.
baselineProfile { useConnectedDevices = true }

dependencies {
  implementation(libs.androidx.junit)
  implementation(libs.androidx.uiautomator)
  implementation(libs.androidx.benchmark.macro.junit4)
}

androidComponents {
  onVariants { v ->
    val loader = v.artifacts.getBuiltArtifactsLoader()
    v.instrumentationRunnerArguments.put("targetAppId", v.testedApks.map { loader.load(it)?.applicationId ?: "" })
  }
}
