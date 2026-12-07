package com.resonance.player.widget

import android.content.Context

/** Per-widget settings. Every widget instance has its own, so widgets are fully independent. */
data class WidgetConfig(
    val style: Int = STYLE_ARTWORK, // dynamic cover colours by default
    val opacity: Int = 80,
    val accent: Int = 0xFF7C4DFF.toInt(),
    val source: String = SOURCE_NOW,
    val sourceId: String = "",
    val showArt: Boolean = true,
    val layout: String = LAYOUT_AUTO,
    /** Edge decoration: auto (library = gold, playlist = silver, music = none), none, gold, silver, or an illustrated frame id (see [WidgetFrames]). */
    val ornament: String = ORNAMENT_AUTO,
    val ornamentAlpha: Int = 85,
    /** Gentle breathing glow on illustrated frames. */
    val frameAnim: Boolean = true,
) {
    companion object {
        const val STYLE_GLASS = 0
        const val STYLE_LIGHT = 1
        const val STYLE_ACCENT = 2
        const val STYLE_ARTWORK = 3
        const val STYLE_CLEAR = 4
        const val STYLE_COVER_PHOTO = 5
        val STYLE_NAMES = listOf("Dark glass", "Light", "Accent colour", "Cover colours (dynamic)", "Transparent", "Cover photo (dynamic)")

        /** Music only: keeps its own song while Library books play elsewhere. */
        const val SOURCE_NOW = "now"
        /** Mirrors whatever is playing, books included. */
        const val SOURCE_ANY = "any"
        const val SOURCE_BOOK = "book"
        /** A whole library: continues whichever of its items you listened to last. */
        const val SOURCE_LIBRARY = "library"
        const val SOURCE_PLAYLIST = "playlist"

        const val ORNAMENT_AUTO = "auto"
        const val ORNAMENT_NONE = "none"
        const val ORNAMENT_GOLD = "gold"
        const val ORNAMENT_SILVER = "silver"

        const val LAYOUT_AUTO = "auto"
        val LAYOUTS = listOf(LAYOUT_AUTO, "small", "medium", "square", "large")
        val LAYOUT_NAMES = listOf("Auto (fits size)", "Compact", "Wide", "Square", "Large")

        val ACCENTS = listOf(
            0xFF7C4DFF, 0xFFFF4F9A, 0xFF00BFA5, 0xFFFFB300, 0xFF2979FF, 0xFFFF5722, 0xFF8BC34A, 0xFFE91E63, 0xFF000000,
        ).map { it.toInt() }
    }
}

object WidgetConfigStore {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    fun get(ctx: Context, id: Int): WidgetConfig {
        val p = sp(ctx)
        val k = "w$id."
        if (!p.contains(k + "style")) return WidgetConfig()
        return WidgetConfig(
            style = p.getInt(k + "style", WidgetConfig.STYLE_ARTWORK),
            opacity = p.getInt(k + "opacity", 80),
            accent = p.getInt(k + "accent", 0xFF7C4DFF.toInt()),
            source = p.getString(k + "source", WidgetConfig.SOURCE_NOW) ?: WidgetConfig.SOURCE_NOW,
            sourceId = p.getString(k + "sourceId", "") ?: "",
            showArt = p.getBoolean(k + "art", true),
            layout = p.getString(k + "layout", WidgetConfig.LAYOUT_AUTO) ?: WidgetConfig.LAYOUT_AUTO,
            ornament = p.getString(k + "orn", WidgetConfig.ORNAMENT_AUTO) ?: WidgetConfig.ORNAMENT_AUTO,
            ornamentAlpha = p.getInt(k + "ornA", 85),
            frameAnim = p.getBoolean(k + "ornAnim", true),
        )
    }

    fun put(ctx: Context, id: Int, c: WidgetConfig) {
        val k = "w$id."
        sp(ctx).edit()
            .putInt(k + "style", c.style)
            .putInt(k + "opacity", c.opacity)
            .putInt(k + "accent", c.accent)
            .putString(k + "source", c.source)
            .putString(k + "sourceId", c.sourceId)
            .putBoolean(k + "art", c.showArt)
            .putString(k + "layout", c.layout)
            .putString(k + "orn", c.ornament)
            .putInt(k + "ornA", c.ornamentAlpha)
            .putBoolean(k + "ornAnim", c.frameAnim)
            .apply()
    }

    fun delete(ctx: Context, id: Int) {
        val k = "w$id."
        val e = sp(ctx).edit()
        sp(ctx).all.keys.filter { it.startsWith(k) }.forEach { e.remove(it) }
        e.apply()
    }
}
