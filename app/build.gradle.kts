import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing (upload key). Never stored in git.
// CI: SIRAJ_KEYSTORE_PATH / SIRAJ_KEYSTORE_PASSWORD / SIRAJ_KEY_ALIAS / SIRAJ_KEY_PASSWORD.
// Local: an optional, git-ignored keystore.properties in the project root with
// storeFile, storePassword, keyAlias, keyPassword. Without either, release builds are unsigned.
val localSigning = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(env: String, prop: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() } ?: localSigning.getProperty(prop)?.takeIf { it.isNotBlank() }

val releaseStorePath = signingValue("SIRAJ_KEYSTORE_PATH", "storeFile")
val releaseSigningAvailable = releaseStorePath?.let { file(it).exists() } == true &&
    signingValue("SIRAJ_KEYSTORE_PASSWORD", "storePassword") != null &&
    signingValue("SIRAJ_KEY_ALIAS", "keyAlias") != null

android {
    namespace = "com.jannahos"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.siraj"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.0.1"
    }



    signingConfigs {
        // One fixed debug key for every test build, so each new APK installs over the last.
        // Not a secret: debug keys only sign test builds (the release key lives elsewhere).
        getByName("debug") {
            storeFile = file("siraj-debug.p12")
            storeType = "pkcs12"
            storePassword = "android"
            keyAlias = "siraj-debug"
            keyPassword = "android"
        }
        if (releaseSigningAvailable) {
            create("release") {
                storeFile = file(releaseStorePath!!)
                storeType = "pkcs12"
                storePassword = signingValue("SIRAJ_KEYSTORE_PASSWORD", "storePassword")
                keyAlias = signingValue("SIRAJ_KEY_ALIAS", "keyAlias")
                keyPassword = signingValue("SIRAJ_KEY_PASSWORD", "keyPassword")
                    ?: signingValue("SIRAJ_KEYSTORE_PASSWORD", "storePassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        compose = true
    }

    lint {
        abortOnError = false
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("com.batoulapps.adhan:adhan:1.2.1")
    // Masjid code: draw a QR (ZXing) and scan one (Google code scanner, no camera permission).
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")

    testImplementation("junit:junit:4.13.2")

    // Screenshot tests (JVM, no emulator): ./gradlew testDebugUnitTest -Pscreenshots
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.43.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.43.0")
    testImplementation(platform("androidx.compose:compose-bom:2024.09.03"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Screenshot tests render every screen; they run only when asked for, and then only they run.
tasks.withType<Test>().configureEach {
    if (project.hasProperty("screenshots")) {
        systemProperty("roborazzi.test.record", "true")
        systemProperty("siraj.screenshots.dir", rootProject.file("app/build/screenshots").absolutePath)
        filter { includeTestsMatching("*AppScreenshots*") }
        maxHeapSize = "3g"
    } else {
        filter { excludeTestsMatching("*AppScreenshots*") }
    }
}



// Show full assertion messages in CI logs (e.g. every prayer-time mismatch).
tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStandardStreams = false
    }
}
