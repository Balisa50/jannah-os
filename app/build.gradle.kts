import java.util.Properties
import java.util.zip.GZIPOutputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Hadith data is kept as readable JSON in data/ and gzipped into the APK at build time.
// hadiths_merged: Arabic of the seven collections. hadeethenc_en: HadeethEnc.com English (licensed).
val hadithSources = mapOf(
    "hadiths_merged.bin" to layout.projectDirectory.file("../data/hadiths_merged.json"),
    "hadeethenc_en.bin" to layout.projectDirectory.file("../data/hadeethenc_en.json")
)
val compressedHadithAssets = layout.buildDirectory.dir("generated/hadith-assets")
val compressHadithAsset by tasks.registering {
    hadithSources.values.forEach { inputs.file(it) }
    outputs.dir(compressedHadithAssets)
    doLast {
        hadithSources.forEach { (name, source) ->
            val output = compressedHadithAssets.get().file(name).asFile
            output.parentFile.mkdirs()
            source.asFile.inputStream().use { input ->
                GZIPOutputStream(output.outputStream().buffered()).use { gzip ->
                    input.copyTo(gzip)
                }
            }
        }
    }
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
        // End-to-end journey tests on an emulator (androidTest/, run by .github/workflows/e2e.yml).
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // 81 MB of Mushaf page images ship as an on-demand Play asset pack (see :mushaf_pack).
    assetPacks += listOf(":mushaf_pack")

    sourceSets {
        getByName("main") {
            assets.srcDir(compressedHadithAssets)
        }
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
        animationsDisabled = true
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
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("com.batoulapps.adhan:adhan:1.2.1")
    implementation("com.google.android.play:asset-delivery:2.2.2")
    implementation("net.zetetic:sqlcipher-android:4.5.4")
    implementation("androidx.sqlite:sqlite-ktx:2.4.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
    implementation("androidx.media3:media3-datasource:1.5.1")
    implementation("androidx.media3:media3-database:1.5.1")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")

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


tasks.named("preBuild").configure {
    dependsOn(compressHadithAsset)
}

// Show full assertion messages in CI logs (e.g. every prayer-time mismatch).
tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStandardStreams = false
    }
}
