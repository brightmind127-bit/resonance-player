package com.resonance.player.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.UserStore
import com.resonance.player.ui.LocalNav
import com.resonance.player.ui.Screen
import com.resonance.player.ui.components.EmptyState
import com.resonance.player.ui.components.ListBottomPadding
import com.resonance.player.ui.components.MediaRow
import com.resonance.player.ui.components.SectionHeader
import com.resonance.player.ui.components.SongRow
import kotlinx.coroutines.delay

@Composable
fun SearchScreen() {
    val nav = LocalNav.current
    val lib by MusicRepository.library.collectAsState()
    val data by UserStore.data.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var debounced by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(query) { delay(180); debounced = query.trim().lowercase() }

    val q = debounced
    val songs = remember(q, lib) {
        if (q.isEmpty()) emptyList() else lib.songs.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
        }.sortedBy { if (it.title.lowercase().startsWith(q)) 0 else 1 }
    }
    val albums = remember(q, lib) { if (q.isEmpty()) emptyList() else lib.albums.filter { it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) } }
    val artists = remember(q, lib) { if (q.isEmpty()) emptyList() else lib.artists.filter { it.name.lowercase().contains(q) } }
    val books = remember(q, data) {
        if (q.isEmpty()) emptyList() else data.libraries.flatMap { it.books }.filter { it.name.lowercase().contains(q) || it.author.lowercase().contains(q) }
    }
    val playlists = remember(q, data) { if (q.isEmpty()) emptyList() else data.playlists.filter { it.name.lowercase().contains(q) } }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            OutlinedTextField(
                query, { query = it }, Modifier.weight(1f).focusRequester(focus),
                placeholder = { Text("Songs, albums, artists, books…") }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") } },
                shape = RoundedCornerShape(50),
            )
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = ListBottomPadding) {
            if (q.isEmpty()) item {
                EmptyState(Icons.Rounded.Search, "Search everything", "Type to search your music, playlists and libraries.")
            } else if (songs.isEmpty() && albums.isEmpty() && artists.isEmpty() && books.isEmpty() && playlists.isEmpty()) item {
                EmptyState(Icons.Rounded.Search, "No results", "Nothing matches \"$query\".")
            }
            if (books.isNotEmpty()) {
                item { SectionHeader("In your libraries") }
                items(books, key = { "b" + it.id }) { b ->
                    MediaRow(b.name, "${b.author} · ${(b.progress * 100).toInt()}%", b.tracks.firstOrNull()?.uri, seed = b.name,
                        icon = Icons.AutoMirrored.Rounded.MenuBook) { nav.push(Screen.BookDetail(b.id)) }
                }
            }
            if (artists.isNotEmpty()) {
                item { SectionHeader("Artists") }
                items(artists.take(8), key = { "ar" + it.name }) { a ->
                    MediaRow(a.name, "${a.songs.size} songs", a.songs.first().key, seed = a.name, icon = Icons.Rounded.Person,
                        artShape = RoundedCornerShape(50)) { nav.push(Screen.ArtistDetail(a.name)) }
                }
            }
            if (albums.isNotEmpty()) {
                item { SectionHeader("Albums") }
                items(albums.take(8), key = { "al" + it.id }) { a ->
                    MediaRow(a.title, a.artist, a.songs.first().key, seed = a.title, icon = Icons.Rounded.Album) { nav.push(Screen.AlbumDetail(a.id)) }
                }
            }
            if (playlists.isNotEmpty()) {
                item { SectionHeader("Playlists") }
                items(playlists, key = { "p" + it.id }) { p ->
                    MediaRow(p.name, "${p.items.size} songs", p.items.firstOrNull(), seed = p.name,
                        icon = Icons.AutoMirrored.Rounded.QueueMusic) { nav.push(Screen.PlaylistDetail(p.id)) }
                }
            }
            if (songs.isNotEmpty()) {
                item { SectionHeader("Songs · ${songs.size}") }
                itemsIndexed(songs.take(200), key = { _, s -> "s" + s.key }) { i, s -> SongRow(s, songs, i, showAlbum = true) }
            }
        }
    }
}
