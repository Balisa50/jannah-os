package com.jannahos.screenshots

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.jannahos.BedtimeActivity
import com.jannahos.BedtimeLockActivity
import com.jannahos.CityStore
import com.jannahos.PrayerAlarmActivity
import com.jannahos.QiblaActivity
import com.jannahos.SalahCommitmentActivity
import com.jannahos.SalahScheduler
import com.jannahos.Settings
import com.jannahos.SettingsActivity
import com.jannahos.SirajClock
import com.jannahos.SirajWidget
import com.jannahos.TahajjudAlarmActivity
import com.jannahos.siraj.layer.IntentionGateActivity
import com.jannahos.siraj.notes.SummonTextActivity
import com.jannahos.ui.JannahApp
import com.jannahos.ui.JannahSplashScreen
import com.jannahos.ui.OnboardingFlow
import com.jannahos.ui.quran.QuranReaderScreen
import com.jannahos.ui.screens.CityPickerScreen
import com.jannahos.ui.screens.CrashReportScreen
import com.jannahos.ui.screens.GuardianSetupScreen
import com.jannahos.ui.screens.MushafPageScreen
import com.jannahos.ui.screens.OfflineSetupScreen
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
 * Renders every page of SIRAJ to PNG, from onboarding to each feature.
 * Run: ./gradlew testDebugUnitTest -Pscreenshots  →  app/build/screenshots/
 * The city is Banjul; Today and the widget are drawn at each of the five prayers.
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

    /** Sets the clock to 25 minutes after the given prayer, today in Banjul. */
    private fun atPrayer(key: String) {
        val times = SalahScheduler.todayTimes(ctx, Settings.lat(ctx), Settings.lon(ctx))
        SirajClock.override = (times[key] ?: error("no $key time")) + 25 * 60_000L
    }

    private fun shootActivity(name: String, cls: Class<out Activity>, extras: Intent.() -> Unit = {}) {
        val controller = Robolectric.buildActivity(cls, Intent(ctx, cls).apply(extras)).setup()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1_500))
        controller.get().window.decorView.captureRoboImage(out(name))
    }

    // ---- Onboarding ----

    @Test fun onboarding() {
        ctx.getSharedPreferences("jannah_settings", Context.MODE_PRIVATE).edit().putBoolean("onboarded", false).apply()
        shoot("01_onboarding_1_welcome") { OnboardingFlow(onDone = {}) }
        clickText("Begin"); capture("01_onboarding_2_outside_the_app")
        clickText("Continue"); capture("01_onboarding_3_name")
        compose.onNode(hasSetTextAction()).performTextInput("Amina")
        capture("01_onboarding_3b_name_typed")
        clickText("Continue"); capture("01_onboarding_4_city")
        clickText("Choose my city"); capture("01_onboarding_5_city_picker")
    }

    @Test fun permissions() = shoot("01_onboarding_6_permissions") { PermissionSetupScreen(onAllSet = {}) }
    @Test fun splash() = shoot("00_splash") { JannahSplashScreen(onTimeout = {}) }

    // ---- Today through the day ----

    @Test fun todayFajr() { atPrayer("fajr"); shoot("02_today_1_fajr") { JannahApp("today") } }
    @Test fun todayDhuhr() { atPrayer("dhuhr"); shoot("02_today_2_dhuhr") { JannahApp("today") } }
    @Test fun todayAsr() { atPrayer("asr"); shoot("02_today_3_asr") { JannahApp("today") } }
    @Test fun todayMaghrib() { atPrayer("maghrib"); shoot("02_today_4_maghrib") { JannahApp("today") } }
    @Test fun todayIsha() { atPrayer("isha"); shoot("02_today_5_isha") { JannahApp("today") } }

    // ---- Tabs ----

    @Test fun quranTab() = shoot("03_quran") { JannahApp("quran") }
    @Test fun notesTab() = shoot("04_notes") { JannahApp("notes") }
    @Test fun sirajTab() { atPrayer("asr"); shoot("05_siraj_1_voice") { JannahApp("siraj") } }
    @Test fun sirajTyping() {
        atPrayer("asr")
        shoot("05_siraj_2_type") { JannahApp("siraj") }
        clickText("Type")
        compose.onNode(hasSetTextAction()).performTextInput("remind me after isha to call home")
        capture("05_siraj_3_typing")
    }
    @Test fun youTab() = shoot("06_you") { JannahApp("you") }

    // ---- Every other page ----

    @Test fun quranReader() = shoot("07_quran_reader_kahf") { QuranReaderScreen(18, 1, onBack = {}, onOpenMushaf = {}) }
    @Test fun quranSearch() = shoot("07_quran_search") { JannahApp("search") }
    @Test fun khatmPlan() = shoot("07_quran_plan") { JannahApp("plan") }
    @Test fun mushaf() = shoot("07_quran_mushaf") { MushafPageScreen(startPage = 293, onBack = {}) }
    @Test fun quranLock() = shoot("07_quran_lock") { JannahApp("quran_lock") }
    @Test fun pray() { atPrayer("asr"); shoot("08_prayer_times") { JannahApp("pray") } }
    @Test fun layer() = shoot("09_layer") { JannahApp("layer") }
    @Test fun aiSettings() = shoot("10_siraj_ai_settings") { JannahApp("siraj_ai") }
    @Test fun diary() = shoot("11_diary") { JannahApp("diary") }
    @Test fun letters() = shoot("12_letters") { JannahApp("letters") }
    @Test fun adhkar() = shoot("13_adhkar") { JannahApp("adhkar") }
    @Test fun ramadan() = shoot("14_ramadan") { JannahApp("ramadan") }
    @Test fun sanctuary() = shoot("15_sanctuary") { JannahApp("sanctuary") }
    @Test fun soundProfile() = shoot("16_sound_profile") { JannahApp("sound_profile") }
    @Test fun backup() = shoot("17_backup") { JannahApp("backup") }
    @Test fun about() = shoot("18_about") { JannahApp("about") }
    @Test fun cityPicker() = shoot("19_city_picker") { CityPickerScreen(onBack = {}, onPicked = { _, _ -> }) }
    @Test fun guardian() = shoot("20_guardian_setup") { GuardianSetupScreen(onBack = {}) }
    @Test fun offline() = shoot("21_offline_setup") { OfflineSetupScreen(onReady = {}) }
    @Test fun crash() = shoot("22_crash_report") {
        CrashReportScreen(trace = "java.lang.IllegalStateException: example\n\tat com.jannahos.Example.run(Example.kt:12)", onDismiss = {})
    }

    // ---- Standalone screens (alarms, locks, gates) ----

    @Test fun qibla() = shootActivity("30_qibla", QiblaActivity::class.java)
    @Test fun settings() = shootActivity("31_settings", SettingsActivity::class.java)
    @Test fun prayerAlarm() {
        // Robolectric's keyguard rejects the null callback real phones accept; a locked keyguard avoids that path.
        shadowOf(ctx.getSystemService(android.app.KeyguardManager::class.java)).setKeyguardLocked(true)
        shootActivity("32_prayer_alarm", PrayerAlarmActivity::class.java) { putExtra("prayer", "Asr") }
    }
    @Test fun tahajjud() = shootActivity("33_tahajjud_alarm", TahajjudAlarmActivity::class.java)
    @Test fun salahCommitment() = shootActivity("34_salah_commitment", SalahCommitmentActivity::class.java)
    @Test fun bedtime() = shootActivity("35_bedtime", BedtimeActivity::class.java)
    @Test fun bedtimeLock() = shootActivity("36_bedtime_lock", BedtimeLockActivity::class.java)
    @Test fun intentionGate() = shootActivity("37_intention_gate", IntentionGateActivity::class.java) {
        putExtra(IntentionGateActivity.EXTRA_PACKAGE, "com.example.social")
        putExtra(IntentionGateActivity.EXTRA_WINDOW_KIND, "SALAH")
        putExtra(IntentionGateActivity.EXTRA_WINDOW_LABEL, "Asr")
        putExtra(IntentionGateActivity.EXTRA_WINDOW_END, System.currentTimeMillis() + 20 * 60_000L)
    }
    @Test fun summon() = shootActivity("38_summon_2_255", SummonTextActivity::class.java) {
        putExtra(Intent.EXTRA_PROCESS_TEXT, "2:255")
    }

    // ---- Home-screen widget at each prayer ----

    private fun shootWidget(name: String, prayer: String) {
        atPrayer(prayer)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), activity.resources.displayMetrics).toInt()
        val frame = FrameLayout(activity).apply {
            setBackgroundColor(0xFF1B2129.toInt())
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val widget = SirajWidget.build(activity).apply(activity, frame)
        frame.addView(widget, FrameLayout.LayoutParams(dp(360), dp(180)))
        activity.setContentView(frame, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        frame.captureRoboImage(out(name))
    }

    @Test fun widgetFajr() = shootWidget("40_widget_1_fajr", "fajr")
    @Test fun widgetDhuhr() = shootWidget("40_widget_2_dhuhr", "dhuhr")
    @Test fun widgetAsr() = shootWidget("40_widget_3_asr", "asr")
    @Test fun widgetMaghrib() = shootWidget("40_widget_4_maghrib", "maghrib")
    @Test fun widgetIsha() = shootWidget("40_widget_5_isha", "isha")
}
