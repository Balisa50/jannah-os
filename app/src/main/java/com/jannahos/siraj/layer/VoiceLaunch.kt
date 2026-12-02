package com.jannahos.siraj.layer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** One-shot request from the assistant entry point to open SIRAJ listening. */
object VoiceLaunch {
    var pending by mutableIntStateOf(0)
        private set

    fun request() { pending++ }

    /** Returns true once per request. */
    fun consume(): Boolean {
        if (pending == 0) return false
        pending = 0
        return true
    }
}
