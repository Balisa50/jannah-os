package com.jannahos

import android.app.Application
import android.content.Context

class App : Application() {
    companion object {
        @Volatile
        var instance: App? = null
            private set

        fun latestCrash(context: Context): String? {
            return CrashLogger.latest(context)
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        CrashLogger.install(this)
        // Older builds cached surahs (with copyrighted English) from an online API.
        if (getDatabasePath(QuranCache.LEGACY_DB).exists()) deleteDatabase(QuranCache.LEGACY_DB)
    }
}
