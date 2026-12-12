plugins {
    // AGP 9 has Kotlin built in; add the Compose compiler plugin for Jetpack Compose.
    id("com.android.application") version "9.2.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}
