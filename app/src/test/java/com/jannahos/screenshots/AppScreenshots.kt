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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.jannahos.CityStore
import com.jannahos.PrayerAlarmActivity
import com.jannahos.SalahScheduler
import com.jannahos.Settings
import com.jannahos.LostTimeActivity
import com.jannahos.PrayerLog
import com.jannahos.PrayerWindow
import com.jannahos.SirajClock
import com.jannahos.ui.AppShell
import com.jannahos.ui.OnboardingFlow
import com.jannahos.ui.rememberNav
import com.jannahos.ui.screens.HomeScreen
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
        com.jannahos.Cities.load(ctx)
    }

    @After
    fun reset() {
        SirajClock.override = null
    }

    private fun settle(ms: Long = 1_500) {
        compose.mainClock.advanceTimeBy(ms)
        // Lists that load on another thread.
        repeat(3) { Thread.sleep(40); shadowOf(Looper.getMainLooper()).idle(); compose.mainClock.advanceTimeBy(50) }
        shadowOf(Looper.getMainLooper()).idle()
        compose.mainClock.advanceTimeBy(100)
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            JannahTheme { Box(Modifier.fillMaxSize().background(JannahColors.Cream)) { content() } }
        }
        settle()
        noTouchingLines()
        compose.onRoot().captureRoboImage(out(name))
    }

    private fun capture(name: String) {
        settle(800)
        noTouchingLines()
        compose.onRoot().captureRoboImage(out(name))
    }

    /** Wrapped text on every page: each line must have at least its own letter height to itself. */
    private fun noTouchingLines() {
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
            val found = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(found)
            found.forEach { r ->
                val letters = with(r.layoutInput.density) { r.layoutInput.style.fontSize.toPx() }
                for (l in 1 until r.lineCount) org.junit.Assert.assertTrue("lines touch in: ${r.layoutInput.text}",
                    r.getLineBaseline(l) - r.getLineBaseline(l - 1) >= letters * 1.1f)
            }
        }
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
        shoot("01_setup_1_welcome") { OnboardingFlow(onDone = {}) }
        clickText("Begin"); capture("01_setup_2_city")
        clickText("Continue"); capture("01_setup_3_masjid")
        clickText("Continue"); capture("01_setup_4_plan")
        clickText("Continue"); capture("01_setup_5_allow")
    }

    /** Opens a page through the real navigation, so the routes and transitions are exercised too. */
    private fun page(name: String, vararg taps: String) {
        shoot(name) { AppShell(rememberNav()) }
        compose.onNodeWithContentDescription("Settings").performClick()
        settle(800)
        taps.forEach { clickText(it) }
        capture(name)
    }
    @Test fun settings() = page("04_settings")
    @Test fun times() = page("04_settings_times", "Prayer times")
    @Test fun city() = page("04_settings_city", "Prayer times", "City")
    @Test fun cityInCountry() {
        page("04_settings_city_country", "Prayer times", "City")
        clickText("Albania")
        compose.onNodeWithText("Tirana").assertExists()
        capture("04_settings_city_country")
    }
    @Test fun citySearch() {
        page("04_settings_city_search", "Prayer times", "City")
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("mad")
        repeat(10) { Thread.sleep(50); settle(300) }
        capture("04_settings_city_search")
    }
    @Test fun method() = page("04_settings_method", "Prayer times", "Method")
    @Test fun masjid() = page("04_settings_masjid", "My masjid")
    @Test fun alerts() = page("04_settings_alerts", "Alerts")
    @Test fun during() {
        PrayerWindow.setBlockOn(ctx, true)
        page("04_settings_during", "During prayer")
    }
    @Test fun plan() = page("04_settings_plan", "Where I pray")
    @Test fun health() = page("04_settings_check", "Alert check")

    /** Scrolls to the saved-masjid rows at the bottom of the page. */
    @Test fun masjidPlaces() {
        com.jannahos.Masjid.add(ctx, com.jannahos.Masjid.Place(13.4549, -16.5790))
        page("04_settings_masjid_place", "My masjid")
        compose.onNodeWithText("I'm at my masjid now").performScrollTo()
        compose.onNodeWithText("Masjid 1").assertExists()
        capture("04_settings_masjid_place")
    }

    @Test fun masjidEditDialog() {
        page("04_settings_masjid_edit", "My masjid")
        clickText("Asr")
        compose.onNodeWithText("Save").assertExists()
        clickText("Save")
    }

    /** A window is open and a verse is waiting: "I prayed" ends the window from Today. */
    @Test fun todayDuringPrayer() {
        val now = System.currentTimeMillis()
        PrayerWindow.open(ctx, "Asr", now - 60_000L, now + 600_000L)
        ctx.getSharedPreferences("siraj_reward", Context.MODE_PRIVATE).edit().putInt("verse", 1).putLong("at", now).commit()
        shoot("03_today_window_and_verse") { HomeScreen(go = {}) }
        clickText("I prayed"); settle(1_000)
        org.junit.Assert.assertNull(PrayerWindow.current(ctx))
    }

    @Test fun lostTime() {
        // No city, so the time of day this test runs at doesn't make the question outdated.
        ctx.getSharedPreferences("jannah_settings", Context.MODE_PRIVATE).edit().putFloat("lat", 0f).putFloat("lon", 0f).commit()
        PrayerLog.setPending(ctx, "Fajr", System.currentTimeMillis() - 3 * 3_600_000L)
        shootActivity("07_missed", LostTimeActivity::class.java)
    }

    private fun today(key: String) { atPrayer(key); shoot("03_today_$key") { HomeScreen(go = {}) } }
    @Test fun todayFajr() = today("fajr")
    @Test fun todayDhuhr() = today("dhuhr")
    @Test fun todayAsr() = today("asr")
    @Test fun todayMaghrib() = today("maghrib")
    @Test fun todayIsha() = today("isha")

    /** The reported bug: Maghrib's last warning is still up when Isha comes in. */
    @Test fun ishaReplacesMaghribOnScreen() {
        shadowOf(ctx.getSystemService(android.app.KeyguardManager::class.java)).setKeyguardLocked(true)
        fun alarm(prayer: String) = Intent(ctx, PrayerAlarmActivity::class.java).putExtra("prayer", prayer)
        val c = Robolectric.buildActivity(PrayerAlarmActivity::class.java, alarm("Maghrib").putExtra(PrayerAlarmActivity.EXTRA_ENDING, true)).setup()
        settle(); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        compose.onNodeWithText("Maghrib is ending").assertExists()
        c.newIntent(alarm("Isha"))
        settle(); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        compose.onNodeWithText("Isha is now").assertExists()
        compose.onNodeWithText("Maghrib is ending").assertDoesNotExist()
        c.get().window.decorView.captureRoboImage(out("05_isha_after_maghrib"))
    }

    /** Noticed as prayed before the window opens: it must not open later, and another prayer's window is untouched. */
    @Test fun prayedEarlyNeverSilencesLater() {
        val now = System.currentTimeMillis()
        PrayerWindow.prayed(ctx, "Asr", now - 60_000L)
        PrayerWindow.open(ctx, "Asr", now - 60_000L, now + 600_000L)
        org.junit.Assert.assertNull(PrayerWindow.current(ctx))
        PrayerWindow.open(ctx, "Maghrib", now, now + 600_000L)
        PrayerWindow.prayed(ctx, "Asr", now - 60_000L)
        org.junit.Assert.assertEquals("Maghrib", PrayerWindow.current(ctx)?.prayer)
    }

    private fun ending(name: String) {
        shadowOf(ctx.getSystemService(android.app.KeyguardManager::class.java)).setKeyguardLocked(true)
        val now = System.currentTimeMillis()
        val c = Robolectric.buildActivity(PrayerAlarmActivity::class.java, Intent(ctx, PrayerAlarmActivity::class.java).putExtra("prayer", "Maghrib")
            .putExtra(PrayerAlarmActivity.EXTRA_ENDING, true).putExtra(com.jannahos.PrayerReminderReceiver.EXTRA_ENDS_AT, now + 1_178_000L)).setup()
        settle(); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        compose.onNodeWithText("Maghrib is ending").assertExists()
        noTouchingLines()
        c.get().window.decorView.captureRoboImage(out(name))
    }

    @Config(qualifiers = "w360dp-h780dp-xxhdpi") @Test fun endingOnAnOrdinaryPhone() = ending("05_ending")

    // Small phones, or large text: the same pages with much less room.
    @Config(qualifiers = SMALL) @Test fun smallEnding() = ending("08_small_ending")
    @Config(qualifiers = SMALL) @Test fun smallToday() { atPrayer("asr"); shoot("08_small_today") { HomeScreen(go = {}) } }
    @Config(qualifiers = SMALL) @Test fun smallAlerts() = page("08_small_alerts", "Alerts")
    @Config(qualifiers = SMALL) @Test fun smallDuring() { PrayerWindow.setBlockOn(ctx, true); page("08_small_during", "During prayer") }
    @Config(qualifiers = SMALL) @Test fun smallMasjid() = page("08_small_masjid", "My masjid")
    @Config(qualifiers = SMALL) @Test fun smallPlan() = page("08_small_plan", "Where I pray")

    /** The whole alerts page at once, on a very tall screen. */
    @Config(qualifiers = "w411dp-h1500dp-xhdpi") @Test fun alertsWhole() {
        page("04_settings_alerts_whole", "Alerts")
        compose.onNodeWithText("Chime").assertExists()
    }

    @Test fun prayerAlarm() {
        shadowOf(ctx.getSystemService(android.app.KeyguardManager::class.java)).setKeyguardLocked(true)
        shootActivity("05_prayer_alarm", PrayerAlarmActivity::class.java) { putExtra("prayer", "Asr") }
    }

    private companion object {
        const val SMALL = "w320dp-h640dp-xhdpi"
    }
}
