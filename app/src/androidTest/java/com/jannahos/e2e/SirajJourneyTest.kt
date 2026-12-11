package com.jannahos.e2e

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.BeforeClass
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.util.regex.Pattern

/**
 * The real app on a real Android emulator, driven like a person would: onboarding, prayer
 * times, the Quran reader and recitation, hadith search, summoning an ayah into a note, the
 * prayer cards in the notification shade, Settings, and finally a crash check. Steps run in
 * order and share state. Every step leaves a screenshot in /sdcard/Download/siraj-e2e,
 * which the CI workflow pulls along with a screen recording and logcat.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class SirajJourneyTest {

    companion object {
        private const val SHOTS = "/sdcard/Download/siraj-e2e"
        private const val SHORT = 10_000L
        private const val LONG = 45_000L

        private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
        private val device: UiDevice get() = UiDevice.getInstance(instrumentation)
        private val context: Context get() = instrumentation.targetContext
        private val pkg: String get() = context.packageName

        @BeforeClass
        @JvmStatic
        fun setUp() {
            device.executeShellCommand("mkdir -p $SHOTS")
            if (Build.VERSION.SDK_INT >= 33) {
                instrumentation.uiAutomation.grantRuntimePermission(pkg, Manifest.permission.POST_NOTIFICATIONS)
            }
            device.wakeUp()
            device.executeShellCommand("wm dismiss-keyguard")
        }
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private fun shot(name: String) {
        device.waitForIdle()
        device.executeShellCommand("screencap -p $SHOTS/$name.png")
    }

    private fun waitFor(selector: BySelector, what: String, timeout: Long = SHORT): UiObject2 =
        device.wait(Until.findObject(selector), timeout) ?: run {
            shot("FAILED_${what.replace(Regex("[^A-Za-z0-9]+"), "_")}")
            fail("Not found within ${timeout / 1000}s: $what")
            throw IllegalStateException()
        }

    private fun tap(text: String, timeout: Long = SHORT) = waitFor(By.text(text), "\"$text\"", timeout).click()

    /** The bottom-most element with this text: the tab bar, not a button with the same label. */
    private fun tapTab(label: String) {
        waitFor(By.text(label), "tab $label")
        device.findObjects(By.text(label)).maxByOrNull { it.visibleBounds.top }!!.click()
        device.waitForIdle()
    }

    private fun typeInto(text: String, index: Int = 0) {
        val fields = device.wait(Until.findObjects(By.clazz("android.widget.EditText")), SHORT)
        if (fields.isNullOrEmpty()) {
            shot("FAILED_no_text_field")
            fail("No text field on screen")
            return
        }
        fields[index].click()
        fields[index].text = text
    }

    private fun launch(activity: String) {
        context.startActivity(
            Intent().setClassName(pkg, activity)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        device.wait(Until.hasObject(By.pkg(pkg).depth(0)), SHORT)
    }

    private fun scrollTo(text: String): UiObject2 {
        device.findObject(By.text(text))?.let { return it }
        val scrollable = device.wait(Until.findObject(By.scrollable(true)), SHORT)
        scrollable?.scrollUntil(Direction.DOWN, Until.findObject(By.text(text)))
        return waitFor(By.text(text), "\"$text\" after scrolling")
    }

    // ── journey ──────────────────────────────────────────────────────────────

    @Test
    fun step01_onboardingWithAccra() {
        launch("com.jannahos.MainActivity")
        waitFor(By.text("Begin"), "onboarding start", LONG)
        shot("01a_welcome")
        tap("Begin")
        tap("Continue")
        shot("01b_name")
        tap("Continue")
        tap("Choose my city")
        tap("Accra")
        waitFor(By.text("Finish Setup"), "permission screen")
        shot("01c_permissions")
        tap("Finish Setup")
    }

    @Test
    fun step02_todayShowsTheNextPrayer() {
        val until = waitFor(
            By.text(Pattern.compile("until (Fajr|Sunrise|Dhuhr|Jumu'ah|Asr|Maghrib|Isha) · .*")),
            "\"until <prayer> · <time>\" on Today", LONG
        )
        shot("02_today")
        assertTrue(until.text, until.text.startsWith("until "))
    }

    @Test
    fun step03_quranReaderAndRecitation() {
        tapTab("Quran")
        waitFor(By.text("Al-Fatihah"), "surah list")
        shot("03a_surah_list")
        typeInto("ikhlas")
        tap("Al-Ikhlas")
        tap("Listen to this surah")
        shot("03b_reader_listening")
        // Streams from the CDN: the recited ayah must move past the first.
        waitFor(By.text(Pattern.compile("Al-Ikhlas · Ayah [2-4]")), "recitation reaching ayah 2", LONG)
        shot("03c_recitation_ayah")
        tap("✕")
        device.pressBack()
    }

    @Test
    fun step04_hadithSearchShowsGradedHadeethEnc() {
        tapTab("Quran")
        tap("Search")
        tap("Hadith")
        typeInto("neighbour")
        waitFor(By.text(Pattern.compile("(?i).*hadeethenc\\.com #\\d+.*")), "a graded HadeethEnc result", LONG)
        shot("04_hadith_search")
        device.pressBack()
    }

    @Test
    fun step05_summonAyatAlKursiIntoANote() {
        tapTab("Notes")
        waitFor(By.textContains("New note"), "New note button").click()
        typeInto("/q 2:255")
        waitFor(By.text("Al-Baqarah 2:255"), "summon result Al-Baqarah 2:255", LONG)
        shot("05a_summon_panel")
        tap("Insert")
        waitFor(By.textContains("— Al-Baqarah 2:255"), "inserted ayah block in the note")
        shot("05b_note_with_ayah")
        tap("Done")
    }

    @Test
    fun step06_prayerCardsInTheNotificationShade() {
        val now = System.currentTimeMillis()
        fun alert(type: String, prayer: String, adhanAt: Long = 0L, iqamahAt: Long = 0L) = context.sendBroadcast(
            Intent().setClassName(pkg, "com.jannahos.PrayerReminderReceiver")
                .putExtra("prayer", prayer).putExtra("type", type)
                .putExtra("adhan_at", adhanAt).putExtra("iqamah_at", iqamahAt)
        )
        alert("test", "Fajr (Test)")
        alert("soon", "Asr", adhanAt = now + 15 * 60_000L, iqamahAt = now + 25 * 60_000L)
        device.openNotification()
        waitFor(By.text("SIRAJ alarm test"), "test alert card")
        val soon = waitFor(By.text(Pattern.compile("Asr in 1[45] min")), "15-minute approach card")
        if (device.findObject(By.text("Park it")) == null) {
            // Expand the approach card to show its actions.
            soon.swipe(Direction.DOWN, 0.5f)
        }
        waitFor(By.text("Park it"), "Park it action on the approach card")
        shot("06_notification_shade")
        device.pressBack()
    }

    @Test
    fun step07_alertStyleCanBeChanged() {
        launch("com.jannahos.SettingsActivity")
        scrollTo("Alert style").click()
        tap("Heavy text")
        shot("07a_alert_styles")
        tap("Done")
        val row = waitFor(By.textStartsWith("Heavy text."), "Alert style row showing Heavy text")
        shot("07b_settings_alert_style")
        assertTrue(row.text.contains("No sound"))
    }

    /**
     * The app records uncaught crashes in filesDir/crashes and shows them on next launch
     * (CrashReportScreen). Relaunch, screenshot what opens, and fail if anything crashed.
     */
    @Test
    fun step08_noCrashesRecorded() {
        launch("com.jannahos.MainActivity")
        device.waitForIdle()
        Thread.sleep(1_500)
        shot("08_relaunch_crash_check")
        val crashes = java.io.File(context.filesDir, "crashes").listFiles()?.filter { it.isFile }.orEmpty()
        crashes.forEach { android.util.Log.e("SIRAJ_E2E", "Recorded crash ${it.name}:\n${it.readText()}") }
        if (crashes.isNotEmpty()) {
            fail("The app recorded ${crashes.size} crash(es):\n" + crashes.joinToString("\n\n") { "${it.name}\n${it.readText()}" })
        }
    }
}
