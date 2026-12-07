package com.resonance.player.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.media3.common.Player
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.UserStore
import com.resonance.player.playback.MediaIds
import com.resonance.player.playback.MusicContext
import com.resonance.player.playback.PlaylistContext
import com.resonance.player.playback.QueueStore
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
    /** SEEK_BASE + n (n = 0..19) jumps to that twentieth of the track. */
    const val SEEK_BASE = 20

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun pending(ctx: Context, widgetId: Int, cmd: Int): PendingIntent {
        val intent = Intent(ctx, PlaybackService::class.java)
            .setAction(ACTION)
            .setData(Uri.parse("resonance://widget/$widgetId/$cmd"))
            .putExtra(EXTRA_CMD, cmd)
            .putExtra(EXTRA_WIDGET, widgetId)
        return PendingIntent.getForegroundService(
            ctx, widgetId * 100 + cmd, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    fun handle(ctx: Context, player: Player, intent: Intent) {
        val cmd = intent.getIntExtra(EXTRA_CMD, 0)
        val wid = intent.getIntExtra(EXTRA_WIDGET, -1)
        val cfg = WidgetConfigStore.get(ctx, wid)
        // The play bar only ever changes the position — it never starts, pauses or switches anything.
        if (cmd in SEEK_BASE until SEEK_BASE + 20) {
            seekOwnContent(ctx, player, cfg, (cmd - SEEK_BASE + 0.5f) / 20f)
            return
        }
        // Each widget controls only its own content. If something else is playing,
        // any button first switches to this widget's content (positions are saved).
        if (!switchToOwnContentIfNeeded(ctx, player, cfg)) return
        when (cmd) {
            PLAY -> toggleOrStart(ctx, player)
            NEXT -> player.seekToNext()
            PREV -> player.seekToPrevious()
            REW -> seekBackward(player)
            FWD -> seekForward(player)
        }
    }

    /** Returns true if the widget's own content is already active and the button should act on it. */
    private fun switchToOwnContentIfNeeded(ctx: Context, player: Player, cfg: WidgetConfig): Boolean {
        val playingBook = MediaIds.parseBook(player.currentMediaItem?.mediaId)?.first
        when (cfg.source) {
            WidgetConfig.SOURCE_BOOK -> {
                // Item removed: never fall back to controlling something else.
                val book = UserStore.findBook(cfg.sourceId) ?: return false
                return !startBookIfNeeded(ctx, player, book, playingBook)
            }
            WidgetConfig.SOURCE_LIBRARY -> {
                val lib = UserStore.data.value.libraries.firstOrNull { it.id == cfg.sourceId } ?: return false
                if (playingBook != null && lib.books.any { it.id == playingBook }) return true
                val book = lib.books.filter { it.tracks.isNotEmpty() }.maxByOrNull { maxOf(it.lastPlayed, it.added) } ?: return false
                return !startBookIfNeeded(ctx, player, book, playingBook)
            }
            WidgetConfig.SOURCE_PLAYLIST -> {
                if (UserStore.data.value.playlists.none { it.id == cfg.sourceId }) return false
                if (PlaylistContext.activeId() == cfg.sourceId && player.mediaItemCount > 0) return true
                MusicContext.save(ctx)
                PlaylistContext.save(ctx)
                withLibrary {
                    val pl = UserStore.data.value.playlists.firstOrNull { it.id == cfg.sourceId }
                    val songs = pl?.items?.mapNotNull { MusicRepository.library.value.byKey[it] }.orEmpty()
                    PlaylistContext.play(ctx, player, cfg.sourceId, songs)
                }
                return false
            }
            WidgetConfig.SOURCE_NOW -> {
                // Music widget: never controls a Library book.
                if (MusicContext.isMusic(player)) return true
                PlaylistContext.save(ctx)
                if (!MusicContext.restore(ctx, player)) playEverything(player)
                return false
            }
            else -> { // SOURCE_ANY
                if (player.mediaItemCount > 0) return true
                val saved = QueueStore.load(ctx)
                if (saved != null) {
                    PlaybackExtras.queueSource.value = saved.source
                    player.shuffleModeEnabled = saved.shuffle
                    player.repeatMode = saved.repeat
                    player.setMediaItems(saved.items, saved.index, saved.positionMs)
                    player.prepare()
                    player.play()
                } else playEverything(player)
                return false
            }
        }
    }

    /** Starts [book] where it was left unless it's already the one playing. Returns true if it started it. */
    private fun startBookIfNeeded(ctx: Context, player: Player, book: com.resonance.player.data.Book, playingBook: String?): Boolean {
        if (book.tracks.isEmpty() || playingBook == book.id) return false
        MusicContext.save(ctx)
        PlaylistContext.save(ctx)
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
        return true
    }

    /** Jumps within this widget's content: live if it's loaded, otherwise moves its saved position. */
    private fun seekOwnContent(ctx: Context, player: Player, cfg: WidgetConfig, fraction: Float) {
        val playingBook = MediaIds.parseBook(player.currentMediaItem?.mediaId)?.first
        fun seekLive() {
            val dur = player.duration
            if (dur != androidx.media3.common.C.TIME_UNSET && dur > 0) player.seekTo((dur * fraction).toLong())
        }
        fun seekBook(book: com.resonance.player.data.Book) {
            if (playingBook == book.id) { seekLive(); return }
            val t = book.tracks.getOrNull(book.trackIndex) ?: return
            if (t.durationMs > 0) UserStore.saveBookProgress(book.id, book.trackIndex, (t.durationMs * fraction).toLong(), flush = true)
        }
        when (cfg.source) {
            WidgetConfig.SOURCE_BOOK -> UserStore.findBook(cfg.sourceId)?.let { seekBook(it) }
            WidgetConfig.SOURCE_LIBRARY -> {
                val lib = UserStore.data.value.libraries.firstOrNull { it.id == cfg.sourceId } ?: return
                val book = lib.books.firstOrNull { it.id == playingBook }
                    ?: lib.books.filter { it.tracks.isNotEmpty() }.maxByOrNull { maxOf(it.lastPlayed, it.added) } ?: return
                seekBook(book)
            }
            WidgetConfig.SOURCE_PLAYLIST -> {
                if (PlaylistContext.activeId() == cfg.sourceId && player.mediaItemCount > 0) seekLive()
                else {
                    QueueStore.setSavedFraction(ctx, "pl_${cfg.sourceId}", fraction)
                    ctx.getSharedPreferences("widget_pl_${cfg.sourceId}", Context.MODE_PRIVATE).edit()
                        .putInt("progress", (fraction * 1000).toInt()).apply()
                }
            }
            WidgetConfig.SOURCE_NOW -> {
                if (MusicContext.isMusic(player)) seekLive()
                else {
                    QueueStore.setSavedFraction(ctx, QueueStore.MUSIC, fraction)
                    ctx.getSharedPreferences("widget_music", Context.MODE_PRIVATE).edit()
                        .putInt("progress", (fraction * 1000).toInt()).apply()
                }
            }
            else -> if (player.mediaItemCount > 0) seekLive()
        }
        WidgetRenderer.updateAll(ctx)
    }

    private fun playEverything(player: Player) {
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
    }

    private fun toggleOrStart(ctx: Context, player: Player) {
        if (player.mediaItemCount == 0) {
            if (!MusicContext.restore(ctx, player)) playEverything(player)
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
