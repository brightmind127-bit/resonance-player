@file:OptIn(ExperimentalFoundationApi::class)

package com.resonance.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.resonance.player.data.Prefs
import com.resonance.player.ui.LocalNav
import com.resonance.player.ui.theme.LocalAppTheme
import com.resonance.player.util.Artwork
import kotlin.math.abs

/** Deterministic pleasant gradient for items without cover art. */
fun seedGradient(seed: String, base: List<Color>): Brush {
    val h = abs(seed.hashCode())
    val hues = listOf(
        Color(0xFF7C4DFF), Color(0xFFFF4F9A), Color(0xFF00BFA5), Color(0xFFFFB300), Color(0xFF2979FF),
        Color(0xFFFF5722), Color(0xFF8BC34A), Color(0xFFAB47BC), Color(0xFF26C6DA),
    )
    val a = hues[h % hues.size]
    val b = hues[(h / 7) % hues.size]
    return Brush.linearGradient(listOf(a, if (a == b) base.first() else b))
}

@Composable
fun rememberArtwork(uri: String?, sizePx: Int = 384): ImageBitmap? {
    val context = LocalContext.current
    val version by Artwork.version.collectAsState()
    var bmp by remember(uri, sizePx, version) {
        mutableStateOf(uri?.let { Artwork.cached(it, sizePx)?.asImageBitmap() })
    }
    LaunchedEffect(uri, sizePx, version) {
        if (uri != null && bmp == null && !Artwork.isMissing(uri)) {
            bmp = Artwork.load(context, uri, sizePx)?.asImageBitmap()
        }
    }
    return bmp
}

/** Cover art with an animated fade-in and a colourful placeholder. */
@Composable
fun ArtworkImage(
    uri: String?,
    modifier: Modifier = Modifier,
    seed: String = uri ?: "",
    shape: Shape = RoundedCornerShape(12.dp),
    sizePx: Int = 384,
    icon: ImageVector = Icons.Rounded.MusicNote,
) {
    val art = rememberArtwork(uri, sizePx)
    val theme = LocalAppTheme.current
    Box(modifier.clip(shape)) {
        Crossfade(targetState = art, animationSpec = tween(350), label = "art") { a ->
            if (a != null) {
                Image(a, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Box(Modifier.fillMaxSize().background(seedGradient(seed, theme.gradient)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.fillMaxSize(0.42f))
                }
            }
        }
    }
}

/** Click with a springy press animation and optional long press + haptics. */
@Composable
fun Modifier.bouncy(
    onLongClick: (() -> Unit)? = null,
    scaleDown: Float = 0.94f,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) scaleDown else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "press",
    )
    val haptic = LocalHapticFeedback.current
    return this
        .scale(scale)
        .combinedClickable(
            interactionSource = source,
            indication = null,
            onClick = {
                if (Prefs.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            onLongClick = onLongClick?.let { lc ->
                {
                    if (Prefs.haptics.value) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    lc()
                }
            },
        )
}

/** Little animated equaliser bars shown next to the playing song. */
@Composable
fun PlayingBars(playing: Boolean, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, bars: Int = 3, height: Dp = 16.dp) {
    val transition = rememberInfiniteTransition(label = "bars")
    Row(modifier.height(height), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        repeat(bars) { i ->
            val anim by transition.animateFloat(
                initialValue = 0.25f, targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(380 + i * 130, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "bar$i",
            )
            val f = if (playing) anim else 0.3f
            Box(
                Modifier
                    .width(3.dp)
                    .height(height * f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(
                action, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).bouncy(onClick = onAction).padding(8.dp),
            )
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val t = rememberInfiniteTransition(label = "float")
        val y by t.animateFloat(0f, -10f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "y")
        Box(
            Modifier.padding(top = (10 + y).dp.coerceAtLeast(0.dp)).size(88.dp).clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer) }
        Spacer(Modifier.height(18.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) {
            Spacer(Modifier.height(16.dp)); action()
        }
    }
}

@Composable
fun DetailTopBar(title: String, actions: @Composable () -> Unit = {}) {
    val nav = LocalNav.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        Text(
            title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

/** Generic two-line row with artwork used across lists. */
@Composable
fun MediaRow(
    title: String,
    subtitle: String,
    artUri: String?,
    modifier: Modifier = Modifier,
    seed: String = title,
    active: Boolean = false,
    playing: Boolean = false,
    selected: Boolean = false,
    icon: ImageVector = Icons.Rounded.MusicNote,
    artShape: Shape = RoundedCornerShape(10.dp),
    trailing: (@Composable () -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val bg by animateFloatAsState(if (active && !selected) 1f else 0f, tween(300), label = "active")
    val sel by animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "selected")
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f * bg + 0.24f * sel))
            .bouncy(onLongClick = onLongClick ?: onMenu, scaleDown = 0.98f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            ArtworkImage(artUri, Modifier.size(50.dp), seed = seed, shape = artShape, sizePx = 160, icon = icon)
            if (bg > 0.01f) {
                Box(
                    Modifier.size(50.dp).clip(artShape).background(Color.Black.copy(alpha = 0.45f * bg)),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayingBars(playing, color = Color.White.copy(alpha = bg))
                }
            }
            if (sel > 0.01f) {
                Box(
                    Modifier.size(50.dp).clip(artShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.75f * sel)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, "Selected", tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size((28 * sel).dp))
                }
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        trailing?.invoke()
        if (onMenu != null) {
            IconButton(onClick = onMenu) { Icon(Icons.Rounded.MoreVert, "More", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** Simple rounded progress bar (no gaps or end dots). */
@Composable
fun SmoothProgress(progress: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, track: Color = color.copy(alpha = 0.2f)) {
    Box(modifier.clip(RoundedCornerShape(50)).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).clip(RoundedCornerShape(50)).background(color))
    }
}

val ListBottomPadding = PaddingValues(bottom = 24.dp)

/** For lists with a floating + button, so the last row can scroll above it. */
val FabListPadding = PaddingValues(bottom = 96.dp)
