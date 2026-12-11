package com.jannahos.screenshots

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.jannahos.CityStore
import com.jannahos.PrayerAlarmActivity
import com.jannahos.SalahScheduler
import com.jannahos.Settings
import com.jannahos.SettingsActivity
import com.jannahos.SirajClock
import com.jannahos.ui.OnboardingFlow
import com.jannahos.ui.screens.HomeScreen
import com.jannahos.ui.screens.PermissionSetupScreen
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/**
 * Renders SIRAJ's prayer screens to PNG.
 * Run: ./gradlew testDebugUnitTest -Pscreenshots  ->  app/build/screenshots/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class AppScreenshots {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private fun out(name: String): String {
        val dir = File(System.getProperty("siraj.screenshots.dir") ?: "build/screenshots")
        dir.mkdirs()
        return File(dir, "$name.png").path
    }

    @Before
    fun seed() {
        ctx.getSharedPreferences("jannah_settings", Context.MODE_PRIVATE).edit()
            .putFloat("lat", 13.4549f).putFloat("lon", -16.5790f).apply()
        CityStore.set(ctx, "Banjul", "Gambia")
        Settings.setOnboardingComplete(ctx)
        compose.mainClock.autoAdvance = false
    }

    @After
    fun reset() {
        SirajClock.override = null
    }

    private fun settle(ms: Long = 1_500) {
        compose.mainClock.advanceTimeBy(ms)
        shadowOf(Looper.getMainLooper()).idle()
        compose.mainClock.advanceTimeBy(100)
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            JannahTheme { Box(Modifier.fillMaxSize().background(JannahColors.Cream)) { content() } }
        }
        settle()
        compose.onRoot().captureRoboImage(out(name))
    }

    private fun capture(name: String) {
        settle(800)
        compose.onRoot().captureRoboImage(out(name))
    }

    private fun clickText(text: String) {
        compose.onNodeWithText(text).performClick()
        settle(800)
    }

    private fun atPrayer(key: String) {
        val times = SalahScheduler.todayTimes(ctx, Settings.lat(ctx), Settings.lon(ctx))
        SirajClock.override = (times[key] ?: error("no $key time")) + 25 * 60_000L
    }

    private fun shootActivity(name: String, cls: Class<out Activity>, extras: Intent.() -> Unit = {}) {
        val controller = Robolectric.buildActivity(cls, Intent(ctx, cls).apply(extras)).setup()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1_500))
        controller.get().window.decorView.captureRoboImage(out(name))
    }

    @Test fun onboarding() {
        ctx.getSharedPreferences("jannah_settings", Context.MODE_PRIVATE).edit().putBoolean("onboarded", false).apply()
        shoot("01_onboarding_1_welcome") { OnboardingFlow(onDone = {}) }
        clickText("Begin"); capture("01_onboarding_2_features")
        clickText("Continue"); capture("01_onboarding_3_name")
        clickText("Continue"); capture("01_onboarding_4_city")
    }

    @Test fun permissions() = shoot("02_permissions") { PermissionSetupScreen(onAllSet = {}) }

    private fun today(key: String) { atPrayer(key); shoot("03_today_$key") { HomeScreen(onOpenSettings = {}) } }
    @Test fun todayFajr() = today("fajr")
    @Test fun todayDhuhr() = today("dhuhr")
    @Test fun todayAsr() = today("asr")
    @Test fun todayMaghrib() = today("maghrib")
    @Test fun todayIsha() = today("isha")

    @Test fun settings() = shootActivity("04_settings", SettingsActivity::class.java)

    @Test fun prayerAlarm() {
        shadowOf(ctx.getSystemService(android.app.KeyguardManager::class.java)).setKeyguardLocked(true)
        shootActivity("05_prayer_alarm", PrayerAlarmActivity::class.java) { putExtra("prayer", "Asr") }
    }
}
