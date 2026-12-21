pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "Wathkkir"

include(":core-prayer")
include(":app")

// Wear OS watch app: only part of the build when asked for, so phone builds are unaffected.
if (providers.gradleProperty("withWear").isPresent) include(":wear")

if (providers.gradleProperty("withVerification").isPresent) include(":widgethost")

if (providers.gradleProperty("withVerification").isPresent) include(":uiprobe")

if (providers.gradleProperty("withVerification").isPresent) include(":tilehost")
