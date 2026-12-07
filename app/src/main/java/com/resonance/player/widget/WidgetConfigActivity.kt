@file:OptIn(ExperimentalLayoutApi::class)

package com.resonance.player.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.resonance.player.data.Prefs
import com.resonance.player.data.UserStore
import com.resonance.player.ui.theme.ResonanceTheme

/** Shown when a widget is added (or reconfigured). Each widget gets its own settings. */
class WidgetConfigActivity : ComponentActivity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish(); return
        }
        val initial = WidgetConfigStore.get(this, widgetId)
        setContent {
            val themeId by Prefs.themeId.flow.collectAsState()
            val darkMode by Prefs.darkMode.flow.collectAsState()
            val amoled by Prefs.amoled.flow.collectAsState()
            ResonanceTheme(themeId, darkMode, amoled) {
                ConfigScreen(initial) { cfg ->
                    WidgetConfigStore.put(this, widgetId, cfg)
                    WidgetRenderer.renderNow(this, widgetId) // draw before closing so it's never left blank
                    setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                    finish()
                }
            }
        }
    }
}

@Composable
private fun ConfigScreen(initial: WidgetConfig, onSave: (WidgetConfig) -> Unit) {
    var cfg by remember { mutableStateOf(initial) }
    val data by UserStore.data.collectAsState()
    val books = data.libraries.flatMap { l -> l.books.map { l.name to it } }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Widget setup", style = MaterialTheme.typography.headlineMedium)
        Text("Every widget is independent — give each one its own look, size and what it plays. Resize it on your home screen any time.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Preview(cfg, when (cfg.source) {
            WidgetConfig.SOURCE_BOOK -> books.firstOrNull { it.second.id == cfg.sourceId }?.second?.name ?: "Choose a book"
            WidgetConfig.SOURCE_PLAYLIST -> data.playlists.firstOrNull { it.id == cfg.sourceId }?.name ?: "Choose a playlist"
            WidgetConfig.SOURCE_ANY -> "Now playing"
            WidgetConfig.SOURCE_LIBRARY -> data.libraries.firstOrNull { it.id == cfg.sourceId }?.name ?: "Choose a library"
            else -> "Your music"
        })

        Section {
        Label("What this widget controls")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(cfg.source == WidgetConfig.SOURCE_NOW, { cfg = cfg.copy(source = WidgetConfig.SOURCE_NOW, sourceId = "") },
                label = { Text("Music") })
            FilterChip(cfg.source == WidgetConfig.SOURCE_ANY, { cfg = cfg.copy(source = WidgetConfig.SOURCE_ANY, sourceId = "") },
                label = { Text("Anything playing") })
            FilterChip(cfg.source == WidgetConfig.SOURCE_LIBRARY, {
                cfg = cfg.copy(source = WidgetConfig.SOURCE_LIBRARY, sourceId = data.libraries.firstOrNull()?.id ?: "")
            }, label = { Text("A whole library") }, enabled = data.libraries.isNotEmpty())
            FilterChip(cfg.source == WidgetConfig.SOURCE_BOOK, {
                cfg = cfg.copy(source = WidgetConfig.SOURCE_BOOK, sourceId = books.firstOrNull()?.second?.id ?: "")
            }, label = { Text("A library item") }, enabled = books.isNotEmpty())
            FilterChip(cfg.source == WidgetConfig.SOURCE_PLAYLIST, {
                cfg = cfg.copy(source = WidgetConfig.SOURCE_PLAYLIST, sourceId = data.playlists.firstOrNull()?.id ?: "")
            }, label = { Text("A playlist") }, enabled = data.playlists.isNotEmpty())
        }
        Text(
            when (cfg.source) {
                WidgetConfig.SOURCE_NOW -> "Your music only. Library books never take over this widget — tap play here to switch back to your music where you left it."
                WidgetConfig.SOURCE_ANY -> "Shows and controls whatever is playing, including library books."
                WidgetConfig.SOURCE_PLAYLIST -> "Only this playlist. Play resumes it at the song where you left off, even after playing other things."
                WidgetConfig.SOURCE_BOOK -> "Always this item. Play resumes it exactly where you left off."
                WidgetConfig.SOURCE_LIBRARY -> "Follows a library: continues whichever of its items you listened to last. Keeps working when you remove or finish books."
                else -> ""
            },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when (cfg.source) {
            WidgetConfig.SOURCE_BOOK -> PickerDropdown(
                label = "Library item",
                options = books.map { (lib, b) -> b.id to "${b.name}  ·  $lib" },
                selectedId = cfg.sourceId,
            ) { cfg = cfg.copy(sourceId = it) }
            WidgetConfig.SOURCE_LIBRARY -> PickerDropdown(
                label = "Library",
                options = data.libraries.map { it.id to "${it.name}  ·  ${it.books.size} items" },
                selectedId = cfg.sourceId,
            ) { cfg = cfg.copy(sourceId = it) }
            WidgetConfig.SOURCE_PLAYLIST -> PickerDropdown(
                label = "Playlist",
                options = data.playlists.map { it.id to "${it.name}  ·  ${it.items.size} songs" },
                selectedId = cfg.sourceId,
            ) { cfg = cfg.copy(sourceId = it) }
        }

        }
        Section {
        Label("Style")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WidgetConfig.STYLE_NAMES.forEachIndexed { i, n -> FilterChip(cfg.style == i, { cfg = cfg.copy(style = i) }, label = { Text(n) }) }
        }
        if (cfg.style == WidgetConfig.STYLE_ARTWORK || cfg.style == WidgetConfig.STYLE_COVER_PHOTO) {
            Text(
                if (cfg.style == WidgetConfig.STYLE_ARTWORK) "Background and play button take their colours from the cover of what's playing, and change with every track."
                else "A soft, darkened version of the cover photo fills the background, and the play button matches its colours.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (cfg.style != WidgetConfig.STYLE_CLEAR) {
            Label("Background opacity ${cfg.opacity}%")
            Slider(cfg.opacity.toFloat(), { cfg = cfg.copy(opacity = it.toInt()) }, valueRange = 10f..100f)
        }
        }
        Section {
        Label("Edge decoration")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                WidgetConfig.ORNAMENT_AUTO to "Auto", WidgetConfig.ORNAMENT_GOLD to "Gold", WidgetConfig.ORNAMENT_SILVER to "Silver",
                WidgetConfig.ORNAMENT_NONE to "None",
            ).forEach { (k, l) -> FilterChip(cfg.ornament == k, { cfg = cfg.copy(ornament = k) }, label = { Text(l) }) }
        }
        Text("Auto: gold filigree for library widgets, silver for playlists, none for music.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Label("Illustrated frames")
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            WidgetFrames.all.forEach { f ->
                val sel = cfg.ornament == f.id
                Column(
                    Modifier.width(132.dp).clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0B0B12))
                        .border(
                            if (sel) 2.dp else 0.8.dp,
                            if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            RoundedCornerShape(14.dp),
                        )
                        .clickable { cfg = cfg.copy(ornament = f.id) }
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painterResource(f.thumb), f.label,
                        Modifier.fillMaxWidth().height(56.dp), contentScale = ContentScale.Fit,
                    )
                    Text(f.label, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
        if (WidgetFrames.byId(cfg.ornament) != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Animated glow", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(cfg.frameAnim, { cfg = cfg.copy(frameAnim = it) })
            }
            Text("Frames need room: a 4×2 widget or bigger looks best. The content shrinks to fit inside the frame.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (cfg.ornament != WidgetConfig.ORNAMENT_NONE) {
            Label("Decoration visibility ${cfg.ornamentAlpha}%")
            Slider(cfg.ornamentAlpha.toFloat(), { cfg = cfg.copy(ornamentAlpha = it.toInt()) }, valueRange = 10f..100f)
        }
        }
        Section {
        Label("Accent colour")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WidgetConfig.ACCENTS.forEach { a ->
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Color(a))
                        .border(3.dp, if (cfg.accent == a) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                        .clickableNoRipple { cfg = cfg.copy(accent = a) }
                )
            }
        }
        }
        Section {
        Label("Layout")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WidgetConfig.LAYOUTS.forEachIndexed { i, l ->
                FilterChip(cfg.layout == l, { cfg = cfg.copy(layout = l) }, label = { Text(WidgetConfig.LAYOUT_NAMES[i]) })
            }
        }
        Text("\"Auto\" switches between compact, wide, square and large as you resize the widget.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Show cover art", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(cfg.showArt, { cfg = cfg.copy(showArt = it) })
        }
        }
        val targetOk = when (cfg.source) {
            WidgetConfig.SOURCE_BOOK -> books.any { it.second.id == cfg.sourceId }
            WidgetConfig.SOURCE_LIBRARY -> data.libraries.any { it.id == cfg.sourceId }
            WidgetConfig.SOURCE_PLAYLIST -> data.playlists.any { it.id == cfg.sourceId }
            else -> true
        }
        if (!targetOk) Text("Pick an item above first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        Button(onClick = { onSave(cfg) }, Modifier.fillMaxWidth().height(52.dp), enabled = targetOk) { Text("Save widget") }
    }
}

/** A thin, subtle outlined box that groups one set of options. */
@Composable
private fun Section(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.titleSmall)

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.clip(CircleShape).clickable(onClick = onClick)

@Composable
private fun Preview(cfg: WidgetConfig, title: String) {
    val bgTarget = when (cfg.style) {
        WidgetConfig.STYLE_LIGHT -> Color.White
        WidgetConfig.STYLE_ACCENT -> Color(cfg.accent)
        WidgetConfig.STYLE_ARTWORK -> Color(0xFF6B3F2A)
        WidgetConfig.STYLE_COVER_PHOTO -> Color(0xFF44403C)
        WidgetConfig.STYLE_CLEAR -> Color.Transparent
        else -> Color.Black
    }
    val alpha = if (cfg.style == WidgetConfig.STYLE_CLEAR) 0f else cfg.opacity / 100f
    val bg by animateColorAsState(bgTarget.copy(alpha = alpha), label = "wbg")
    val fg = if (cfg.style == WidgetConfig.STYLE_LIGHT || (cfg.style == WidgetConfig.STYLE_ACCENT && Color(cfg.accent).luminance() > 0.55f))
        Color(0xFF1C1B1F) else Color.White
    val accent = if (cfg.style == WidgetConfig.STYLE_ACCENT) fg else Color(cfg.accent)
    val frame = WidgetFrames.byId(cfg.ornament)
    val glow = if (frame != null && cfg.frameAnim) {
        val t = rememberInfiniteTransition(label = "glow")
        t.animateFloat(0.72f, 1f, infiniteRepeatable(tween(1500), RepeatMode.Reverse), label = "glowA").value
    } else 1f
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF355C7D), Color(0xFF6C5B7B), Color(0xFFC06C84))))
            .padding(18.dp)
    ) {
      val k = if (frame != null) maxWidth.value / frame.w else 0f
      Box(Modifier.fillMaxWidth()) {
        if (frame != null) Image(
            painterResource(frame.thumb), null,
            Modifier.matchParentSize().graphicsLayer { this.alpha = (cfg.ornamentAlpha / 100f) * glow },
            contentScale = ContentScale.FillBounds,
        )
        Row(
            Modifier.fillMaxWidth()
                .then(if (frame != null) Modifier.padding(
                    start = (frame.l * k).dp, top = (frame.t * k).dp, end = (frame.r * k).dp, bottom = (frame.b * k).dp,
                ) else Modifier)
                .clip(RoundedCornerShape(24.dp)).background(bg)
                .then(
                    previewOrnament(cfg)?.takeIf { frame == null }?.let { c ->
                        Modifier.border(1.5.dp, c.copy(alpha = cfg.ornamentAlpha / 100f), RoundedCornerShape(24.dp))
                            .padding(3.dp)
                            .border(0.8.dp, c.copy(alpha = cfg.ornamentAlpha / 160f), RoundedCornerShape(21.dp))
                    } ?: Modifier
                )
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (cfg.showArt) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MusicNote, null, tint = fg)
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = fg, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text("Artist · preview", color = fg.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Rounded.SkipPrevious, null, tint = fg)
            Box(Modifier.padding(horizontal = 8.dp).size(44.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, null, tint = if (accent.luminance() > 0.55f) Color(0xFF1C1B1F) else Color.White)
            }
            Icon(Icons.Rounded.SkipNext, null, tint = fg)
        }
      }
    }
}


/** Tap-to-open dropdown for picking one item from a list. */
@Composable
private fun PickerDropdown(label: String, options: List<Pair<String, String>>, selectedId: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.first == selectedId }?.second ?: "Choose…"
    Box(Modifier.fillMaxWidth()) {
        androidx.compose.material3.OutlinedCard(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(current, style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                Icon(
                    androidx.compose.material.icons.Icons.Rounded.ArrowDropDown, null,
                    modifier = Modifier.graphicsLayer { rotationZ = if (open) 180f else 0f },
                )
            }
        }
        androidx.compose.material3.DropdownMenu(
            expanded = open, onDismissRequest = { open = false },
            modifier = Modifier.heightIn(max = 380.dp),
        ) {
            options.forEach { (id, name) ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(name, maxLines = 2) },
                    onClick = { onSelect(id); open = false },
                    trailingIcon = if (id == selectedId) ({ Icon(androidx.compose.material.icons.Icons.Rounded.Check, null) }) else null,
                )
            }
        }
    }
}

private fun previewOrnament(cfg: WidgetConfig): Color? {
    val o = if (cfg.ornament == WidgetConfig.ORNAMENT_AUTO) when (cfg.source) {
        WidgetConfig.SOURCE_BOOK, WidgetConfig.SOURCE_LIBRARY -> WidgetConfig.ORNAMENT_GOLD
        WidgetConfig.SOURCE_PLAYLIST -> WidgetConfig.ORNAMENT_SILVER
        else -> WidgetConfig.ORNAMENT_NONE
    } else cfg.ornament
    return when (o) {
        WidgetConfig.ORNAMENT_GOLD -> Color(0xFFD4AF37)
        WidgetConfig.ORNAMENT_SILVER -> Color(0xFFC9CCD1)
        else -> null
    }
}
