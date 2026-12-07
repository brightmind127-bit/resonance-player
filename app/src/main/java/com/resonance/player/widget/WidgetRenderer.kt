package com.resonance.player.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import com.resonance.player.R
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.UserStore
import com.resonance.player.playback.MediaIds
import com.resonance.player.playback.PlaybackExtras
import com.resonance.player.ui.MainActivity
import com.resonance.player.util.Artwork
import com.resonance.player.util.formatDurationWords
import com.resonance.player.util.formatTime
import java.util.concurrent.Executors

/** What a widget should show. */
private data class Display(
    val title: String,
    val subtitle: String,
    val extra: String,
    val artUri: String?,
    val playing: Boolean,
    val progress: Int, // 0..1000
    /** The widget's item/playlist/library no longer exists: buttons open the widget setup. */
    val missing: Boolean = false,
    val posMs: Long = 0,
    val durMs: Long = 0,
    /** This widget's own content is what's loaded in the player right now. */
    val active: Boolean = false,
)

private data class NowState(
    val mediaId: String?, val title: String, val artist: String, val artUri: String?,
    val playing: Boolean, val progress: Int, val source: String?,
    val posMs: Long = 0, val durMs: Long = 0,
    /** Read on the main thread: something is loaded in the player right now. */
    val live: Boolean = false,
)

object WidgetRenderer {
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun ids(ctx: Context): IntArray =
        AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, MusicWidgetProvider::class.java))

    /** Safe to call from anywhere; reads the player on the main thread, renders in the background. */
    private val allQueued = java.util.concurrent.atomic.AtomicBoolean(false)

    /** Safe to call from anywhere. Overlapping requests are merged so refreshes never pile up. */
    fun updateAll(ctx: Context) {
        val app = ctx.applicationContext
        if (!allQueued.compareAndSet(false, true)) return
        main.post {
            val ids = ids(app)
            if (ids.isEmpty()) { allQueued.set(false); return@post }
            executor.execute {
                allQueued.set(false)
                // Read the player state as late as possible so the newest state is drawn.
                val nowRef = java.util.concurrent.atomic.AtomicReference<NowState>()
                val latch = java.util.concurrent.CountDownLatch(1)
                main.post { nowRef.set(readNow(app)); latch.countDown() }
                latch.await(500, java.util.concurrent.TimeUnit.MILLISECONDS)
                val now = nowRef.get() ?: return@execute
                ids.forEach { renderSafely(app, it, now) }
            }
        }
    }

    fun update(ctx: Context, id: Int) {
        val app = ctx.applicationContext
        main.post {
            val now = readNow(app)
            executor.execute { renderSafely(app, id, now) }
        }
    }

    /**
     * Draws one widget right now on the calling (main) thread. Used when a widget is set up,
     * because the phone may freeze the app as soon as the setup screen closes.
     */
    fun renderNow(ctx: Context, id: Int) {
        val app = ctx.applicationContext
        renderSafely(app, id, readNow(app))
    }

    /** Draws a widget; if anything fails, shows a short error on the widget instead of a blank box. */
    private fun renderSafely(ctx: Context, id: Int, now: NowState) {
        try {
            render(ctx, id, now)
        } catch (t: Throwable) {
            val msg = (t.javaClass.simpleName + ": " + (t.message ?: "")).take(160)
            ctx.getSharedPreferences("widget_errors", Context.MODE_PRIVATE).edit().putString("last", msg).apply()
            runCatching {
                val v = RemoteViews(ctx.packageName, R.layout.widget_medium).apply {
                    setInt(R.id.bg, "setColorFilter", 0xFF1C1B1F.toInt())
                    setTextViewText(R.id.title, "Ripple widget error")
                    setTextViewText(R.id.subtitle, msg)
                    setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(
                        ctx, 600_000 + id,
                        Intent(ctx, WidgetConfigActivity::class.java)
                            .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                            .setData(android.net.Uri.parse("resonance://widget-error/$id"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ))
                }
                AppWidgetManager.getInstance(ctx).updateAppWidget(id, v)
            }
        }
    }

    // Caches so each refresh is cheap: cover colours per cover, and cover backgrounds.
    private val paletteCache = android.util.LruCache<String, IntArray>(48)
    private val coverBgCache = android.util.LruCache<String, Bitmap>(24)

    private fun readNow(ctx: Context): NowState {
        val p: Player? = PlaybackExtras.player
        val item = p?.currentMediaItem
        if (p != null && item != null) {
            val dur = p.duration
            val prog = if (dur != C.TIME_UNSET && dur > 0) (p.currentPosition * 1000 / dur).toInt() else 0
            return NowState(
                item.mediaId, item.mediaMetadata.title?.toString() ?: "Unknown",
                item.mediaMetadata.artist?.toString() ?: "", MediaIds.artUri(item), p.isPlaying, prog,
                PlaybackExtras.queueSource.value,
                posMs = p.currentPosition.coerceAtLeast(0), durMs = if (dur != C.TIME_UNSET && dur > 0) dur else 0,
                live = true,
            )
        }
        val sp = ctx.getSharedPreferences("widget_snapshot", Context.MODE_PRIVATE)
        val id = sp.getString("id", null)
        return NowState(
            id, sp.getString("title", null) ?: "Ripple", sp.getString("artist", null) ?: "Tap play to start",
            id?.let { MediaIds.uriOf(it).toString() }, false, sp.getInt("progress", 0), sp.getString("source", null),
        )
    }

    fun saveSnapshot(ctx: Context, player: Player) {
        val item = player.currentMediaItem ?: return
        val dur = player.duration
        ctx.getSharedPreferences("widget_snapshot", Context.MODE_PRIVATE).edit()
            .putString("id", item.mediaId)
            .putString("title", item.mediaMetadata.title?.toString())
            .putString("artist", item.mediaMetadata.artist?.toString())
            .putInt("progress", if (dur != C.TIME_UNSET && dur > 0) (player.currentPosition * 1000 / dur).toInt() else 0)
            .putString("source", PlaybackExtras.queueSource.value)
            .apply()
    }

    /** Last music (non-library) item, so the Music widget keeps it while a book plays. */
    fun saveMusicSnapshot(ctx: Context, player: Player) {
        val item = player.currentMediaItem ?: return
        val dur = player.duration
        ctx.getSharedPreferences("widget_music", Context.MODE_PRIVATE).edit()
            .putString("id", item.mediaId)
            .putString("title", item.mediaMetadata.title?.toString())
            .putString("artist", item.mediaMetadata.artist?.toString())
            .putInt("progress", if (dur != C.TIME_UNSET && dur > 0) (player.currentPosition * 1000 / dur).toInt() else 0)
            .apply()
    }

    fun savePlaylistSnapshot(ctx: Context, player: Player, playlistId: String) {
        val item = player.currentMediaItem ?: return
        val dur = player.duration
        ctx.getSharedPreferences("widget_pl_$playlistId", Context.MODE_PRIVATE).edit()
            .putString("id", item.mediaId)
            .putString("title", item.mediaMetadata.title?.toString())
            .putString("artist", item.mediaMetadata.artist?.toString())
            .putInt("progress", if (dur != C.TIME_UNSET && dur > 0) (player.currentPosition * 1000 / dur).toInt() else 0)
            .apply()
    }

    private fun display(cfg: WidgetConfig, now: NowState): Display {
        val nowDisplay = Display(now.title, now.artist, "", now.artUri, now.playing, now.progress,
            posMs = now.posMs, durMs = now.durMs, active = now.live)
        when (cfg.source) {
            WidgetConfig.SOURCE_NOW -> {
                val nowIsMusic = now.mediaId != null && MediaIds.parseBook(now.mediaId) == null &&
                    now.source?.startsWith("playlist:") != true
                if (nowIsMusic) return nowDisplay
                val empty = Display("Music", "Tap play to shuffle your music", "", null, false, 0)
                val sp = app?.getSharedPreferences("widget_music", Context.MODE_PRIVATE) ?: return empty
                val id = sp.getString("id", null) ?: return empty
                return Display(
                    sp.getString("title", null) ?: "Music", sp.getString("artist", null) ?: "",
                    "Paused · tap play to switch back", MediaIds.uriOf(id).toString(), false, sp.getInt("progress", 0),
                )
            }
            WidgetConfig.SOURCE_BOOK -> {
                val book = UserStore.findBook(cfg.sourceId) ?: return missingDisplay("This library item was removed")
                return bookDisplay(book, now, null)
            }
            WidgetConfig.SOURCE_LIBRARY -> {
                val lib = UserStore.data.value.libraries.firstOrNull { it.id == cfg.sourceId }
                    ?: return missingDisplay("This library was removed")
                val playingId = MediaIds.parseBook(now.mediaId)?.first
                val book = lib.books.firstOrNull { it.id == playingId }
                    ?: lib.books.filter { it.tracks.isNotEmpty() }.maxByOrNull { maxOf(it.lastPlayed, it.added) }
                    ?: return Display(lib.name, "Empty library", "Add items in Ripple", null, false, 0)
                return bookDisplay(book, now, lib.name)
            }
            WidgetConfig.SOURCE_PLAYLIST -> {
                val pl = UserStore.data.value.playlists.firstOrNull { it.id == cfg.sourceId }
                    ?: return missingDisplay("This playlist was removed")
                if (now.source == "playlist:${pl.id}" && now.mediaId != null) return nowDisplay.copy(extra = pl.name)
                // Not playing right now: show where this playlist was left.
                val sp = app?.getSharedPreferences("widget_pl_${pl.id}", Context.MODE_PRIVATE)
                val id = sp?.getString("id", null)
                if (sp != null && id != null) {
                    return Display(
                        sp.getString("title", null) ?: pl.name, sp.getString("artist", null) ?: "",
                        "${pl.name} · paused", MediaIds.uriOf(id).toString(), false, sp.getInt("progress", 0),
                    )
                }
                val first = pl.items.firstOrNull()
                return Display(pl.name, "${pl.items.size} songs", "Playlist", first, false, 0)
            }
        }
        return nowDisplay
    }

    private fun missingDisplay(reason: String) =
        Display("Tap to choose", reason, "Tap the widget to pick what it plays", null, false, 0, missing = true)

    private fun bookDisplay(book: com.resonance.player.data.Book, now: NowState, libName: String?): Display {
        val playingThis = MediaIds.parseBook(now.mediaId)?.first == book.id
        val pct = (book.progress * 100).toInt()
        val extra = (if (libName != null) "$libName · " else "") +
            if (book.finished) "Finished" else "$pct% · ${formatDurationWords(book.remainingMs)} left"
        val chapter = book.tracks.getOrNull(book.trackIndex)?.title ?: ""
        return Display(
            title = book.name,
            subtitle = if (playingThis && book.tracks.size > 1) now.artist.ifBlank { chapter }
                else if (book.tracks.size > 1) chapter else book.author.ifBlank { libName ?: "Library" },
            extra = extra,
            artUri = if (playingThis) now.artUri
                else book.tracks.getOrNull(book.trackIndex)?.uri ?: book.tracks.firstOrNull()?.uri,
            playing = playingThis && now.playing,
            progress = if (playingThis) now.progress else (book.progress * 1000).toInt(),
            active = playingThis && now.live,
            posMs = if (playingThis) now.posMs else book.positionMs,
            durMs = if (playingThis) now.durMs else book.tracks.getOrNull(book.trackIndex)?.durationMs ?: 0,
        )
    }

    private val SEEK_IDS = listOf(
        R.id.seek0, R.id.seek1, R.id.seek2, R.id.seek3, R.id.seek4,
        R.id.seek5, R.id.seek6, R.id.seek7, R.id.seek8, R.id.seek9,
        R.id.seek10, R.id.seek11, R.id.seek12, R.id.seek13, R.id.seek14,
        R.id.seek15, R.id.seek16, R.id.seek17, R.id.seek18, R.id.seek19,
    )

    @Volatile private var app: Context? = null

    /** Which layout to use and which frame size, so the frame never squeezes the player. */
    class Plan(val layout: Int, val variant: Int, val insets: FloatArray)

    /** Minimum room (dp) each layout needs to show everything without clipping. */
    private fun needs(layout: Int): Pair<Int, Int> = when (layout) {
        R.layout.widget_large -> 210 to 170
        R.layout.widget_square -> 110 to 112
        R.layout.widget_medium -> 210 to 76
        else -> 130 to 54
    }

    private fun plainLayout(w: Int, h: Int) = when {
        h >= 130 && w >= 230 -> R.layout.widget_large
        h >= 130 -> R.layout.widget_square
        w >= 180 -> R.layout.widget_medium
        else -> R.layout.widget_small
    }

    private val layoutFor = mapOf(
        "small" to R.layout.widget_small, "medium" to R.layout.widget_medium,
        "square" to R.layout.widget_square, "large" to R.layout.widget_large,
    )

    /**
     * Keeps the layout the widget would have without a frame and shrinks the frame (full → medium → small)
     * until the player fits inside it. Only if even the small frame doesn't leave room does an automatic
     * layout step down to a more compact one.
     */
    fun plan(cfg: WidgetConfig, wDp: Int, hDp: Int): Plan? {
        val art = WidgetFrames.byId(cfg.ornament) ?: return null
        val w = if (wDp > 0) wDp else 300
        val h = if (hDp > 0) hDp else 110
        val first = if (cfg.layout != WidgetConfig.LAYOUT_AUTO) layoutFor[cfg.layout] ?: R.layout.widget_medium else plainLayout(w, h)
        val candidates = if (cfg.layout != WidgetConfig.LAYOUT_AUTO) listOf(first) else when (first) {
            R.layout.widget_large -> listOf(R.layout.widget_large, R.layout.widget_medium, R.layout.widget_small)
            R.layout.widget_square -> listOf(R.layout.widget_square, R.layout.widget_small)
            R.layout.widget_medium -> listOf(R.layout.widget_medium, R.layout.widget_small)
            else -> listOf(R.layout.widget_small)
        }
        for (layout in candidates) {
            val (nw, nh) = needs(layout)
            for (v in FrameArt.SCALES.indices) {
                val i = art.insets(w.toFloat(), h.toFloat(), v)
                if (w - i[0] - i[2] >= nw && h - i[1] - i[3] >= nh) return Plan(layout, v, i)
            }
        }
        val last = candidates.last()
        return Plan(last, FrameArt.SCALES.lastIndex, art.insets(w.toFloat(), h.toFloat(), FrameArt.SCALES.lastIndex))
    }

    private fun render(ctx: Context, id: Int, now: NowState) {
        app = ctx.applicationContext
        val mgr = AppWidgetManager.getInstance(ctx)
        val cfg = WidgetConfigStore.get(ctx, id)
        val opts = runCatching { mgr.getAppWidgetOptions(id) }.getOrNull()
        val w = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val h = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) ?: 0
        mgr.updateAppWidget(id, buildViews(ctx, id, cfg, now, w, h, single = false))
    }

    /**
     * The exact widget the home screen would show for [cfg] at [wDp] x [hDp], for the live preview in setup.
     * Call on the main thread.
     */
    fun previewViews(ctx: Context, id: Int, cfg: WidgetConfig, wDp: Int, hDp: Int): RemoteViews {
        val app = ctx.applicationContext
        return buildViews(app, id, cfg, readNow(app), wDp, hDp, single = true)
    }

    private fun buildViews(ctx: Context, id: Int, cfg: WidgetConfig, now: NowState, widgetWidthDp: Int, widgetHeightDp: Int, single: Boolean): RemoteViews {
        // Illustrated frame (if chosen): the panel sits inside it, so the content gets padded in.
        val frameArt = WidgetFrames.byId(cfg.ornament)
        val framePlan = plan(cfg, widgetWidthDp, widgetHeightDp)
        val frameInsets = framePlan?.insets ?: floatArrayOf(0f, 0f, 0f, 0f)
        val density = ctx.resources.displayMetrics.density
        val innerWidthDp = widgetWidthDp - (frameInsets[0] + frameInsets[2]).toInt()
        val d = display(cfg, now)
        val art: Bitmap? = if (cfg.showArt && d.artUri != null) Artwork.loadBlocking(ctx, d.artUri, 200) else null

        // Colours
        var bg = Color.BLACK
        var fg = Color.WHITE
        var alpha = (cfg.opacity * 255 / 100)
        when (cfg.style) {
            WidgetConfig.STYLE_LIGHT -> { bg = Color.WHITE; fg = 0xFF1C1B1F.toInt() }
            WidgetConfig.STYLE_ACCENT -> { bg = cfg.accent; fg = contrast(cfg.accent) }
            WidgetConfig.STYLE_CLEAR -> { alpha = 0 }
        }
        // Dynamic cover styles: colours (and photo) taken from the current cover, like the in-app mini player.
        val coverStyle = cfg.style == WidgetConfig.STYLE_ARTWORK || cfg.style == WidgetConfig.STYLE_COVER_PHOTO
        val colours: IntArray? = if (coverStyle && art != null && d.artUri != null) {
            paletteCache.get(d.artUri) ?: runCatching {
                val pal = Palette.from(art).generate()
                val main = pal.vibrantSwatch?.rgb ?: pal.dominantSwatch?.rgb ?: pal.mutedSwatch?.rgb ?: cfg.accent
                val acc = pal.lightVibrantSwatch?.rgb ?: pal.vibrantSwatch?.rgb ?: main
                intArrayOf(main, acc)
            }.getOrNull()?.also { paletteCache.put(d.artUri, it) }
        } else null
        val artMain = colours?.get(0) ?: cfg.accent
        val artAccent = colours?.get(1) ?: artMain
        if (coverStyle) fg = Color.WHITE
        val accent = when {
            cfg.style == WidgetConfig.STYLE_ACCENT -> fg
            coverStyle -> artAccent
            else -> cfg.accent
        }
        val onAccent = when {
            cfg.style == WidgetConfig.STYLE_ACCENT -> cfg.accent
            else -> contrast(accent)
        }
        val coverBgs = HashMap<Int, Bitmap>()
        fun coverBackground(layout: Int): Bitmap = coverBgs.getOrPut(layout) {
          val cacheKey = "${d.artUri}|${cfg.style}|${cfg.opacity}|$layout|$artMain"
          coverBgCache.get(cacheKey) ?: run {
            // Tiny bitmaps: the widget scales them up smoothly, which also gives a free soft blur.
            val (w, h) = when (layout) {
                R.layout.widget_small -> 44 to 20
                R.layout.widget_square -> 36 to 40
                R.layout.widget_large -> 64 to 32
                else -> 64 to 16
            }
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            val a = (cfg.opacity * 255 / 100).coerceIn(40, 255)
            if (cfg.style == WidgetConfig.STYLE_COVER_PHOTO && art != null) {
                val src = art
                val scale = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
                val sw = (src.width * scale).toInt().coerceAtLeast(1); val sh = (src.height * scale).toInt().coerceAtLeast(1)
                val tiny = Bitmap.createScaledBitmap(src, (sw / 3).coerceAtLeast(1), (sh / 3).coerceAtLeast(1), true)
                val scaled = Bitmap.createScaledBitmap(tiny, sw, sh, true)
                val p = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply { this.alpha = a }
                c.drawBitmap(scaled, (w - sw) / 2f, (h - sh) / 2f, p)
                // Darken for readable white text.
                c.drawColor(Color.argb((a * 0.45f).toInt(), 0, 0, 0))
            } else {
                val start = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(artMain, Color.BLACK, 0.35f), a)
                val end = ColorUtils.setAlphaComponent(0xFF1E1E1E.toInt(), a)
                val p = android.graphics.Paint().apply {
                    shader = android.graphics.LinearGradient(0f, 0f, w.toFloat(), h * 0.4f, start, end, android.graphics.Shader.TileMode.CLAMP)
                }
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            }
            bmp.also { coverBgCache.put(cacheKey, it) }
          }
        }

        fun build(layout: Int): RemoteViews = RemoteViews(ctx.packageName, layout).apply {
            if (coverStyle) {
                // The rounded shape behind clips the picture to the widget's rounded corners.
                setInt(R.id.bg, "setBackgroundResource", R.drawable.widget_bg_clip)
                setImageViewBitmap(R.id.bg, coverBackground(layout))
                setInt(R.id.bg, "setColorFilter", Color.TRANSPARENT)
                setInt(R.id.bg, "setImageAlpha", 255)
            } else {
                setInt(R.id.bg, "setBackgroundResource", 0)
                setImageViewResource(R.id.bg, R.drawable.widget_bg)
                setInt(R.id.bg, "setColorFilter", bg)
                setInt(R.id.bg, "setImageAlpha", alpha)
            }
            setTextViewText(R.id.title, d.title)
            setTextViewText(R.id.subtitle, d.subtitle)
            setTextColor(R.id.title, fg)
            setTextColor(R.id.subtitle, fg)
            if (layout == R.layout.widget_large) {
                setTextViewText(R.id.extra, d.extra)
                setTextColor(R.id.extra, fg)
                setTextViewText(R.id.time_pos, if (d.durMs > 0) formatTime(d.posMs) else "")
                setTextViewText(R.id.time_dur, if (d.durMs > 0) formatTime(d.durMs) else "")
                setTextColor(R.id.time_pos, fg)
                setTextColor(R.id.time_dur, fg)
            }
            if (layout != R.layout.widget_small) {
                setProgressBar(R.id.progress, 1000, d.progress.coerceIn(0, 1000), false)
                // Thick round marker at the current position (Android 12+ can position it).
                if (Build.VERSION.SDK_INT >= 31 && widgetWidthDp > 0) {
                    val sidePadding = when (layout) {
                        R.layout.widget_large -> 28
                        R.layout.widget_square -> 24
                        else -> 20
                    }
                    val barDp = (innerWidthDp - sidePadding).coerceAtLeast(40)
                    val x = (d.progress.coerceIn(0, 1000) / 1000f) * (barDp - 16)
                    setViewVisibility(R.id.thumb, View.VISIBLE)
                    setViewLayoutMargin(R.id.thumb, RemoteViews.MARGIN_START, x, android.util.TypedValue.COMPLEX_UNIT_DIP)
                    setInt(R.id.thumb, "setColorFilter", accent)
                } else setViewVisibility(R.id.thumb, View.GONE)
                if (Build.VERSION.SDK_INT >= 31) {
                    setColorStateList(R.id.progress, "setProgressTintList", android.content.res.ColorStateList.valueOf(accent))
                    setColorStateList(R.id.progress, "setProgressBackgroundTintList",
                        android.content.res.ColorStateList.valueOf(ColorUtils.setAlphaComponent(fg, 70)))
                }
            }
            if (cfg.showArt) {
                setViewVisibility(R.id.art, View.VISIBLE)
                if (art != null) {
                    setImageViewBitmap(R.id.art, art)
                    setInt(R.id.art, "setColorFilter", Color.TRANSPARENT)
                } else {
                    setImageViewResource(R.id.art, R.drawable.ic_w_note)
                    setInt(R.id.art, "setColorFilter", fg)
                }
            } else setViewVisibility(R.id.art, View.GONE)

            // Edge decoration: gold or silver filigree corners with a fine line, instead of a coloured border.
            val ornament = when (cfg.ornament) {
                WidgetConfig.ORNAMENT_AUTO -> when (cfg.source) {
                    WidgetConfig.SOURCE_BOOK, WidgetConfig.SOURCE_LIBRARY -> WidgetConfig.ORNAMENT_GOLD
                    WidgetConfig.SOURCE_PLAYLIST -> WidgetConfig.ORNAMENT_SILVER
                    else -> WidgetConfig.ORNAMENT_NONE
                }
                else -> cfg.ornament
            }
            val corners = listOf(R.id.corner_tl, R.id.corner_tr, R.id.corner_br, R.id.corner_bl)
            if (frameArt != null) {
                val a = (cfg.ornamentAlpha.coerceIn(5, 100) * 255 / 100)
                setViewPadding(
                    R.id.panel,
                    (frameInsets[0] * density).toInt(), (frameInsets[1] * density).toInt(),
                    (frameInsets[2] * density).toInt(), (frameInsets[3] * density).toInt(),
                )
                setViewVisibility(R.id.deco, View.VISIBLE)
                setImageViewResource(R.id.deco, frameArt.bases[framePlan?.variant ?: 0])
                setInt(R.id.deco, "setImageAlpha", a)
                if (cfg.frameAnim) {
                    setViewVisibility(R.id.deco_glow, View.VISIBLE)
                    setImageViewResource(R.id.deco_glow_img, frameArt.glows[framePlan?.variant ?: 0])
                    setInt(R.id.deco_glow_img, "setImageAlpha", (a * 0.9f).toInt())
                } else setViewVisibility(R.id.deco_glow, View.GONE)
            } else {
                setViewPadding(R.id.panel, 0, 0, 0, 0)
                setViewVisibility(R.id.deco, View.GONE)
                setViewVisibility(R.id.deco_glow, View.GONE)
            }
            if (frameArt != null) {
                setViewVisibility(R.id.frame, View.GONE)
                corners.forEach { setViewVisibility(it, View.GONE) }
                setViewVisibility(R.id.badge, View.GONE)
            } else if (ornament == WidgetConfig.ORNAMENT_GOLD || ornament == WidgetConfig.ORNAMENT_SILVER) {
                val gold = ornament == WidgetConfig.ORNAMENT_GOLD
                val lineColor = if (gold) 0xFFD4AF37.toInt() else 0xFFC9CCD1.toInt()
                val a = (cfg.ornamentAlpha.coerceIn(5, 100) * 255 / 100)
                setViewVisibility(R.id.frame, View.VISIBLE)
                setImageViewResource(R.id.frame, R.drawable.widget_frame_line)
                setInt(R.id.frame, "setColorFilter", lineColor)
                setInt(R.id.frame, "setImageAlpha", (a * 0.7f).toInt())
                corners.forEach {
                    setViewVisibility(it, View.VISIBLE)
                    setImageViewResource(it, if (gold) R.drawable.widget_corner_gold else R.drawable.widget_corner_silver)
                    setInt(it, "setImageAlpha", a)
                }
                val showBadge = cfg.source == WidgetConfig.SOURCE_BOOK || cfg.source == WidgetConfig.SOURCE_LIBRARY ||
                    cfg.source == WidgetConfig.SOURCE_PLAYLIST
                setViewVisibility(R.id.badge, if (showBadge) View.VISIBLE else View.GONE)
                setImageViewResource(R.id.badge, if (cfg.source == WidgetConfig.SOURCE_PLAYLIST) R.drawable.ic_w_playlist else R.drawable.ic_w_book)
                setInt(R.id.badge, "setColorFilter", lineColor)
                setInt(R.id.badge, "setImageAlpha", a)
            } else {
                setViewVisibility(R.id.frame, View.GONE)
                corners.forEach { setViewVisibility(it, View.GONE) }
                setViewVisibility(R.id.badge, View.GONE)
            }

            setImageViewResource(R.id.btn_play, if (d.playing) R.drawable.ic_w_pause else R.drawable.ic_w_play)
            setInt(R.id.play_bg, "setColorFilter", accent)
            setInt(R.id.btn_play, "setColorFilter", onAccent)
            listOf(R.id.btn_prev, R.id.btn_next, R.id.btn_rew, R.id.btn_fwd).forEach { setInt(it, "setColorFilter", fg) }
            if (layout != R.layout.widget_small) {
                setTextViewText(R.id.skip_back_txt, com.resonance.player.data.Prefs.skipBackSec.value.toString())
                setTextViewText(R.id.skip_fwd_txt, com.resonance.player.data.Prefs.skipFwdSec.value.toString())
                setTextColor(R.id.skip_back_txt, fg)
                setTextColor(R.id.skip_fwd_txt, fg)
            }

            if (d.missing) {
                val setup = PendingIntent.getActivity(
                    ctx, 800_000 + id,
                    Intent(ctx, WidgetConfigActivity::class.java)
                        .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                        .setData(android.net.Uri.parse("resonance://widget-setup/$id"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                (listOf(R.id.btn_play, R.id.btn_next, R.id.btn_prev, R.id.btn_rew, R.id.btn_fwd, R.id.root, R.id.art, R.id.title, R.id.subtitle) + SEEK_IDS)
                    .forEach { setOnClickPendingIntent(it, setup) }
            } else {
                setOnClickPendingIntent(R.id.btn_play, WidgetActions.pending(ctx, id, WidgetActions.PLAY))
                setOnClickPendingIntent(R.id.btn_next, WidgetActions.pending(ctx, id, WidgetActions.NEXT))
                setOnClickPendingIntent(R.id.btn_prev, WidgetActions.pending(ctx, id, WidgetActions.PREV))
                setOnClickPendingIntent(R.id.btn_rew, WidgetActions.pending(ctx, id, WidgetActions.REW))
                setOnClickPendingIntent(R.id.btn_fwd, WidgetActions.pending(ctx, id, WidgetActions.FWD))
                // Tap anywhere on the play bar to jump there (20 tap zones).
                // Tapping the bar moves the position to that spot (never plays or pauses).
                if (layout != R.layout.widget_small) {
                    SEEK_IDS.forEachIndexed { i, zone ->
                        setOnClickPendingIntent(zone, WidgetActions.pending(ctx, id, WidgetActions.SEEK_BASE + i))
                    }
                    // Tapping the circle opens a floating bar where the circle can be dragged.
                    if (d.active) setOnClickPendingIntent(
                        R.id.thumb,
                        PendingIntent.getActivity(
                            ctx, 700_000 + id,
                            Intent(ctx, SeekPopupActivity::class.java)
                                .setData(android.net.Uri.parse("resonance://seek/$id"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                        ),
                    )
                }
            }
            val open = PendingIntent.getActivity(
                ctx, 900_000 + id, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_PLAYER, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            if (!d.missing) {
                setOnClickPendingIntent(R.id.art, open)
                setOnClickPendingIntent(R.id.title, open)
                setOnClickPendingIntent(R.id.subtitle, open)
            }
        }

        return when {
            framePlan != null -> build(framePlan.layout)
            cfg.layout != WidgetConfig.LAYOUT_AUTO -> build(layoutFor[cfg.layout] ?: R.layout.widget_medium)
            !single && Build.VERSION.SDK_INT >= 31 -> RemoteViews(
                mapOf(
                    SizeF(50f, 40f) to build(R.layout.widget_small),
                    SizeF(180f, 40f) to build(R.layout.widget_medium),
                    SizeF(100f, 130f) to build(R.layout.widget_square),
                    SizeF(230f, 130f) to build(R.layout.widget_large),
                )
            )
            else -> build(plainLayout(if (widgetWidthDp > 0) widgetWidthDp else 250, if (widgetHeightDp > 0) widgetHeightDp else 60))
        }
    }

    private fun contrast(color: Int): Int =
        if (ColorUtils.calculateLuminance(color) > 0.55) 0xFF1C1B1F.toInt() else Color.WHITE

    /** For the config screen preview / choosing a book. */
    fun libraryReady() = MusicRepository.library.value.loaded
}
