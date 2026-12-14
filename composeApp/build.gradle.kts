import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Shared app: UPI parsing, the reward engine, every screen and the theme. androidMain only bridges
// to the camera scanner, the UPI app hand-off and the photo picker.
plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.kotlin.multiplatform.library)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
  alias(libs.plugins.room3)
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
      implementation(appkit.bundles.appkit.theme)
      implementation(appkit.bundles.appkit.ui)
      implementation(libs.bundles.compose.mp)
      implementation(libs.bundles.lifecycle.mp)
      implementation(libs.bundles.koin.mp)
      implementation(libs.navigation3.ui.mp)
      implementation(libs.kotlinx.coroutines.core)
      implementation(libs.kotlinx.serialization.json)
      implementation(libs.kotlinx.collections.immutable)
      implementation(libs.compottie)
      implementation(libs.materialkolor)
      implementation(libs.multiplatform.settings)
      implementation(libs.multiplatform.settings.no.arg)
      implementation(libs.androidx.room3.runtime)
      implementation(libs.androidx.sqlite.bundled)
    }
    androidMain.dependencies {
      implementation(libs.compose.activity)
      implementation(libs.compose.ui.preview)
      implementation(libs.koin.android)
      implementation(libs.play.services.auth)
      implementation(libs.play.services.code.scanner)
      implementation(libs.play.services.mlkit.text.recognition)
      implementation(libs.mlkit.barcode.scanning)
      implementation(libs.work.runtime)
      implementation(libs.glance.appwidget)
      implementation(libs.glance.material3)
      // Android runs ahead of CMP: androidx Navigation 3 alpha and Compose Animation alpha bring
      // SharedContentConfig / DeferredTransitionBehavior.SeekToTarget for predictive back.
      implementation(libs.navigation3.ui)
      implementation(libs.navigation3.runtime)
      implementation(libs.lifecycle.viewmodel.navigation3)
      implementation(libs.compose.animation)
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
  add("kspAndroid", libs.androidx.room3.compiler)
}
