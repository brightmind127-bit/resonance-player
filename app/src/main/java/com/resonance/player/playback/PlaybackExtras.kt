package com.resonance.player.playback

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.resonance.player.data.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** In-process state shared between the service, UI and widgets. */
object PlaybackExtras {
    /** The player owned by the running service (null when the service is not running). */
    @Volatile var player: Player? = null

    /** What started the current queue: "book:<id>", "playlist:<id>" or null. */
    val queueSource = MutableStateFlow<String?>(null)

    /** A-B repeat: the loop applies only while this mediaId is playing. */
    data class AbLoop(val mediaId: String, val startMs: Long, val endMs: Long?)
    val abLoop = MutableStateFlow<AbLoop?>(null)
}

object SleepTimer {
    private val _endAt = MutableStateFlow<Long?>(null)
    val endAt: StateFlow<Long?> = _endAt.asStateFlow()
    private val _endOfTrack = MutableStateFlow(false)
    val endOfTrack: StateFlow<Boolean> = _endOfTrack.asStateFlow()
    private const val FADE_MS = 30_000L

    fun start(minutes: Int) {
        _endOfTrack.value = false
        _endAt.value = System.currentTimeMillis() + minutes * 60_000L
    }

    fun extend(minutes: Int) {
        val base = _endAt.value?.coerceAtLeast(System.currentTimeMillis()) ?: System.currentTimeMillis()
        _endAt.value = base + minutes * 60_000L
    }

    fun startEndOfTrack() {
        _endAt.value = null
        _endOfTrack.value = true
    }

    fun cancel() {
        _endAt.value = null
        _endOfTrack.value = false
        PlaybackExtras.player?.volume = 1f
    }

    /** Called by the service every tick while playing. */
    fun tick(player: Player) {
        val end = _endAt.value ?: return
        val remaining = end - System.currentTimeMillis()
        if (remaining <= 0) {
            player.pause()
            player.volume = 1f
            _endAt.value = null
        } else if (Prefs.sleepFadeOut.value && remaining < FADE_MS) {
            player.volume = (remaining.toFloat() / FADE_MS).coerceIn(0.05f, 1f)
        }
    }

    fun consumeEndOfTrack() {
        _endOfTrack.value = false
    }
}

/** Saves the queue so the app (and widgets, and headset buttons) can resume after a restart. */
object QueueStore {
    data class Saved(
        val items: List<MediaItem>, val index: Int, val positionMs: Long,
        val shuffle: Boolean, val repeat: Int, val source: String?,
    )

    const val MUSIC = "music_queue"

    private fun file(ctx: Context, name: String) = File(ctx.filesDir, "$name.json")

    fun save(ctx: Context, player: Player, name: String = "queue") {
        val count = player.mediaItemCount
        // Keep the last real queue on disk so "Stop & close" can still be resumed later.
        if (count == 0) return
        val arr = JSONArray()
        for (i in 0 until count) {
            val it = player.getMediaItemAt(i)
            val m = it.mediaMetadata
            arr.put(JSONObject()
                .put("id", it.mediaId)
                .put("t", m.title?.toString() ?: "")
                .put("a", m.artist?.toString() ?: "")
                .put("al", m.albumTitle?.toString() ?: "")
                .put("art", m.artworkUri?.toString() ?: "")
                .put("d", m.extras?.getLong("duration") ?: 0L))
        }
        val o = JSONObject()
            .put("items", arr)
            .put("index", player.currentMediaItemIndex)
            .put("pos", player.currentPosition)
            .put("shuffle", player.shuffleModeEnabled)
            .put("repeat", player.repeatMode)
            .put("source", PlaybackExtras.queueSource.value ?: "")
        runCatching { file(ctx, name).writeText(o.toString()) }
    }

    /** Moves the saved position of a stored queue to [fraction] of its current item. */
    fun setSavedFraction(ctx: Context, name: String, fraction: Float) {
        runCatching {
            val f = file(ctx, name)
            if (!f.exists()) return
            val o = JSONObject(f.readText())
            val arr = o.getJSONArray("items")
            val idx = o.optInt("index").coerceIn(0, arr.length() - 1)
            val d = arr.getJSONObject(idx).optLong("d")
            if (d > 0) {
                o.put("pos", (d * fraction.coerceIn(0f, 1f)).toLong())
                f.writeText(o.toString())
            }
        }
    }

    fun load(ctx: Context, name: String = "queue"): Saved? = runCatching {
        val f = file(ctx, name)
        if (!f.exists()) return null
        val o = JSONObject(f.readText())
        val arr = o.getJSONArray("items")
        val items = (0 until arr.length()).map { i ->
            val j = arr.getJSONObject(i)
            val id = j.getString("id")
            MediaIds.build(
                id = id, uri = MediaIds.uriOf(id), title = j.optString("t"), artist = j.optString("a"),
                album = j.optString("al"), art = j.optString("art").takeIf { it.isNotEmpty() }?.let { Uri.parse(it) },
                durationMs = j.optLong("d"),
            )
        }
        if (items.isEmpty()) return null
        Saved(items, o.optInt("index").coerceIn(0, items.size - 1), o.optLong("pos"), o.optBoolean("shuffle"),
            o.optInt("repeat"), o.optString("source").takeIf { it.isNotEmpty() })
    }.getOrNull()
}

/** Equalizer, bass boost and loudness boost attached to the player's audio session. */
object AudioEffects {
    data class EqInfo(val bandFreqsHz: List<Int>, val minLevel: Int, val maxLevel: Int, val presets: List<String>)

    private val _info = MutableStateFlow<EqInfo?>(null)
    val info: StateFlow<EqInfo?> = _info.asStateFlow()
    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var loud: LoudnessEnhancer? = null

    fun attach(sessionId: Int) {
        release()
        eq = runCatching { Equalizer(0, sessionId) }.getOrNull()
        bass = runCatching { BassBoost(0, sessionId) }.getOrNull()
        loud = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        eq?.let { e ->
            runCatching {
                val range = e.bandLevelRange
                _info.value = EqInfo(
                    bandFreqsHz = (0 until e.numberOfBands).map { b -> e.getCenterFreq(b.toShort()) / 1000 },
                    minLevel = range[0].toInt(), maxLevel = range[1].toInt(),
                    presets = (0 until e.numberOfPresets).map { p -> e.getPresetName(p.toShort()) },
                )
            }
        }
        apply()
    }

    /** Current band levels (millibels) taken from settings, or zeros. */
    fun bandLevels(): List<Int> {
        val n = _info.value?.bandFreqsHz?.size ?: 0
        val saved = Prefs.eqBands.value.split(',').mapNotNull { it.trim().toIntOrNull() }
        return List(n) { saved.getOrElse(it) { 0 } }
    }

    fun usePreset(index: Int) {
        val e = eq ?: return
        runCatching {
            e.usePreset(index.toShort())
            val levels = (0 until e.numberOfBands).map { e.getBandLevel(it.toShort()).toInt() }
            Prefs.eqPreset.set(index)
            Prefs.eqBands.set(levels.joinToString(","))
        }
        apply()
    }

    fun apply() {
        val enabled = Prefs.eqEnabled.value
        eq?.let { e ->
            runCatching {
                e.enabled = enabled
                if (enabled) bandLevels().forEachIndexed { i, lvl -> e.setBandLevel(i.toShort(), lvl.toShort()) }
            }
        }
        bass?.let { b ->
            runCatching {
                val s = Prefs.bassBoost.value
                b.enabled = enabled && s > 0
                if (b.strengthSupported && s > 0) b.setStrength(s.toShort())
            }
        }
        loud?.let { l ->
            runCatching {
                val g = Prefs.loudness.value
                l.enabled = enabled && g > 0
                l.setTargetGain(g)
            }
        }
    }

    fun release() {
        runCatching { eq?.release() }; runCatching { bass?.release() }; runCatching { loud?.release() }
        eq = null; bass = null; loud = null
    }
}

/**
 * The "music" context: the last queue that wasn't a Library book. Widgets set to Music keep
 * showing it and can switch back to it, so books and music never take over each other's widget.
 */
object MusicContext {
    /** General music: not a Library book and not a playlist (playlists keep their own context). */
    fun isMusic(player: Player): Boolean =
        player.mediaItemCount > 0 && MediaIds.parseBook(player.currentMediaItem?.mediaId) == null &&
            PlaybackExtras.queueSource.value?.startsWith("playlist:") != true

    /** Remembers the music queue and exact position (call before replacing it with a book). */
    fun save(ctx: Context) {
        val p = PlaybackExtras.player ?: return
        if (!isMusic(p)) return
        QueueStore.save(ctx, p, QueueStore.MUSIC)
        com.resonance.player.widget.WidgetRenderer.saveMusicSnapshot(ctx, p)
    }

    /** Switches playback back to the saved music queue. Returns false if there is none. */
    fun restore(ctx: Context, player: Player, play: Boolean = true): Boolean {
        val saved = QueueStore.load(ctx, QueueStore.MUSIC) ?: return false
        PlaybackExtras.queueSource.value = saved.source
        player.shuffleModeEnabled = saved.shuffle
        player.repeatMode = saved.repeat
        player.setMediaItems(saved.items, saved.index, saved.positionMs)
        player.prepare()
        if (play) player.play()
        return true
    }
}

/** Each playlist remembers its own queue and position, so a playlist widget always resumes it. */
object PlaylistContext {
    fun activeId(): String? = PlaybackExtras.queueSource.value?.takeIf { it.startsWith("playlist:") }?.removePrefix("playlist:")

    fun save(ctx: Context) {
        val p = PlaybackExtras.player ?: return
        val id = activeId() ?: return
        if (p.mediaItemCount == 0 || MediaIds.parseBook(p.currentMediaItem?.mediaId) != null) return
        QueueStore.save(ctx, p, "pl_$id")
        com.resonance.player.widget.WidgetRenderer.savePlaylistSnapshot(ctx, p, id)
    }

    /** Plays [id] from where it was left (or from the start), using the playlist's current songs. */
    fun play(ctx: Context, player: Player, id: String, songs: List<com.resonance.player.data.Song>) {
        if (songs.isEmpty()) return
        val items = songs.map { MediaIds.song(it) }
        val saved = QueueStore.load(ctx, "pl_$id")
        val savedId = saved?.items?.getOrNull(saved.index)?.mediaId
        val startIndex = items.indexOfFirst { it.mediaId == savedId }.takeIf { it >= 0 } ?: 0
        val startPos = if (startIndex > 0 || items.firstOrNull()?.mediaId == savedId) saved?.positionMs ?: 0 else 0
        PlaybackExtras.queueSource.value = "playlist:$id"
        if (saved != null) { player.shuffleModeEnabled = saved.shuffle; player.repeatMode = saved.repeat }
        player.setMediaItems(items, startIndex, startPos)
        player.prepare()
        player.play()
    }
}
