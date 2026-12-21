plugins {
    id("com.android.application") version "9.5.3" apply false
    // AGP 9 brings Kotlin itself; the Compose plugin version also sets the Kotlin version.
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    // The app's texts (assets/i18n/*.json) are read into classes.
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21" apply false
}
