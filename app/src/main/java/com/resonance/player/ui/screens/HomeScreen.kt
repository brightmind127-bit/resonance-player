package com.resonance.player.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.resonance.player.data.Book
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.UserStore
import com.resonance.player.playback.PlayerConnection
import com.resonance.player.ui.LocalNav
import com.resonance.player.ui.SMART_FAVORITES
import com.resonance.player.ui.SMART_MOST_PLAYED
import com.resonance.player.ui.SMART_RECENT_ADDED
import com.resonance.player.ui.SMART_RECENT_PLAYED
import com.resonance.player.ui.Screen
import com.resonance.player.ui.Tab
import com.resonance.player.ui.components.ArtworkImage
import com.resonance.player.ui.components.EmptyState
import com.resonance.player.ui.components.ListBottomPadding
import com.resonance.player.ui.components.SectionHeader
import com.resonance.player.ui.components.SmoothProgress
import com.resonance.player.ui.components.bouncy
import com.resonance.player.ui.theme.LocalAppTheme
import com.resonance.player.util.formatDurationWords
import java.util.Calendar

@Composable
fun HomeScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val lib by MusicRepository.library.collectAsState()
    val data by UserStore.data.collectAsState()
    val theme = LocalAppTheme.current
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Late night vibes"
        }
    }
    val inProgress = remember(data.libraries) {
        data.libraries.flatMap { it.books }.filter { it.started && !it.finished }.sortedByDescending { it.lastPlayed }.take(10)
    }
    val recent = remember(data.recent, lib) { data.recent.mapNotNull { lib.byKey[it] }.take(15) }
    val newest = remember(lib) { lib.songs.sortedByDescending { it.dateAdded }.take(15) }
    val albums = remember(lib) { lib.albums.shuffled().take(12) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListBottomPadding) {
        item {
            Box(
                Modifier.fillMaxWidth().background(
                    Brush.verticalGradient(theme.gradient.map { it.copy(alpha = 0.55f) } + Color.Transparent)
                ).statusBarsPadding()
            ) {
                Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(greeting, style = MaterialTheme.typography.headlineMedium)
                            Text(
                                if (lib.loaded) "${lib.songs.size} songs · ${formatDurationWords(lib.songs.sumOf { it.durationMs })} of music"
                                else "Scanning your music…",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { nav.push(Screen.Search) }) { Icon(Icons.Rounded.Search, "Search") }
                        IconButton(onClick = { nav.home(Tab.SETTINGS) }) { Icon(Icons.Rounded.Settings, "Settings") }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickTile(Icons.Rounded.Shuffle, "Shuffle all", Modifier.weight(1f)) {
                            PlayerConnection.playSongs(ctx, lib.songs, shuffle = true)
                        }
                        QuickTile(Icons.Rounded.Favorite, "Favourites", Modifier.weight(1f)) {
                            nav.push(Screen.PlaylistDetail(SMART_FAVORITES))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickTile(Icons.Rounded.NewReleases, "Recently added", Modifier.weight(1f)) {
                            nav.push(Screen.PlaylistDetail(SMART_RECENT_ADDED))
                        }
                        QuickTile(Icons.AutoMirrored.Rounded.TrendingUp, "Most played", Modifier.weight(1f)) {
                            nav.push(Screen.PlaylistDetail(SMART_MOST_PLAYED))
                        }
                    }
                }
            }
        }

        if (inProgress.isNotEmpty()) {
            item { SectionHeader("Continue listening", action = "Libraries") { nav.home(Tab.LIBRARIES) } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(inProgress, key = { it.id }) { b -> ContinueCard(b) }
                }
            }
        }

        if (recent.isNotEmpty()) {
            item { SectionHeader("Recently played", action = "See all") { nav.push(Screen.PlaylistDetail(SMART_RECENT_PLAYED)) } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent, key = { it.key }) { s ->
                        CoverCard(s.title, s.artist, s.key, s.album) { PlayerConnection.playSongs(ctx, recent, recent.indexOf(s)) }
                    }
                }
            }
        }

        if (data.playlists.isNotEmpty()) {
            item { SectionHeader("Your playlists", action = "All") { nav.home(Tab.PLAYLISTS) } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(data.playlists, key = { it.id }) { p ->
                        CoverCard(p.name, "${p.items.size} songs", p.items.firstOrNull(), p.name, icon = Icons.AutoMirrored.Rounded.QueueMusic) {
                            nav.push(Screen.PlaylistDetail(p.id))
                        }
                    }
                }
            }
        }

        if (albums.isNotEmpty()) {
            item { SectionHeader("Albums to revisit", action = "All albums") { nav.musicPage.value = 1; nav.home(Tab.MUSIC) } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(albums, key = { it.id }) { a ->
                        CoverCard(a.title, a.artist, a.songs.first().key, a.title) { nav.push(Screen.AlbumDetail(a.id)) }
                    }
                }
            }
        }

        if (newest.isNotEmpty()) {
            item { SectionHeader("Fresh in your collection", action = "See all") { nav.push(Screen.PlaylistDetail(SMART_RECENT_ADDED)) } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(newest, key = { it.key }) { s ->
                        CoverCard(s.title, s.artist, s.key, s.album) { PlayerConnection.playSongs(ctx, newest, newest.indexOf(s)) }
                    }
                }
            }
        }

        if (lib.loaded && lib.songs.isEmpty()) {
            item {
                EmptyState(Icons.Rounded.LibraryMusic, "No music found yet",
                    "Copy audio files (MP3, M4A, FLAC, OGG, OPUS, WAV…) to your phone, or allow access to audio in the permission prompt.")
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(20.dp).clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer).bouncy { nav.push(Screen.PlaylistDetail(SMART_RECENT_PLAYED)) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text("Listening history", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text("${data.recent.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun QuickTile(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f))
            .bouncy(onClick = onClick).padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun CoverCard(
    title: String, subtitle: String, artUri: String?, seed: String,
    icon: ImageVector = Icons.Rounded.LibraryMusic, width: Int = 140, onClick: () -> Unit,
) {
    val theme = LocalAppTheme.current
    Column(Modifier.width(width.dp).bouncy(onClick = onClick)) {
        ArtworkImage(artUri, Modifier.size(width.dp), seed = seed, shape = RoundedCornerShape(theme.corner.dp), icon = icon)
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ContinueCard(book: Book) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val progress by animateFloatAsState(book.progress, tween(900), label = "bookProgress")
    Row(
        Modifier.width(290.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .bouncy(onLongClick = { nav.push(Screen.BookDetail(book.id)) }) { PlayerConnection.playBook(ctx, book) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(book.tracks.firstOrNull()?.uri, Modifier.size(60.dp), seed = book.name, icon = Icons.AutoMirrored.Rounded.MenuBook)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(book.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface)
            Text("${(book.progress * 100).toInt()}% · ${formatDurationWords(book.remainingMs)} left",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SmoothProgress(progress, Modifier.padding(top = 8.dp).fillMaxWidth().height(5.dp), MaterialTheme.colorScheme.primary)
        }
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, "Continue", tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

