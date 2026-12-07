package com.resonance.player.data

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Everything the scanner found, grouped for the library tabs. */
data class MusicLibrary(
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val byKey: Map<String, Song> = emptyMap(),
    val loaded: Boolean = false,
)

object MusicRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _library = MutableStateFlow(MusicLibrary())
    val library: StateFlow<MusicLibrary> = _library.asStateFlow()
    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private lateinit var app: Context
    private var observerRegistered = false
    private var pendingRescan: Job? = null

    fun init(context: Context) {
        app = context.applicationContext
    }

    fun refresh() {
        scope.launch { scan() }
    }

    /** Re-scan automatically when files are added/removed (debounced). */
    fun watchChanges() {
        if (observerRegistered) return
        observerRegistered = true
        app.contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true,
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    pendingRescan?.cancel()
                    pendingRescan = scope.launch { delay(1500); scan() }
                }
            })
    }

    suspend fun scan() = withContext(Dispatchers.IO) {
        _scanning.value = true
        try {
            val songs = query(app)
            val excluded = Prefs.excludedFolders.value
            val minMs = Prefs.minDurationSec.value * 1000L
            val visible = songs.filter { s ->
                s.durationMs >= minMs && excluded.none { ex -> s.folder == ex || s.folder.startsWith("$ex/") }
            }
            _library.value = build(visible)
        } catch (t: Throwable) {
            _library.value = _library.value.copy(loaded = true)
        } finally {
            _scanning.value = false
        }
    }

    private fun build(songs: List<Song>): MusicLibrary {
        val sorted = songs.sortedBy { it.title.lowercase() }
        val albums = songs.groupBy { it.albumId }.map { (id, list) ->
            val ordered = list.sortedWith(compareBy<Song> { it.track }.thenBy { it.title.lowercase() })
            Album(
                id = id,
                title = ordered.first().album,
                artist = ordered.groupingBy { it.artist }.eachCount().maxByOrNull { it.value }?.key ?: "",
                year = ordered.maxOf { it.year },
                songs = ordered,
            )
        }.sortedBy { it.title.lowercase() }
        val artists = songs.groupBy { it.artist }.map { (name, list) ->
            Artist(name, list.sortedBy { it.title.lowercase() }, list.map { it.albumId }.distinct().size)
        }.sortedBy { it.name.lowercase() }
        val folders = songs.groupBy { it.folder }.map { (path, list) ->
            Folder(path, path.trimEnd('/').substringAfterLast('/').ifEmpty { path },
                list.sortedWith(compareBy<Song> { it.displayName.lowercase() }))
        }.sortedBy { it.name.lowercase() }
        return MusicLibrary(sorted, albums, artists, folders, songs.associateBy { it.key }, loaded = true)
    }

    private fun query(context: Context): List<Song> {
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DISPLAY_NAME,
        )
        if (Build.VERSION.SDK_INT >= 29) projection += MediaStore.Audio.Media.RELATIVE_PATH
        // Every audio file the system knows about (mp3, m4a/aac, flac, ogg, opus, wav, amr, mid, wma-if-supported...)
        val selection = "${MediaStore.Audio.Media.DURATION} > 0"
        val out = ArrayList<Song>()
        context.contentResolver.query(uri, projection.toTypedArray(), selection, null, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val iTrack = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val iYear = c.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val iAdded = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val iData = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val iMime = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val iSize = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val iName = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val iRel = if (Build.VERSION.SDK_INT >= 29) c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH) else -1
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val path = c.getString(iData) ?: ""
                val name = c.getString(iName) ?: path.substringAfterLast('/')
                val folder = when {
                    path.isNotEmpty() -> File(path).parent ?: "/"
                    iRel >= 0 -> "/storage/emulated/0/" + (c.getString(iRel) ?: "").trimEnd('/')
                    else -> "/"
                }
                val rawArtist = c.getString(iArtist)
                val rawTitle = c.getString(iTitle)
                out += Song(
                    id = id,
                    uri = ContentUris.withAppendedId(uri, id),
                    title = rawTitle?.takeIf { it.isNotBlank() } ?: name.substringBeforeLast('.'),
                    artist = rawArtist?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown artist",
                    album = c.getString(iAlbum)?.takeIf { it.isNotBlank() } ?: "Unknown album",
                    albumId = c.getLong(iAlbumId),
                    durationMs = c.getLong(iDur),
                    track = c.getInt(iTrack) % 1000,
                    year = c.getInt(iYear),
                    dateAdded = c.getLong(iAdded),
                    folder = folder,
                    path = path,
                    mime = c.getString(iMime) ?: "audio/*",
                    size = c.getLong(iSize),
                    displayName = name,
                )
            }
        }
        return out
    }
}
