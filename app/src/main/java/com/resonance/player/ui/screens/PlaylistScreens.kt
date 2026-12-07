package com.resonance.player.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.resonance.player.data.BookTrack
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.Song
import com.resonance.player.data.UserStore
import com.resonance.player.ui.LocalNav
import com.resonance.player.ui.PickPurpose
import com.resonance.player.ui.SMART_FAVORITES
import com.resonance.player.ui.SMART_MOST_PLAYED
import com.resonance.player.ui.SMART_RECENT_ADDED
import com.resonance.player.ui.SMART_RECENT_PLAYED
import com.resonance.player.ui.Screen
import com.resonance.player.ui.components.DetailTopBar
import com.resonance.player.ui.components.dragged
import com.resonance.player.ui.components.EmptyState
import com.resonance.player.ui.components.ListBottomPadding
import com.resonance.player.ui.components.LocalUi
import com.resonance.player.ui.components.MediaRow
import com.resonance.player.ui.components.SectionHeader
import com.resonance.player.ui.components.SongRow
import com.resonance.player.util.formatTime

@Composable
fun PlaylistsTab() {
    val data by UserStore.data.collectAsState()
    val nav = LocalNav.current
    var creating by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = com.resonance.player.ui.components.FabListPadding) {
            item {
                Text("Playlists", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 20.dp, top = 16.dp))
            }
            item { SectionHeader("Smart playlists") }
            item {
                MediaRow("Favourites", "${data.favorites.size} songs", null, seed = "fav", icon = Icons.Rounded.Favorite) {
                    nav.push(Screen.PlaylistDetail(SMART_FAVORITES))
                }
            }
            item {
                MediaRow("Recently added", "Newest 100 songs", null, seed = "new2", icon = Icons.Rounded.NewReleases) {
                    nav.push(Screen.PlaylistDetail(SMART_RECENT_ADDED))
                }
            }
            item {
                MediaRow("Most played", "Your top 100", null, seed = "top", icon = Icons.AutoMirrored.Rounded.TrendingUp) {
                    nav.push(Screen.PlaylistDetail(SMART_MOST_PLAYED))
                }
            }
            item {
                MediaRow("Recently played", "${data.recent.size} songs", null, seed = "hist", icon = Icons.Rounded.History) {
                    nav.push(Screen.PlaylistDetail(SMART_RECENT_PLAYED))
                }
            }
            item { SectionHeader("Your playlists") }
            if (data.playlists.isEmpty()) item {
                EmptyState(Icons.AutoMirrored.Rounded.QueueMusic, "No playlists yet", "Tap + to create one, or long-press any song.")
            }
            items(data.playlists, key = { it.id }) { p ->
                MediaRow(p.name, "${p.items.size} songs", p.items.firstOrNull(), Modifier.animateItem(), seed = p.name,
                    icon = Icons.AutoMirrored.Rounded.QueueMusic) { nav.push(Screen.PlaylistDetail(p.id)) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { creating = true },
            icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("New playlist") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
        )
    }
    if (creating) NameDialog("New playlist", "", onDismiss = { creating = false }) { name ->
        val id = UserStore.createPlaylist(name)
        creating = false
        nav.push(Screen.PlaylistDetail(id))
    }
}

@Composable
fun NameDialog(title: String, initial: String, confirm: String = "Save", onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") }) },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onConfirm(name.trim()) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun PlaylistDetailScreen(id: String) {
    val data by UserStore.data.collectAsState()
    val lib by MusicRepository.library.collectAsState()
    val nav = LocalNav.current
    val playlist = data.playlists.firstOrNull { it.id == id }
    val (title, allSongs) = remember(id, data, lib) {
        when (id) {
            SMART_FAVORITES -> "Favourites" to data.favorites.mapNotNull { lib.byKey[it] }.sortedBy { it.title.lowercase() }
            SMART_RECENT_ADDED -> "Recently added" to lib.songs.sortedByDescending { it.dateAdded }.take(100)
            SMART_MOST_PLAYED -> "Most played" to lib.songs.filter { (data.playCounts[it.key] ?: 0) > 0 }
                .sortedByDescending { data.playCounts[it.key] ?: 0 }.take(100)
            SMART_RECENT_PLAYED -> "Recently played" to data.recent.mapNotNull { lib.byKey[it] }
            else -> (playlist?.name ?: "") to (playlist?.items?.mapNotNull { lib.byKey[it] } ?: emptyList())
        }
    }
    if (!id.startsWith("smart:") && playlist == null) return Missing()
    val qf = rememberQuickFilter("pl$id")
    val songs = qf.apply(allSongs)
    val canReorder = qf.sort.value == QuickSort.DEFAULT && qf.range.value == DateRange.ALL
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val reorder = com.resonance.player.ui.components.rememberReorderState(listState)
    val ui = LocalUi.current
    val showHandles = playlist != null && canReorder && ui.selected.isEmpty()
    reorder.onMove = { from, to ->
        val items = UserStore.data.value.playlists.firstOrNull { it.id == id }?.items.orEmpty()
        val a = items.indexOf(from); val b = items.indexOf(to)
        if (a >= 0 && b >= 0) UserStore.movePlaylistItem(id, a, b)
    }
    reorder.canMoveTo = { k -> k is String && k in (playlist?.items ?: emptyList()) }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = ListBottomPadding) {
        item {
            CollectionHeader(
                title, if (playlist != null) "Playlist" else "Smart playlist", songs.firstOrNull()?.key, title, songs,
                source = if (playlist != null) "playlist:${playlist.id}" else null,
            ) {
                if (playlist != null) {
                    var open by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                        DropdownMenu(open, { open = false }) {
                            DropdownMenuItem({ Text("Add songs") }, onClick = {
                                open = false; nav.push(Screen.SongPicker(PickPurpose.AddToPlaylist(playlist.id)))
                            })
                            DropdownMenuItem({ Text("Rename") }, onClick = { renaming = true; open = false })
                            DropdownMenuItem({ Text("Delete playlist") }, onClick = { confirmDelete = true; open = false })
                        }
                    }
                } else CollectionMenu(songs)
            }
        }
        if (allSongs.isNotEmpty()) item { QuickFilterBar(qf, songs.size, allSongs.size) }
        if (songs.isEmpty()) item {
            EmptyState(Icons.AutoMirrored.Rounded.QueueMusic, "Nothing here yet",
                if (playlist != null) "Use ⋮ › Add songs, or long-press any song and choose Add to playlist." else "Play some music and it will show up here.")
        }
        itemsIndexed(songs, key = { _, s -> s.key }) { i, s ->
            val itemMod = if (reorder.draggingKey == s.key) Modifier.dragged(reorder) else Modifier.animateItem()
            Row(itemMod, verticalAlignment = Alignment.CenterVertically) {
                if (showHandles) com.resonance.player.ui.components.DragHandle(reorder, s.key, Modifier.padding(start = 4.dp))
                Box(Modifier.weight(1f)) {
                    SongRow(s, songs, i, source = playlist?.let { "playlist:${it.id}" }, playlistId = playlist?.id,
                        leading = when {
                            qf.showDates -> addedLabel(s)
                            id == SMART_MOST_PLAYED -> "${data.playCounts[s.key] ?: 0} plays"
                            else -> null
                        })
                }
            }
        }
    }
    if (renaming && playlist != null) NameDialog("Rename playlist", playlist.name, onDismiss = { renaming = false }) {
        UserStore.renamePlaylist(playlist.id, it); renaming = false
    }
    if (confirmDelete && playlist != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete \"${playlist.name}\"?") },
        text = { Text("The songs stay on your phone. Only the playlist is removed.") },
        confirmButton = { TextButton(onClick = { UserStore.deletePlaylist(playlist.id); confirmDelete = false; nav.pop() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}

/** Multi-select song picker with search. */
@Composable
fun SongPickerScreen(purpose: PickPurpose) {
    val lib by MusicRepository.library.collectAsState()
    val nav = LocalNav.current
    val ui = LocalUi.current
    var query by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<String>() }
    val songs = remember(lib, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) lib.songs else lib.songs.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q) ||
                it.folder.lowercase().contains(q)
        }
    }
    var naming by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            DetailTopBar(if (selected.isEmpty()) "Choose songs" else "${selected.size} selected") {
                TextButton(onClick = {
                    if (selected.size == songs.size) selected.clear() else { selected.clear(); selected.addAll(songs.map { it.key }) }
                }) { Text(if (selected.size == songs.size && songs.isNotEmpty()) "None" else "All") }
            }
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, null) }, placeholder = { Text("Filter by title, artist, album, folder") },
                singleLine = true,
            )
            LazyColumn(Modifier.weight(1f), contentPadding = ListBottomPadding) {
                items(songs, key = { it.key }) { s ->
                    val on = s.key in selected
                    MediaRow(
                        s.title, "${s.artist} · ${formatTime(s.durationMs)}", s.key, seed = s.album, active = on,
                        trailing = {
                            Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                                tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                        },
                    ) { if (on) selected.remove(s.key) else selected.add(s.key) }
                }
            }
        }
        AnimatedVisibility(selected.isNotEmpty(), Modifier.align(Alignment.BottomCenter), enter = scaleIn(), exit = scaleOut()) {
            ExtendedFloatingActionButton(
                onClick = {
                    when (purpose) {
                        is PickPurpose.AddToPlaylist -> {
                            UserStore.addToPlaylist(purpose.playlistId, selected.toList())
                            ui.toast("Added ${selected.size} songs"); nav.pop()
                        }
                        is PickPurpose.NewBook -> naming = true
                    }
                },
                icon = { Icon(Icons.Rounded.Check, null) },
                text = { Text(if (purpose is PickPurpose.NewBook) "Create item" else "Add ${selected.size}") },
                modifier = Modifier.navigationBarsPadding().padding(bottom = 24.dp),
            )
        }
    }
    if (naming && purpose is PickPurpose.NewBook) {
        val picked: List<Song> = selected.mapNotNull { lib.byKey[it] }
        BookInfoDialog(
            initialName = picked.firstOrNull()?.let { if (picked.size == 1) it.title else it.album } ?: "",
            initialAuthor = picked.firstOrNull()?.artist ?: "",
            onDismiss = { naming = false },
        ) { name, author ->
            UserStore.addBook(purpose.libraryId, name, author, picked.map { BookTrack(it.key, it.title, it.durationMs) })
            naming = false
            ui.toast("Added to library")
            nav.pop()
        }
    }
}

@Composable
fun BookInfoDialog(initialName: String, initialAuthor: String, title: String = "Item details", onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var author by remember { mutableStateOf(initialAuthor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(author, { author = it }, label = { Text("Author / narrator") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name.ifBlank { "Untitled" }, author) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

