package com.resonance.player.data

import android.net.Uri

data class Song(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val track: Int,
    val year: Int,
    val dateAdded: Long,
    val folder: String,
    val path: String,
    val mime: String,
    val size: Long,
    val displayName: String,
) {
    val key: String get() = uri.toString()
    val format: String
        get() = displayName.substringAfterLast('.', "").uppercase().ifEmpty { mime.substringAfter('/').uppercase() }
}

data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val year: Int,
    val songs: List<Song>,
) {
    val durationMs: Long get() = songs.sumOf { it.durationMs }
}

data class Artist(val name: String, val songs: List<Song>, val albumCount: Int)

data class Folder(val path: String, val name: String, val songs: List<Song>)

data class Playlist(
    val id: String,
    val name: String,
    val items: List<String>, // song uris
    val created: Long,
)

/** A single audio file that belongs to a book (a book can be one file or many chapter files). */
data class BookTrack(val uri: String, val title: String, val durationMs: Long)

data class Bookmark(
    val id: String,
    val trackIndex: Int,
    val positionMs: Long,
    val label: String,
    val created: Long,
)

/** An entry inside a Library. Remembers exactly where you stopped listening. */
data class Book(
    val id: String,
    val name: String,
    val author: String,
    val tracks: List<BookTrack>,
    val trackIndex: Int = 0,
    val positionMs: Long = 0,
    val speed: Float = 1f,
    val lastPlayed: Long = 0,
    val finished: Boolean = false,
    val bookmarks: List<Bookmark> = emptyList(),
    val added: Long = System.currentTimeMillis(),
) {
    val totalMs: Long get() = tracks.sumOf { it.durationMs }
    val listenedMs: Long
        get() = tracks.take(trackIndex.coerceIn(0, tracks.size)).sumOf { it.durationMs } + positionMs
    val progress: Float
        get() = if (finished) 1f else if (totalMs <= 0) 0f else (listenedMs.toFloat() / totalMs).coerceIn(0f, 1f)
    val remainingMs: Long get() = (totalMs - listenedMs).coerceAtLeast(0)
    val started: Boolean get() = trackIndex > 0 || positionMs > 0
}

data class Library(
    val id: String,
    val name: String,
    val colorIndex: Int,
    val icon: String,
    val books: List<Book>,
    val created: Long = System.currentTimeMillis(),
)

data class UserData(
    val playlists: List<Playlist> = emptyList(),
    val libraries: List<Library> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val playCounts: Map<String, Int> = emptyMap(),
    val recent: List<String> = emptyList(),
)

enum class SongSort(val label: String) {
    TITLE("Title"), ARTIST("Artist"), ALBUM("Album"), DATE_ADDED("Recently added"),
    DURATION("Duration"), MOST_PLAYED("Most played")
}
