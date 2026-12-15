package com.jannahos

import com.jannahos.ui.screens.HomeScreen
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.jannahos.ui.OnboardingFlow
import com.jannahos.ui.screens.CrashReportScreen
import com.jannahos.ui.theme.JannahTheme

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_ROUTE = "siraj_route"
    }

    override fun onResume() {
        super.onResume()
        // You picked up the phone: the prayer alert has done its job.
        PrayerVibration.stop(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        // Rebuild prayer reminders when the app is opened again after a force-stop.
        ScheduleRestorer.restore(this)
        // A missed prayer waits for its answer first.
        if (PrayerLog.pending(this) != null) startActivity(android.content.Intent(this, LostTimeActivity::class.java))

        setContent {
            JannahTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        var onboarded by remember { mutableStateOf(Settings.onboardingComplete(this@MainActivity)) }
                        var pendingCrash by remember { mutableStateOf(CrashLogger.latest(this@MainActivity)) }
                        when {
                            pendingCrash != null -> CrashReportScreen(trace = pendingCrash!!, onDismiss = {
                                CrashLogger.clearAll(this@MainActivity)
                                pendingCrash = null
                            })
                            onboarded -> HomeScreen(onOpenSettings = {
                                startActivity(android.content.Intent(this@MainActivity, SettingsActivity::class.java))
                            })
                            else -> OnboardingFlow(onDone = {
                                Settings.setOnboardingComplete(this@MainActivity)
                                onboarded = true
                            })
                        }
                    }
                }
            }
        }
    }
}
