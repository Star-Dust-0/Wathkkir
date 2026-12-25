plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

android {
  namespace = "com.wathakker.wear"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.wathakker.app" + (if (providers.gradleProperty("compareSuffix").isPresent) ".compare" else "")
    minSdk = 30
    targetSdk = 36
    versionCode = 202104
    versionName = "2.1.4"
  }

  signingConfigs {
    create("debugConfig") {
      storeFile = file("${System.getProperty("user.home")}/.android/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
    val relPath = System.getenv("WATHKKIR_RELEASE_KEYSTORE") ?: providers.gradleProperty("WATHKKIR_RELEASE_KEYSTORE").orNull
    val relStorePass = System.getenv("WATHKKIR_STORE_PASSWORD") ?: providers.gradleProperty("WATHKKIR_STORE_PASSWORD").orNull
    val relAlias = System.getenv("WATHKKIR_KEY_ALIAS") ?: providers.gradleProperty("WATHKKIR_KEY_ALIAS").orNull
    val relKeyPass = System.getenv("WATHKKIR_KEY_PASSWORD") ?: providers.gradleProperty("WATHKKIR_KEY_PASSWORD").orNull
    if (!relPath.isNullOrBlank() && !relStorePass.isNullOrBlank() && !relAlias.isNullOrBlank() && !relKeyPass.isNullOrBlank()) {
      create("releaseConfig") {
        storeFile = file(relPath)
        storePassword = relStorePass
        keyAlias = relAlias
        keyPassword = relKeyPass
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.findByName("releaseConfig")
    }
    debug { signingConfig = signingConfigs.getByName("debugConfig") }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    buildConfig = true
  }
  // 4.2.5: keep only the watch app's two languages out of the libraries' translations.
  androidResources {
    localeFilters += listOf("ar", "en")
  }
  lint { abortOnError = true }
}

// Print each unit test as it runs, so a green CI run shows which tests executed.
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
  testLogging { events("passed", "failed", "skipped") }
}

dependencies {
  implementation(project(":core-prayer"))
  debugImplementation("androidx.wear.protolayout:protolayout-expression-pipeline:1.3.0")
  implementation(platform("androidx.compose:compose-bom:${providers.gradleProperty("composeBom").getOrElse("2025.10.01")}"))
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.activity.compose)
  implementation("androidx.compose.ui:ui")
  implementation("androidx.compose.foundation:foundation")
  implementation("androidx.wear.compose:compose-foundation:1.5.0")
  implementation("androidx.wear.compose:compose-material3:1.5.0")
  implementation("androidx.wear.compose:compose-navigation:1.5.0")
  implementation("androidx.wear.watchface:watchface-complications-data-source-ktx:1.2.1")
  implementation("androidx.wear.tiles:tiles:1.4.1")
  implementation("androidx.wear.protolayout:protolayout:1.3.0")
  implementation("androidx.wear.protolayout:protolayout-expression:1.3.0")
  implementation("androidx.wear:wear:1.3.0")
  // 4.2.5: kept deliberately. Removing it made :wear:lintRelease fail with
  // InvalidFragmentVersionForActivityResult: the ActivityResult APIs used in MainActivity need
  // androidx.fragment >= 1.3 on the classpath, and the transitive copy is older. The saving from
  // dropping the line was nil anyway (the library arrives transitively).
  implementation("androidx.fragment:fragment:1.8.5")
  implementation("androidx.wear:wear-remote-interactions:1.1.0")
  implementation("androidx.concurrent:concurrent-futures:1.2.0")
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation("com.google.android.gms:play-services-wearable:19.0.0")
  debugImplementation("androidx.wear.tiles:tiles-renderer:1.4.1")
  debugImplementation("androidx.wear.watchface:watchface-complications-rendering:1.2.1")
  // 4.0: the iqama sync parser is unit-tested in CI (:wear:testDebugUnitTest).
  testImplementation(libs.junit)
  // The unit tests parse a release payload with org.json; the mockable android.jar stub would throw.
  testImplementation("org.json:json:20240303")
}
