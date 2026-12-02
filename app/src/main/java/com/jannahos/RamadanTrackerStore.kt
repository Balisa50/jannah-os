package com.jannahos

import android.content.Context

object RamadanTrackerStore {
    private const val PREFS = "ramadan_tracker"
    
    // Laylatul Qadr tracking (Nights 21-29)
    fun getMissedFasts(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("missed_fasts", 0)
        
    fun addMissedFast(ctx: Context) {
        val current = getMissedFasts(ctx)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("missed_fasts", current + 1).apply()
    }
    
    fun removeMissedFast(ctx: Context) {
        val current = getMissedFasts(ctx)
        if (current > 0) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("missed_fasts", current - 1).apply()
        }
    }
}
