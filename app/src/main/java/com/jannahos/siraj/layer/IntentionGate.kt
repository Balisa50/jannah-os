package com.jannahos.siraj.layer

import android.content.Context
import android.content.Intent
import android.os.SystemClock

/**
 * Intention Gate: when the user opens an app they chose to guard, inside a
 * protected window, SIRAJ shows their own intention back to them for a few
 * seconds and lets THEM decide. It never blocks, never logs, never scores.
 */
object IntentionGate {
    /** How long "Open anyway" lets the user stay before the gate can return. */
    const val PASS_MINUTES = 10L
    private const val DEBOUNCE_MS = 1_500L

    private val passes = HashMap<String, Long>() // package -> wall-clock until
    private var lastShownAt = 0L
    private var lastShownPackage: String? = null

    /** Pure decision. */
    fun shouldGate(
        enabled: Boolean,
        packageName: String,
        gated: Set<String>,
        window: ProtectedWindow?,
        passUntil: Long?,
        now: Long
    ): Boolean {
        if (!enabled || window == null) return false
        if (packageName !in gated) return false
        if (passUntil != null && passUntil > now) return false
        return true
    }

    fun onAppForeground(context: Context, packageName: String) {
        if (packageName == context.packageName) return
        val gated = LayerSettings.gatedPackages(context)
        if (packageName !in gated) return // cheap exit before computing prayer times
        val now = System.currentTimeMillis()
        val window = PrayerWindows.active(context, now)
        val pass = synchronized(passes) { passes[packageName] }
        if (!shouldGate(LayerSettings.gateEnabled(context), packageName, gated, window, pass, now)) return

        val elapsed = SystemClock.elapsedRealtime()
        if (packageName == lastShownPackage && elapsed - lastShownAt < DEBOUNCE_MS) return
        lastShownAt = elapsed
        lastShownPackage = packageName

        context.startActivity(
            Intent(context, IntentionGateActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .putExtra(IntentionGateActivity.EXTRA_PACKAGE, packageName)
                .putExtra(IntentionGateActivity.EXTRA_WINDOW_KIND, window!!.kind.name)
                .putExtra(IntentionGateActivity.EXTRA_WINDOW_LABEL, window.prayer)
                .putExtra(IntentionGateActivity.EXTRA_WINDOW_END, window.end)
        )
    }

    fun grantPass(packageName: String, windowEnd: Long) {
        val until = minOf(windowEnd, System.currentTimeMillis() + PASS_MINUTES * 60_000L)
        synchronized(passes) { passes[packageName] = until }
    }

    /** Pure, unit-tested. */
    fun contextLine(kind: String, label: String, windowEnd: Long, now: Long): String {
        val minutes = ((windowEnd - now + 59_999L) / 60_000L).coerceAtLeast(1L)
        val span = if (minutes >= 90) "${minutes / 60}h ${minutes % 60}m" else "$minutes min"
        return when (kind) {
            ProtectedWindow.Kind.NIGHT.name -> "It is late. Fajr is in $span."
            ProtectedWindow.Kind.MANUAL.name -> "You said you were going to pray."
            else -> "It is $label time. This window closes in $span."
        }
    }
}
