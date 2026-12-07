package com.resonance.player.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Playlists, Libraries (books with remembered positions), favourites and play history.
 * Kept in memory as a StateFlow and saved to a JSON file shortly after every change.
 */
object UserStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _data = MutableStateFlow(UserData())
    val data: StateFlow<UserData> = _data.asStateFlow()
    private lateinit var file: File
    private var saveJob: Job? = null

    fun init(context: Context) {
        file = File(context.filesDir, "userdata.json")
        _data.value = runCatching { if (file.exists()) decode(JSONObject(file.readText())) else null }.getOrNull()
            ?: UserData()
    }

    private fun mutate(block: (UserData) -> UserData) {
        _data.update(block)
        scheduleSave()
    }

    private fun scheduleSave(delayMs: Long = 800) {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(delayMs)
            saveNow()
        }
    }

    fun saveNow() {
        if (!::file.isInitialized) return
        val json = encode(_data.value).toString()
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json)
            tmp.renameTo(file)
        }
    }

    fun newId(): String = UUID.randomUUID().toString().take(12)

    // ---------- favourites / history ----------
    fun toggleFavorite(key: String) = mutate { d ->
        d.copy(favorites = if (key in d.favorites) d.favorites - key else d.favorites + key)
    }

    /** Adds (or removes) many songs to favourites in one go. */
    fun setFavorites(keys: List<String>, favorite: Boolean) = mutate { d ->
        d.copy(favorites = if (favorite) d.favorites + keys else d.favorites - keys.toSet())
    }

    fun removeManyFromPlaylist(id: String, keys: Collection<String>) {
        val set = keys.toSet()
        updatePlaylist(id) { p -> p.copy(items = p.items.filter { it !in set }) }
    }

    fun recordPlay(key: String) = mutate { d ->
        d.copy(
            playCounts = d.playCounts + (key to ((d.playCounts[key] ?: 0) + 1)),
            recent = (listOf(key) + d.recent.filter { it != key }).take(200),
        )
    }

    // ---------- playlists ----------
    fun createPlaylist(name: String, items: List<String> = emptyList()): String {
        val id = newId()
        mutate { it.copy(playlists = it.playlists + Playlist(id, name.ifBlank { "New playlist" }, items.distinct(), System.currentTimeMillis())) }
        return id
    }

    fun renamePlaylist(id: String, name: String) = updatePlaylist(id) { it.copy(name = name) }
    fun deletePlaylist(id: String) = mutate { d -> d.copy(playlists = d.playlists.filter { it.id != id }) }
    fun addToPlaylist(id: String, keys: List<String>) = updatePlaylist(id) { p -> p.copy(items = (p.items + keys).distinct()) }
    fun removeFromPlaylist(id: String, key: String) = updatePlaylist(id) { p -> p.copy(items = p.items - key) }
    fun movePlaylistItem(id: String, from: Int, to: Int) = updatePlaylist(id) { p ->
        if (from !in p.items.indices || to !in p.items.indices) p
        else p.copy(items = p.items.toMutableList().apply { add(to, removeAt(from)) })
    }

    private fun updatePlaylist(id: String, f: (Playlist) -> Playlist) = mutate { d ->
        d.copy(playlists = d.playlists.map { if (it.id == id) f(it) else it })
    }

    // ---------- libraries & books ----------
    fun createLibrary(name: String, colorIndex: Int, icon: String): String {
        val id = newId()
        mutate { it.copy(libraries = it.libraries + Library(id, name.ifBlank { "My library" }, colorIndex, icon, emptyList())) }
        return id
    }

    fun updateLibrary(id: String, name: String, colorIndex: Int, icon: String) = mutate { d ->
        d.copy(libraries = d.libraries.map { if (it.id == id) it.copy(name = name, colorIndex = colorIndex, icon = icon) else it })
    }

    fun deleteLibrary(id: String) = mutate { d -> d.copy(libraries = d.libraries.filter { it.id != id }) }

    fun addBook(libraryId: String, name: String, author: String, tracks: List<BookTrack>): String {
        val id = newId()
        mutate { d ->
            d.copy(libraries = d.libraries.map {
                if (it.id == libraryId) it.copy(books = it.books + Book(id, name, author, tracks)) else it
            })
        }
        return id
    }

    fun findBook(bookId: String): Book? =
        _data.value.libraries.firstNotNullOfOrNull { lib -> lib.books.firstOrNull { it.id == bookId } }

    fun libraryOfBook(bookId: String): Library? =
        _data.value.libraries.firstOrNull { lib -> lib.books.any { it.id == bookId } }

    fun updateBook(bookId: String, f: (Book) -> Book) = mutate { d ->
        d.copy(libraries = d.libraries.map { lib ->
            if (lib.books.none { it.id == bookId }) lib else lib.copy(books = lib.books.map { if (it.id == bookId) f(it) else it })
        })
    }

    /** Reorders a book inside its library (custom order). */
    fun moveBookInLibrary(libraryId: String, fromId: String, toId: String) = mutate { d ->
        d.copy(libraries = d.libraries.map { lib ->
            if (lib.id != libraryId) lib else {
                val list = lib.books.toMutableList()
                val a = list.indexOfFirst { it.id == fromId }; val b = list.indexOfFirst { it.id == toId }
                if (a < 0 || b < 0) lib else lib.copy(books = list.apply { add(b, removeAt(a)) })
            }
        })
    }

    /** Moves a chapter, keeping the saved position and bookmarks on the same files. */
    fun moveTrack(bookId: String, from: Int, to: Int) = updateBook(bookId) { b ->
        if (from !in b.tracks.indices || to !in b.tracks.indices) return@updateBook b
        val order = b.tracks.indices.toMutableList().apply { add(to, removeAt(from)) } // order[newIndex] = oldIndex
        val newIndexOf = order.withIndex().associate { (n, o) -> o to n }
        b.copy(
            tracks = order.map { b.tracks[it] },
            trackIndex = newIndexOf[b.trackIndex] ?: b.trackIndex,
            bookmarks = b.bookmarks.map { m -> m.copy(trackIndex = newIndexOf[m.trackIndex] ?: m.trackIndex) },
        )
    }

    // ---------- bulk book operations ----------
    fun deleteBooks(ids: Set<String>) = mutate { d ->
        d.copy(libraries = d.libraries.map { lib -> lib.copy(books = lib.books.filter { it.id !in ids }) })
    }

    fun moveBooks(ids: Set<String>, toLibrary: String) = mutate { d ->
        val moving = d.libraries.flatMap { it.books }.filter { it.id in ids }
        d.copy(libraries = d.libraries.map { lib ->
            val kept = lib.books.filter { it.id !in ids }
            if (lib.id == toLibrary) lib.copy(books = kept + moving) else lib.copy(books = kept)
        })
    }

    fun updateBooks(ids: Set<String>, f: (Book) -> Book) = mutate { d ->
        d.copy(libraries = d.libraries.map { lib -> lib.copy(books = lib.books.map { if (it.id in ids) f(it) else it }) })
    }

    /** Removes chapters (by index) from a book, keeping the saved position on the right chapter. */
    fun removeTracks(bookId: String, indices: Set<Int>) = updateBook(bookId) { b ->
        val keep = b.tracks.indices.filter { it !in indices }
        if (keep.isEmpty()) return@updateBook b
        val newIndexOf = keep.withIndex().associate { (newI, oldI) -> oldI to newI }
        val (ti, pos) = when {
            b.trackIndex in newIndexOf -> newIndexOf.getValue(b.trackIndex) to b.positionMs
            else -> (keep.indexOfFirst { it > b.trackIndex }.takeIf { it >= 0 } ?: (keep.size - 1)) to 0L
        }
        b.copy(
            tracks = keep.map { b.tracks[it] },
            trackIndex = ti, positionMs = pos,
            bookmarks = b.bookmarks.mapNotNull { m -> newIndexOf[m.trackIndex]?.let { m.copy(trackIndex = it) } },
        )
    }

    fun deleteBook(bookId: String) = mutate { d ->
        d.copy(libraries = d.libraries.map { lib -> lib.copy(books = lib.books.filter { it.id != bookId }) })
    }

    fun moveBook(bookId: String, toLibrary: String) {
        val book = findBook(bookId) ?: return
        mutate { d ->
            d.copy(libraries = d.libraries.map { lib ->
                val without = lib.books.filter { it.id != bookId }
                if (lib.id == toLibrary) lib.copy(books = without + book) else lib.copy(books = without)
            })
        }
    }

    /** Called by the player every second while a book plays. Saved to disk at most every few seconds. */
    fun saveBookProgress(bookId: String, trackIndex: Int, positionMs: Long, flush: Boolean = false) {
        _data.update { d ->
            d.copy(libraries = d.libraries.map { lib ->
                if (lib.books.none { it.id == bookId }) lib else lib.copy(books = lib.books.map { b ->
                    if (b.id != bookId) b else {
                        val last = trackIndex >= b.tracks.size - 1
                        val nearEnd = last && b.tracks.getOrNull(trackIndex)?.let { it.durationMs - positionMs < 15_000 } == true
                        b.copy(trackIndex = trackIndex, positionMs = positionMs, lastPlayed = System.currentTimeMillis(),
                            finished = b.finished || nearEnd)
                    }
                })
            })
        }
        if (flush) scheduleSave(0) else if (saveJob?.isActive != true) scheduleSave(4000)
    }

    fun resetBook(bookId: String) = updateBook(bookId) { it.copy(trackIndex = 0, positionMs = 0, finished = false) }
    fun setBookFinished(bookId: String, finished: Boolean) = updateBook(bookId) { it.copy(finished = finished) }
    fun setBookSpeed(bookId: String, speed: Float) = updateBook(bookId) { it.copy(speed = speed) }
    fun addBookmark(bookId: String, trackIndex: Int, positionMs: Long, label: String) = updateBook(bookId) {
        it.copy(bookmarks = (it.bookmarks + Bookmark(newId(), trackIndex, positionMs, label, System.currentTimeMillis()))
            .sortedWith(compareBy({ b -> b.trackIndex }, { b -> b.positionMs })))
    }
    fun deleteBookmark(bookId: String, bookmarkId: String) = updateBook(bookId) {
        it.copy(bookmarks = it.bookmarks.filter { b -> b.id != bookmarkId })
    }

    // ---------- JSON ----------
    private fun encode(d: UserData) = JSONObject().apply {
        put("playlists", JSONArray().apply {
            d.playlists.forEach { p ->
                put(JSONObject().put("id", p.id).put("name", p.name).put("created", p.created)
                    .put("items", JSONArray(p.items)))
            }
        })
        put("libraries", JSONArray().apply {
            d.libraries.forEach { l ->
                put(JSONObject().put("id", l.id).put("name", l.name).put("color", l.colorIndex).put("icon", l.icon)
                    .put("created", l.created)
                    .put("books", JSONArray().apply { l.books.forEach { put(encodeBook(it)) } }))
            }
        })
        put("favorites", JSONArray(d.favorites.toList()))
        put("plays", JSONObject().apply { d.playCounts.forEach { (k, v) -> put(k, v) } })
        put("recent", JSONArray(d.recent))
    }

    private fun encodeBook(b: Book) = JSONObject().apply {
        put("id", b.id); put("name", b.name); put("author", b.author)
        put("ti", b.trackIndex); put("pos", b.positionMs); put("speed", b.speed.toDouble())
        put("last", b.lastPlayed); put("fin", b.finished); put("added", b.added)
        put("tracks", JSONArray().apply {
            b.tracks.forEach { put(JSONObject().put("u", it.uri).put("t", it.title).put("d", it.durationMs)) }
        })
        put("marks", JSONArray().apply {
            b.bookmarks.forEach {
                put(JSONObject().put("id", it.id).put("ti", it.trackIndex).put("pos", it.positionMs)
                    .put("label", it.label).put("c", it.created))
            }
        })
    }

    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
    private inline fun <T> JSONArray?.mapObj(f: (JSONObject) -> T): List<T> =
        if (this == null) emptyList() else (0 until length()).map { f(getJSONObject(it)) }

    private fun decode(o: JSONObject): UserData {
        val playlists = o.optJSONArray("playlists").mapObj { p ->
            Playlist(p.getString("id"), p.getString("name"), p.optJSONArray("items")?.strings() ?: emptyList(), p.optLong("created"))
        }
        val libraries = o.optJSONArray("libraries").mapObj { l ->
            Library(l.getString("id"), l.getString("name"), l.optInt("color"), l.optString("icon", "book"),
                l.optJSONArray("books").mapObj { decodeBook(it) }, l.optLong("created"))
        }
        val plays = o.optJSONObject("plays")
        val counts = HashMap<String, Int>()
        plays?.keys()?.forEach { k -> counts[k] = plays.optInt(k) }
        return UserData(
            playlists = playlists,
            libraries = libraries,
            favorites = o.optJSONArray("favorites")?.strings()?.toSet() ?: emptySet(),
            playCounts = counts,
            recent = o.optJSONArray("recent")?.strings() ?: emptyList(),
        )
    }

    private fun decodeBook(b: JSONObject) = Book(
        id = b.getString("id"),
        name = b.optString("name"),
        author = b.optString("author"),
        tracks = b.optJSONArray("tracks").mapObj { BookTrack(it.getString("u"), it.optString("t"), it.optLong("d")) },
        trackIndex = b.optInt("ti"),
        positionMs = b.optLong("pos"),
        speed = b.optDouble("speed", 1.0).toFloat(),
        lastPlayed = b.optLong("last"),
        finished = b.optBoolean("fin"),
        bookmarks = b.optJSONArray("marks").mapObj {
            Bookmark(it.getString("id"), it.optInt("ti"), it.optLong("pos"), it.optString("label"), it.optLong("c"))
        },
        added = b.optLong("added"),
    )
}
