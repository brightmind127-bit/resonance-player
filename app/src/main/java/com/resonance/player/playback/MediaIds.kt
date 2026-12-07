package com.resonance.player.playback

import android.content.ContentUris
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.resonance.player.data.Book
import com.resonance.player.data.CoverStore
import com.resonance.player.data.Song

/** Builds MediaItems and encodes where an item came from inside its mediaId. */
object MediaIds {
    private const val BOOK = "book|"
    private val ALBUM_ART: Uri = Uri.parse("content://media/external/audio/albumart")

    fun song(s: Song): MediaItem = build(
        id = s.key, uri = s.uri, title = s.title, artist = s.artist, album = s.album,
        art = CoverStore.fileFor(s.key)?.let { Uri.fromFile(it) }
            ?: if (s.albumId > 0) ContentUris.withAppendedId(ALBUM_ART, s.albumId) else null,
        durationMs = s.durationMs,
    )

    fun bookTrack(book: Book, index: Int): MediaItem {
        val t = book.tracks[index]
        val chapter = if (book.tracks.size > 1) t.title else book.author.ifBlank { "Library" }
        return build(
            id = "$BOOK${book.id}|$index|${t.uri}", uri = Uri.parse(t.uri),
            title = if (book.tracks.size > 1) book.name else t.title.ifBlank { book.name },
            artist = if (book.tracks.size > 1) chapter else book.author.ifBlank { "Library" },
            album = book.name, art = CoverStore.fileFor(t.uri)?.let { Uri.fromFile(it) }, durationMs = t.durationMs,
        )
    }

    fun external(uri: Uri, title: String, artist: String?): MediaItem =
        build(uri.toString(), uri, title, artist ?: "", "", null, 0)

    fun build(
        id: String, uri: Uri, title: String, artist: String, album: String, art: Uri?, durationMs: Long,
    ): MediaItem {
        val extras = Bundle().apply { putLong("duration", durationMs) }
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setDisplayTitle(title)
            .setArtworkUri(art)
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(uri)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
            .setMediaMetadata(meta)
            .build()
    }

    /** MediaItems coming from a controller lose their uri; restore it. */
    fun resolve(item: MediaItem): MediaItem {
        if (item.localConfiguration != null) return item
        val uri = item.requestMetadata.mediaUri ?: uriOf(item.mediaId)
        return item.buildUpon().setUri(uri).build()
    }

    /** Returns (bookId, trackIndex) when the item is a chapter of a Library book. */
    fun parseBook(mediaId: String?): Pair<String, Int>? {
        if (mediaId == null || !mediaId.startsWith(BOOK)) return null
        val parts = mediaId.removePrefix(BOOK).split('|', limit = 3)
        if (parts.size < 2) return null
        val idx = parts[1].toIntOrNull() ?: return null
        return parts[0] to idx
    }

    /** The playable uri a mediaId refers to. */
    fun uriOf(mediaId: String): Uri =
        if (mediaId.startsWith(BOOK)) Uri.parse(mediaId.removePrefix(BOOK).split('|', limit = 3).getOrElse(2) { "" })
        else Uri.parse(mediaId)

    /** Key used for favourites/play counts (the content uri). */
    fun songKey(item: MediaItem?): String? = item?.mediaId?.takeIf { !it.startsWith(BOOK) }

    fun artUri(item: MediaItem?): String? = item?.let { uriOf(it.mediaId).toString() }
}
