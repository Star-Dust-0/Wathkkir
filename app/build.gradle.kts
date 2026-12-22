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
abstract class GenerateAdhanResourceIds : org.gradle.api.DefaultTask() {
  @get:org.gradle.api.tasks.InputDirectory
  abstract val rawResources: org.gradle.api.file.DirectoryProperty

  @get:org.gradle.api.tasks.OutputDirectory
  abstract val outputDirectory: org.gradle.api.file.DirectoryProperty

  @org.gradle.api.tasks.TaskAction
  fun generate() {
    val names = rawResources.get().asFile.listFiles().orEmpty()
      .filter { it.isFile && it.name.startsWith("adhan_") }
      .map { it.nameWithoutExtension }
      .distinct()
      .sorted()
    val source = buildString {
      appendLine("package com.example.utils;")
      appendLine("import com.example.R;")
      appendLine("public final class AdhanResourceIds {")
      appendLine("  private AdhanResourceIds() {}")
      appendLine("  public static int id(String rawName) {")
      appendLine("    switch (rawName) {")
      names.forEach { name -> appendLine("      case \"$name\": return R.raw.$name;") }
      appendLine("      default: return 0;")
      appendLine("    }")
      appendLine("  }")
      appendLine("}")
    }
    outputDirectory.get().file("com/example/utils/AdhanResourceIds.java").asFile.apply {
      parentFile.mkdirs()
      writeText(source)
    }
  }
}

val generatedAdhanDir = layout.buildDirectory.dir("generated/source/adhanIds/main")
val generateAdhanResourceIds = tasks.register<GenerateAdhanResourceIds>("generateAdhanResourceIds") {
  rawResources.set(layout.projectDirectory.dir("src/main/res/raw"))
  outputDirectory.set(generatedAdhanDir)
}
android.sourceSets.getByName("main").java.srcDir(generatedAdhanDir.get().asFile)
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
  dependsOn(generateAdhanResourceIds)
}
tasks.matching { it.name.startsWith("ksp") && it.name.endsWith("Kotlin") }.configureEach {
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
