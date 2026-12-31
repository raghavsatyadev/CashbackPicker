import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Shared app: UPI parsing, the reward engine, every screen and the theme. androidMain only bridges
// to the camera scanner, the UPI app hand-off and the photo picker.
plugins {
  alias(appkit.plugins.kotlin.multiplatform)
  alias(appkit.plugins.kotlin.multiplatform.library)
  alias(appkit.plugins.compose.multiplatform)
  alias(appkit.plugins.compose.compiler)
  alias(appkit.plugins.kotlin.serialization)
  alias(appkit.plugins.ksp)
  alias(appkit.plugins.room3)
}

kotlin {
  android {
    namespace = libs.versions.sharedAndroidId.get()
    compileSdk {
      version =
        release(libs.versions.compileSdk.get().toInt()) {
          minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }
    minSdk = libs.versions.minSdk.get().toInt()
    androidResources.enable = true
    compilerOptions { jvmTarget.set(JvmTarget.JVM_21) }
  }

  jvmToolchain(21)

  sourceSets {
    commonMain.dependencies {
      // AppKit. api: the Android shell initializes diagnostics, binds the updater and registers
      // the agent settings drop.
      api(appkit.bundles.appkit.diagnostics)
      api(appkit.bundles.appkit.updater.play.clean)
      api(appkit.appkit.settings.transfer)
      implementation(appkit.appkit.backup.crypto)
      implementation(appkit.bundles.appkit.theme)
      implementation(appkit.bundles.appkit.ui)
      implementation(appkit.bundles.appkit.energy)
      implementation(appkit.appkit.onboarding)
      implementation(appkit.bundles.compose.mp)
      implementation(appkit.bundles.lifecycle.mp)
      implementation(appkit.bundles.koin.mp)
      implementation(appkit.navigation3.ui.mp)
      implementation(appkit.kotlinx.coroutines.core)
      implementation(appkit.kotlinx.serialization.json)
      implementation(appkit.kotlinx.collections.immutable)
      implementation(libs.compottie)
      implementation(libs.materialkolor)
      implementation(appkit.bundles.multiplatform.settings)
      // Room only: each target brings its own SQLite driver (encrypted on Android).
      implementation(appkit.room3.runtime.mp)
    }
    androidMain.dependencies {
      implementation(appkit.androidx.activity.compose)
      implementation(appkit.androidx.compose.ui.tooling.preview)
      implementation(appkit.koin.android)
      implementation(appkit.appkit.encrypted.database)
      implementation(appkit.play.services.auth)
      implementation(appkit.play.services.code.scanner)
      implementation(libs.play.services.mlkit.text.recognition)
      implementation(libs.play.services.mlkit.barcode.scanning)
      implementation(libs.camerax.camera2)
      implementation(libs.camerax.compose)
      implementation(libs.camerax.lifecycle)
      implementation(libs.mlkit.genai.prompt)
      implementation(libs.pdfbox.android)
      implementation(appkit.androidx.work.runtime)
      implementation(appkit.bundles.glance)
      // Android runs ahead of CMP: androidx Navigation 3 alpha and Compose Animation alpha bring
      // SharedContentConfig / DeferredTransitionBehavior.SeekToTarget for predictive back.
      implementation(appkit.bundles.navigation)
      implementation(appkit.lifecycle.viewmodel.navigation3)
      implementation(appkit.androidx.compose.animation)
    }
  }

  compilerOptions {
    freeCompilerArgs.add("-Xexpect-actual-classes")
    optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
    optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
  }
}

compose.resources {
  packageOfResClass = "io.github.raghavsatyadev.cashbackpicker.resources"
  publicResClass = true
}

room3 {
  schemaDirectory("$projectDir/schemas")
}

dependencies {
  add("kspAndroid", appkit.room3.compiler.mp)
}
