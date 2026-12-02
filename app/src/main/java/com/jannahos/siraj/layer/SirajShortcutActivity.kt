package com.jannahos.siraj.layer

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.jannahos.MainActivity
import com.jannahos.QiblaActivity

/**
 * Home-screen shortcuts (long-press the SIRAJ icon). "Pray now" works without
 * opening the app at all: it starts prayer mode, confirms with a toast, and leaves.
 */
class SirajShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent.getStringExtra(EXTRA_ACTION)) {
            "pray_now" -> {
                if (PrayNow.isActive(this)) {
                    PrayNow.stop(this)
                    Toast.makeText(this, "Welcome back. Notifications are returning.", Toast.LENGTH_SHORT).show()
                } else {
                    LayerSettings.setShieldEnabled(this, true)
                    PrayNow.start(this)
                    val shieldReady = LayerSettings.notificationListenerGranted(this)
                    Toast.makeText(
                        this,
                        if (shieldReady) "In prayer. Notifications held for ${LayerSettings.PRAY_NOW_MINUTES} minutes."
                        else "In prayer. Allow notification access in SIRAJ to hold notifications.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            "qibla" -> startActivity(Intent(this, QiblaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            else -> startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra(MainActivity.EXTRA_ROUTE, intent.getStringExtra(EXTRA_ROUTE) ?: "today")
            )
        }
        finish()
    }

    companion object {
        const val EXTRA_ACTION = "siraj_action"
        const val EXTRA_ROUTE = "siraj_route"
    }
}
