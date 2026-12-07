package com.resonance.player.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import com.resonance.player.data.Prefs
import com.resonance.player.playback.PlaybackExtras
import com.resonance.player.playback.seekBackward
import com.resonance.player.playback.seekForward
import com.resonance.player.ui.theme.ResonanceTheme
import com.resonance.player.util.formatTime
import kotlinx.coroutines.delay

/**
 * Small floating seek bar opened from a widget's play bar: drag the circle, let go to jump.
 * Closes by itself after a few seconds, or when you tap outside it.
 */
class SeekPopupActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val player = PlaybackExtras.player
        if (player == null || player.currentMediaItem == null) {
            finish(); return
        }
        val startFraction = intent.getFloatExtra(EXTRA_FRACTION, -1f)
        setContent {
            val themeId by Prefs.themeId.flow.collectAsState()
            val darkMode by Prefs.darkMode.flow.collectAsState()
            val amoled by Prefs.amoled.flow.collectAsState()
            ResonanceTheme(themeId, darkMode, amoled) {
                SeekPopup(startFraction) { finish() }
            }
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, android.R.anim.fade_out)
    }

    companion object {
        const val EXTRA_FRACTION = "fraction"
    }
}

@Composable
private fun SeekPopup(startFraction: Float, onClose: () -> Unit) {
    val player = PlaybackExtras.player ?: return onClose()
    var pos by remember { mutableLongStateOf(player.currentPosition) }
    var dur by remember { mutableLongStateOf(player.duration.takeIf { it != C.TIME_UNSET } ?: 0L) }
    var playing by remember { mutableStateOf(player.isPlaying) }
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // Jump to the spot you tapped on the widget right away; then drag the circle to fine-tune.
    LaunchedEffect(Unit) {
        if (startFraction in 0f..1f && dur > 0) {
            player.seekTo((startFraction * dur).toLong())
            pos = (startFraction * dur).toLong()
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val p = PlaybackExtras.player ?: break
            if (!dragging) pos = p.currentPosition
            dur = p.duration.takeIf { it != C.TIME_UNSET } ?: dur
            playing = p.isPlaying
            if (!dragging && System.currentTimeMillis() - lastTouch > 4500) { onClose(); break }
            delay(200)
        }
    }
    fun seekTo(f: Float) {
        val p = PlaybackExtras.player ?: return
        if (dur > 0) p.seekTo((f.coerceIn(0f, 1f) * dur).toLong())
        pos = (f * dur).toLong()
    }

    val item = player.currentMediaItem
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            Modifier
                .padding(16.dp)
                .navigationBarsPadding()
                .fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { lastTouch = System.currentTimeMillis() },
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 16.dp,
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text(item?.mediaMetadata?.title?.toString() ?: "", style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item?.mediaMetadata?.artist?.toString() ?: "", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))

                val value = if (dragging) dragFraction else if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
                val thumb by animateFloatAsState(if (dragging) 30f else 24f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "t")
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .pointerInput(dur) {
                            detectTapGestures { o ->
                                lastTouch = System.currentTimeMillis()
                                dragging = false
                                seekTo(o.x / size.width)
                            }
                        }
                        .pointerInput(dur) {
                            detectHorizontalDragGestures(
                                onDragStart = { o ->
                                    lastTouch = System.currentTimeMillis()
                                    dragging = true
                                    dragFraction = (o.x / size.width).coerceIn(0f, 1f)
                                },
                                onDragEnd = { seekTo(dragFraction); dragging = false; lastTouch = System.currentTimeMillis() },
                                onDragCancel = { dragging = false },
                            ) { change, _ ->
                                lastTouch = System.currentTimeMillis()
                                dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                            }
                        },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val w = maxWidth
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.22f)))
                    Box(Modifier.width(w * value).height(8.dp).clip(RoundedCornerShape(50)).background(accent))
                    Box(
                        Modifier.offset(x = w * value - (thumb / 2).dp).size(thumb.dp)
                            .shadow(6.dp, CircleShape).clip(CircleShape).background(accent)
                    )
                }
                Row(Modifier.fillMaxWidth()) {
                    Text(formatTime(if (dragging) (dragFraction * dur).toLong() else pos), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.weight(1f))
                    Text("Drag the circle", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Text(formatTime(dur), style = MaterialTheme.typography.labelMedium)
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        lastTouch = System.currentTimeMillis(); dragging = false
                        PlaybackExtras.player?.let { seekBackward(it) }
                    }) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Replay, "Back", Modifier.size(34.dp))
                            Text("${Prefs.skipBackSec.value}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(accent).clickable {
                            lastTouch = System.currentTimeMillis()
                            PlaybackExtras.player?.let { if (it.isPlaying) it.pause() else it.play() }
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null,
                            tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(30.dp))
                    }
                    IconButton(onClick = {
                        lastTouch = System.currentTimeMillis(); dragging = false
                        PlaybackExtras.player?.let { seekForward(it) }
                    }) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Replay, "Forward", Modifier.size(34.dp).graphicsLayer { scaleX = -1f })
                            Text("${Prefs.skipFwdSec.value}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                }
            }
        }
    }
}
