@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)

package com.resonance.player.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import com.resonance.player.data.CoverStore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.Prefs
import com.resonance.player.data.UserStore
import com.resonance.player.playback.MediaIds
import com.resonance.player.playback.PlaybackExtras
import com.resonance.player.playback.PlayerConnection
import com.resonance.player.playback.SleepTimer
import com.resonance.player.ui.LocalNav
import com.resonance.player.ui.Screen
import com.resonance.player.ui.theme.LocalAppTheme
import com.resonance.player.util.formatDurationWords
import com.resonance.player.util.formatSpeed
import com.resonance.player.util.formatTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** Polls the playback position while composed. */
@Composable
fun rememberPosition(intervalMs: Long = 250): Long {
    var pos by remember { mutableLongStateOf(PlayerConnection.position()) }
    LaunchedEffect(intervalMs) {
        while (true) {
            pos = PlayerConnection.position()
            delay(intervalMs)
        }
    }
    return pos
}

/** Ticking "now" for countdowns. */
@Composable
fun rememberNow(intervalMs: Long = 1000): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis(); delay(intervalMs)
        }
    }
    return now
}

/** Dominant colour of the current artwork, animated. */
@Composable
fun rememberArtColor(uri: String?, fallback: Color): Color {
    val art = rememberArtwork(uri, 384)
    var color by remember { mutableStateOf(fallback) }
    LaunchedEffect(art, fallback) {
        color = if (art == null) fallback else withContext(Dispatchers.Default) {
            runCatching {
                val p = Palette.from(art.asAndroidBitmap()).generate()
                val rgb = p.vibrantSwatch?.rgb ?: p.darkVibrantSwatch?.rgb ?: p.dominantSwatch?.rgb
                rgb?.let { Color(it) } ?: fallback
            }.getOrDefault(fallback)
        }
    }
    val animated by animateColorAsState(color, tween(700), label = "artColor")
    return animated
}

fun MediaItem?.titleText() = this?.mediaMetadata?.title?.toString() ?: "Nothing playing"
fun MediaItem?.artistText() = this?.mediaMetadata?.artist?.toString() ?: ""

// ============================================================================ Mini player

@Composable
fun MiniPlayer(modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val state by PlayerConnection.state.collectAsState()
    val ctx = LocalContext.current
    val item = state.current ?: return
    val pos = rememberPosition(500)
    val progress = if (state.durationMs > 0) pos.toFloat() / state.durationMs else 0f
    val theme = LocalAppTheme.current
    val artColor = rememberArtColor(MediaIds.artUri(item), MaterialTheme.colorScheme.primary)
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val swipe by Prefs.swipeMiniPlayer.flow.collectAsState()

    Surface(
        modifier = modifier
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(theme.corner.dp))
            .clip(RoundedCornerShape(theme.corner.dp))
            .pointerInput(swipe) {
                if (!swipe) return@pointerInput
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            val v = offsetX.value
                            if (abs(v) > 160) {
                                if (v < 0) PlayerConnection.next() else PlayerConnection.previous()
                                offsetX.animateTo(if (v < 0) -600f else 600f, tween(120))
                                offsetX.snapTo(if (v < 0) 300f else -300f)
                            }
                            offsetX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                        }
                    },
                ) { _, drag -> scope.launch { offsetX.snapTo(offsetX.value + drag) } }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dy -> if (dy < -12) onOpen() }
            },
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
    ) {
        Box(Modifier.background(Brush.horizontalGradient(listOf(artColor.copy(alpha = 0.28f), Color.Transparent)))) {
            Row(
                Modifier.fillMaxWidth().bouncy(scaleDown = 0.98f, onClick = onOpen).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.offset { IntOffset(offsetX.value.roundToInt(), 0) }.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val rot = vinylRotation(state.isPlaying && theme.vinyl)
                        ArtworkImage(
                            MediaIds.artUri(item), Modifier.size(48.dp).rotate(rot), seed = item.mediaMetadata.albumTitle?.toString() ?: "",
                            shape = if (theme.vinyl) CircleShape else RoundedCornerShape(10.dp), sizePx = 160,
                        )
                        AnimatedContent(
                            targetState = item.mediaId,
                            transitionSpec = {
                                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                            },
                            label = "miniTitle", modifier = Modifier.padding(horizontal = 12.dp).weight(1f),
                        ) { _ ->
                            Column {
                                Text(item.titleText(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text(item.artistText(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                PlayPauseButton(state.isPlaying, size = 44, onClick = { PlayerConnection.togglePlay(ctx) })
                IconButton(onClick = { PlayerConnection.next() }) { Icon(Icons.Rounded.SkipNext, "Next") }
                IconButton(onClick = { PlayerConnection.stopAndClose() }, Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Close, "Stop and close", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SmoothProgress(progress, Modifier.fillMaxWidth().height(3.dp).align(Alignment.BottomCenter), artColor, Color.Transparent)
        }
    }
}

@Composable
fun vinylRotation(spinning: Boolean): Float {
    val rot = remember { Animatable(0f) }
    LaunchedEffect(spinning) {
        if (spinning) {
            while (true) {
                rot.animateTo(rot.value + 360f, tween(8000, easing = LinearEasing))
            }
        }
    }
    return rot.value % 360f
}

@Composable
fun PlayPauseButton(playing: Boolean, size: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) {
    val corner by animateFloatAsState(if (playing) 0.32f else 0.5f, spring(stiffness = Spring.StiffnessLow), label = "morph")
    Box(
        modifier
            .size(size.dp)
            .clip(RoundedCornerShape(percent = (corner * 100).toInt()))
            .background(color)
            .bouncy(scaleDown = 0.86f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(playing, transitionSpec = {
            (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn()) togetherWith (scaleOut() + fadeOut())
        }, label = "pp") { p ->
            Icon(
                if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (p) "Pause" else "Play",
                tint = MaterialTheme.colorScheme.onColorFor(color),
                modifier = Modifier.size((size * 0.55f).dp),
            )
        }
    }
}

@Composable
private fun androidx.compose.material3.ColorScheme.onColorFor(c: Color): Color =
    if (c == primary) onPrimary else if ((c.red * 0.3f + c.green * 0.59f + c.blue * 0.11f) > 0.6f) Color.Black else Color.White

// ============================================================================ Full player

@Composable
fun NowPlayingScreen(onClose: () -> Unit) {
    val state by PlayerConnection.state.collectAsState()
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val ui = LocalUi.current
    val theme = LocalAppTheme.current
    val item = state.current
    val data by UserStore.data.collectAsState()
    val library by MusicRepository.library.collectAsState()
    val artTint by Prefs.artTint.flow.collectAsState()
    val vinylPref by Prefs.vinylArt.flow.collectAsState()
    val showViz by Prefs.showVisualizer.flow.collectAsState()
    val doubleTap by Prefs.doubleTapSeek.flow.collectAsState()
    val skipBack by Prefs.skipBackSec.flow.collectAsState()
    val skipFwd by Prefs.skipFwdSec.flow.collectAsState()
    val sleepEnd by SleepTimer.endAt.collectAsState()
    val sleepEot by SleepTimer.endOfTrack.collectAsState()
    val abLoop by PlaybackExtras.abLoop.collectAsState()
    val source by PlaybackExtras.queueSource.collectAsState()
    val vinyl = theme.vinyl || vinylPref

    val artUri = MediaIds.artUri(item)
    val artColor = rememberArtColor(artUri, MaterialTheme.colorScheme.primary)
    val accent = if (artTint) artColor else MaterialTheme.colorScheme.primary
    val bookRef = MediaIds.parseBook(item?.mediaId)
    val book = bookRef?.let { ref -> data.libraries.firstNotNullOfOrNull { l -> l.books.firstOrNull { it.id == ref.first } } }
    val song = MediaIds.songKey(item)?.let { library.byKey[it] }

    var sheet by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    val dragY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = dragY.value
                val s = 1f - (dragY.value / 4000f).coerceIn(0f, 0.08f)
                scaleX = s; scaleY = s
            }
            .clip(RoundedCornerShape(if (dragY.value > 1f) 28.dp else 0.dp))
            .background(MaterialTheme.colorScheme.background)
            .background(
                Brush.verticalGradient(
                    listOf(accent.copy(alpha = if (theme.isDark == false) 0.35f else 0.55f), MaterialTheme.colorScheme.background),
                )
            )
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ---- top bar (drag down here to close)
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp).pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (dragY.value > 220f) {
                                    onClose(); dragY.snapTo(0f)
                                } else dragY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                            }
                        },
                    ) { _, dy -> scope.launch { dragY.snapTo((dragY.value + dy).coerceAtLeast(0f)) } }
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Close", Modifier.size(32.dp)) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when {
                            book != null -> "FROM YOUR LIBRARY"
                            source?.startsWith("playlist:") == true -> "PLAYING PLAYLIST"
                            else -> "NOW PLAYING"
                        },
                        style = MaterialTheme.typography.labelSmall, letterSpacing = 2.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val srcName = when {
                        book != null -> UserStore.libraryOfBook(book.id)?.name ?: ""
                        source?.startsWith("playlist:") == true ->
                            data.playlists.firstOrNull { "playlist:${it.id}" == source }?.name ?: ""
                        else -> item?.mediaMetadata?.albumTitle?.toString() ?: ""
                    }
                    Text(srcName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        if (song != null) {
                            DropdownMenuItem({ Text("Add to playlist") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                                onClick = { ui.addToPlaylist = listOf(song); menu = false })
                            DropdownMenuItem({ Text("Add to a library") }, leadingIcon = { Icon(Icons.Rounded.LibraryAdd, null) },
                                onClick = { ui.addToLibrary = listOf(song); menu = false })
                            DropdownMenuItem({ Text("Go to album") }, leadingIcon = { Icon(Icons.Rounded.Album, null) },
                                onClick = { menu = false; onClose(); nav.push(Screen.AlbumDetail(song.albumId)) })
                            DropdownMenuItem({ Text("Song info") }, leadingIcon = { Icon(Icons.Rounded.Info, null) },
                                onClick = { ui.info = song; menu = false })
                        }
                        if (book != null) {
                            DropdownMenuItem({ Text("Open in library") }, leadingIcon = { Icon(Icons.Rounded.Album, null) },
                                onClick = { menu = false; onClose(); nav.push(Screen.BookDetail(book.id)) })
                        }
                        val coverUris = book?.tracks?.map { it.uri } ?: listOfNotNull(artUri)
                        DropdownMenuItem(
                            { Text(if (book != null) "Change cover photo (whole item)" else "Change cover photo") },
                            leadingIcon = { Icon(Icons.Rounded.Image, null) },
                            onClick = { menu = false; ui.pickCover(coverUris, book?.name ?: item.titleText()) },
                        )
                        if (CoverStore.hasCover(artUri)) {
                            DropdownMenuItem({ Text("Remove custom cover") }, leadingIcon = { Icon(Icons.Rounded.HideImage, null) },
                                onClick = { menu = false; CoverStore.remove(ctx, coverUris) })
                        }
                        DropdownMenuItem({ Text("Equalizer") }, leadingIcon = { Icon(Icons.Rounded.Equalizer, null) },
                            onClick = { menu = false; onClose(); nav.push(Screen.Equalizer) })
                        DropdownMenuItem({ Text("Stop & close player") }, leadingIcon = { Icon(Icons.Rounded.Close, null) },
                            onClick = { menu = false; onClose(); PlayerConnection.stopAndClose() })
                    }
                }
            }

            // ---- artwork
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val side = minOf(maxWidth, maxHeight) * 0.92f
                val scale by animateFloatAsState(
                    if (state.isPlaying) 1f else 0.86f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), label = "artScale",
                )
                var seekBubble by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
                var bubbleKey by remember { mutableIntStateOf(0) }
                val swipeX = remember { Animatable(0f) }
                val rot = vinylRotation(state.isPlaying && vinyl)
                Box(
                    Modifier
                        .size(side)
                        .scale(scale)
                        .offset { IntOffset(swipeX.value.roundToInt(), 0) }
                        .graphicsLayer { rotationZ = swipeX.value / 40f }
                        .pointerInput(doubleTap) {
                            detectTapGestures(
                                onDoubleTap = { o ->
                                    if (!doubleTap) return@detectTapGestures
                                    val fwd = o.x > size.width / 2
                                    if (fwd) PlayerConnection.skipForward() else PlayerConnection.skipBack()
                                    seekBubble = fwd to (if (fwd) skipFwd else skipBack)
                                    bubbleKey++
                                },
                                onTap = { PlayerConnection.togglePlay(ctx) },
                            )
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(onDragEnd = {
                                scope.launch {
                                    val v = swipeX.value
                                    if (abs(v) > 200) {
                                        if (v < 0) PlayerConnection.next() else PlayerConnection.previous()
                                        swipeX.animateTo(if (v < 0) -1200f else 1200f, tween(150))
                                        swipeX.snapTo(if (v < 0) 600f else -600f)
                                    }
                                    swipeX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioLowBouncy))
                                }
                            }) { _, d -> scope.launch { swipeX.snapTo(swipeX.value + d) } }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (vinyl) {
                        VinylRecord(artUri, item?.mediaMetadata?.albumTitle?.toString() ?: "", rot, Modifier.fillMaxSize())
                    } else {
                        ArtworkImage(
                            artUri, Modifier.fillMaxSize().shadow(28.dp, RoundedCornerShape((theme.corner + 8).dp), ambientColor = accent, spotColor = accent),
                            seed = item?.mediaMetadata?.albumTitle?.toString() ?: "", shape = RoundedCornerShape((theme.corner + 8).dp), sizePx = 900,
                        )
                    }
                    // Double-tap feedback bubble
                    seekBubble?.let { (fwd, secs) ->
                        val k = bubbleKey
                        val alpha = remember(k) { Animatable(1f) }
                        LaunchedEffect(k) { alpha.animateTo(0f, tween(700, delayMillis = 250)) }
                        Box(Modifier.fillMaxSize(), contentAlignment = if (fwd) Alignment.CenterEnd else Alignment.CenterStart) {
                            Box(
                                Modifier.padding(18.dp).graphicsLayer { this.alpha = alpha.value }
                                    .clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).padding(18.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (fwd) Icons.Rounded.FastForward else Icons.Rounded.FastRewind, null, tint = Color.White)
                                    Text("${if (fwd) "+" else "−"}${secs}s", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // ---- title row
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(item?.mediaId, transitionSpec = {
                    (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
                }, label = "title", modifier = Modifier.weight(1f)) { _ ->
                    Column {
                        Text(item.titleText(), style = MaterialTheme.typography.headlineSmall, maxLines = 1,
                            modifier = Modifier.basicMarquee())
                        Text(
                            if (book != null && book.tracks.size > 1) "${item.artistText()} · ${bookRef.second + 1} of ${book.tracks.size}"
                            else item.artistText(),
                            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (song != null) {
                    val fav = song.key in data.favorites
                    val favScale by animateFloatAsState(if (fav) 1.15f else 1f, spring(dampingRatio = 0.3f), label = "fav")
                    IconButton(onClick = { UserStore.toggleFavorite(song.key) }) {
                        Icon(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favourite",
                            tint = if (fav) accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.scale(favScale))
                    }
                }
                if (book != null) {
                    IconButton(onClick = {
                        val p = PlayerConnection.position()
                        UserStore.addBookmark(book.id, bookRef.second, p, "${item.artistText()} · ${formatTime(p)}")
                        ui.toast("Bookmark added at ${formatTime(p)}")
                    }) { Icon(Icons.Rounded.BookmarkAdd, "Bookmark") }
                }
            }

            if (showViz) FakeVisualizer(state.isPlaying, accent, Modifier.fillMaxWidth().height(26.dp).padding(top = 6.dp))

            // ---- seek bar
            SeekBar(state.durationMs, accent, abLoop?.takeIf { it.mediaId == item?.mediaId })
            if (book != null) {
                Text(
                    "${(book.progress * 100).toInt()}% of book · ${formatDurationWords(book.remainingMs)} left",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // ---- main controls
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                ToggleIcon(Icons.Rounded.Shuffle, "Shuffle", state.shuffle, accent) { PlayerConnection.toggleShuffle() }
                IconButton(onClick = { PlayerConnection.previous() }, Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", Modifier.size(40.dp))
                }
                PlayPauseButton(state.isPlaying, 76, color = accent) { PlayerConnection.togglePlay(ctx) }
                IconButton(onClick = { PlayerConnection.next() }, Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", Modifier.size(40.dp))
                }
                ToggleIcon(
                    if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    "Repeat", state.repeatMode != Player.REPEAT_MODE_OFF, accent,
                ) { PlayerConnection.cycleRepeat() }
            }

            // ---- secondary controls
            Row(
                Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                SkipButton(false, skipBack) { PlayerConnection.skipBack() }
                Pill(Icons.Rounded.Speed, formatSpeed(state.speed), state.speed != 1f, accent) { sheet = "speed" }
                val now = rememberNow()
                val sleepLabel = when {
                    sleepEot -> "End"
                    sleepEnd != null -> formatTime((sleepEnd!! - now).coerceAtLeast(0))
                    else -> "Sleep"
                }
                Pill(Icons.Rounded.Bedtime, sleepLabel, sleepEnd != null || sleepEot, accent) { sheet = "sleep" }
                SkipButton(true, skipFwd) { PlayerConnection.skipForward() }
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
            ) {
                val abLabel = when {
                    abLoop?.mediaId != item?.mediaId || abLoop == null -> "A-B"
                    abLoop?.endMs == null -> "A-…"
                    else -> "A-B ✓"
                }
                TextButton(onClick = {
                    PlayerConnection.abPress()
                    val l = PlaybackExtras.abLoop.value
                    ui.toast(when {
                        l == null -> "A-B repeat off"
                        l.endMs == null -> "Point A set — tap again at point B"
                        else -> "Looping ${formatTime(l.startMs)} – ${formatTime(l.endMs)}"
                    })
                }) {
                    Icon(Icons.Rounded.SyncAlt, null, tint = if (abLabel != "A-B") accent else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp)); Text(abLabel, color = MaterialTheme.colorScheme.onSurface)
                }
                TextButton(onClick = { sheet = "queue" }) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, null)
                    Spacer(Modifier.width(6.dp)); Text("Queue · ${state.queue.size}", color = MaterialTheme.colorScheme.onSurface)
                }
                TextButton(onClick = { onClose(); nav.push(Screen.Equalizer) }) {
                    Icon(Icons.Rounded.Equalizer, null)
                    Spacer(Modifier.width(6.dp)); Text("EQ", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }

    when (sheet) {
        "speed" -> SpeedSheet(isBook = book != null) { sheet = null }
        "sleep" -> SleepSheet { sheet = null }
        "queue" -> QueueSheet { sheet = null }
    }

    state.error?.let { err ->
        LaunchedEffect(err) {
            ui.toast("Couldn't play: $err")
            PlayerConnection.clearError()
        }
    }
}

@Composable
private fun SeekBar(durationMs: Long, accent: Color, loop: PlaybackExtras.AbLoop?) {
    val pos = rememberPosition(200)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val dur = durationMs.coerceAtLeast(1)
    val value = if (dragging) dragValue else (pos.toFloat() / dur).coerceIn(0f, 1f)
    val thumb by animateFloatAsState(if (dragging) 22f else 14f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "thumb")
    val trackH by animateFloatAsState(if (dragging) 8f else 5f, label = "track")
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(32.dp)
                .pointerInput(dur) {
                    detectTapGestures { o ->
                        PlayerConnection.seekTo(((o.x / size.width).coerceIn(0f, 1f) * dur).toLong())
                    }
                }
                .pointerInput(dur) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> dragging = true; dragValue = (o.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = { PlayerConnection.seekTo((dragValue * dur).toLong()); dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, _ -> dragValue = (change.position.x / size.width).coerceIn(0f, 1f) }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            val w = maxWidth
            // track
            Box(Modifier.fillMaxWidth().height(trackH.dp).clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.22f)))
            // A-B loop region
            if (loop != null) {
                val start = (loop.startMs.toFloat() / dur).coerceIn(0f, 1f)
                val end = ((loop.endMs ?: pos).toFloat() / dur).coerceIn(start, 1f)
                Box(
                    Modifier.offset(x = w * start).width(w * (end - start)).height(16.dp)
                        .clip(RoundedCornerShape(8.dp)).background(accent.copy(alpha = 0.28f))
                )
            }
            // progress
            Box(Modifier.width(w * value).height(trackH.dp).clip(RoundedCornerShape(50)).background(accent))
            // thumb
            Box(
                Modifier.offset(x = (w * value) - (thumb / 2).dp).size(thumb.dp)
                    .shadow(4.dp, CircleShape).clip(CircleShape).background(accent)
            )
        }
        Row(Modifier.fillMaxWidth()) {
            Text(formatTime(if (dragging) (dragValue * dur).toLong() else pos), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text("-" + formatTime(dur - (if (dragging) (dragValue * dur).toLong() else pos)), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ToggleIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, on: Boolean, accent: Color, onClick: () -> Unit) {
    val tint by animateColorAsState(if (on) accent else MaterialTheme.colorScheme.onSurfaceVariant, label = "tog")
    Box(contentAlignment = Alignment.BottomCenter) {
        IconButton(onClick = onClick) { Icon(icon, desc, tint = tint) }
        AnimatedVisibility(on, enter = scaleIn(), exit = scaleOut()) {
            Box(Modifier.padding(bottom = 2.dp).size(4.dp).clip(CircleShape).background(accent))
        }
    }
}

@Composable
private fun SkipButton(forward: Boolean, secs: Int, onClick: () -> Unit) {
    val rot = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(
        Modifier.size(56.dp).clip(CircleShape).bouncy {
            onClick()
            scope.launch {
                rot.snapTo(0f); rot.animateTo(if (forward) 30f else -30f, tween(120)); rot.animateTo(0f, spring(dampingRatio = 0.35f))
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        // Rounded arrow with the number of seconds inside.
        Icon(
            Icons.Rounded.Replay, if (forward) "Forward $secs seconds" else "Back $secs seconds",
            Modifier.size(40.dp).rotate(rot.value).graphicsLayer { scaleX = if (forward) -1f else 1f },
        )
        Text("$secs", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
            fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Pill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, accent: Color, onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) accent.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerHigh, label = "pill")
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg).bouncy(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = if (on) accent else MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun FakeVisualizer(playing: Boolean, color: Color, modifier: Modifier = Modifier, bars: Int = 32) {
    val t = rememberInfiniteTransition(label = "viz")
    val phase by t.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "phase")
    val amp by animateFloatAsState(if (playing) 1f else 0.08f, tween(600), label = "amp")
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(bars) { i ->
            val v = (0.25f + 0.75f * abs(sin(phase * (1 + (i % 5) * 0.21f) + i * 0.7f))) * amp
            Box(
                Modifier.weight(1f).fillMaxHeight(v.coerceIn(0.08f, 1f)).clip(RoundedCornerShape(2.dp))
                    .background(color.copy(alpha = 0.35f + 0.5f * v))
            )
        }
    }
}

@Composable
private fun VinylRecord(artUri: String?, seed: String, rotation: Float, modifier: Modifier) {
    Box(modifier.shadow(24.dp, CircleShape).clip(CircleShape).background(Color(0xFF0B0B0B)), contentAlignment = Alignment.Center) {
        // grooves
        repeat(6) { i ->
            Box(Modifier.fillMaxSize(0.95f - i * 0.09f).border(1.dp, Color.White.copy(alpha = 0.06f), CircleShape))
        }
        ArtworkImage(artUri, Modifier.fillMaxSize(0.42f).rotate(rotation), seed = seed, shape = CircleShape, sizePx = 600)
        Box(Modifier.size(14.dp).clip(CircleShape).background(MaterialTheme.colorScheme.background))
        // light reflection
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.White.copy(alpha = 0.05f)))
            )
        )
    }
}

// ============================================================================ Sheets

@Composable
fun SpeedSheet(isBook: Boolean, onDismiss: () -> Unit) {
    val state by PlayerConnection.state.collectAsState()
    val keepPitch by Prefs.keepPitch.flow.collectAsState()
    val pitch by Prefs.pitch.flow.collectAsState()
    var speed by remember { mutableFloatStateOf(state.speed) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).navigationBarsPadding()) {
            Text("Playback speed", style = MaterialTheme.typography.titleLarge)
            Text(
                if (isBook) "Saved for this library item only" else "Used for all music (library items keep their own speed)",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(formatSpeed(speed), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { speed = ((speed - 0.05f) * 100).roundToInt() / 100f; PlayerConnection.setSpeed(speed.coerceAtLeast(0.25f)) }) { Text("−") }
                Slider(
                    value = speed, onValueChange = { speed = (it * 20).roundToInt() / 20f },
                    onValueChangeFinished = { PlayerConnection.setSpeed(speed) },
                    valueRange = 0.25f..3f, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { speed = ((speed + 0.05f) * 100).roundToInt() / 100f; PlayerConnection.setSpeed(speed.coerceAtMost(3f)) }) { Text("+") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f).forEach { s ->
                    FilterChip(selected = abs(speed - s) < 0.01f, onClick = { speed = s; PlayerConnection.setSpeed(s) },
                        label = { Text(formatSpeed(s)) })
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Keep natural pitch", style = MaterialTheme.typography.bodyLarge)
                    Text("Voices don't sound like chipmunks when sped up", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(keepPitch, { Prefs.keepPitch.set(it) })
            }
            AnimatedVisibility(!keepPitch) {
                Column {
                    Text("Pitch ${formatSpeed(pitch).removeSuffix("x")}", style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 10.dp))
                    Slider(pitch, { Prefs.pitch.set((it * 20).roundToInt() / 20f) }, valueRange = 0.5f..2f)
                }
            }
        }
    }
}

@Composable
fun SleepSheet(onDismiss: () -> Unit) {
    val end by SleepTimer.endAt.collectAsState()
    val eot by SleepTimer.endOfTrack.collectAsState()
    val fade by Prefs.sleepFadeOut.flow.collectAsState()
    var custom by remember { mutableFloatStateOf(25f) }
    val now = rememberNow()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).navigationBarsPadding()) {
            Text("Sleep timer", style = MaterialTheme.typography.titleLarge)
            AnimatedVisibility(end != null || eot) {
                Column(Modifier.padding(vertical = 12.dp)) {
                    Text(
                        if (eot) "Stops at the end of this track" else "Stops in ${formatTime(((end ?: now) - now).coerceAtLeast(0))}",
                        style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        if (!eot) {
                            AssistChip(onClick = { SleepTimer.extend(5) }, label = { Text("+5 min") })
                            AssistChip(onClick = { SleepTimer.extend(15) }, label = { Text("+15 min") })
                        }
                        AssistChip(onClick = { SleepTimer.cancel() }, label = { Text("Turn off") },
                            leadingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(16.dp)) })
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                listOf(5, 10, 15, 20, 30, 45, 60, 90, 120).forEach { m ->
                    FilterChip(false, onClick = { SleepTimer.start(m); onDismiss() }, label = { Text(if (m < 60) "$m min" else "${m / 60}h${if (m % 60 > 0) " ${m % 60}m" else ""}") })
                }
                FilterChip(eot, onClick = { SleepTimer.startEndOfTrack(); onDismiss() }, label = { Text("End of track") })
            }
            Text("Custom: ${custom.roundToInt()} min", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(custom, { custom = it }, valueRange = 1f..180f, modifier = Modifier.weight(1f))
                TextButton(onClick = { SleepTimer.start(custom.roundToInt()); onDismiss() }) { Text("Start") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Text("Fade out gently over the last 30 seconds", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Switch(fade, { Prefs.sleepFadeOut.set(it) })
            }
        }
    }
}

@Composable
fun QueueSheet(onDismiss: () -> Unit) {
    val state by PlayerConnection.state.collectAsState()
    val listState = rememberLazyListState()
    val order = state.playOrder.ifEmpty { state.queue.indices.toList() }
    val currentPos = order.indexOf(state.currentIndex).coerceAtLeast(0)
    LaunchedEffect(Unit) { if (currentPos > 0) listState.scrollToItem((currentPos - 1).coerceAtLeast(0)) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxHeight(0.85f)) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Up next", style = MaterialTheme.typography.titleLarge)
                    Text("${state.queue.size} items" + if (state.shuffle) " · shuffled" else "",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { PlayerConnection.toggleShuffle() }) { Text(if (state.shuffle) "Unshuffle" else "Shuffle") }
                TextButton(onClick = { PlayerConnection.clearQueue(); onDismiss() }) { Text("Clear") }
            }
            // Stable keys (mediaId + occurrence) so an item keeps its identity while being dragged.
            val keys = remember(state.queue) {
                val seen = HashMap<String, Int>()
                state.queue.map { m -> val n = (seen[m.mediaId] ?: 0) + 1; seen[m.mediaId] = n; "${m.mediaId}#$n" }
            }
            val reorder = rememberReorderState(listState)
            reorder.onMove = { from, to ->
                val a = keys.indexOf(from); val b = keys.indexOf(to)
                if (a >= 0 && b >= 0) PlayerConnection.move(a, b)
            }
            if (!state.shuffle) {
                Text("Drag ≡ to change the order", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp, bottom = 4.dp))
            }
            LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                itemsIndexed(order, key = { _, idx -> keys.getOrElse(idx) { "x$idx" } }) { pos, idx ->
                    val item = state.queue.getOrNull(idx) ?: return@itemsIndexed
                    val isCurrent = idx == state.currentIndex
                    val key = keys.getOrElse(idx) { "x$idx" }
                    val itemMod = if (reorder.draggingKey == key) Modifier.dragged(reorder) else Modifier.animateItem()
                    Row(itemMod.graphicsLayer { alpha = if (pos < currentPos && reorder.draggingKey != key) 0.5f else 1f },
                        verticalAlignment = Alignment.CenterVertically) {
                        if (!state.shuffle) DragHandle(reorder, key, Modifier.padding(start = 6.dp))
                        Box(Modifier.weight(1f)) {
                            MediaRow(
                                title = item.titleText(), subtitle = item.artistText(), artUri = MediaIds.artUri(item),
                                seed = item.mediaMetadata.albumTitle?.toString() ?: "",
                                active = isCurrent, playing = isCurrent && state.isPlaying,
                                trailing = {
                                    if (!isCurrent) IconButton(onClick = { PlayerConnection.removeAt(idx) }) {
                                        Icon(Icons.Rounded.Close, "Remove", Modifier.size(18.dp))
                                    }
                                },
                            ) { PlayerConnection.jumpTo(idx) }
                        }
                    }
                }
            }
        }
    }
}
