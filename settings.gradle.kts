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
    mavenLocal { content { includeGroup("com.github.raghavsatyadev.AppKit") } }
    google()
    mavenCentral()
    maven("https://jitpack.io") { content { includeGroup("com.github.raghavsatyadev.AppKit") } }
  }
  // Shared AppKit modules and versions (appkit.*); app-specific versions stay in libs.
  versionCatalogs { create("appkit") { from("com.github.raghavsatyadev.AppKit:catalog:0.2.19") } }
}

rootProject.name = "CashbackPicker"

include(":composeApp", ":androidCMP", ":baselineprofile")
