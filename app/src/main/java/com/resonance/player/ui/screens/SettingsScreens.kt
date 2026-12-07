@file:OptIn(ExperimentalLayoutApi::class)

package com.resonance.player.ui.screens

import android.content.Intent
import android.media.audiofx.AudioEffect
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.Pref
import com.resonance.player.data.Prefs
import com.resonance.player.playback.AudioEffects
import com.resonance.player.playback.PlaybackExtras
import com.resonance.player.ui.LocalNav
import com.resonance.player.ui.Screen
import com.resonance.player.ui.components.DetailTopBar
import com.resonance.player.ui.components.ListBottomPadding
import com.resonance.player.ui.components.LocalUi
import com.resonance.player.ui.components.SectionHeader
import com.resonance.player.ui.components.bouncy
import com.resonance.player.ui.theme.AppTheme
import com.resonance.player.ui.theme.LocalAppTheme
import com.resonance.player.ui.theme.Themes
import kotlin.math.roundToInt

@Composable
private fun SwitchRow(title: String, body: String?, pref: Pref<Boolean>) {
    val v by pref.flow.collectAsState()
    Row(
        Modifier.fillMaxWidth().bouncy(scaleDown = 0.99f) { pref.set(!v) }.padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (body != null) Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(v, { pref.set(it) })
    }
}

@Composable
private fun ChoiceRow(title: String, options: List<Pair<Int, String>>, pref: Pref<Int>, body: String? = null) {
    val v by pref.flow.collectAsState()
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (body != null) Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            options.forEach { (value, label) -> FilterChip(v == value, { pref.set(value) }, label = { Text(label) }) }
        }
    }
}

@Composable
private fun LinkRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().bouncy(scaleDown = 0.99f, onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SettingsScreen(showBack: Boolean = true) {
    val nav = LocalNav.current
    val ui = LocalUi.current
    val darkMode by Prefs.darkMode.flow.collectAsState()
    val themeId by Prefs.themeId.flow.collectAsState()
    val excluded by Prefs.excludedFolders.flow.collectAsState()
    val minDur by Prefs.minDurationSec.flow.collectAsState()
    val secs = listOf(5, 10, 15, 30, 45, 60).map { it to "${it}s" }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = ListBottomPadding) {
        item {
            if (showBack) DetailTopBar("Settings")
            else Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 20.dp, top = 16.dp))
        }

        item { SectionHeader("Theme", action = "See all") { nav.push(Screen.ThemePicker) } }
        item {
            Text("Tap a design to apply it instantly", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
        }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(Themes.all, key = { it.id }) { t ->
                    Box(Modifier.width(150.dp)) { ThemeCard(t, t.id == themeId) { Prefs.themeId.set(t.id) } }
                }
            }
        }

        item { SectionHeader("Appearance") }
        item { LinkRow(Icons.Rounded.Palette, "All themes", Themes.byId(themeId).name + " · browse every design in a grid") { nav.push(Screen.ThemePicker) } }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Light / dark", style = MaterialTheme.typography.bodyLarge)
                Text("Used by Classic and Material You. Creative themes have their own mood.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (k, l) ->
                        FilterChip(darkMode == k, { Prefs.darkMode.set(k) }, label = { Text(l) })
                    }
                }
            }
        }
        item { SwitchRow("Pure black (AMOLED)", "Saves battery on OLED screens with dark themes", Prefs.amoled) }
        item { SwitchRow("Tint player with album colours", "The Now Playing screen picks up colours from the cover art", Prefs.artTint) }
        item { SwitchRow("Spinning vinyl artwork", "Show a turning record instead of a square cover", Prefs.vinylArt) }
        item { SwitchRow("Animated visualizer bars", null, Prefs.showVisualizer) }

        item { SectionHeader("Playback") }
        item { ChoiceRow("Skip back", secs, Prefs.skipBackSec, "Used by the ⏪ buttons, notification and widgets") }
        item { ChoiceRow("Skip forward", secs, Prefs.skipFwdSec) }
        item {
            val nb by Prefs.notifButtons.flow.collectAsState()
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text("Notification & lock-screen buttons", style = MaterialTheme.typography.bodyLarge)
                Text("The two extra buttons next to previous / play / next", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    FilterChip(nb == "back_close", { Prefs.notifButtons.set("back_close") }, label = { Text("Skip back + Close ✕") })
                    FilterChip(nb == "back_forward", { Prefs.notifButtons.set("back_forward") }, label = { Text("Skip back + forward") })
                }
            }
        }
        item {
            ChoiceRow("Library auto-rewind", listOf(0 to "Off", 2 to "2s", 3 to "3s", 5 to "5s", 10 to "10s", 15 to "15s"),
                Prefs.bookAutoRewindSec, "When you resume a library item after a pause, jump back a little so you don't lose the thread")
        }
        item { SwitchRow("Skip silence", "Cut out silent parts automatically (great for podcasts & lectures)", Prefs.skipSilence) }
        item { SwitchRow("Restore queue on start", "Pick up exactly where you left off after closing the app or rebooting", Prefs.resumeOnStart) }
        item { SwitchRow("Sleep timer fade-out", "Lower the volume gently before stopping", Prefs.sleepFadeOut) }
        item { LinkRow(Icons.Rounded.Equalizer, "Equalizer & sound", "Bands, presets, bass boost and loudness") { nav.push(Screen.Equalizer) } }

        item { SectionHeader("Gestures") }
        item { SwitchRow("Swipe the mini player", "Swipe left/right to change track, up to open", Prefs.swipeMiniPlayer) }
        item { SwitchRow("Double-tap cover to seek", "Left side goes back, right side goes forward", Prefs.doubleTapSeek) }
        item { SwitchRow("Haptic feedback", null, Prefs.haptics) }

        item { SectionHeader("Library") }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Ignore files shorter than ${minDur}s", style = MaterialTheme.typography.bodyLarge)
                Text("Hides ringtones, notification sounds and voice clips", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                var v by remember { mutableFloatStateOf(minDur.toFloat()) }
                Slider(v, { v = it }, valueRange = 0f..120f, steps = 23,
                    onValueChangeFinished = { Prefs.minDurationSec.set(v.roundToInt()); MusicRepository.refresh() })
            }
        }
        if (excluded.isNotEmpty()) {
            item { Text("Hidden folders", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 20.dp, top = 8.dp)) }
            items(excluded.toList(), key = { it }) { f ->
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(f, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { Prefs.excludedFolders.set(excluded - f); MusicRepository.refresh() }) {
                        Icon(Icons.Rounded.Close, "Show again")
                    }
                }
            }
        }
        item {
            LinkRow(Icons.Rounded.Refresh, "Rescan music", "Look for new or removed files now") {
                MusicRepository.refresh(); ui.toast("Scanning…")
            }
        }

        item { SectionHeader("Updates") }
        item { com.resonance.player.ui.components.UpdatesSettingsSection() }

        item { SectionHeader("About") }
        item {
            LinkRow(Icons.Rounded.Info, "Ripple", "Plays MP3, AAC/M4A/M4B, FLAC, OGG/Vorbis, Opus, WAV, AMR, MIDI*, WebM/MKA and more. (*depends on your phone)") {}
        }
        item {
            LinkRow(Icons.AutoMirrored.Rounded.MenuBook, "Home-screen widgets",
                "Long-press your home screen › Widgets › Ripple. Add as many as you like; each has its own style, size and source.") {}
        }
    }
}

// ============================================================================ Themes

@Composable
fun ThemePickerScreen() {
    val current by Prefs.themeId.flow.collectAsState()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(160.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 160.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { DetailTopBar("Themes") }
        items(Themes.all, key = { it.id }) { t -> ThemeCard(t, t.id == current) { Prefs.themeId.set(t.id) } }
    }
}

@Composable
private fun ThemeCard(t: AppTheme, selected: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (selected) 1f else 0.96f, label = "themeScale")
    val ctx = LocalContext.current
    val dynamicUnsupported = t.id == "dynamic" && Build.VERSION.SDK_INT < 31
    val bg = if (t.isDark == false) t.background else if (t.isDark == true) t.background else MaterialTheme.colorScheme.background
    Column(
        Modifier.scale(scale).clip(RoundedCornerShape(22.dp))
            .border(if (selected) 3.dp else 1.dp, if (selected) t.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            .background(bg)
            .bouncy(onClick = { if (!dynamicUnsupported) onClick() })
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.4f).background(Brush.linearGradient(t.gradient + bg))) {
            // mini mock of the player
            Column(Modifier.padding(12.dp)) {
                Box(Modifier.size(46.dp).clip(if (t.vinyl) CircleShape else RoundedCornerShape(t.corner.dp / 2)).background(
                    Brush.linearGradient(listOf(t.primary, t.secondary))))
                Spacer(Modifier.height(8.dp))
                Box(Modifier.width(80.dp).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.8f)))
                Spacer(Modifier.height(4.dp))
                Box(Modifier.width(50.dp).height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.5f)))
            }
            Box(Modifier.align(Alignment.BottomEnd).padding(10.dp).size(30.dp).clip(CircleShape).background(t.primary))
            if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = t.primary,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).background(Color.White, CircleShape))
        }
        Column(Modifier.padding(12.dp)) {
            Text(t.name, style = MaterialTheme.typography.titleSmall,
                color = if (t.isDark == null) MaterialTheme.colorScheme.onSurface else if (t.isDark) Color.White else Color(0xFF1C1B1F))
            Text(if (dynamicUnsupported) "Needs Android 12+" else t.tagline, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                color = (if (t.isDark == null) MaterialTheme.colorScheme.onSurfaceVariant else if (t.isDark) Color.White else Color(0xFF1C1B1F)).copy(alpha = 0.7f))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(t.primary, t.secondary, t.tertiary).forEach { Box(Modifier.size(14.dp).clip(CircleShape).background(it)) }
            }
        }
    }
}

// ============================================================================ Equalizer

@Composable
fun EqualizerScreen() {
    val info by AudioEffects.info.collectAsState()
    val enabled by Prefs.eqEnabled.flow.collectAsState()
    val bandsCsv by Prefs.eqBands.flow.collectAsState()
    val preset by Prefs.eqPreset.flow.collectAsState()
    val bass by Prefs.bassBoost.flow.collectAsState()
    val loud by Prefs.loudness.flow.collectAsState()
    val ctx = LocalContext.current
    val theme = LocalAppTheme.current
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = ListBottomPadding) {
        item {
            DetailTopBar("Equalizer") { Switch(enabled, { Prefs.eqEnabled.set(it) }, Modifier.padding(end = 12.dp)) }
        }
        val eq = info
        if (eq == null) {
            item {
                Text("Start playing something, then come back here — the equalizer attaches to the player.",
                    Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            item {
                Text("Presets", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 20.dp, top = 8.dp))
                FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(preset == -1, {
                        Prefs.eqPreset.set(-1); Prefs.eqBands.set(List(eq.bandFreqsHz.size) { 0 }.joinToString(","))
                    }, label = { Text("Flat") }, enabled = enabled)
                    eq.presets.forEachIndexed { i, name ->
                        FilterChip(preset == i, { AudioEffects.usePreset(i) }, label = { Text(name) }, enabled = enabled)
                    }
                }
            }
            item {
                // Visual curve of the bands
                val levels = bandsCsv.split(',').mapNotNull { it.toIntOrNull() }
                Row(
                    Modifier.fillMaxWidth().padding(20.dp).height(120.dp).clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom,
                ) {
                    eq.bandFreqsHz.indices.forEach { i ->
                        val lvl = levels.getOrElse(i) { 0 }
                        val frac by animateFloatAsState(
                            ((lvl - eq.minLevel).toFloat() / (eq.maxLevel - eq.minLevel).coerceAtLeast(1)).coerceIn(0.04f, 1f), label = "eq$i")
                        Box(Modifier.weight(1f).fillMaxHeight(frac).clip(RoundedCornerShape(8.dp))
                            .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary, theme.secondary.copy(alpha = 0.6f)))))
                    }
                }
            }
            items(eq.bandFreqsHz.size) { i ->
                val levels = AudioEffects.bandLevels()
                var v by remember(bandsCsv, i) { mutableFloatStateOf(levels.getOrElse(i) { 0 }.toFloat()) }
                val hz = eq.bandFreqsHz[i]
                Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (hz >= 1000) "${hz / 1000}k" else "$hz", Modifier.width(48.dp), style = MaterialTheme.typography.labelLarge)
                    Slider(
                        v, { v = it }, Modifier.weight(1f), enabled = enabled,
                        valueRange = eq.minLevel.toFloat()..eq.maxLevel.toFloat(),
                        onValueChangeFinished = {
                            val l = AudioEffects.bandLevels().toMutableList()
                            if (i < l.size) l[i] = v.roundToInt()
                            Prefs.eqPreset.set(-2)
                            Prefs.eqBands.set(l.joinToString(","))
                        },
                    )
                    Text("${(v / 100).roundToInt()} dB", Modifier.width(52.dp), style = MaterialTheme.typography.labelSmall)
                }
            }
            item { HorizontalDivider(Modifier.padding(vertical = 12.dp)) }
            item {
                var b by remember(bass) { mutableFloatStateOf(bass.toFloat()) }
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text("Bass boost ${(b / 10).roundToInt()}%", style = MaterialTheme.typography.bodyLarge)
                    Slider(b, { b = it }, enabled = enabled, valueRange = 0f..1000f, onValueChangeFinished = { Prefs.bassBoost.set(b.roundToInt()) })
                }
            }
            item {
                var l by remember(loud) { mutableFloatStateOf(loud.toFloat()) }
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text("Volume boost +${"%.1f".format(l / 100)} dB", style = MaterialTheme.typography.bodyLarge)
                    Text("Makes quiet recordings louder. Keep it low to avoid distortion.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(l, { l = it }, enabled = enabled, valueRange = 0f..1500f, onValueChangeFinished = { Prefs.loudness.set(l.roundToInt()) })
                }
            }
        }
        item {
            OutlinedButton(onClick = {
                val sid = (PlaybackExtras.player as? androidx.media3.exoplayer.ExoPlayer)?.audioSessionId ?: 0
                val i = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
                    .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sid)
                    .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, ctx.packageName)
                    .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                runCatching { ctx.startActivity(i) }
            }, Modifier.padding(20.dp).fillMaxWidth()) {
                Icon(Icons.Rounded.Album, null); Spacer(Modifier.width(8.dp)); Text("Open system / Dolby equalizer")
            }
        }
    }
}
