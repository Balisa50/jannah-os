package com.jannahos

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.jannahos.ui.AppShell
import com.jannahos.ui.OnboardingFlow
import com.jannahos.ui.Route
import com.jannahos.ui.rememberNav
import com.jannahos.ui.screens.CrashReportScreen
import com.jannahos.ui.theme.JannahTheme

class MainActivity : ComponentActivity() {
    companion object {
        /** Opens a given page, e.g. "health" from the "your phone updated" card. */
        const val EXTRA_ROUTE = "siraj_route"
    }

    private var route by mutableStateOf<Route?>(null)

    private fun readRoute(i: Intent?) {
        val name = i?.getStringExtra(EXTRA_ROUTE) ?: return
        i.removeExtra(EXTRA_ROUTE)
        route = Route.values().firstOrNull { it.name.equals(name, ignoreCase = true) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readRoute(intent)
    }

    override fun onResume() {
        super.onResume()
        // You picked up the phone: the prayer alert has done its job.
        PrayerVibration.stop(this)
        // Ask about a missed prayer, but not while the next one is on.
        if (PrayerLog.pending(this) != null && PrayerWindow.current(this) == null) startActivity(Intent(this, LostTimeActivity::class.java))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        readRoute(intent)
        // Rebuild the alarms after a force-stop, away from the main thread so opening stays smooth.
        val app = applicationContext
        Thread { ScheduleRestorer.restore(app) }.start()

        setContent {
            JannahTheme {
                var onboarded by remember { mutableStateOf(Settings.onboardingComplete(this)) }
                var crash by remember { mutableStateOf(CrashLogger.latest(this)) }
                val stage = when { crash != null -> 0; onboarded -> 2; else -> 1 }
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    AnimatedContent(stage, label = "stage", transitionSpec = { fadeIn(tween(280)) togetherWith fadeOut(tween(200)) }) { s ->
                        when (s) {
                            0 -> CrashReportScreen(trace = crash.orEmpty(), onDismiss = {
                                CrashLogger.clearAll(this@MainActivity)
                                crash = null
                            })
                            1 -> OnboardingFlow(onDone = {
                                Settings.setOnboardingComplete(this@MainActivity)
                                PrayerReminderScheduler.reschedule(this@MainActivity)
                                onboarded = true
                            })
                            else -> {
                                val nav = rememberNav()
                                LaunchedEffect(route) { route?.let { nav.go(it); route = null } }
                                AppShell(nav)
                            }
                        }
                    }
                }
            }
        }
    }
}
