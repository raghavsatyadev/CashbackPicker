import java.util.Properties

plugins {
  alias(appkit.plugins.android.application)
  alias(appkit.plugins.compose.multiplatform)
  alias(appkit.plugins.compose.compiler)
  alias(appkit.plugins.baselineprofile)
  alias(libs.plugins.screenshot)
}

// Compose HotSwan hot reload is opt-in (-Photswan=true): its interpreter crashes on API 37
// (unsupported SwitchBootstraps.typeSwitch invokedynamic), so normal debug builds leave it out.
if (providers.gradleProperty("hotswan").orNull == "true") {
  apply(plugin = "com.github.skydoves.compose.hotswan.compiler")
}

kotlin { jvmToolchain(21) }

// Release signing, from the untracked secret.properties at the repo root. Without it the release
// build is left unsigned rather than failing.
val signingProps =
  Properties().apply {
    rootProject.file("secret.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
  }

// Google OAuth Android clients (secret.properties: gmailOAuthClientIdDebug /
// gmailOAuthClientIdRelease).
// Google matches an Android client by package name + signing SHA-1, so the id is not sent in the
// sign-in call; a blank id means this build has no Google sign-in. Pass -PgmailMock=true to point
// the Dev build at the local Gmail mock (server/gmail-mock) even when a debug id is present.
val gmailMock = providers.gradleProperty("gmailMock").orNull == "true"
val gmailApiGoogle = "https://gmail.googleapis.com"
val gmailClientIdDebug = signingProps.getProperty("gmailOAuthClientIdDebug", "").trim()
val gmailClientIdRelease = signingProps.getProperty("gmailOAuthClientIdRelease", "").trim()
val catalogUrlRelease = signingProps.getProperty("catalogUrl", "").trim()
val catalogPublicKeyRelease = signingProps.getProperty("catalogPublicKey", "").trim()

// Dev catalogue key: server/catalog-worker/.dev.vars holds the private half (gitignored).
val catalogDevKey = "uT1d4kNm9MsJEVhOigF+EzPV4vIJ5+s3LdFQdGNaLvQ="

// One APK per ABI. Off for app bundles (Play splits those itself); -PenableAbiSplits overrides.
val enableAbiSplits =
  providers
    .gradleProperty("enableAbiSplits")
    .map { it.toBoolean() }
    .orElse(gradle.startParameter.taskNames.none { it.contains("bundle", ignoreCase = true) })
    .get()

android {
  experimentalProperties["android.experimental.enableScreenshotTest"] = true
  namespace = libs.versions.nameSpace.get()
  compileSdk {
    version =
      release(libs.versions.compileSdk.get().toInt()) {
        minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
      }
  }
  buildToolsVersion = libs.versions.buildTools.get()

  defaultConfig {
    minSdk = libs.versions.minSdk.get().toInt()
    targetSdk = libs.versions.targetSdk.get().toInt()
    versionCode = libs.versions.versionCode.get().toInt()
    versionName = libs.versions.versionName.get()
    // AGP rejects abiFilters together with ABI splits, which list the same ABIs below.
    if (!enableAbiSplits) {
      ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }
  }
  flavorDimensions += "isPlayStoreVersion"
  productFlavors {
    create("Prod") {
      dimension = "isPlayStoreVersion"
      applicationId = libs.versions.appIdProd.get()
      resValue("string", "app_name", libs.versions.releaseAppName.get())
      buildConfigField("boolean", "SELF_UPDATE_ENABLED", "false")
      buildConfigField("boolean", "SMS_TRACKING_ENABLED", "false")
    }
    // The GitHub Releases APK: same app as Prod, plus the in-app self-updater (src/Git).
    create("Git") {
      dimension = "isPlayStoreVersion"
      applicationId = libs.versions.appIdProd.get()
      resValue("string", "app_name", libs.versions.releaseAppName.get())
      buildConfigField("boolean", "SELF_UPDATE_ENABLED", "true")
      buildConfigField("boolean", "SMS_TRACKING_ENABLED", "true")
      // No Git flavor in :baselineprofile: GitRelease is the same code, so it uses Prod's profile.
      matchingFallbacks += "Prod"
    }
    create("Dev") {
      dimension = "isPlayStoreVersion"
      applicationId = "${libs.versions.appIdProd.get()}.debug"
      resValue("string", "app_name", "${libs.versions.releaseAppName.get()} [D]")
      buildConfigField("boolean", "SELF_UPDATE_ENABLED", "true")
      buildConfigField("boolean", "SMS_TRACKING_ENABLED", "true")
    }
  }
  buildFeatures {
    resValues = true
    buildConfig = true
  }
  signingConfigs {
    create("release") {
      signingProps.getProperty("storeFile")?.let { storeFile = file(it) }
      storePassword = signingProps.getProperty("storePassword")
      keyAlias = signingProps.getProperty("keyAlias")
      keyPassword = signingProps.getProperty("keyPassword")
    }
  }
  buildTypes {
    getByName("debug") {
      // Local dev server (server/catalog-worker/dev-server.ts); the emulator sees the host as
      // 10.0.2.2.
      // The key is the dev public key printed by scripts/gen-dev-keys.ts; it only signs local
      // catalogues.
      buildConfigField("String", "CATALOG_URL", "\"http://10.0.2.2:8787\"")
      buildConfigField("String", "CATALOG_PUBLIC_KEY", "\"${catalogDevKey}\"")
      // Real Google sign-in against gmail.googleapis.com when the debug OAuth client is set;
      // otherwise (or with -PgmailMock=true) the local Gmail mock (server/gmail-mock).
      val realGmail = gmailClientIdDebug.isNotEmpty() && !gmailMock
      buildConfigField(
        "String",
        "GMAIL_API_URL",
        "\"${if (realGmail) gmailApiGoogle else "http://10.0.2.2:8788"}\"",
      )
      buildConfigField(
        "String",
        "GMAIL_OAUTH_CLIENT_ID",
        "\"${if (realGmail) gmailClientIdDebug else ""}\"",
      )
    }
    getByName("release") {
      // Production Worker URL and signing key arrive with deploy (D8); empty means "use bundled".
      // ProdRelease and GitRelease refuse to build without both (verifyProdReleaseSecrets below).
      buildConfigField("String", "CATALOG_URL", "\"$catalogUrlRelease\"")
      buildConfigField("String", "CATALOG_PUBLIC_KEY", "\"$catalogPublicKeyRelease\"")
      // Gmail needs the release Google OAuth client; blank keeps the Settings row "not set up".
      buildConfigField(
        "String",
        "GMAIL_API_URL",
        "\"${if (gmailClientIdRelease.isNotEmpty()) gmailApiGoogle else ""}\"",
      )
      buildConfigField("String", "GMAIL_OAUTH_CLIENT_ID", "\"$gmailClientIdRelease\"")
      isMinifyEnabled = true
      isShrinkResources = true
      vcsInfo { include = false }
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (signingProps.getProperty("storeFile") != null) {
        signingConfig = signingConfigs.getByName("release")
      }
    }
    // Minified like release but installable without secret.properties: used for R8 launch checks
    // and by :baselineprofile (cold start, Lottie frame time). Same app id as release.
    create("benchmark") {
      initWith(getByName("release"))
      matchingFallbacks += listOf("release")
      signingConfig = signingConfigs.getByName("debug")
      isDebuggable = false
    }
  }
  packaging {
    resources {
      excludes +=
        listOf(
          "/META-INF/{AL2.0,LGPL2.1}",
          "DebugProbesKt.bin",
          "kotlin-tooling-metadata.json",
          // BouncyCastle's post-quantum lookup tables; PDF encryption never uses them.
          "org/bouncycastle/pqc/**",
          "META-INF/native-image/**",
          "META-INF/third_party_licenses/**",
        )
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = false
  }
  // PDFBox ships CJK CMaps as assets (statements here are Latin script). These patterns match file
  // names in every asset folder, so keep them specific. Identity-H/V stay. The first line repeats
  // AGP's defaults, which setting this replaces.
  androidResources {
    localeFilters += listOf("en", "hi")
    // Read in place from the APK. Compressed, every weight of the variable font takes 4 MB of heap.
    noCompress += "ttf"
    ignoreAssetsPattern =
      "!.svn:!.git:!.ds_store:!*.scc:.*:<dir>_*:!CVS:!thumbs.db:!picasa.ini:!*~:" +
        "<file>UniCNS*:<file>UniGB*:<file>UniJIS*:<file>UniKS*:" +
        "<file>Adobe-CNS*:<file>Adobe-GB*:<file>Adobe-Japan*:<file>Adobe-Korea*:" +
        "<file>GB*:<file>CNS*:<file>KSC*:<file>ETen*:<file>B5*:<file>HKscs*:" +
        "<file>90ms*:<file>90pv*:<file>83pv*:<file>Add-*:<file>EUC-*:<file>Ext-*:<file>*RKSJ-H:<file>*RKSJ-V"
  }
  splits {
    abi {
      isEnable = enableAbiSplits
      reset()
      if (enableAbiSplits) {
        include("arm64-v8a", "armeabi-v7a", "x86_64")
        isUniversalApk = false
      }
    }
  }
}

// Profile source lives in androidCMP/src/main/generated/baselineProfiles (mergeIntoMain). CI
// regenerates and commits it (baseline-profile.yml), never during a normal build.
baselineProfile {
  automaticGenerationDuringBuild = false
  saveInSrc = true
  mergeIntoMain = true
  dexLayoutOptimization = true
}

androidComponents {
  beforeVariants { variant ->
    if (
      (variant.flavorName == "Dev" && variant.buildType != "debug") ||
        (variant.flavorName == "Prod" && variant.buildType == "debug") ||
        (variant.flavorName == "Git" && variant.buildType != "release")
    ) {
      variant.enable = false
    }
  }
}

// ProdRelease and GitRelease must ship the production catalogue Worker URL and signing key. A blank
// value would silently fall back to the bundled catalogue, so fail the build up front. DevDebug is
// unaffected.
val verifyProdReleaseSecrets by tasks.registering {
  val url = catalogUrlRelease
  val key = catalogPublicKeyRelease
  doLast {
    val missing =
      listOfNotNull(
        "catalogUrl".takeIf { url.isEmpty() },
        "catalogPublicKey".takeIf { key.isEmpty() },
      )
    if (missing.isNotEmpty()) {
      throw GradleException(
        "Release builds need ${missing.joinToString(" and ")} in secret.properties (repo root, untracked). " +
          "Add the production catalogue Worker URL and its Ed25519 public key, then rebuild."
      )
    }
  }
}

tasks
  .matching { it.name == "preProdReleaseBuild" || it.name == "preGitReleaseBuild" }
  .configureEach { dependsOn(verifyProdReleaseSecrets) }

dependencies {
  implementation(projects.composeApp)
  implementation(appkit.androidx.activity.compose)
  implementation(appkit.androidx.splashscreen)
  implementation(appkit.androidx.compose.ui.tooling.preview)
  implementation(appkit.compose.foundation)
  // Pin androidx foundation to the androidx.compose.ui version (a mismatch crashed release builds).
  implementation(appkit.androidx.compose.foundation)
  implementation(appkit.compose.material3)
  implementation(appkit.bundles.appkit.energy)
  implementation(appkit.koin.android)
  implementation(appkit.androidx.profileinstaller)
  "baselineProfile"(projects.baselineprofile)
  // Self-updater APK installer: sideloaded builds only. ProdRelease stays Play-clean.
  "DevImplementation"(appkit.appkit.updater.android.installer)
  "GitImplementation"(appkit.appkit.updater.android.installer)
  debugImplementation(appkit.androidx.compose.ui.tooling)

  screenshotTestImplementation(projects.composeApp)
  screenshotTestImplementation(appkit.screenshot.validation.api)
  screenshotTestImplementation(appkit.androidx.compose.ui.tooling)
  screenshotTestImplementation(appkit.bundles.compose.mp)
  screenshotTestImplementation(appkit.kotlinx.collections.immutable)
}

// Rendering every screenshot preview needs more than the test JVM's 512 MB default.
tasks.withType<Test>().configureEach { maxHeapSize = "2g" }
