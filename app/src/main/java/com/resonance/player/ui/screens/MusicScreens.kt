@file:OptIn(ExperimentalMaterial3Api::class)

package com.resonance.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.Prefs
import com.resonance.player.data.Song
import com.resonance.player.data.SongSort
import com.resonance.player.data.UserStore
import com.resonance.player.playback.PlayerConnection
import com.resonance.player.ui.LocalNav
import com.resonance.player.ui.Screen
import com.resonance.player.ui.components.ArtworkImage
import com.resonance.player.ui.components.DetailTopBar
import com.resonance.player.ui.components.EmptyState
import com.resonance.player.ui.components.ListBottomPadding
import com.resonance.player.ui.components.LocalUi
import com.resonance.player.ui.components.MediaRow
import com.resonance.player.ui.components.SongRow
import com.resonance.player.ui.components.bouncy
import com.resonance.player.ui.components.rememberArtColor
import com.resonance.player.ui.theme.LocalAppTheme
import com.resonance.player.util.formatDurationWords
import kotlinx.coroutines.launch

fun sortSongs(songs: List<Song>, sort: SongSort, plays: Map<String, Int>): List<Song> = when (sort) {
    SongSort.TITLE -> songs.sortedBy { it.title.lowercase() }
    SongSort.ARTIST -> songs.sortedWith(compareBy({ it.artist.lowercase() }, { it.album.lowercase() }, { it.track }))
    SongSort.ALBUM -> songs.sortedWith(compareBy({ it.album.lowercase() }, { it.track }))
    SongSort.DATE_ADDED -> songs.sortedByDescending { it.dateAdded }
    SongSort.DURATION -> songs.sortedByDescending { it.durationMs }
    SongSort.MOST_PLAYED -> songs.sortedByDescending { plays[it.key] ?: 0 }
}

@Composable
fun MusicTab() {
    val nav = LocalNav.current
    val titles = listOf("Songs", "Albums", "Artists", "Folders")
    val pager = rememberPagerState(initialPage = nav.musicPage.value) { titles.size }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager.currentPage) { nav.musicPage.value = pager.currentPage }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Music", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = { MusicRepository.refresh() }) { Icon(Icons.Rounded.Refresh, "Rescan") }
            IconButton(onClick = { nav.push(Screen.Search) }) { Icon(Icons.Rounded.Search, "Search") }
        }
        ScrollableTabRow(selectedTabIndex = pager.currentPage, edgePadding = 12.dp, containerColor = Color.Transparent, divider = {}) {
            titles.forEachIndexed { i, t ->
                Tab(selected = pager.currentPage == i, onClick = { scope.launch { pager.animateScrollToPage(i) } }, text = { Text(t) })
            }
        }
        HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1) { page ->
            when (page) {
                0 -> SongsPage()
                1 -> AlbumsPage()
                2 -> ArtistsPage()
                else -> FoldersPage()
            }
        }
    }
}

@Composable
fun PlayShuffleRow(songs: List<Song>, source: String? = null, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = { PlayerConnection.playSongs(ctx, songs, source = source) }, Modifier.weight(1f), enabled = songs.isNotEmpty()) {
            Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Play")
        }
        FilledTonalButton(onClick = { PlayerConnection.playSongs(ctx, songs, shuffle = true, source = source) }, Modifier.weight(1f),
            enabled = songs.isNotEmpty()) {
            Icon(Icons.Rounded.Shuffle, null); Spacer(Modifier.width(6.dp)); Text("Shuffle")
        }
    }
}

@Composable
private fun SongsPage() {
    val lib by MusicRepository.library.collectAsState()
    val data by UserStore.data.collectAsState()
    val sortName by Prefs.songSort.flow.collectAsState()
    val scanning by MusicRepository.scanning.collectAsState()
    val sort = runCatching { SongSort.valueOf(sortName) }.getOrDefault(SongSort.TITLE)
    val qf = rememberQuickFilter("songs")
    val sorted = remember(lib, sort, data.playCounts) { sortSongs(lib.songs, sort, data.playCounts) }
    val songs = remember(sorted, qf.range.value) { qf.apply(sorted) }
    val showDates = sort == SongSort.DATE_ADDED || qf.range.value != DateRange.ALL
    var sortMenu by remember { mutableStateOf(false) }
    PullToRefreshBox(isRefreshing = scanning, onRefresh = { MusicRepository.refresh() }) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = ListBottomPadding) {
            item {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (songs.size == lib.songs.size) "${songs.size} songs" else "${songs.size} of ${lib.songs.size} songs", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f))
                    Box {
                        Row(Modifier.clip(RoundedCornerShape(8.dp)).bouncy { sortMenu = true }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp)); Text(sort.label, style = MaterialTheme.typography.labelLarge)
                        }
                        DropdownMenu(sortMenu, { sortMenu = false }) {
                            SongSort.entries.forEach { s ->
                                DropdownMenuItem({ Text(s.label) }, onClick = { Prefs.songSort.set(s.name); sortMenu = false })
                            }
                        }
                    }
                }
            }
            item { DateRangeChips(qf) }
            item { PlayShuffleRow(songs) }
            if (lib.loaded && songs.isEmpty()) item {
                EmptyState(Icons.Rounded.Search, "No songs", "Pull down to rescan, or check Settings › Library filters.")
            }
            itemsIndexed(songs, key = { _, s -> s.key }) { i, s ->
                SongRow(s, songs, i, Modifier.animateItem(), leading = if (showDates) addedLabel(s) else null)
            }
        }
    }
}

@Composable
private fun AlbumsPage() {
    val lib by MusicRepository.library.collectAsState()
    val grid by Prefs.albumGrid.flow.collectAsState()
    val nav = LocalNav.current
    val theme = LocalAppTheme.current
    LazyVerticalGrid(
        columns = if (grid) GridCells.Adaptive(150.dp) else GridCells.Fixed(1),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = if (grid) 14.dp else 0.dp, end = if (grid) 14.dp else 0.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(if (grid) 16.dp else 0.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${lib.albums.size} albums", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = { Prefs.albumGrid.set(!grid) }) {
                    Icon(if (grid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView, "Layout")
                }
            }
        }
        items(lib.albums, key = { it.id }) { a ->
            if (grid) {
                Column(Modifier.animateItem().bouncy { nav.push(Screen.AlbumDetail(a.id)) }) {
                    ArtworkImage(a.songs.first().key, Modifier.fillMaxWidth().aspectRatio(1f), seed = a.title,
                        shape = RoundedCornerShape(theme.corner.dp), icon = Icons.Rounded.Album)
                    Text(a.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp))
                    Text("${a.artist} · ${a.songs.size}", style = MaterialTheme.typography.bodySmall, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                MediaRow(a.title, "${a.artist} · ${a.songs.size} songs", a.songs.first().key, Modifier.animateItem(),
                    seed = a.title, icon = Icons.Rounded.Album) { nav.push(Screen.AlbumDetail(a.id)) }
            }
        }
    }
}

@Composable
private fun ArtistsPage() {
    val lib by MusicRepository.library.collectAsState()
    val nav = LocalNav.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListBottomPadding) {
        items(lib.artists, key = { it.name }) { a ->
            MediaRow(a.name, "${a.albumCount} albums · ${a.songs.size} songs", a.songs.first().key, Modifier.animateItem(),
                seed = a.name, icon = Icons.Rounded.Person, artShape = RoundedCornerShape(50)) {
                nav.push(Screen.ArtistDetail(a.name))
            }
        }
    }
}

@Composable
private fun FoldersPage() {
    val lib by MusicRepository.library.collectAsState()
    val nav = LocalNav.current
    val ui = LocalUi.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListBottomPadding) {
        items(lib.folders, key = { it.path }) { f ->
            var menu by remember { mutableStateOf(false) }
            Box {
                MediaRow(f.name, "${f.songs.size} songs · ${f.path}", null, Modifier.animateItem(), seed = f.path,
                    icon = Icons.Rounded.Folder, onMenu = { menu = true }) { nav.push(Screen.FolderDetail(f.path)) }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Add folder to a library (as one book)") }, leadingIcon = { Icon(Icons.Rounded.LibraryAdd, null) },
                        onClick = { ui.addToLibrary = f.songs; menu = false })
                    DropdownMenuItem({ Text("Add to playlist") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                        onClick = { ui.addToPlaylist = f.songs; menu = false })
                    DropdownMenuItem({ Text("Hide this folder") }, leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                        onClick = {
                            Prefs.excludedFolders.set(Prefs.excludedFolders.value + f.path)
                            MusicRepository.refresh(); menu = false
                            ui.toast("Hidden. Undo in Settings › Library")
                        })
                }
            }
        }
    }
}

/** Shared header for album/artist/folder/playlist detail pages. */
@Composable
fun CollectionHeader(title: String, subtitle: String, artUri: String?, seed: String, songs: List<Song>, source: String? = null,
                     menu: (@Composable () -> Unit)? = null) {
    val accent = rememberArtColor(artUri, MaterialTheme.colorScheme.primary)
    val theme = LocalAppTheme.current
    Column(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.45f), Color.Transparent))).statusBarsPadding()
    ) {
        DetailTopBar("") { menu?.invoke() }
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            ArtworkImage(artUri, Modifier.size(132.dp), seed = seed, shape = RoundedCornerShape((theme.corner + 4).dp), sizePx = 512)
            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${songs.size} songs · ${formatDurationWords(songs.sumOf { it.durationMs })}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        PlayShuffleRow(songs, source, Modifier.padding(top = 8.dp))
    }
}

@Composable
fun CollectionMenu(songs: List<Song>) {
    val ui = LocalUi.current
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "More") }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text("Play next") }, onClick = { PlayerConnection.playNext(ctx, songs); open = false; ui.toast("Plays next") })
            DropdownMenuItem({ Text("Add to queue") }, onClick = { PlayerConnection.addToQueue(ctx, songs); open = false; ui.toast("Added to queue") })
            DropdownMenuItem({ Text("Add to playlist") }, onClick = { ui.addToPlaylist = songs; open = false })
            DropdownMenuItem({ Text("Add to a library") }, onClick = { ui.addToLibrary = songs; open = false })
        }
    }
}

@Composable
fun AlbumDetailScreen(id: Long) {
    val lib by MusicRepository.library.collectAsState()
    val album = lib.albums.firstOrNull { it.id == id } ?: return Missing()
    val qf = rememberQuickFilter("album$id")
    val songs = qf.apply(album.songs)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListBottomPadding) {
        item {
            CollectionHeader(album.title, album.artist + if (album.year > 0) " · ${album.year}" else "", album.songs.first().key,
                album.title, songs) { CollectionMenu(songs) }
        }
        item { QuickFilterBar(qf, songs.size, album.songs.size) }
        itemsIndexed(songs, key = { _, s -> s.key }) { i, s ->
            SongRow(s, songs, i, leading = if (qf.showDates) addedLabel(s) else if (s.track > 0) "${s.track}" else null)
        }
    }
}

@Composable
fun ArtistDetailScreen(name: String) {
    val lib by MusicRepository.library.collectAsState()
    val nav = LocalNav.current
    val artist = lib.artists.firstOrNull { it.name == name } ?: return Missing()
    val albums = remember(lib, name) { lib.albums.filter { al -> al.songs.any { it.artist == name } } }
    val qf = rememberQuickFilter("artist$name")
    val artistSongs = qf.apply(artist.songs)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListBottomPadding) {
        item { CollectionHeader(artist.name, "${albums.size} albums", artist.songs.first().key, artist.name, artistSongs) { CollectionMenu(artistSongs) } }
        if (albums.size > 1) {
            item {
                androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    items(albums, key = { it.id }) { a ->
                        CoverCard(a.title, if (a.year > 0) "${a.year}" else "${a.songs.size} songs", a.songs.first().key, a.title, width = 120) {
                            nav.push(Screen.AlbumDetail(a.id))
                        }
                    }
                }
            }
        }
        item { QuickFilterBar(qf, artistSongs.size, artist.songs.size) }
        itemsIndexed(artistSongs, key = { _, s -> s.key }) { i, s ->
            SongRow(s, artistSongs, i, showAlbum = !qf.showDates, leading = if (qf.showDates) addedLabel(s) else null)
        }
    }
}

@Composable
fun FolderDetailScreen(path: String) {
    val lib by MusicRepository.library.collectAsState()
    val folder = lib.folders.firstOrNull { it.path == path } ?: return Missing()
    val qf = rememberQuickFilter("folder$path")
    val songs = qf.apply(folder.songs)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListBottomPadding) {
        item { CollectionHeader(folder.name, folder.path, folder.songs.first().key, folder.path, songs) { CollectionMenu(songs) } }
        item { QuickFilterBar(qf, songs.size, folder.songs.size) }
        itemsIndexed(songs, key = { _, s -> s.key }) { i, s ->
            SongRow(s, songs, i, leading = if (qf.showDates) addedLabel(s) else null)
        }
    }
}

@Composable
fun Missing() {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        DetailTopBar("")
        EmptyState(Icons.Rounded.Search, "Not found", "This item isn't available anymore.")
    }
}
