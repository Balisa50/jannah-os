package com.jannahos.siraj.layer

import android.content.ComponentName
import android.content.Context
import android.provider.Settings as AndroidSettings
import com.jannahos.Settings

data class LayerConfig(
    val iqamahGapMinutes: Int = 15,
    val afterPrayerMinutes: Int = 15,
    val nightEnabled: Boolean = false,
    val nightDelayMinutes: Int = 60
)

/**
 * User choices for the SIRAJ layer. Only settings are stored here, never a
 * record of what the user did: there is no log, score or streak to keep.
 */
object LayerSettings {
    private const val PREFS = "siraj_layer"

    private const val KEY_SHIELD = "shield_enabled"
    private const val KEY_GATE = "gate_enabled"
    private const val KEY_NIGHT = "night_enabled"
    private const val KEY_NIGHT_DELAY = "night_delay_min"
    private const val KEY_AFTER_PRAYER = "after_prayer_min"
    private const val KEY_GATED = "gated_packages"
    private const val KEY_ALLOWED = "allowed_packages"
    private const val KEY_INTENTION = "intention"
    private const val KEY_MANUAL_UNTIL = "manual_until"
    private const val KEY_PRAY_NOW_DND = "pray_now_dnd"

    const val PRAY_NOW_MINUTES = 25

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun config(context: Context) = LayerConfig(
        iqamahGapMinutes = Settings.getIqamahGap(context).coerceIn(5, 180),
        afterPrayerMinutes = prefs(context).getInt(KEY_AFTER_PRAYER, 15).coerceIn(5, 60),
        nightEnabled = nightEnabled(context),
        nightDelayMinutes = prefs(context).getInt(KEY_NIGHT_DELAY, 60).coerceIn(0, 240)
    )

    fun shieldEnabled(c: Context) = prefs(c).getBoolean(KEY_SHIELD, false)
    fun setShieldEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_SHIELD, v).apply()

    fun gateEnabled(c: Context) = prefs(c).getBoolean(KEY_GATE, false)
    fun setGateEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_GATE, v).apply()

    fun nightEnabled(c: Context) = prefs(c).getBoolean(KEY_NIGHT, false)
    fun setNightEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_NIGHT, v).apply()

    fun nightDelayMinutes(c: Context) = prefs(c).getInt(KEY_NIGHT_DELAY, 60)
    fun setNightDelayMinutes(c: Context, v: Int) =
        prefs(c).edit().putInt(KEY_NIGHT_DELAY, v.coerceIn(0, 240)).apply()

    fun gatedPackages(c: Context): Set<String> = prefs(c).getStringSet(KEY_GATED, emptySet()).orEmpty().toSet()
    fun setGatedPackages(c: Context, v: Set<String>) = prefs(c).edit().putStringSet(KEY_GATED, v.toSet()).apply()

    fun allowedPackages(c: Context): Set<String> = prefs(c).getStringSet(KEY_ALLOWED, emptySet()).orEmpty().toSet()
    fun setAllowedPackages(c: Context, v: Set<String>) = prefs(c).edit().putStringSet(KEY_ALLOWED, v.toSet()).apply()

    fun intention(c: Context): String = prefs(c).getString(KEY_INTENTION, "").orEmpty()
    fun setIntention(c: Context, v: String) = prefs(c).edit().putString(KEY_INTENTION, v.trim().take(200)).apply()

    fun manualUntil(c: Context): Long = prefs(c).getLong(KEY_MANUAL_UNTIL, 0L)
    fun setManualUntil(c: Context, v: Long) = prefs(c).edit().putLong(KEY_MANUAL_UNTIL, v).apply()

    fun prayNowUsesDnd(c: Context) = prefs(c).getBoolean(KEY_PRAY_NOW_DND, true)
    fun setPrayNowUsesDnd(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_PRAY_NOW_DND, v).apply()

    fun notificationListenerGranted(context: Context): Boolean {
        val enabled = AndroidSettings.Secure.getString(
            context.contentResolver, "enabled_notification_listeners"
        ).orEmpty()
        val me = ComponentName(context, SalahShieldService::class.java).flattenToString()
        return enabled.split(':').any { it.equals(me, ignoreCase = true) }
    }
}
