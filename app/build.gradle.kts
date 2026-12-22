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
    versionCode = 104202
    versionName = "4.2.2"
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
  lint { abortOnError = true }
}

// Generate a compile-time static raw-resource lookup from resources present in this build.
// Approved adhan assets are supplied by release workflows, not committed to the repository.
val generatedAdhanDir = layout.buildDirectory.dir("generated/source/adhanIds/main")
val generatedAdhanFile = generatedAdhanDir.map { it.file("com/example/utils/AdhanResourceIds.kt") }
val generateAdhanResourceIds by tasks.registering {
  val rawResources = file("src/main/res/raw")
  inputs.files(fileTree(rawResources) { include("adhan_*") })
  outputs.file(generatedAdhanFile)
  doLast {
    val names = fileTree(rawResources).files
      .map { it.nameWithoutExtension }
      .filter { it.startsWith("adhan_") }
      .distinct()
      .sorted()
    val source = buildString {
      appendLine("package com.example.utils")
      appendLine("import com.example.R")
      appendLine("internal object AdhanResourceIds {")
      appendLine("  fun id(rawName: String): Int = when (rawName) {")
      names.forEach { name -> appendLine("    \"$name\" -> R.raw.$name") }
      appendLine("    else -> 0")
      appendLine("  }")
      appendLine("}")
    }
    generatedAdhanFile.get().asFile.apply {
      parentFile.mkdirs()
      writeText(source)
    }
  }
}
android.sourceSets.getByName("main").java.srcDir(generatedAdhanDir.get().asFile)
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
  dependsOn(generateAdhanResourceIds)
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
