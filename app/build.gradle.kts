import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.fadhli.sonata"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.fadhli.sonata"
        minSdk = 26
        targetSdk = 36
        // Local builds default to 1 / 0.1.0; the release workflow overrides both
        // with -PsonataVersionCode / -PsonataVersionName (see .github/workflows/release.yml).
        versionCode = (findProperty("sonataVersionCode") as String?)?.toInt() ?: 1
        versionName = (findProperty("sonataVersionName") as String?) ?: "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing comes ONLY from the environment (CI secrets); with
    // SONATA_KEYSTORE_PATH unset the release build stays unsigned (PR CI, local).
    val keystorePath: String? = System.getenv("SONATA_KEYSTORE_PATH")
    if (!keystorePath.isNullOrBlank()) {
        signingConfigs {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("SONATA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SONATA_KEY_ALIAS")
                keyPassword = System.getenv("SONATA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            if (!keystorePath.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests {
            // Robolectric needs merged resources/assets (Compose screenshots, Room schemas).
            isIncludeAndroidResources = true
            all { it.systemProperty("robolectric.pixelCopyRenderMode", "hardware") }
        }
    }
    sourceSets {
        // Robolectric unit tests read the debug variant's merged assets, so the
        // exported Room schemas go in as debug assets for the JVM migration test.
        // Debug builds only; the release APK does not carry them.
        getByName("debug").assets.srcDir("$projectDir/schemas")
        // Exported Room schemas (app/schemas/) as androidTest assets, so
        // MigrationTestHelper can create the database at an old version.
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // mockk-android (androidTest) drags in junit-jupiter jars that each
            // ship these; androidTest packaging fails on the duplicates.
            excludes += "/META-INF/{LICENSE.md,LICENSE-notice.md}"
        }
    }
}

kotlin {
    // Match compileOptions above — without this, Kotlin infers its JVM
    // target from the JDK running Gradle rather than from this project's
    // declared Java compatibility, which only actually surfaces as a build
    // failure ("Inconsistent JVM Target Compatibility") on a JDK newer than
    // 11 (e.g. Android Studio's bundled JBR 21).
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

ksp {
    // Room's schema history, committed to the repo — lets Room detect
    // schema changes between versions and is needed before any real
    // migration (not needed yet at version 1, but cheap to wire up now
    // rather than retrofitting it once a migration is actually due).
    // Configured directly as a KSP processor arg rather than pulling in the
    // separate `androidx.room` Gradle plugin, which isn't otherwise needed
    // (that plugin's only job is this DSL + a couple of lint conveniences)
    // — one fewer new dependency to flag per CLAUDE.md.
    arg("room.schemaLocation", "$projectDir/schemas")
}

// room-testing -> room-migration is built against kotlinx-serialization 1.8.1,
// but the androidTest classpath is aligned to the app's own runtime classpath,
// which resolves 1.7.3 (Navigation/Lifecycle) — MigrationTestHelper then dies
// with AbstractMethodError in room-migration's schema bundle serializers.
// Pin androidTest and the JVM unit-test classpath only (the JVM migration test
// hits the same error); the shipped app's classpath is untouched.
configurations.matching {
    it.name.contains("AndroidTest", ignoreCase = true) || it.name.contains("UnitTest", ignoreCase = true)
}.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlinx" && requested.name.startsWith("kotlinx-serialization-core")) {
            useVersion("1.8.1")
        }
    }
}

dependencies {
    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)

    // AndroidX core / lifecycle
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Persistence for prefs (theme, sort order, last played, etc.)
    implementation(libs.androidx.datastore.preferences)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Playback: Media3 ExoPlayer + MediaSession (background playback, notification, lockscreen controls)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.common)

    // Album art loading/caching, backed by a custom Fetcher (see ui/common/AlbumArtFetcher.kt)
    implementation(libs.coil.compose)

    // Persistence for user-generated data (playlists, favorites) — Room,
    // keyed by MediaStore track ID, distinct from the library data itself.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Test
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.truth)
    // JVM screenshot + migration tests (Robolectric native graphics)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.room.testing)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    // MigrationTestHelper for SonataDatabaseMigrationTest; same version as Room.
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.mockk.android)
    androidTestImplementation(libs.truth)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
