package com.jannahos

import android.content.Context

object Settings {
    private const val PREFS = "jannah_settings"
    private const val KEY_LAT = "lat"
    private const val KEY_LON = "lon"
    private const val KEY_METHOD = "method"

    fun lat(context: Context): Double = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat(KEY_LAT, 0.0f).toDouble()
    fun lon(context: Context): Double = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat(KEY_LON, 0.0f).toDouble()
    fun method(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_METHOD, "MWL") ?: "MWL"

    fun setMethod(context: Context, method: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_METHOD, method).apply()
    }

    fun set(context: Context, lat: Double, lon: Double, method: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat(KEY_LAT, lat.toFloat())
            .putFloat(KEY_LON, lon.toFloat())
            .putString(KEY_METHOD, method).apply()
    }

    fun onboardingComplete(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("onboarded", false)
    fun setOnboardingComplete(context: Context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("onboarded", true).putLong("onboarded_at", System.currentTimeMillis()).apply() }

    /** When setup finished: prayers from before then are never called missed. */
    fun onboardedAt(context: Context): Long = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("onboarded_at", 0L)

    fun getIqamahGap(ctx: Context): Int = ctx.getSharedPreferences("jannah_prefs", Context.MODE_PRIVATE).getInt("iqamah_gap", 15)
}
