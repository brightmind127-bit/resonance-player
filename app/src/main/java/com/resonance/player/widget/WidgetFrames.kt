package com.resonance.player.widget

import com.resonance.player.R

/**
 * Illustrated home-screen widget frames. Each one is a 9-patch: the art keeps its size and only a thin
 * strip in the middle of each edge stretches, so the frame fits any widget size.
 * All sizes are in dp at the frame's natural size; [l]/[t]/[r]/[b] are where the inner panel sits.
 */
data class FrameArt(
    val id: String, val label: String,
    val base: Int, val glow: Int, val thumb: Int,
    val w: Float, val h: Float,
    val l: Float, val t: Float, val r: Float, val b: Float,
    /** Width/height of the stretchable strips. */
    val sw: Float, val sh: Float,
) {
    /** Panel insets (dp) for a widget of [wDp] x [hDp]; the frame shrinks evenly if the widget is smaller than it. */
    fun insets(wDp: Float, hDp: Float): FloatArray {
        val sx = if (wDp > 0) (wDp / (w - sw)).coerceAtMost(1f) else 1f
        val sy = if (hDp > 0) (hDp / (h - sh)).coerceAtMost(1f) else 1f
        return floatArrayOf(l * sx, t * sy, r * sx, b * sy)
    }
}

object WidgetFrames {
    val all = listOf(
        FrameArt("f_kraken", "Kraken", R.drawable.frame_kraken, R.drawable.frame_kraken_glow, R.drawable.frame_kraken_thumb, 227.5f, 100.5f, 27.6f, 43.9f, 12.4f, 22.1f, 22.8f, 2.2f),
        FrameArt("f_thorn_crown", "Thorn crown", R.drawable.frame_thorn_crown, R.drawable.frame_thorn_crown_glow, R.drawable.frame_thorn_crown_thumb, 226.5f, 103.5f, 19.5f, 39.0f, 19.5f, 30.0f, 22.7f, 2.2f),
        FrameArt("f_phantom", "Phantom", R.drawable.frame_phantom, R.drawable.frame_phantom_glow, R.drawable.frame_phantom_thumb, 231.0f, 90.8f, 32.6f, 36.2f, 10.9f, 20.1f, 23.1f, 2.2f),
        FrameArt("f_glitch", "Neon glitch", R.drawable.frame_glitch, R.drawable.frame_glitch_glow, R.drawable.frame_glitch_thumb, 232.5f, 75.8f, 23.8f, 21.4f, 21.2f, 19.9f, 23.2f, 2.2f),
        FrameArt("f_dragon", "Shadow dragon", R.drawable.frame_dragon, R.drawable.frame_dragon_glow, R.drawable.frame_dragon_thumb, 231.0f, 92.5f, 28.7f, 35.8f, 14.8f, 22.2f, 23.1f, 2.2f),
        FrameArt("f_orbit", "Orbit", R.drawable.frame_orbit, R.drawable.frame_orbit_glow, R.drawable.frame_orbit_thumb, 230.5f, 90.8f, 24.0f, 34.3f, 19.0f, 21.9f, 23.1f, 2.2f),
        FrameArt("f_bone_chains", "Bones & chains", R.drawable.frame_bone_chains, R.drawable.frame_bone_chains_glow, R.drawable.frame_bone_chains_thumb, 228.2f, 88.5f, 27.0f, 30.4f, 13.8f, 23.6f, 22.8f, 2.2f),
        FrameArt("f_butterfly", "Butterflies", R.drawable.frame_butterfly, R.drawable.frame_butterfly_glow, R.drawable.frame_butterfly_thumb, 232.5f, 88.5f, 23.6f, 31.3f, 21.4f, 22.7f, 23.2f, 2.2f),
        FrameArt("f_inferno", "Inferno", R.drawable.frame_inferno, R.drawable.frame_inferno_glow, R.drawable.frame_inferno_thumb, 235.0f, 92.2f, 32.8f, 30.2f, 14.7f, 27.6f, 23.5f, 2.2f),
        FrameArt("f_tidal_koi", "Tidal koi", R.drawable.frame_tidal_koi, R.drawable.frame_tidal_koi_glow, R.drawable.frame_tidal_koi_thumb, 232.0f, 91.5f, 21.0f, 33.4f, 23.5f, 23.6f, 23.2f, 2.2f),
    )
    fun byId(id: String): FrameArt? = all.firstOrNull { it.id == id }
}
