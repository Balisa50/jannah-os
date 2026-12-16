package com.jannahos

import android.content.Context

object CityStore {
    private const val PREFS = "jannah_city"

    fun name(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("name", "") ?: ""

    fun country(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("country", "") ?: ""

    fun useCity(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("use_city", false)

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove("name")
            .remove("country")
            .putBoolean("use_city", false)
            .apply()
    }

    fun set(context: Context, name: String, country: String) {
        // Follow the country's official method unless the user picked one by hand.
        if (!context.getSharedPreferences("siraj_prayer_profile", Context.MODE_PRIVATE).getBoolean("method_manual", false)) {
            Settings.setMethod(context, CountryMethodMapper.methodNameFor(country))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("name", name.trim())
            .putString("country", country.trim())
            .putBoolean("use_city", true)
            .apply()
    }
}
