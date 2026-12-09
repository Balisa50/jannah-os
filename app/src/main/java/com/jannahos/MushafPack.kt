package com.jannahos

import android.content.Context
import com.google.android.play.core.assetpacks.AssetPackManager
import com.google.android.play.core.assetpacks.AssetPackManagerFactory
import com.google.android.play.core.assetpacks.AssetPackState
import com.google.android.play.core.assetpacks.AssetPackStateUpdateListener
import com.google.android.play.core.assetpacks.model.AssetPackStatus
import java.io.File

/**
 * The 604 Mushaf page images live in an on-demand Play asset pack ("mushaf_pack"),
 * so the app itself stays small. Play downloads the pack the first time the Mushaf
 * is opened; after that it is local and works offline.
 */
object MushafPack {
    const val NAME = "mushaf_pack"

    sealed interface State {
        data object Ready : State
        data object NotDownloaded : State
        data class Downloading(val downloaded: Long, val total: Long) : State
        data object WaitingForWifi : State
        data object NeedsConfirmation : State
        data class Failed(val reason: String) : State
    }

    private fun manager(context: Context): AssetPackManager =
        AssetPackManagerFactory.getInstance(context.applicationContext)

    /** Folder holding quran/NNN.webp, or null until the pack is on the device. */
    fun pagesDir(context: Context): File? =
        runCatching { manager(context).getPackLocation(NAME)?.assetsPath()?.let { File(it) } }.getOrNull()

    fun isReady(context: Context): Boolean = pagesDir(context) != null

    /** Starts (or resumes) the download and reports every change to [onState]. Returns a stop function. */
    fun download(context: Context, onState: (State) -> Unit): () -> Unit {
        if (isReady(context)) {
            onState(State.Ready)
            return {}
        }
        val m = manager(context)
        val listener = AssetPackStateUpdateListener { s -> if (s.name() == NAME) onState(map(s)) }
        m.registerListener(listener)
        m.fetch(listOf(NAME))
            .addOnSuccessListener { states -> states.packStates()[NAME]?.let { onState(map(it)) } }
            .addOnFailureListener { e -> onState(State.Failed(explain(e))) }
        return { runCatching { m.unregisterListener(listener) } }
    }

    /** Play asks before a large download over mobile data; this shows that prompt. */
    fun confirm(context: Context, launcher: androidx.activity.result.ActivityResultLauncher<androidx.activity.result.IntentSenderRequest>) {
        runCatching { manager(context).showConfirmationDialog(launcher) }
    }

    private fun map(s: AssetPackState): State = when (s.status()) {
        AssetPackStatus.COMPLETED -> State.Ready
        AssetPackStatus.PENDING, AssetPackStatus.DOWNLOADING, AssetPackStatus.TRANSFERRING ->
            State.Downloading(s.bytesDownloaded(), s.totalBytesToDownload())
        AssetPackStatus.WAITING_FOR_WIFI -> State.WaitingForWifi
        AssetPackStatus.REQUIRES_USER_CONFIRMATION -> State.NeedsConfirmation
        AssetPackStatus.FAILED -> State.Failed("The download stopped (code ${s.errorCode()}). Check your connection and try again.")
        AssetPackStatus.CANCELED -> State.NotDownloaded
        else -> State.NotDownloaded
    }

    private fun explain(e: Exception): String {
        val msg = e.message.orEmpty()
        // Sideloaded/test installs have no Play-hosted packs.
        return if (msg.contains("APP_UNAVAILABLE", true) || msg.contains("-1") || msg.contains("unavailable", true))
            "The page Mushaf downloads from Google Play. It isn't available in this test install; the Quran reader works everywhere."
        else "The Mushaf couldn't be downloaded: ${msg.take(120)}"
    }
}
