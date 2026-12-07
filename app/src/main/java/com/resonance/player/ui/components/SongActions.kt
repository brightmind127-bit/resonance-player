@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.resonance.player.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import com.resonance.player.data.CoverStore
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.resonance.player.data.BookTrack
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.Prefs
import com.resonance.player.data.Song
import com.resonance.player.data.UserStore
import com.resonance.player.playback.PlayerConnection
import com.resonance.player.ui.LocalNav
import com.resonance.player.ui.Screen
import com.resonance.player.util.formatSize
import com.resonance.player.util.formatTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** App-wide holder for song option sheets, dialogs and snackbars. */
class UiActions(val snackbar: SnackbarHostState, private val scope: CoroutineScope) {
    var optionsFor by mutableStateOf<Song?>(null)
    var optionsPlaylistId by mutableStateOf<String?>(null)
    var addToPlaylist by mutableStateOf<List<Song>?>(null)
    var addToLibrary by mutableStateOf<List<Song>?>(null)
    var info by mutableStateOf<Song?>(null)
    var coverTarget: Pair<List<String>, String>? = null
    var coverLaunch by mutableIntStateOf(0)

    /** Opens the photo picker; the chosen image becomes the cover of every uri in [audioUris]. */
    fun pickCover(audioUris: List<String>, name: String) {
        if (audioUris.isEmpty()) return
        coverTarget = audioUris to name
        coverLaunch++
    }

    // ---------------- multi-select ----------------
    val selected = mutableStateListOf<String>()
    val selectedSet: Set<String> by derivedStateOf { selected.toSet() }
    var selectionPool by mutableStateOf<List<Song>>(emptyList())
    var selectionPlaylistId by mutableStateOf<String?>(null)

    /** Long-press: enter selection mode with this song selected (or toggle it if already selecting). */
    fun startSelection(song: Song, pool: List<Song>, playlistId: String?) {
        if (selected.isEmpty()) {
            selectionPool = pool
            selectionPlaylistId = playlistId
            selected.add(song.key)
            toast("Tap more songs to select them")
        } else toggleSelection(song)
    }

    fun toggleSelection(song: Song) {
        if (song.key in selected) selected.remove(song.key) else selected.add(song.key)
    }

    fun selectAll() {
        val keys = selectionPool.map { it.key }.distinct()
        selected.clear(); selected.addAll(keys)
    }

    fun clearSelection() {
        if (selected.isNotEmpty()) selected.clear()
    }

    /** Selected songs in list order. */
    fun selectedSongs(): List<Song> {
        val set = selectedSet
        return selectionPool.filter { it.key in set }.distinctBy { it.key }
    }

    fun options(song: Song, playlistId: String? = null) {
        optionsPlaylistId = playlistId
        optionsFor = song
    }

    fun toast(msg: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }
}

val LocalUi = staticCompositionLocalOf<UiActions> { error("No UiActions") }

@Composable
fun rememberUiActions(): UiActions {
    val scope = rememberCoroutineScope()
    return remember { UiActions(SnackbarHostState(), scope) }
}

/** Song row that plays [queue] from [index] and opens the options sheet on long press / menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRow(
    song: Song,
    queue: List<Song>,
    index: Int,
    modifier: Modifier = Modifier,
    source: String? = null,
    playlistId: String? = null,
    showAlbum: Boolean = false,
    leading: String? = null,
) {
    val ui = LocalUi.current
    val ctx = LocalContext.current
    val state by PlayerConnection.state.collectAsState()
    val active = state.current?.mediaId == song.key
    val selecting = ui.selected.isNotEmpty()
    val isSelected = selecting && song.key in ui.selectedSet
    MediaRow(
        title = song.title,
        subtitle = buildString {
            if (leading != null) append("$leading  ·  ")
            append(song.artist)
            if (showAlbum) append("  ·  ${song.album}")
            append("  ·  ${formatTime(song.durationMs)}")
        },
        artUri = song.key,
        seed = song.album,
        active = active,
        playing = active && state.isPlaying,
        selected = isSelected,
        modifier = modifier,
        onLongClick = { ui.startSelection(song, queue, playlistId) },
        onMenu = if (selecting) null else ({ ui.options(song, playlistId) }),
        trailing = if (selecting) ({
            Icon(
                if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(end = 8.dp),
            )
        }) else null,
    ) {
        when {
            selecting -> ui.toggleSelection(song)
            active -> PlayerConnection.togglePlay(ctx)
            else -> PlayerConnection.playSongs(ctx, queue, index, source = source)
        }
    }
}

@Composable
fun UiHost() {
    val ui = LocalUi.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val target = ui.coverTarget
        ui.coverTarget = null
        if (uri != null && target != null) scope.launch {
            val ok = CoverStore.set(ctx, target.first, uri, target.second)
            ui.toast(if (ok) "Cover photo updated" else "Couldn't use that image")
        }
    }
    LaunchedEffect(ui.coverLaunch) {
        if (ui.coverLaunch > 0) runCatching {
            coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }
    ui.optionsFor?.let { SongOptionsSheet(it, ui.optionsPlaylistId) { ui.optionsFor = null } }
    ui.addToPlaylist?.let { AddToPlaylistDialog(it) { ui.addToPlaylist = null } }
    ui.addToLibrary?.let { AddToLibraryDialog(it) { ui.addToLibrary = null } }
    ui.info?.let { SongInfoDialog(it) { ui.info = null } }
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().bouncy(scaleDown = 0.98f, onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun SongOptionsSheet(song: Song, playlistId: String?, onDismiss: () -> Unit) {
    val ui = LocalUi.current
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val data by UserStore.data.collectAsState()
    val fav = song.key in data.favorites
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ArtworkImage(song.key, Modifier.size(56.dp), seed = song.album, sizePx = 160)
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${song.artist} · ${song.album}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            SheetAction(Icons.Rounded.PlayArrow, "Play") { PlayerConnection.playSongs(ctx, listOf(song)); onDismiss() }
            SheetAction(Icons.Rounded.SkipNext, "Play next") {
                PlayerConnection.playNext(ctx, listOf(song)); ui.toast("Plays next"); onDismiss()
            }
            SheetAction(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue") {
                PlayerConnection.addToQueue(ctx, listOf(song)); ui.toast("Added to queue"); onDismiss()
            }
            SheetAction(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (fav) "Remove from favourites" else "Add to favourites") {
                UserStore.toggleFavorite(song.key); onDismiss()
            }
            SheetAction(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist…") { ui.addToPlaylist = listOf(song); onDismiss() }
            SheetAction(Icons.Rounded.LibraryAdd, "Add to a library (remembers position)…") { ui.addToLibrary = listOf(song); onDismiss() }
            if (playlistId != null) {
                SheetAction(Icons.Rounded.Delete, "Remove from this playlist") {
                    UserStore.removeFromPlaylist(playlistId, song.key); onDismiss()
                }
            }
            SheetAction(Icons.Rounded.Album, "Go to album") { nav.push(Screen.AlbumDetail(song.albumId)); onDismiss() }
            SheetAction(Icons.Rounded.Person, "Go to artist") { nav.push(Screen.ArtistDetail(song.artist)); onDismiss() }
            SheetAction(Icons.Rounded.Share, "Share") {
                val send = Intent(Intent.ACTION_SEND).setType(song.mime).putExtra(Intent.EXTRA_STREAM, song.uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                runCatching { ctx.startActivity(Intent.createChooser(send, "Share ${song.title}")) }
                onDismiss()
            }
            SheetAction(Icons.Rounded.Image, "Change cover photo") { ui.pickCover(listOf(song.key), song.title); onDismiss() }
            if (CoverStore.hasCover(song.key)) {
                SheetAction(Icons.Rounded.Delete, "Remove custom cover") { CoverStore.remove(ctx, listOf(song.key)); onDismiss() }
            }
            SheetAction(Icons.Rounded.Info, "Song info") { ui.info = song; onDismiss() }
            SheetAction(Icons.Rounded.VisibilityOff, "Hide this folder from the library") {
                Prefs.excludedFolders.set(Prefs.excludedFolders.value + song.folder)
                MusicRepository.refresh()
                ui.toast("Folder hidden. Undo in Settings › Library")
                onDismiss()
            }
        }
    }
}

@Composable
fun AddToPlaylistDialog(songs: List<Song>, onDismiss: () -> Unit) {
    val data by UserStore.data.collectAsState()
    val ui = LocalUi.current
    var creating by remember { mutableStateOf(data.playlists.isEmpty()) }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (creating) "New playlist" else "Add to playlist") },
        text = {
            if (creating) {
                OutlinedTextField(name, { name = it }, label = { Text("Playlist name") }, singleLine = true)
            } else {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    item {
                        MediaRow("New playlist", "Create and add", null, icon = Icons.Rounded.Add, seed = "new") { creating = true }
                    }
                    items(data.playlists, key = { it.id }) { p ->
                        MediaRow(p.name, "${p.items.size} songs", p.items.firstOrNull(), seed = p.name,
                            icon = Icons.AutoMirrored.Rounded.QueueMusic) {
                            UserStore.addToPlaylist(p.id, songs.map { it.key })
                            ui.toast("Added to ${p.name}")
                            onDismiss()
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (creating) TextButton(onClick = {
                UserStore.createPlaylist(name.ifBlank { "Playlist ${data.playlists.size + 1}" }, songs.map { it.key })
                ui.toast("Playlist created")
                onDismiss()
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Adds songs to a Library as one book (multiple files become chapters) or as separate items. */
@Composable
fun AddToLibraryDialog(songs: List<Song>, onDismiss: () -> Unit) {
    val data by UserStore.data.collectAsState()
    val ui = LocalUi.current
    var libId by remember { mutableStateOf(data.libraries.firstOrNull()?.id) }
    var newLibName by remember { mutableStateOf("") }
    var name by remember { mutableStateOf(if (songs.size == 1) songs[0].title else songs.first().album) }
    var author by remember { mutableStateOf(songs.first().artist) }
    var asOne by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to library") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Libraries remember exactly where you stopped in every item, even after you play other things.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (data.libraries.isEmpty()) {
                    OutlinedTextField(newLibName, { newLibName = it }, label = { Text("New library name") },
                        placeholder = { Text("Audiobooks") }, singleLine = true)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.libraries.forEach { l ->
                            FilterChip(selected = libId == l.id, onClick = { libId = l.id }, label = { Text(l.name) })
                        }
                    }
                }
                if (songs.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(asOne, { asOne = true }, label = { Text("One item, ${songs.size} chapters") })
                        FilterChip(!asOne, { asOne = false }, label = { Text("${songs.size} items") })
                    }
                }
                if (asOne || songs.size == 1) {
                    OutlinedTextField(name, { name = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(author, { author = it }, label = { Text("Author / artist") }, singleLine = true)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val target = libId ?: UserStore.createLibrary(newLibName.ifBlank { "Audiobooks" }, 0, "book")
                if (asOne || songs.size == 1) {
                    UserStore.addBook(target, name.ifBlank { songs.first().title }, author,
                        songs.map { BookTrack(it.key, it.title, it.durationMs) })
                } else songs.forEach {
                    UserStore.addBook(target, it.title, it.artist, listOf(BookTrack(it.key, it.title, it.durationMs)))
                }
                ui.toast("Added to library")
                onDismiss()
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun SongInfoDialog(song: Song, onDismiss: () -> Unit) {
    val data by UserStore.data.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text(song.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "Artist" to song.artist, "Album" to song.album,
                    "Track" to (if (song.track > 0) song.track.toString() else "—"),
                    "Year" to (if (song.year > 0) song.year.toString() else "—"),
                    "Length" to formatTime(song.durationMs), "Format" to "${song.format} (${song.mime})",
                    "Size" to formatSize(song.size),
                    "Bitrate" to (if (song.durationMs > 0) "${song.size * 8 / song.durationMs} kbps (approx.)" else "—"),
                    "Plays" to (data.playCounts[song.key] ?: 0).toString(),
                    "File" to song.path.ifEmpty { song.displayName },
                ).forEach { (k, v) ->
                    Row {
                        Text(k, Modifier.weight(0.32f), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(v, Modifier.weight(0.68f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
    )
}

/** Small round coloured badge used for library icons. */
@Composable
fun IconBadge(icon: ImageVector, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier, size: Int = 48) {
    Box(modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp)).background(color), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size((size / 2).dp))
    }
}

/** Bottom bar shown while songs are selected: bulk actions for everything selected. */
@Composable
fun SelectionBar(modifier: Modifier = Modifier) {
    val ui = LocalUi.current
    val ctx = LocalContext.current
    val data by UserStore.data.collectAsState()
    val count = ui.selected.size
    val allSelected = count >= ui.selectionPool.distinctBy { it.key }.size && count > 0
    val songs = { ui.selectedSongs() }
    fun done(msg: String?) {
        ui.clearSelection()
        if (msg != null) ui.toast(msg)
    }
    androidx.compose.material3.Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 8.dp,
        shadowElevation = 12.dp,
    ) {
        Column(Modifier.navigationBarsPadding().padding(top = 6.dp, bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.IconButton(onClick = { ui.clearSelection() }) {
                    Icon(Icons.Rounded.Close, "Cancel selection")
                }
                Text("$count selected", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { if (allSelected) ui.clearSelection() else ui.selectAll() }) {
                    Text(if (allSelected) "Deselect all" else "Select all (${ui.selectionPool.distinctBy { it.key }.size})")
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState())
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BulkAction(Icons.Rounded.PlayArrow, "Play") {
                    PlayerConnection.playSongs(ctx, songs(), 0); done(null)
                }
                BulkAction(Icons.Rounded.Shuffle, "Shuffle") {
                    PlayerConnection.playSongs(ctx, songs(), shuffle = true); done(null)
                }
                BulkAction(Icons.Rounded.SkipNext, "Play next") {
                    val s = songs(); PlayerConnection.playNext(ctx, s); done("${s.size} songs play next")
                }
                BulkAction(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue") {
                    val s = songs(); PlayerConnection.addToQueue(ctx, s); done("${s.size} songs added to queue")
                }
                BulkAction(Icons.AutoMirrored.Rounded.PlaylistAdd, "Playlist") {
                    ui.addToPlaylist = songs(); ui.clearSelection()
                }
                BulkAction(Icons.Rounded.LibraryAdd, "Library") {
                    ui.addToLibrary = songs(); ui.clearSelection()
                }
                val allFav = ui.selected.all { it in data.favorites }
                BulkAction(if (allFav) Icons.Rounded.FavoriteBorder else Icons.Rounded.Favorite, if (allFav) "Unfavourite" else "Favourite") {
                    val s = songs()
                    UserStore.setFavorites(s.map { it.key }, !allFav)
                    done(if (allFav) "Removed from favourites" else "${s.size} added to favourites")
                }
                ui.selectionPlaylistId?.let { pid ->
                    BulkAction(Icons.Rounded.Delete, "Remove") {
                        val s = songs()
                        UserStore.removeManyFromPlaylist(pid, s.map { it.key })
                        done("Removed ${s.size} from playlist")
                    }
                }
                BulkAction(Icons.Rounded.Share, "Share") {
                    val s = songs()
                    val uris = ArrayList(s.map { it.uri })
                    val send = Intent(Intent.ACTION_SEND_MULTIPLE).setType("audio/*")
                        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching { ctx.startActivity(Intent.createChooser(send, "Share ${s.size} songs")) }
                    done(null)
                }
            }
        }
    }
}

@Composable
private fun BulkAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).bouncy(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp), maxLines = 1)
    }
}
