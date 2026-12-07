package com.resonance.player.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.media3.common.Player
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.UserStore
import com.resonance.player.playback.MediaIds
import com.resonance.player.playback.PlaybackExtras
import com.resonance.player.playback.PlaybackService
import com.resonance.player.playback.seekBackward
import com.resonance.player.playback.seekForward
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object WidgetActions {
    const val ACTION = "com.resonance.player.WIDGET_COMMAND"
    private const val EXTRA_CMD = "cmd"
    private const val EXTRA_WIDGET = "wid"
    const val PLAY = 1
    const val NEXT = 2
    const val PREV = 3
    const val REW = 4
    const val FWD = 5

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun pending(ctx: Context, widgetId: Int, cmd: Int): PendingIntent {
        val intent = Intent(ctx, PlaybackService::class.java)
            .setAction(ACTION)
            .setData(Uri.parse("resonance://widget/$widgetId/$cmd"))
            .putExtra(EXTRA_CMD, cmd)
            .putExtra(EXTRA_WIDGET, widgetId)
        return PendingIntent.getForegroundService(
            ctx, widgetId * 10 + cmd, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    fun handle(ctx: Context, player: Player, intent: Intent) {
        val cmd = intent.getIntExtra(EXTRA_CMD, 0)
        val wid = intent.getIntExtra(EXTRA_WIDGET, -1)
        val cfg = WidgetConfigStore.get(ctx, wid)
        when (cmd) {
            PLAY -> play(ctx, player, cfg)
            NEXT -> player.seekToNext()
            PREV -> player.seekToPrevious()
            REW -> seekBackward(player)
            FWD -> seekForward(player)
        }
    }

    private fun play(ctx: Context, player: Player, cfg: WidgetConfig) {
        val currentSource = PlaybackExtras.queueSource.value
        when (cfg.source) {
            WidgetConfig.SOURCE_BOOK -> {
                val book = UserStore.findBook(cfg.sourceId)
                val playingBook = MediaIds.parseBook(player.currentMediaItem?.mediaId)?.first
                if (book != null && book.tracks.isNotEmpty() && playingBook != book.id) {
                    val restart = book.finished
                    if (restart) UserStore.resetBook(book.id)
                    val items = book.tracks.indices.map { MediaIds.bookTrack(book, it) }
                    PlaybackExtras.queueSource.value = "book:${book.id}"
                    player.shuffleModeEnabled = false
                    player.repeatMode = Player.REPEAT_MODE_OFF
                    player.setMediaItems(
                        items,
                        if (restart) 0 else book.trackIndex.coerceIn(0, items.size - 1),
                        if (restart) 0 else book.positionMs,
                    )
                    player.prepare()
                    player.play()
                    return
                }
            }
            WidgetConfig.SOURCE_PLAYLIST -> {
                if (currentSource != "playlist:${cfg.sourceId}") {
                    withLibrary {
                        val pl = UserStore.data.value.playlists.firstOrNull { it.id == cfg.sourceId }
                        val songs = pl?.items?.mapNotNull { MusicRepository.library.value.byKey[it] }.orEmpty()
                        if (songs.isNotEmpty()) {
                            PlaybackExtras.queueSource.value = "playlist:${cfg.sourceId}"
                            player.setMediaItems(songs.map { MediaIds.song(it) }, 0, 0)
                            player.prepare()
                            player.play()
                        } else toggle(player)
                    }
                    return
                }
            }
        }
        if (player.mediaItemCount == 0) {
            withLibrary {
                val songs = MusicRepository.library.value.songs
                if (songs.isNotEmpty()) {
                    PlaybackExtras.queueSource.value = null
                    player.shuffleModeEnabled = true
                    player.setMediaItems(songs.map { MediaIds.song(it) }, songs.indices.random(), 0)
                    player.prepare()
                    player.play()
                }
            }
        } else toggle(player)
    }

    private fun toggle(player: Player) {
        if (player.isPlaying) player.pause() else {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
            player.play()
        }
    }

    private fun withLibrary(block: () -> Unit) {
        if (MusicRepository.library.value.loaded) block() else scope.launch {
            MusicRepository.scan()
            block()
        }
    }
}
