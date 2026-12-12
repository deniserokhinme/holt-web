plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

/**
 * Versions are year.minor.patch: 2026.1.0, 2026.1.1 (a newer engine build), 2026.2.0, then 2027.1.0.
 * The version code follows from it (2026.1.0 → 20260100), so only versionName is ever changed.
 */
fun versionCodeOf(name: String): Int {
    val (year, minor, patch) = name.split('.').map(String::toInt)
    require(minor in 0..99 && patch in 0..99) { "minor and patch go up to 99: $name" }
    return year * 10000 + minor * 100 + patch
}

android {
    namespace = "dev.erokhin.holt.web"
    // GeckoView 161 requires the minor API version 37.2.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "dev.erokhin.holt.web"
        minSdk = 26
        targetSdk = 35
        versionName = "2026.2.0"
        versionCode = versionCodeOf(versionName!!)
    }

    // Release key from the environment (CI secrets): HOLT_KEYSTORE is the path to the keystore.
    val keystore = System.getenv("HOLT_KEYSTORE")?.takeIf { it.isNotBlank() }?.let { file(it) }
    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = keystore
                storePassword = System.getenv("HOLT_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("HOLT_KEY_ALIAS")
                keyPassword = System.getenv("HOLT_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Without a release key it's signed with the debug key,
            // so `assembleRelease` gives an installable APK right away.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        jniLibs.useLegacyPackaging = true
    }

    // One APK per processor: the engine for all of them in one file is ~260 MB, for one ~100 MB.
    // TVs are ARM: arm64-v8a for the newer ones, armeabi-v7a for 32-bit systems.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }
}

dependencies {
    implementation("org.mozilla.geckoview:geckoview:162.0.20261204170453")

    implementation("androidx.core:core-ktx:1.16.0")
    // QR code for "Send from phone".
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.activity:activity-compose:1.10.1")

    implementation(platform("androidx.compose:compose-bom:2025.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
}
