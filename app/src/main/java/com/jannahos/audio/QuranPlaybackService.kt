package com.jannahos.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.jannahos.MainActivity
import com.jannahos.siraj.notes.SurahCatalog
import java.io.File

/**
 * Quran recitation, verse by verse. A Media3 session gives the system media controls on the
 * lock screen, in the notification shade and on headsets. Every ayah played is kept in a
 * bounded on-device cache (as the CDN asks), so what you have heard plays again offline.
 */
@OptIn(UnstableApi::class)
class QuranPlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer

    override fun onCreate() {
        super.onCreate()
        val upstream = DefaultHttpDataSource.Factory().setUserAgent("SIRAJ")
        val dataSource = CacheDataSource.Factory()
            .setCache(cache(this))
            .setUpstreamDataSourceFactory(upstream)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = publish()
            override fun onIsPlayingChanged(isPlaying: Boolean) = publish()
            override fun onRepeatModeChanged(repeatMode: Int) = publish()
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) PlaybackBus.stopped() else publish()
            }
            override fun onPlayerError(error: PlaybackException) {
                PlaybackBus.failed(
                    if (error.errorCode in 2000..2999) "No connection. Ayahs you have heard before play offline."
                    else "This recitation could not be played."
                )
            }
        })
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, "quran"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        session = MediaSession.Builder(this, player).setSessionActivity(open).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> play(
                intent.getIntExtra(EXTRA_SURAH, 0),
                intent.getIntExtra(EXTRA_FROM, 1),
                intent.getIntExtra(EXTRA_TO, 0)
            )
            ACTION_TOGGLE -> if (player.isPlaying) player.pause() else player.play()
            ACTION_NEXT -> if (player.hasNextMediaItem()) player.seekToNextMediaItem()
            ACTION_PREVIOUS -> if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() else player.seekTo(0)
            ACTION_REPEAT -> player.repeatMode =
                if (player.repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
            ACTION_STOP -> { player.stop(); player.clearMediaItems(); PlaybackBus.stopped(); stopSelf() }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun play(surah: Int, from: Int, to: Int) {
        if (surah !in 1..114) return
        val reciter = Recitation.current(this)
        val end = if (to <= 0) Recitation.ayahCount(surah) else to
        val name = SurahCatalog.byNumber(surah)?.name ?: "Surah $surah"
        val items = Recitation.queue(surah, from, end).map { item ->
            MediaItem.Builder()
                .setMediaId(item.mediaId)
                .setUri(Recitation.urlFor(reciter, item))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(if (item.bismillah) "$name · Bismillah" else "$name · Ayah ${item.ayah}")
                        .setArtist(reciter.name)
                        .setAlbumTitle("$name ($surah)")
                        .build()
                )
                .build()
        }
        if (items.isEmpty()) return
        player.setMediaItems(items)
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.prepare()
        player.play()
        PlaybackBus.queued(surah, reciter.name)
    }

    private fun publish() {
        val id = player.currentMediaItem?.mediaId ?: return
        val (surah, ayah) = PlaybackBus.parse(id) ?: return
        PlaybackBus.update(surah, ayah, player.isPlaying, player.repeatMode == Player.REPEAT_MODE_ONE)
    }

    /** Stop when the user swipes the app away while nothing is playing. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.release()
        session = null
        player.release()
        PlaybackBus.stopped()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY = "com.jannahos.audio.PLAY"
        const val ACTION_TOGGLE = "com.jannahos.audio.TOGGLE"
        const val ACTION_NEXT = "com.jannahos.audio.NEXT"
        const val ACTION_PREVIOUS = "com.jannahos.audio.PREVIOUS"
        const val ACTION_REPEAT = "com.jannahos.audio.REPEAT"
        const val ACTION_STOP = "com.jannahos.audio.STOP"
        private const val EXTRA_SURAH = "surah"
        private const val EXTRA_FROM = "from"
        private const val EXTRA_TO = "to"
        private const val CACHE_BYTES = 400L * 1024 * 1024

        @Volatile private var simpleCache: SimpleCache? = null

        @Synchronized
        private fun cache(c: Context): SimpleCache = simpleCache ?: SimpleCache(
            File(c.filesDir, "recitation"),
            LeastRecentlyUsedCacheEvictor(CACHE_BYTES),
            StandaloneDatabaseProvider(c)
        ).also { simpleCache = it }

        fun play(context: Context, surah: Int, from: Int = 1, to: Int = 0) = send(context, ACTION_PLAY) {
            putExtra(EXTRA_SURAH, surah); putExtra(EXTRA_FROM, from); putExtra(EXTRA_TO, to)
        }

        fun toggle(context: Context) = send(context, ACTION_TOGGLE)
        fun next(context: Context) = send(context, ACTION_NEXT)
        fun previous(context: Context) = send(context, ACTION_PREVIOUS)
        fun repeat(context: Context) = send(context, ACTION_REPEAT)
        fun stop(context: Context) = send(context, ACTION_STOP)

        /** Called from a visible screen, so a plain start is allowed; Media3 promotes it to foreground while playing. */
        private fun send(context: Context, action: String, extras: Intent.() -> Unit = {}) {
            runCatching {
                context.startService(Intent(context, QuranPlaybackService::class.java).setAction(action).apply(extras))
            }
        }
    }
}
