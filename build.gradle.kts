plugins {
    id("com.android.application") version "9.5.3" apply false
    // AGP 9 brings Kotlin itself; the Compose plugin version also sets the Kotlin version.
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    // SBOM (CycloneDX): which libraries and versions go into the APK, published with each release.
    id("org.cyclonedx.bom") version "3.6.1" apply false
}
