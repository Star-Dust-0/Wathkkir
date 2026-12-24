plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.wathakker.app" + (if (providers.gradleProperty("compareSuffix").isPresent) ".compare" else "")
    minSdk = 24
    targetSdk = 36
    versionCode = 104205
    versionName = "4.2.5"
  }

  signingConfigs {
    create("debugConfig") {
      storeFile = file("${System.getProperty("user.home")}/.android/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  testOptions { unitTests.isIncludeAndroidResources = true }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      // All widget layouts/IDs use static R.* refs; res/raw/keep.xml preserves CI-injected adhan_* files.
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
  // 4.2.5: only the languages the app ships strings for are kept out of the libraries' translations.
  androidResources {
    localeFilters += listOf("ar", "de", "en", "es", "fr", "id", "it", "pt", "ru", "tr", "ur")
  }
  lint { abortOnError = true }
}

// Room writes its schema JSON here so migrations are reviewable and testable.
ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}

tasks.withType<JavaCompile>().configureEach {
  options.compilerArgs.addAll(listOf("-Xmaxerrs", "200000", "-Xmaxwarns", "50"))
}

dependencies {
  implementation(project(":core-prayer"))
  ksp(libs.androidx.room.compiler)
  implementation(platform("androidx.compose:compose-bom:${providers.gradleProperty("composeBom").getOrElse("2025.09.00")}"))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  // Verification override only. Default stays the currently recovered BOM until paired regression passes.
  implementation("androidx.compose.material3:material3:${providers.gradleProperty("material3Version").getOrElse("1.4.0")}")
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.appcompat)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation("androidx.autofill:autofill:1.1.0")
  implementation("com.google.android.gms:play-services-wearable:19.0.0")
  implementation("androidx.profileinstaller:profileinstaller:1.4.1")
  implementation("dev.chrisbanes.haze:haze:1.6.0")

  testImplementation(libs.junit)
  testImplementation(libs.robolectric)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.androidx.core)
  testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
  testImplementation("androidx.room:room-testing:2.7.0")
}
