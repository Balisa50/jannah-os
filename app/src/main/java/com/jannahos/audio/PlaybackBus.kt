package com.jannahos.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What is playing. The service writes; screens read. */
object PlaybackBus {
    data class State(
        val surah: Int = 0,
        val ayah: Int = 0,
        val playing: Boolean = false,
        val repeatAyah: Boolean = false,
        val reciter: String = "",
        val error: String? = null
    ) {
        val active: Boolean get() = surah > 0
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    fun queued(surah: Int, reciter: String) {
        _state.value = State(surah = surah, ayah = 0, playing = true, reciter = reciter)
    }

    fun update(surah: Int, ayah: Int, playing: Boolean, repeatAyah: Boolean) {
        _state.value = _state.value.copy(surah = surah, ayah = ayah, playing = playing, repeatAyah = repeatAyah, error = null)
    }

    fun failed(message: String) {
        _state.value = _state.value.copy(playing = false, error = message)
    }

    fun stopped() {
        _state.value = State()
    }

    /** "2:255" → (2, 255); "b:2" (the basmala before surah 2) → (2, 0). */
    fun parse(mediaId: String): Pair<Int, Int>? {
        if (mediaId.startsWith("b:")) return mediaId.removePrefix("b:").toIntOrNull()?.let { it to 0 }
        val parts = mediaId.split(':')
        val s = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val a = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return s to a
    }
}
