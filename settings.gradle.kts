@file:Suppress("UnstableApiUsage")

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    mavenLocal { content { includeGroup("com.github.raghavsatyadev.LocalDiagnostics") } }
    google()
    mavenCentral()
    maven("https://jitpack.io") { content { includeGroup("com.github.raghavsatyadev.LocalDiagnostics") } }
  }
}

rootProject.name = "CashbackPicker"

include(":composeApp", ":androidCMP", ":baselineprofile")
