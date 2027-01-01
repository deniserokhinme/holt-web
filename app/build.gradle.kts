plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.cyclonedx.bom")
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

/**
 * A bundle is being built (the Play build): it splits by processor itself, and can't with `splits` on.
 * This counts for the whole Gradle run: build the APKs in a run of their own, or they come out unsplit.
 */
val bundling = gradle.startParameter.taskNames.any { it.contains("bundle", ignoreCase = true) }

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
        targetSdk = 36
        versionName = "2026.7.0"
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

    // Two builds of the same app (same id and key, so each updates the other):
    // - github: the releases on GitHub (APKs, Downloader); updates itself from there and installs
    //   Holt Drop from its releases;
    // - play: for Google Play, which updates it; no updater of its own (Play doesn't allow one),
    //   Holt Drop is a link to its releases page.
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            buildConfigField("boolean", "PLAY_STORE_BUILD", "false")
        }
        create("play") {
            dimension = "store"
            buildConfigField("boolean", "PLAY_STORE_BUILD", "true")
        }
    }

    buildTypes {
        release {
            // R8: unused code and resources out, the rest shrunk (keep rules in proguard-rules.pro;
            // GeckoView brings its own).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
        buildConfig = true
    }

    // Only the app's own languages from the libraries' resources (it has en, de and pl).
    androidResources {
        localeFilters += listOf("en", "de", "pl")
    }

    // Unit tests live next to the code they check, in a tests/ folder (input/tests/, state/tests/, …):
    // the test source set reads them from src/main/java, and the app's own build leaves them out
    // (see the compile tasks below).
    sourceSets {
        getByName("test").kotlin.directories.add("src/main/java")
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Robolectric loads its native runtime with System.load: allow it (newer JDKs warn otherwise).
        unitTests.all { it.jvmArgs("--enable-native-access=ALL-UNNAMED") }
    }

    packaging {
        jniLibs.useLegacyPackaging = true
        // The native libraries all come ready-made (GeckoView, androidx) with their debug symbols
        // already stripped; there's nothing to strip, so don't try (it only warned and gave up).
        jniLibs.keepDebugSymbols += "**/*.so"
        // Library metadata nothing reads at run time.
        resources.excludes += listOf("META-INF/*.version", "META-INF/*.kotlin_module", "kotlin/**", "DebugProbesKt.bin")
    }

    // One APK per processor: the engine for all of them in one file is ~260 MB, for one ~100 MB.
    // TVs are ARM: arm64-v8a for the newer ones, armeabi-v7a for 32-bit systems.
    splits {
        abi {
            isEnable = !bundling
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }
}

dependencies {
    implementation("org.mozilla.geckoview:geckoview:162.0.20261218144139")

    implementation("androidx.core:core-ktx:1.20.0")
    // QR code for "Send from phone".
    implementation("com.google.zxing:core:3.6.0")
    implementation("androidx.activity:activity-compose:1.13.1")

    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    val junit = "junit:junit:4.13.2"
    val robolectric = "org.robolectric:robolectric:4.18.1"
    val testCore = "androidx.test:core:1.7.0"
    testImplementation(junit)
    testImplementation(robolectric)
    testImplementation(testCore)
    // Android Studio sees the tests/ folders as app code: these let it resolve the test imports.
    // compileOnly never reaches the APK, and the app's own build leaves tests/ out anyway.
    compileOnly(junit)
    compileOnly(robolectric)
    compileOnly(testCore)
}

// SBOM of the release APK (the github build): only what ships in it (no tests, no build tools), as
// build/reports/cyclonedx-direct/bom.json. CI attaches it to each release.
tasks.named<org.cyclonedx.gradle.CyclonedxDirectTask>("cyclonedxDirectBom") {
    includeConfigs.set(listOf("githubReleaseRuntimeClasspath"))
    componentName.set("holt-web")
    componentVersion.set(android.defaultConfig.versionName)
    projectType.set(org.cyclonedx.model.Component.Type.APPLICATION)
    includeBuildSystem.set(false)
}

// tests/ folders: only in the unit tests, never in the app.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    if (name.contains("UnitTest")) include("**/tests/**") else exclude("**/tests/**")
}
