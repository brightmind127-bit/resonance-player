package com.resonance.player.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.resonance.player.data.Book
import com.resonance.player.data.Prefs
import com.resonance.player.data.Song
import com.resonance.player.data.UserStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

/** Snapshot of the player for the UI. Position is polled separately. */
data class PlayerUiState(
    val current: MediaItem? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val speed: Float = 1f,
    val pitch: Float = 1f,
    val queue: List<MediaItem> = emptyList(),
    val currentIndex: Int = 0,
    /** Indices of [queue] in the order they will play (respects shuffle). */
    val playOrder: List<Int> = emptyList(),
    val error: String? = null,
)

object PlayerConnection {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _controller = MutableStateFlow<MediaController?>(null)
    val controller: StateFlow<MediaController?> = _controller.asStateFlow()
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()
    private var connecting = false
    private val pending = ArrayList<(MediaController) -> Unit>()

    fun connect(context: Context) {
        if (_controller.value != null || connecting) return
        connecting = true
        val app = context.applicationContext
        scope.launch {
            try {
                val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
                val c = MediaController.Builder(app, token).buildAsync().await()
                c.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) = refresh()
                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        _state.value = _state.value.copy(error = error.message ?: "Can't play this file")
                    }
                })
                _controller.value = c
                refresh()
                pending.forEach { it(c) }
                pending.clear()
            } catch (t: Throwable) {
                // Service could not start; try again on next interaction.
            } finally {
                connecting = false
            }
        }
    }

    fun release() {
        _controller.value?.release()
        _controller.value = null
    }

    private fun withController(context: Context? = null, block: (MediaController) -> Unit) {
        val c = _controller.value
        if (c != null) block(c) else {
            pending += block
            context?.let { connect(it) }
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    private fun refresh() {
        val c = _controller.value ?: return
        val count = c.mediaItemCount
        val queue = List(count) { c.getMediaItemAt(it) }
        _state.value = PlayerUiState(
            current = c.currentMediaItem,
            isPlaying = c.isPlaying,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            durationMs = c.duration.takeIf { it != C.TIME_UNSET } ?: 0L,
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode,
            speed = c.playbackParameters.speed,
            pitch = c.playbackParameters.pitch,
            queue = queue,
            currentIndex = c.currentMediaItemIndex,
            playOrder = playOrder(c.currentTimeline, c.shuffleModeEnabled, count),
            error = _state.value.error,
        )
    }

    private fun playOrder(t: Timeline, shuffle: Boolean, count: Int): List<Int> {
        if (t.isEmpty || t.windowCount != count) return List(count) { it }
        val out = ArrayList<Int>(count)
        var i = t.getFirstWindowIndex(shuffle)
        while (i != C.INDEX_UNSET && out.size < count) {
            out += i
            i = t.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, shuffle)
        }
        return out
    }

    fun position(): Long = _controller.value?.currentPosition ?: 0L
    fun bufferedPosition(): Long = _controller.value?.bufferedPosition ?: 0L

    // ---------------------------------------------------------------- commands

    fun playSongs(context: Context, songs: List<Song>, startIndex: Int = 0, shuffle: Boolean = false, source: String? = null) {
        if (songs.isEmpty()) return
        val items = songs.map { MediaIds.song(it) }
        playItems(context, items, if (shuffle) items.indices.random() else startIndex, 0, shuffle, source)
    }

    fun playItems(context: Context, items: List<MediaItem>, startIndex: Int, startPos: Long, shuffle: Boolean?, source: String?) {
        withController(context) { c ->
            // Remember where the music / playlist context was before switching to something else.
            MusicContext.save(context)
            PlaylistContext.save(context)
            PlaybackExtras.queueSource.value = source
            if (shuffle != null) c.shuffleModeEnabled = shuffle
            c.setMediaItems(items, startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)), startPos)
            c.prepare()
            c.play()
        }
    }

    /** Continue a Library book exactly where it was left. */
    fun playBook(context: Context, book: Book, trackIndex: Int? = null, positionMs: Long? = null) {
        if (book.tracks.isEmpty()) return
        val restart = book.finished && trackIndex == null
        if (restart) UserStore.resetBook(book.id)
        val idx = trackIndex ?: if (restart) 0 else book.trackIndex.coerceIn(0, book.tracks.size - 1)
        val pos = positionMs ?: if (restart) 0 else book.positionMs
        val current = _controller.value?.currentMediaItem?.mediaId
        val currentBook = MediaIds.parseBook(current)
        if (currentBook?.first == book.id && trackIndex == null && positionMs == null) {
            withController(context) { it.play() }
            return
        }
        val items = book.tracks.indices.map { MediaIds.bookTrack(book, it) }
        MusicContext.save(context) // remember the music queue so the Music widget can return to it
        playItems(context, items, idx, pos, shuffle = false, source = "book:${book.id}")
        withController(context) { it.repeatMode = Player.REPEAT_MODE_OFF }
    }

    fun playUri(context: Context, uri: Uri, title: String, artist: String?) {
        playItems(context, listOf(MediaIds.external(uri, title, artist)), 0, 0, null, null)
    }

    fun playNext(context: Context, songs: List<Song>) = withController(context) { c ->
        val items = songs.map { MediaIds.song(it) }
        if (c.mediaItemCount == 0) {
            c.setMediaItems(items); c.prepare(); c.play()
        } else c.addMediaItems(c.currentMediaItemIndex + 1, items)
    }

    fun addToQueue(context: Context, songs: List<Song>) = withController(context) { c ->
        val items = songs.map { MediaIds.song(it) }
        if (c.mediaItemCount == 0) {
            c.setMediaItems(items); c.prepare(); c.play()
        } else c.addMediaItems(items)
    }

    fun togglePlay(context: Context) = withController(context) { c ->
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            if (c.playbackState == Player.STATE_ENDED) c.seekToDefaultPosition()
            c.play()
        }
    }

    fun next() = _controller.value?.seekToNext()
    fun previous() = _controller.value?.seekToPrevious()
    fun seekTo(ms: Long) = _controller.value?.seekTo(ms)
    fun skipBack() = _controller.value?.let { seekBackward(it) }
    fun skipForward() = _controller.value?.let { seekForward(it) }
    fun jumpTo(index: Int) = _controller.value?.let { it.seekToDefaultPosition(index); it.play() }
    fun removeAt(index: Int) = _controller.value?.removeMediaItem(index)
    fun move(from: Int, to: Int) = _controller.value?.moveMediaItem(from, to)
    fun clearQueue() = _controller.value?.let { it.stop(); it.clearMediaItems() }

    /**
     * Stops playback completely and hides the player and its notification.
     * Library positions are saved first; the last queue stays saved so it can be resumed next time.
     */
    fun stopAndClose() = _controller.value?.let {
        it.pause()
        SleepTimer.cancel()
        PlaybackExtras.abLoop.value = null
        it.stop()
        it.clearMediaItems()
    }

    fun toggleShuffle() = _controller.value?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeat() = _controller.value?.let {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setSpeed(speed: Float) = _controller.value?.let {
        val pitch = if (Prefs.keepPitch.value) 1f else Prefs.pitch.value
        it.playbackParameters = PlaybackParameters(speed.coerceIn(0.25f, 4f), pitch)
    }

    fun setPitch(pitch: Float) {
        Prefs.pitch.set(pitch)
    }

    // ---------------------------------------------------------------- A-B repeat

    fun abPress() {
        val c = _controller.value ?: return
        val id = c.currentMediaItem?.mediaId ?: return
        val loop = PlaybackExtras.abLoop.value
        PlaybackExtras.abLoop.value = when {
            loop == null || loop.mediaId != id -> PlaybackExtras.AbLoop(id, c.currentPosition, null)
            loop.endMs == null -> {
                val end = c.currentPosition
                if (end <= loop.startMs + 500) null else loop.copy(endMs = end).also { c.seekTo(loop.startMs) }
            }
            else -> null
        }
    }
}
