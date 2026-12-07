package com.resonance.player.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * A complete look for the app. "Classic" and "Material You" follow the light/dark setting;
 * the creative themes each have their own fixed mood.
 */
data class AppTheme(
    val id: String,
    val name: String,
    val tagline: String,
    val isDark: Boolean?, // null = follows the light/dark setting
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val background: Color,
    val surface: Color,
    val gradient: List<Color>,
    val vinyl: Boolean = false,
    val fontFamily: FontFamily = FontFamily.Default,
    val corner: Int = 20,
)

object Themes {
    val classic = AppTheme(
        "classic", "Classic", "Clean and simple, follows light/dark", null,
        Color(0xFF6750A4), Color(0xFF625B71), Color(0xFF7D5260), Color(0xFFFFFBFE), Color(0xFFFFFBFE),
        listOf(Color(0xFF6750A4), Color(0xFF9A82DB)),
    )
    val dynamic = AppTheme(
        "dynamic", "Material You", "Colours from your wallpaper (Android 12+)", null,
        Color(0xFF6750A4), Color(0xFF625B71), Color(0xFF7D5260), Color(0xFFFFFBFE), Color(0xFFFFFBFE),
        listOf(Color(0xFF6750A4), Color(0xFF9A82DB)),
    )

    val all: List<AppTheme> = listOf(
        AppTheme("midnight", "Midnight", "Deep violet night with a pink glow", true,
            Color(0xFFB69DFF), Color(0xFFFF7AB6), Color(0xFF7CE7FF), Color(0xFF0E0B1A), Color(0xFF17132A),
            listOf(Color(0xFF2A1B5C), Color(0xFF0E0B1A))),
        classic,
        dynamic,
        AppTheme("neon", "Neon Nights", "Synthwave sunset over a palm-lined city", true,
            Color(0xFFFF2E97), Color(0xFF00F0FF), Color(0xFFFFB86C), Color(0xFF0D0221), Color(0xFF1A0B3B),
            listOf(Color(0xFFFF2E97), Color(0xFF7B2CBF), Color(0xFF0D0221)), corner = 14),
        AppTheme("highway", "Desert Highway", "Dusty roads, burnt orange skies", true,
            Color(0xFFF2A541), Color(0xFF6EC5E9), Color(0xFFE76F51), Color(0xFF1E1410), Color(0xFF2B1D16),
            listOf(Color(0xFFE76F51), Color(0xFF6B3A1E), Color(0xFF1E1410)), corner = 10),
        AppTheme("coffee", "Coffeehouse", "Big couch, warm latte, good friends", false,
            Color(0xFF8B4A2B), Color(0xFFE07A3F), Color(0xFF5E8C61), Color(0xFFF5EBDD), Color(0xFFFFF7EC),
            listOf(Color(0xFFE9C9A5), Color(0xFFF5EBDD)), corner = 24),
        AppTheme("cassette", "Retro Cassette", "Mixtapes, mustard and 70s stripes", false,
            Color(0xFFE4572E), Color(0xFF29335C), Color(0xFFF3A712), Color(0xFFF3E9D2), Color(0xFFFFF6E0),
            listOf(Color(0xFFF3A712), Color(0xFFE4572E), Color(0xFFF3E9D2)), corner = 8,
            fontFamily = FontFamily.Monospace),
        AppTheme("cyber", "Cyber Grid", "Acid lime on pitch black", true,
            Color(0xFFC6FF00), Color(0xFFFF0080), Color(0xFF00E5FF), Color(0xFF050505), Color(0xFF111111),
            listOf(Color(0xFF1B3300), Color(0xFF050505)), corner = 4, fontFamily = FontFamily.Monospace),
        AppTheme("vinyl", "Vinyl Noir", "Spinning records, red velvet, gold", true,
            Color(0xFFE63946), Color(0xFFD4AF37), Color(0xFFF1FAEE), Color(0xFF0A0A0A), Color(0xFF161616),
            listOf(Color(0xFF4A0D12), Color(0xFF0A0A0A)), vinyl = true, fontFamily = FontFamily.Serif),
        AppTheme("ocean", "Deep Ocean", "Calm blues and sea-glass greens", true,
            Color(0xFF4FC3F7), Color(0xFF6EE7B7), Color(0xFFFFD166), Color(0xFF021526), Color(0xFF0A2540),
            listOf(Color(0xFF0B4F6C), Color(0xFF021526))),
        AppTheme("forest", "Forest Cabin", "Pine green and campfire amber", true,
            Color(0xFF7BC67E), Color(0xFFE0A458), Color(0xFFB5838D), Color(0xFF0F1A14), Color(0xFF17261D),
            listOf(Color(0xFF1F3B2A), Color(0xFF0F1A14))),
        AppTheme("arcade", "Arcade", "Bright 8-bit energy", true,
            Color(0xFFFFD23F), Color(0xFF3BCEAC), Color(0xFFEE4266), Color(0xFF1A1B41), Color(0xFF25265A),
            listOf(Color(0xFFEE4266), Color(0xFF540D6E), Color(0xFF1A1B41)), corner = 6),
        AppTheme("aurora", "Aurora", "Northern lights in a winter sky", true,
            Color(0xFF7CFFCB), Color(0xFFB388FF), Color(0xFF82B1FF), Color(0xFF0B1021), Color(0xFF141B33),
            listOf(Color(0xFF0F5E4F), Color(0xFF3B1E6E), Color(0xFF0B1021))),
        AppTheme("sakura", "Sakura", "Soft cherry blossom pink", false,
            Color(0xFFD94F7C), Color(0xFF8E7DBE), Color(0xFF5DA9A1), Color(0xFFFFF5F7), Color(0xFFFFFFFF),
            listOf(Color(0xFFFFC2D4), Color(0xFFFFF5F7)), corner = 28),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all.first()
}

val LocalAppTheme = staticCompositionLocalOf { Themes.all.first() }

private fun onColor(c: Color) = if (c.luminance() > 0.5f) Color(0xFF111111) else Color.White

/** Nudges an accent colour until it stands out clearly against the background. */
private fun readable(c: Color, dark: Boolean): Color {
    var out = c
    if (dark) {
        repeat(6) { if (out.luminance() < 0.28f) out = lerp(out, Color.White, 0.25f) }
    } else {
        repeat(6) { if (out.luminance() > 0.38f) out = lerp(out, Color.Black, 0.2f) }
    }
    return out
}

fun AppTheme.scheme(dark: Boolean, amoled: Boolean): ColorScheme {
    val bg = if (dark && amoled) Color.Black else if (isDark == null) (if (dark) Color(0xFF141218) else Color(0xFFFFFBFE)) else background
    val surf = if (dark && amoled) Color(0xFF0B0B0B) else if (isDark == null) (if (dark) Color(0xFF1D1B20) else Color(0xFFFFFBFE)) else surface
    val primary = readable(this.primary, dark)
    val secondary = readable(this.secondary, dark)
    val tertiary = readable(this.tertiary, dark)
    return if (dark) {
        val onBg = Color(0xFFECE6F0)
        darkColorScheme(
            primary = primary, onPrimary = onColor(primary),
            primaryContainer = lerp(surf, primary, 0.30f), onPrimaryContainer = Color.White,
            secondary = secondary, onSecondary = onColor(secondary),
            secondaryContainer = lerp(surf, secondary, 0.25f), onSecondaryContainer = Color.White,
            tertiary = tertiary, onTertiary = onColor(tertiary),
            background = bg, onBackground = onBg,
            surface = surf, onSurface = onBg,
            surfaceVariant = lerp(surf, Color.White, 0.08f), onSurfaceVariant = Color(0xFFC9C3D0),
            surfaceContainer = lerp(surf, Color.White, 0.05f),
            surfaceContainerHigh = lerp(surf, Color.White, 0.09f),
            surfaceContainerHighest = lerp(surf, Color.White, 0.13f),
            surfaceContainerLow = lerp(surf, Color.White, 0.03f),
            surfaceContainerLowest = bg,
            outline = lerp(surf, Color.White, 0.35f), outlineVariant = lerp(surf, Color.White, 0.18f),
        )
    } else {
        val onBg = Color(0xFF1C1B1F)
        lightColorScheme(
            primary = primary, onPrimary = onColor(primary),
            primaryContainer = lerp(Color.White, primary, 0.18f), onPrimaryContainer = lerp(primary, Color.Black, 0.5f),
            secondary = secondary, onSecondary = onColor(secondary),
            secondaryContainer = lerp(Color.White, secondary, 0.18f), onSecondaryContainer = lerp(secondary, Color.Black, 0.5f),
            tertiary = tertiary, onTertiary = onColor(tertiary),
            background = bg, onBackground = onBg,
            surface = surf, onSurface = onBg,
            surfaceVariant = lerp(bg, Color.Black, 0.06f), onSurfaceVariant = Color(0xFF49454F),
            surfaceContainer = lerp(bg, Color.Black, 0.04f),
            surfaceContainerHigh = lerp(bg, Color.Black, 0.07f),
            surfaceContainerHighest = lerp(bg, Color.Black, 0.10f),
            surfaceContainerLow = lerp(bg, Color.Black, 0.02f),
            surfaceContainerLowest = Color.White,
            outline = lerp(bg, Color.Black, 0.40f), outlineVariant = lerp(bg, Color.Black, 0.15f),
        )
    }
}

@Composable
fun ResonanceTheme(themeId: String, darkMode: String, amoled: Boolean, content: @Composable () -> Unit) {
    val theme = Themes.byId(themeId)
    val systemDark = isSystemInDarkTheme()
    val dark = theme.isDark ?: when (darkMode) {
        "light" -> false
        "dark" -> true
        else -> systemDark
    }
    val context = LocalContext.current
    val target = when {
        theme.id == "dynamic" && Build.VERSION.SDK_INT >= 31 -> {
            val s = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (dark && amoled) s.copy(background = Color.Black, surface = Color(0xFF0B0B0B)) else s
        }
        else -> theme.scheme(dark, amoled)
    }
    val effective = if (theme.id == "dynamic" && Build.VERSION.SDK_INT >= 31)
        theme.copy(primary = target.primary, secondary = target.secondary, background = target.background,
            gradient = listOf(target.primaryContainer, target.background))
    else theme.copy(background = target.background)

    // Animate the main colours when switching themes.
    val primary by animateColorAsState(target.primary, tween(500), label = "p")
    val bg by animateColorAsState(target.background, tween(500), label = "bg")
    val surface by animateColorAsState(target.surface, tween(500), label = "s")
    val scheme = target.copy(primary = primary, background = bg, surface = surface)

    val base = Typography()
    val ff = theme.fontFamily
    val typography = base.copy(
        displaySmall = base.displaySmall.copy(fontFamily = ff, fontWeight = FontWeight.Bold),
        headlineLarge = base.headlineLarge.copy(fontFamily = ff, fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontFamily = ff, fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.copy(fontFamily = ff, fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontFamily = ff, fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontFamily = ff, fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontFamily = ff),
        bodyLarge = base.bodyLarge.copy(fontFamily = ff),
        bodyMedium = base.bodyMedium.copy(fontFamily = ff),
        bodySmall = base.bodySmall.copy(fontFamily = ff),
        labelLarge = base.labelLarge.copy(fontFamily = ff, fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontFamily = ff),
        labelSmall = base.labelSmall.copy(fontFamily = ff, fontSize = 11.sp),
    )
    CompositionLocalProvider(LocalAppTheme provides effective.copy(isDark = dark)) {
        MaterialTheme(colorScheme = scheme, typography = typography) {
            // Screens draw on plain Boxes, not Surfaces, so set the default text/icon colour here.
            // Without this, text without an explicit colour falls back to black (unreadable on dark themes).
            CompositionLocalProvider(
                LocalContentColor provides scheme.onBackground,
                content = content,
            )
        }
    }
}

