plugins {
  alias(libs.plugins.kotlin.jvm)
}

kotlin {
  jvmToolchain(17)
}

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
  testLogging { events("passed", "failed", "skipped") }
}

dependencies {
  testImplementation(libs.junit)
}
