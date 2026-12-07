@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.resonance.player.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.resonance.player.data.Book
import com.resonance.player.data.BookTrack
import com.resonance.player.data.Library
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.UserStore
import com.resonance.player.playback.MediaIds
import com.resonance.player.playback.PlayerConnection
import com.resonance.player.ui.LocalNav
import com.resonance.player.ui.PickPurpose
import com.resonance.player.ui.Screen
import com.resonance.player.ui.components.ArtworkImage
import com.resonance.player.ui.components.DetailTopBar
import com.resonance.player.ui.components.EmptyState
import com.resonance.player.ui.components.IconBadge
import com.resonance.player.ui.components.ListBottomPadding
import com.resonance.player.ui.components.LocalUi
import com.resonance.player.ui.components.MediaRow
import com.resonance.player.ui.components.PlayingBars
import com.resonance.player.ui.components.SectionHeader
import com.resonance.player.ui.components.SmoothProgress
import com.resonance.player.ui.components.dragged
import com.resonance.player.ui.components.bouncy
import com.resonance.player.ui.components.rememberArtColor
import com.resonance.player.ui.components.rememberPosition
import com.resonance.player.ui.theme.LocalAppTheme
import com.resonance.player.util.FileMeta
import com.resonance.player.util.formatDurationWords
import com.resonance.player.util.formatSpeed
import com.resonance.player.util.formatTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val LibraryColors = listOf(
    Color(0xFF7C4DFF), Color(0xFFFF4F9A), Color(0xFF00BFA5), Color(0xFFFFB300), Color(0xFF2979FF),
    Color(0xFFFF5722), Color(0xFF43A047), Color(0xFF8D6E63), Color(0xFF546E7A), Color(0xFFD81B60),
)

val LibraryIcons: Map<String, ImageVector> = linkedMapOf(
    "book" to Icons.AutoMirrored.Rounded.MenuBook,
    "stories" to Icons.Rounded.AutoStories,
    "headphones" to Icons.Rounded.Headphones,
    "podcast" to Icons.Rounded.Podcasts,
    "school" to Icons.Rounded.School,
    "language" to Icons.Rounded.Language,
    "mic" to Icons.Rounded.Mic,
    "calm" to Icons.Rounded.SelfImprovement,
    "music" to Icons.Rounded.LibraryMusic,
    "star" to Icons.Rounded.Star,
    "heart" to Icons.Rounded.Favorite,
)

fun libIcon(key: String) = LibraryIcons[key] ?: Icons.AutoMirrored.Rounded.MenuBook
fun libColor(i: Int) = LibraryColors[i.mod(LibraryColors.size)]

// ============================================================================ Libraries tab

@Composable
fun LibrariesTab() {
    val data by UserStore.data.collectAsState()
    val nav = LocalNav.current
    var creating by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = com.resonance.player.ui.components.FabListPadding) {
            item {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                    Text("Libraries", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Collections of books, courses, podcasts or any long audio. Each item remembers exactly where you stopped — switch to anything else and come back any time.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            if (data.libraries.isEmpty()) item {
                EmptyState(Icons.Rounded.AutoStories, "Create your first library",
                    "For example \"Audiobooks\", \"Language course\" or \"Podcasts\".") {
                    Button(onClick = { creating = true }) { Text("Create library") }
                }
            }
            items(data.libraries, key = { it.id }) { lib -> LibraryCard(lib, Modifier.animateItem()) { nav.push(Screen.LibraryDetail(lib.id)) } }
        }
        ExtendedFloatingActionButton(
            onClick = { creating = true }, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("New library") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
        )
    }
    if (creating) LibraryEditDialog(null, onDismiss = { creating = false }) { name, color, icon ->
        val id = UserStore.createLibrary(name, color, icon)
        creating = false
        nav.push(Screen.LibraryDetail(id))
    }
}

@Composable
private fun LibraryCard(lib: Library, modifier: Modifier, onClick: () -> Unit) {
    val color = libColor(lib.colorIndex)
    val total = lib.books.sumOf { it.totalMs }
    val listened = lib.books.sumOf { if (it.finished) it.totalMs else it.listenedMs }
    val progress by animateFloatAsState(if (total > 0) listened.toFloat() / total else 0f, tween(900), label = "lib")
    val theme = LocalAppTheme.current
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape((theme.corner + 4).dp))
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.35f), MaterialTheme.colorScheme.surfaceContainer)))
            .bouncy(scaleDown = 0.97f, onClick = onClick).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(libIcon(lib.icon), color)
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text(lib.name, style = MaterialTheme.typography.titleLarge)
                val inProgress = lib.books.count { it.started && !it.finished }
                Text(
                    "${lib.books.size} items · ${formatDurationWords(total)}" + if (inProgress > 0) " · $inProgress in progress" else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (lib.books.isNotEmpty()) {
            SmoothProgress(progress, Modifier.fillMaxWidth().padding(top = 14.dp).height(6.dp).clip(CircleShape), color, color.copy(alpha = 0.18f))
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                lib.books.sortedByDescending { it.lastPlayed }.take(6).forEach { b ->
                    ArtworkImage(b.tracks.firstOrNull()?.uri, Modifier.size(40.dp).border(2.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp)),
                        seed = b.name, shape = RoundedCornerShape(10.dp), sizePx = 128, icon = libIcon(lib.icon))
                }
            }
        }
    }
}

@Composable
fun LibraryEditDialog(lib: Library?, onDismiss: () -> Unit, onSave: (String, Int, String) -> Unit) {
    var name by remember { mutableStateOf(lib?.name ?: "") }
    var color by remember { mutableStateOf(lib?.colorIndex ?: 0) }
    var icon by remember { mutableStateOf(lib?.icon ?: "book") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (lib == null) "New library" else "Edit library") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, placeholder = { Text("Audiobooks") }, singleLine = true)
                Text("Colour", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibraryColors.forEachIndexed { i, c ->
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(c)
                                .border(3.dp, if (color == i) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                                .bouncy { color = i }
                        )
                    }
                }
                Text("Icon", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibraryIcons.forEach { (k, v) ->
                        Box(Modifier.bouncy { icon = k }) {
                            IconBadge(v, if (icon == k) libColor(color) else MaterialTheme.colorScheme.surfaceContainerHighest, size = 40)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name.ifBlank { "My library" }, color, icon) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ============================================================================ Library detail

private enum class BookFilter(val label: String) { ALL("All"), IN_PROGRESS("In progress"), NEW("Not started"), DONE("Finished") }
private enum class BookSort(val label: String) { CUSTOM("My order (drag ≡)"), RECENT("Recently played"), ADDED("Recently added"), NAME("Title"), PROGRESS("Progress") }

@Composable
fun LibraryDetailScreen(id: String) {
    val data by UserStore.data.collectAsState()
    val nav = LocalNav.current
    val ui = LocalUi.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val lib = data.libraries.firstOrNull { it.id == id } ?: return Missing()
    var filter by remember { mutableStateOf(BookFilter.ALL) }
    var sort by remember { mutableStateOf(BookSort.CUSTOM) }
    var addSheet by remember { mutableStateOf(false) }
    var folderPicker by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var pendingTracks by remember { mutableStateOf<Triple<String, String, List<BookTrack>>?>(null) }
    var menu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val color = libColor(lib.colorIndex)
    val selected = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    val selecting = selected.isNotEmpty()
    var confirmRemove by remember { mutableStateOf(false) }
    var moveSelected by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = selecting) { selected.clear() }

    val filesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val tracks = withContext(Dispatchers.IO) { uris.map { trackFromUri(ctx, it) } }.sortedWith(byTitleNatural())
            val meta = withContext(Dispatchers.IO) { FileMeta.read(ctx, uris.first()) }
            pendingTracks = Triple(
                if (tracks.size == 1) tracks[0].title else meta.album ?: tracks[0].title,
                meta.artist ?: "", tracks,
            )
        }
    }
    val treeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree == null) return@rememberLauncherForActivityResult
        scope.launch {
            val (folderName, tracks) = withContext(Dispatchers.IO) { tracksFromTree(ctx, tree) }
            if (tracks.isEmpty()) ui.toast("No audio files in that folder")
            else {
                val meta = withContext(Dispatchers.IO) { FileMeta.read(ctx, Uri.parse(tracks.first().uri)) }
                pendingTracks = Triple(meta.album ?: folderName, meta.artist ?: "", tracks)
            }
        }
    }

    val books = remember(lib, filter, sort) {
        lib.books.filter {
            when (filter) {
                BookFilter.ALL -> true
                BookFilter.IN_PROGRESS -> it.started && !it.finished
                BookFilter.NEW -> !it.started && !it.finished
                BookFilter.DONE -> it.finished
            }
        }.let { list ->
            when (sort) {
                BookSort.CUSTOM -> list
                BookSort.RECENT -> list.sortedByDescending { maxOf(it.lastPlayed, it.added) }
                BookSort.ADDED -> list.sortedByDescending { it.added }
                BookSort.NAME -> list.sortedBy { it.name.lowercase() }
                BookSort.PROGRESS -> list.sortedByDescending { it.progress }
            }
        }
    }

    val booksListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val bookReorder = com.resonance.player.ui.components.rememberReorderState(booksListState)
    val bookHandles = sort == BookSort.CUSTOM && filter == BookFilter.ALL && !selecting
    bookReorder.onMove = { from, to -> UserStore.moveBookInLibrary(lib.id, from as String, to as String) }
    bookReorder.canMoveTo = { k -> k is String && lib.books.any { it.id == k } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = booksListState, contentPadding = com.resonance.player.ui.components.FabListPadding) {
            item {
                Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(color.copy(alpha = 0.4f), Color.Transparent))).statusBarsPadding()) {
                    DetailTopBar("") {
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem({ Text("Edit library") }, onClick = { editing = true; menu = false })
                                DropdownMenuItem({ Text("Delete library") }, onClick = { deleting = true; menu = false })
                            }
                        }
                    }
                    Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(libIcon(lib.icon), color, size = 64)
                        Column(Modifier.padding(start = 16.dp)) {
                            Text(lib.name, style = MaterialTheme.typography.headlineSmall)
                            Text("${lib.books.size} items · ${formatDurationWords(lib.books.sumOf { it.totalMs })}",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BookFilter.entries.forEach { f ->
                                FilterChip(filter == f, { filter = f }, label = { Text(f.label, maxLines = 1) })
                            }
                        }
                    }
                    Box(Modifier.padding(start = 12.dp)) {
                        TextButton(onClick = { sortMenu = true }) { Text("Sort: ${sort.label}") }
                        DropdownMenu(sortMenu, { sortMenu = false }) {
                            BookSort.entries.forEach { s -> DropdownMenuItem({ Text(s.label) }, onClick = { sort = s; sortMenu = false }) }
                        }
                    }
                }
            }
            if (books.isEmpty()) item {
                EmptyState(libIcon(lib.icon), if (lib.books.isEmpty()) "Empty library" else "Nothing in this filter",
                    "Tap Add to put in a folder of chapters, single files, or songs from your music.")
            }
            items(books, key = { it.id }) { b ->
                val bookMod = if (bookReorder.draggingKey == b.id) Modifier.dragged(bookReorder) else Modifier.animateItem()
                Row(bookMod, verticalAlignment = Alignment.CenterVertically) {
                if (bookHandles) com.resonance.player.ui.components.DragHandle(bookReorder, b.id, Modifier.padding(start = 4.dp))
                BookCard(
                    b, color, Modifier.weight(1f),
                    selecting = selecting, selected = b.id in selected,
                    onLongPress = {
                        if (b.id in selected) selected.remove(b.id) else selected.add(b.id)
                    },
                    onToggle = { if (b.id in selected) selected.remove(b.id) else selected.add(b.id) },
                )
                }
            }
            if (selecting) item { Spacer(Modifier.height(170.dp)) }
        }
        if (!selecting) ExtendedFloatingActionButton(
            onClick = { addSheet = true }, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Add") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
        )
        androidx.compose.animation.AnimatedVisibility(
            selecting, Modifier.align(Alignment.BottomCenter),
            enter = androidx.compose.animation.slideInVertically { it }, exit = androidx.compose.animation.slideOutVertically { it },
        ) {
            ItemSelectionBar(
                count = selected.size, total = books.size,
                onClose = { selected.clear() },
                onSelectAll = { if (selected.size == books.size) selected.clear() else { selected.clear(); selected.addAll(books.map { it.id }) } },
                actions = buildList<Triple<ImageVector, String, () -> Unit>> {
                    add(Triple(Icons.Rounded.Delete, "Remove") { confirmRemove = true })
                    if (data.libraries.size > 1) add(Triple(Icons.Rounded.DriveFileMove, "Move") { moveSelected = true })
                    add(Triple(Icons.Rounded.CheckCircle, "Mark done") {
                        UserStore.updateBooks(selected.toSet()) { it.copy(finished = true) }; ui.toast("Marked as finished"); selected.clear()
                    })
                    add(Triple(Icons.Rounded.RadioButtonUnchecked, "Not done") {
                        UserStore.updateBooks(selected.toSet()) { it.copy(finished = false) }; selected.clear()
                    })
                    add(Triple(Icons.Rounded.RestartAlt, "Reset") {
                        UserStore.updateBooks(selected.toSet()) { it.copy(trackIndex = 0, positionMs = 0, finished = false) }
                        ui.toast("Positions reset"); selected.clear()
                    })
                },
            )
        }
    }
    if (confirmRemove) AlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text("Remove ${selected.size} item${if (selected.size == 1) "" else "s"}?") },
        text = { Text("They're removed from this library with their saved positions and bookmarks. The audio files stay on your phone.") },
        confirmButton = {
            TextButton(onClick = {
                val n = selected.size
                UserStore.deleteBooks(selected.toSet()); selected.clear(); confirmRemove = false
                ui.toast("Removed $n")
            }) { Text("Remove") }
        },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
    )
    if (moveSelected) AlertDialog(
        onDismissRequest = { moveSelected = false },
        title = { Text("Move ${selected.size} to…") },
        text = {
            Column {
                data.libraries.filter { it.id != lib.id }.forEach { l ->
                    MediaRow(l.name, "${l.books.size} items", null, seed = l.name, icon = libIcon(l.icon)) {
                        UserStore.moveBooks(selected.toSet(), l.id); selected.clear(); moveSelected = false
                        ui.toast("Moved to ${l.name}")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { moveSelected = false }) { Text("Cancel") } },
    )

    if (addSheet) ModalBottomSheet(onDismissRequest = { addSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("Add to ${lib.name}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            MediaRow("A music folder", "Every file in a scanned folder becomes one item with chapters", null, seed = "folder",
                icon = Icons.Rounded.Folder) { addSheet = false; folderPicker = true }
            MediaRow("Pick songs", "Choose files from your music collection", null, seed = "songs", icon = Icons.Rounded.MusicNote) {
                addSheet = false; nav.push(Screen.SongPicker(PickPurpose.NewBook(lib.id)))
            }
            MediaRow("Any folder on the phone", "Browse storage — works for files the music scan doesn't show", null, seed = "tree",
                icon = Icons.Rounded.FolderOpen) { addSheet = false; treeLauncher.launch(null) }
            MediaRow("Files on the phone", "Select one or more audio files", null, seed = "files", icon = Icons.Rounded.AudioFile) {
                addSheet = false; filesLauncher.launch(arrayOf("audio/*", "application/ogg", "application/x-flac"))
            }
        }
    }
    if (folderPicker) FolderChooser(onDismiss = { folderPicker = false }) { folder ->
        folderPicker = false
        pendingTracks = Triple(folder.songs.first().album.takeIf { a -> folder.songs.all { it.album == a } } ?: folder.name,
            folder.songs.first().artist, folder.songs.map { BookTrack(it.key, it.title, it.durationMs) })
    }
    pendingTracks?.let { (n, a, tracks) ->
        BookInfoDialog(n, a, title = "${tracks.size} file${if (tracks.size == 1) "" else "s"} · ${formatDurationWords(tracks.sumOf { it.durationMs })}",
            onDismiss = { pendingTracks = null }) { name, author ->
            UserStore.addBook(lib.id, name, author, tracks)
            pendingTracks = null
            ui.toast("Added \"$name\"")
        }
    }
    if (editing) LibraryEditDialog(lib, onDismiss = { editing = false }) { n, c, i -> UserStore.updateLibrary(lib.id, n, c, i); editing = false }
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Delete \"${lib.name}\"?") },
        text = { Text("Removes the library and saved positions. Your audio files are not deleted.") },
        confirmButton = { TextButton(onClick = { UserStore.deleteLibrary(lib.id); deleting = false; nav.pop() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
}

@Composable
private fun FolderChooser(onDismiss: () -> Unit, onPick: (com.resonance.player.data.Folder) -> Unit) {
    val lib by MusicRepository.library.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a folder") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(lib.folders, key = { it.path }) { f ->
                    MediaRow(f.name, "${f.songs.size} files · ${formatDurationWords(f.songs.sumOf { it.durationMs })}", null,
                        seed = f.path, icon = Icons.Rounded.Folder) { onPick(f) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun BookCard(
    book: Book, color: Color, modifier: Modifier,
    selecting: Boolean = false, selected: Boolean = false,
    onLongPress: () -> Unit = {}, onToggle: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val state by PlayerConnection.state.collectAsState()
    val isCurrent = MediaIds.parseBook(state.current?.mediaId)?.first == book.id
    val progress by animateFloatAsState(book.progress, tween(700), label = "bp")
    val theme = LocalAppTheme.current
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp).clip(RoundedCornerShape((theme.corner).dp))
            .background(
                when {
                    selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                    isCurrent -> color.copy(alpha = 0.18f)
                    else -> MaterialTheme.colorScheme.surfaceContainer
                }
            )
            .bouncy(scaleDown = 0.97f, onLongClick = onLongPress) {
                if (selecting) onToggle() else nav.push(Screen.BookDetail(book.id))
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            ArtworkImage(book.tracks.getOrNull(book.trackIndex)?.uri ?: book.tracks.firstOrNull()?.uri, Modifier.size(68.dp),
                seed = book.name, shape = RoundedCornerShape(12.dp), sizePx = 200, icon = Icons.AutoMirrored.Rounded.MenuBook)
            if (isCurrent) Box(Modifier.size(68.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                PlayingBars(state.isPlaying, color = Color.White)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(book.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (book.author.isNotBlank()) Text(book.author, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            SmoothProgress(progress, Modifier.fillMaxWidth().height(5.dp).clip(CircleShape), color, color.copy(alpha = 0.18f))
            Text(
                when {
                    book.finished -> "Finished ✓"
                    !book.started -> "Not started · ${formatDurationWords(book.totalMs)}"
                    else -> "${(book.progress * 100).toInt()}% · ${formatDurationWords(book.remainingMs)} left" +
                        if (book.tracks.size > 1) " · ch. ${book.trackIndex + 1}/${book.tracks.size}" else ""
                },
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (selecting) {
            Icon(
                if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(30.dp),
            )
        } else Box(
            Modifier.size(46.dp).clip(CircleShape).background(color).bouncy(scaleDown = 0.85f) {
                if (isCurrent) PlayerConnection.togglePlay(ctx) else PlayerConnection.playBook(ctx, book)
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (isCurrent && state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                "Play", tint = Color.White)
        }
    }
}

// ============================================================================ Book detail

@Composable
fun BookDetailScreen(id: String) {
    val data by UserStore.data.collectAsState()
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val ui = LocalUi.current
    val book = data.libraries.firstNotNullOfOrNull { l -> l.books.firstOrNull { it.id == id } } ?: return Missing()
    val lib = data.libraries.first { l -> l.books.any { it.id == id } }
    val color = libColor(lib.colorIndex)
    val state by PlayerConnection.state.collectAsState()
    val current = MediaIds.parseBook(state.current?.mediaId)
    val isCurrent = current?.first == book.id
    val pos = rememberPosition(500)
    val art = book.tracks.getOrNull(book.trackIndex)?.uri ?: book.tracks.firstOrNull()?.uri
    val accent = rememberArtColor(art, color)
    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(book.progress, tween(700), label = "bd")
    val chSel = remember(id) { androidx.compose.runtime.mutableStateListOf<Int>() }
    val chSelecting = chSel.isNotEmpty()
    var confirmChRemove by remember { mutableStateOf(false) }
    val chListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val chReorder = com.resonance.player.ui.components.rememberReorderState(chListState)
    val chKeys = remember(book.tracks) {
        val seen = HashMap<String, Int>()
        book.tracks.map { t -> val n = (seen[t.uri] ?: 0) + 1; seen[t.uri] = n; "ch:${t.uri}#$n" }
    }
    chReorder.onMove = { from, to ->
        val a = chKeys.indexOf(from); val b = chKeys.indexOf(to)
        if (a >= 0 && b >= 0) UserStore.moveTrack(book.id, a, b)
    }
    chReorder.canMoveTo = { k -> k is String && k.startsWith("ch:") }
    chReorder.onDragEnd = {
        // If this item is playing, reload it so the player follows the new chapter order.
        if (isCurrent) UserStore.findBook(book.id)?.let { nb -> PlayerConnection.playBook(ctx, nb, nb.trackIndex, PlayerConnection.position()) }
    }
    androidx.activity.compose.BackHandler(enabled = chSelecting) { chSel.clear() }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), state = chListState, contentPadding = ListBottomPadding) {
        item {
            Column(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.5f), Color.Transparent))).statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DetailTopBar(lib.name) {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem({ Text("Edit title / author") }, onClick = { editing = true; menu = false })
                            DropdownMenuItem({ Text("Change cover photo") }, onClick = {
                                menu = false; ui.pickCover(book.tracks.map { it.uri }, book.name)
                            })
                            if (com.resonance.player.data.CoverStore.hasCover(book.tracks.firstOrNull()?.uri)) {
                                DropdownMenuItem({ Text("Remove custom cover") }, onClick = {
                                    menu = false; com.resonance.player.data.CoverStore.remove(ctx, book.tracks.map { it.uri })
                                })
                            }
                            DropdownMenuItem({ Text(if (book.finished) "Mark as not finished" else "Mark as finished") },
                                onClick = { UserStore.setBookFinished(book.id, !book.finished); menu = false })
                            DropdownMenuItem({ Text("Start over (reset position)") }, onClick = { UserStore.resetBook(book.id); menu = false; ui.toast("Position reset") })
                            if (data.libraries.size > 1) DropdownMenuItem({ Text("Move to another library") }, onClick = { moving = true; menu = false })
                            DropdownMenuItem({ Text("Remove from library") }, onClick = { deleting = true; menu = false })
                        }
                    }
                }
                ArtworkImage(art, Modifier.padding(top = 8.dp).size(200.dp), seed = book.name, shape = RoundedCornerShape(24.dp),
                    sizePx = 600, icon = Icons.AutoMirrored.Rounded.MenuBook)
                Text(book.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp, start = 24.dp, end = 24.dp),
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (book.author.isNotBlank()) Text(book.author, style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                SmoothProgress(progress, Modifier.padding(horizontal = 40.dp, vertical = 14.dp).fillMaxWidth().height(8.dp).clip(CircleShape), color, color.copy(alpha = 0.2f))
                Text(
                    "${(book.progress * 100).toInt()}% · ${formatTime(book.listenedMs)} of ${formatTime(book.totalMs)} · ${formatDurationWords(book.remainingMs)} left",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { if (isCurrent) PlayerConnection.togglePlay(ctx) else PlayerConnection.playBook(ctx, book) },
                    modifier = Modifier.padding(top = 16.dp).fillMaxWidth().padding(horizontal = 32.dp).height(54.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
                ) {
                    Icon(if (isCurrent && state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            isCurrent && state.isPlaying -> "Pause"
                            book.finished -> "Listen again"
                            book.started -> "Continue at ${formatTime(book.positionMs)}" + if (book.tracks.size > 1) " · ch. ${book.trackIndex + 1}" else ""
                            else -> "Start listening"
                        }
                    )
                }
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Speed, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text("Speed for this item:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf(1f, 1.25f, 1.5f, 2f).forEach { s ->
                        TextButton(onClick = {
                            UserStore.setBookSpeed(book.id, s)
                            if (isCurrent) PlayerConnection.setSpeed(s)
                        }) {
                            Text(formatSpeed(s), color = if (book.speed == s) color else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        if (book.bookmarks.isNotEmpty()) {
            item { SectionHeader("Bookmarks") }
            items(book.bookmarks, key = { "bm" + it.id }) { m ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .bouncy(scaleDown = 0.98f) { PlayerConnection.playBook(ctx, book, m.trackIndex, m.positionMs) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Bookmark, null, tint = color)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(m.label, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            (if (book.tracks.size > 1) "Chapter ${m.trackIndex + 1} · " else "") + formatTime(m.positionMs),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { UserStore.deleteBookmark(book.id, m.id) }) { Icon(Icons.Rounded.Close, "Delete bookmark") }
                }
            }
        }

        item { SectionHeader(if (book.tracks.size > 1) "Chapters · ${book.tracks.size}" else "File") }
        itemsIndexed(book.tracks, key = { i, _ -> chKeys.getOrElse(i) { "ch:x$i" } }) { i, t ->
            val playingThis = isCurrent && current?.second == i
            val saved = i == book.trackIndex && book.started && !book.finished
            val chapterProgress = when {
                playingThis && t.durationMs > 0 -> pos.toFloat() / t.durationMs
                book.finished || i < book.trackIndex -> 1f
                i == book.trackIndex && t.durationMs > 0 -> book.positionMs.toFloat() / t.durationMs
                else -> 0f
            }
            val chKey = chKeys.getOrElse(i) { "ch:x$i" }
            val chMod = if (chReorder.draggingKey == chKey) Modifier.dragged(chReorder) else Modifier.animateItem()
            Row(chMod, verticalAlignment = Alignment.CenterVertically) {
            if (!chSelecting && book.tracks.size > 1) com.resonance.player.ui.components.DragHandle(chReorder, chKey, Modifier.padding(start = 4.dp))
            Column(Modifier.weight(1f)) {
                MediaRow(
                    title = t.title.ifBlank { "Chapter ${i + 1}" },
                    subtitle = buildString {
                        append("${i + 1}. ${formatTime(t.durationMs)}")
                        if (saved && !playingThis) append(" · stopped at ${formatTime(book.positionMs)}")
                        if (chapterProgress >= 0.999f) append(" · done")
                    },
                    artUri = t.uri, seed = "${book.id}$i", active = playingThis, playing = playingThis && state.isPlaying,
                    selected = i in chSel,
                    icon = Icons.Rounded.Headphones,
                    onLongClick = { if (i in chSel) chSel.remove(i) else chSel.add(i) },
                    trailing = if (chSelecting) ({
                        Icon(
                            if (i in chSel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                            tint = if (i in chSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }) else null,
                ) {
                    if (chSelecting) { if (i in chSel) chSel.remove(i) else chSel.add(i) }
                    else PlayerConnection.playBook(ctx, book, i, if (i == book.trackIndex) book.positionMs else 0)
                }
                if (chapterProgress in 0.001f..0.999f) {
                    SmoothProgress(chapterProgress.coerceIn(0f, 1f), Modifier.padding(start = 84.dp, end = 24.dp).fillMaxWidth().height(3.dp).clip(CircleShape), color, color.copy(alpha = 0.15f))
                }
            }
            }
        }
        if (chSelecting) item { Spacer(Modifier.height(170.dp)) }
    }
    androidx.compose.animation.AnimatedVisibility(
        chSelecting, Modifier.align(Alignment.BottomCenter),
        enter = androidx.compose.animation.slideInVertically { it }, exit = androidx.compose.animation.slideOutVertically { it },
    ) {
        ItemSelectionBar(
            count = chSel.size, total = book.tracks.size,
            onClose = { chSel.clear() },
            onSelectAll = { if (chSel.size == book.tracks.size) chSel.clear() else { chSel.clear(); chSel.addAll(book.tracks.indices) } },
            actions = listOf(
                Triple(Icons.Rounded.Delete, "Remove") { confirmChRemove = true },
                Triple(Icons.Rounded.PlayArrow, "Play first") {
                    val first = chSel.min(); chSel.clear(); PlayerConnection.playBook(ctx, book, first, 0)
                },
            ),
        )
    }
    }

    if (confirmChRemove) {
        val all = chSel.size >= book.tracks.size
        AlertDialog(
            onDismissRequest = { confirmChRemove = false },
            title = { Text(if (all) "Remove the whole item?" else "Remove ${chSel.size} chapter${if (chSel.size == 1) "" else "s"}?") },
            text = {
                Text(
                    if (all) "All chapters are selected, so \"${book.name}\" will be removed from the library. The audio files stay on your phone."
                    else "They're removed from this item only. Your position is kept and the audio files stay on your phone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (all) { UserStore.deleteBook(book.id); nav.pop() } else {
                        UserStore.removeTracks(book.id, chSel.toSet())
                        // If this item is playing, reload it so the player matches the new chapter list.
                        if (isCurrent) UserStore.findBook(book.id)?.let { nb ->
                            PlayerConnection.playBook(ctx, nb, nb.trackIndex, nb.positionMs)
                        }
                    }
                    chSel.clear(); confirmChRemove = false
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmChRemove = false }) { Text("Cancel") } },
        )
    }

    if (editing) BookInfoDialog(book.name, book.author, onDismiss = { editing = false }) { n, a ->
        UserStore.updateBook(book.id) { it.copy(name = n, author = a) }; editing = false
    }
    if (moving) AlertDialog(
        onDismissRequest = { moving = false },
        title = { Text("Move to…") },
        text = {
            Column {
                data.libraries.filter { it.id != lib.id }.forEach { l ->
                    MediaRow(l.name, "${l.books.size} items", null, seed = l.name, icon = libIcon(l.icon)) {
                        UserStore.moveBook(book.id, l.id); moving = false; ui.toast("Moved to ${l.name}")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { moving = false }) { Text("Cancel") } },
    )
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Remove \"${book.name}\"?") },
        text = { Text("Your saved position and bookmarks are removed. The audio files stay on your phone.") },
        confirmButton = { TextButton(onClick = { UserStore.deleteBook(book.id); deleting = false; nav.pop() }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
}

// ============================================================================ file helpers

/** Natural sort so "Chapter 2" comes before "Chapter 10". */
private fun byTitleNatural(): Comparator<BookTrack> = Comparator { a, b -> naturalCompare(a.title, b.title) }

fun naturalCompare(a: String, b: String): Int {
    val re = Regex("(\\d+)|(\\D+)")
    val pa = re.findAll(a.lowercase()).map { it.value }.toList()
    val pb = re.findAll(b.lowercase()).map { it.value }.toList()
    for (i in 0 until minOf(pa.size, pb.size)) {
        val x = pa[i]; val y = pb[i]
        val nx = x.toBigIntegerOrNull(); val ny = y.toBigIntegerOrNull()
        val c = if (nx != null && ny != null) nx.compareTo(ny) else x.compareTo(y)
        if (c != 0) return c
    }
    return pa.size - pb.size
}

private fun trackFromUri(ctx: Context, uri: Uri): BookTrack {
    runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    val meta = FileMeta.read(ctx, uri)
    val name = FileMeta.displayName(ctx, uri).substringBeforeLast('.')
    return BookTrack(uri.toString(), meta.title?.takeIf { it.isNotBlank() } ?: name, meta.durationMs)
}

private val audioExt = setOf("mp3", "m4a", "m4b", "aac", "flac", "ogg", "oga", "opus", "wav", "amr", "3gp", "mka", "wma", "mid", "midi", "webm", "aiff", "aif")

private fun tracksFromTree(ctx: Context, tree: Uri): Pair<String, List<BookTrack>> {
    runCatching { ctx.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    val rootId = DocumentsContract.getTreeDocumentId(tree)
    var folderName = rootId.substringAfterLast(':').substringAfterLast('/').ifEmpty { "Folder" }
    val out = ArrayList<Pair<String, Uri>>()
    fun walk(docId: String, depth: Int) {
        if (depth > 3) return
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        ctx.contentResolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0); val name = c.getString(1) ?: ""; val mime = c.getString(2) ?: ""
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) walk(id, depth + 1)
                else if (mime.startsWith("audio/") || name.substringAfterLast('.', "").lowercase() in audioExt) {
                    out += name to DocumentsContract.buildDocumentUriUsingTree(tree, id)
                }
            }
        }
    }
    walk(rootId, 0)
    if (folderName.isBlank()) folderName = "Folder"
    val sorted = out.sortedWith { a, b -> naturalCompare(a.first, b.first) }
    val tracks = sorted.map { (name, uri) ->
        val meta = FileMeta.read(ctx, uri)
        BookTrack(uri.toString(), meta.title?.takeIf { it.isNotBlank() } ?: name.substringBeforeLast('.'), meta.durationMs)
    }
    return folderName to tracks
}


/** Bottom bar for selected library items or chapters. */
@Composable
fun ItemSelectionBar(
    count: Int, total: Int, onClose: () -> Unit, onSelectAll: () -> Unit,
    actions: List<Triple<ImageVector, String, () -> Unit>>,
) {
    androidx.compose.material3.Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 12.dp,
    ) {
        Column(Modifier.padding(top = 6.dp, bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Cancel selection") }
                Text("$count selected", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onSelectAll) { Text(if (count == total) "Deselect all" else "Select all ($total)") }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                actions.forEach { (icon, label, action) ->
                    Column(
                        Modifier.clip(RoundedCornerShape(16.dp)).bouncy(onClick = action).padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}
