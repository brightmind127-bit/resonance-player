package com.resonance.player.widget

import com.resonance.player.R

/**
 * Illustrated home-screen widget frames. Each one is a 9-patch: the art keeps its size and only a thin
 * strip in the middle of each edge stretches, so the frame fits any widget size.
 * All sizes are in dp at the frame's natural size; [l]/[t]/[r]/[b] are where the inner panel sits.
 */
data class FrameArt(
    val id: String, val label: String,
    /** Full, medium (70%) and small (50%) versions of the art and its glow. */
    val bases: IntArray, val glows: IntArray, val thumb: Int,
    val w: Float, val h: Float,
    val l: Float, val t: Float, val r: Float, val b: Float,
    /** Width/height of the stretchable strips. */
    val sw: Float, val sh: Float,
) {
    /**
     * Panel insets (dp) for a widget of [wDp] x [hDp] using size [variant] (0 full, 1 medium, 2 small).
     * The frame also shrinks evenly if the widget is smaller than it.
     */
    fun insets(wDp: Float, hDp: Float, variant: Int = 0): FloatArray {
        val v = SCALES[variant]
        val sx = if (wDp > 0) (wDp / ((w - sw) * v)).coerceAtMost(1f) else 1f
        val sy = if (hDp > 0) (hDp / ((h - sh) * v)).coerceAtMost(1f) else 1f
        return floatArrayOf(l * v * sx, t * v * sy, r * v * sx, b * v * sy)
    }

    companion object {
        val SCALES = floatArrayOf(1f, 0.7f, 0.5f)
    }
}

object WidgetFrames {
    val all = listOf(
        FrameArt("f_kraken", "Kraken", intArrayOf(R.drawable.frame_kraken, R.drawable.frame_kraken_m, R.drawable.frame_kraken_s), intArrayOf(R.drawable.frame_kraken_glow, R.drawable.frame_kraken_m_glow, R.drawable.frame_kraken_s_glow), R.drawable.frame_kraken_thumb, 227.5f, 100.5f, 27.6f, 43.9f, 12.4f, 22.1f, 22.8f, 2.2f),
        FrameArt("f_thorn_crown", "Thorn crown", intArrayOf(R.drawable.frame_thorn_crown, R.drawable.frame_thorn_crown_m, R.drawable.frame_thorn_crown_s), intArrayOf(R.drawable.frame_thorn_crown_glow, R.drawable.frame_thorn_crown_m_glow, R.drawable.frame_thorn_crown_s_glow), R.drawable.frame_thorn_crown_thumb, 226.5f, 103.5f, 19.5f, 39.0f, 19.5f, 30.0f, 22.7f, 2.2f),
        FrameArt("f_phantom", "Phantom", intArrayOf(R.drawable.frame_phantom, R.drawable.frame_phantom_m, R.drawable.frame_phantom_s), intArrayOf(R.drawable.frame_phantom_glow, R.drawable.frame_phantom_m_glow, R.drawable.frame_phantom_s_glow), R.drawable.frame_phantom_thumb, 231.0f, 90.8f, 32.6f, 36.2f, 10.9f, 20.1f, 23.1f, 2.2f),
        FrameArt("f_glitch", "Neon glitch", intArrayOf(R.drawable.frame_glitch, R.drawable.frame_glitch_m, R.drawable.frame_glitch_s), intArrayOf(R.drawable.frame_glitch_glow, R.drawable.frame_glitch_m_glow, R.drawable.frame_glitch_s_glow), R.drawable.frame_glitch_thumb, 232.5f, 75.8f, 23.8f, 21.4f, 21.2f, 19.9f, 23.2f, 2.2f),
        FrameArt("f_dragon", "Shadow dragon", intArrayOf(R.drawable.frame_dragon, R.drawable.frame_dragon_m, R.drawable.frame_dragon_s), intArrayOf(R.drawable.frame_dragon_glow, R.drawable.frame_dragon_m_glow, R.drawable.frame_dragon_s_glow), R.drawable.frame_dragon_thumb, 231.0f, 92.5f, 28.7f, 35.8f, 14.8f, 22.2f, 23.1f, 2.2f),
        FrameArt("f_orbit", "Orbit", intArrayOf(R.drawable.frame_orbit, R.drawable.frame_orbit_m, R.drawable.frame_orbit_s), intArrayOf(R.drawable.frame_orbit_glow, R.drawable.frame_orbit_m_glow, R.drawable.frame_orbit_s_glow), R.drawable.frame_orbit_thumb, 230.5f, 90.8f, 24.0f, 34.3f, 19.0f, 21.9f, 23.1f, 2.2f),
        FrameArt("f_bone_chains", "Bones & chains", intArrayOf(R.drawable.frame_bone_chains, R.drawable.frame_bone_chains_m, R.drawable.frame_bone_chains_s), intArrayOf(R.drawable.frame_bone_chains_glow, R.drawable.frame_bone_chains_m_glow, R.drawable.frame_bone_chains_s_glow), R.drawable.frame_bone_chains_thumb, 228.2f, 88.5f, 27.0f, 30.4f, 13.8f, 23.6f, 22.8f, 2.2f),
        FrameArt("f_butterfly", "Butterflies", intArrayOf(R.drawable.frame_butterfly, R.drawable.frame_butterfly_m, R.drawable.frame_butterfly_s), intArrayOf(R.drawable.frame_butterfly_glow, R.drawable.frame_butterfly_m_glow, R.drawable.frame_butterfly_s_glow), R.drawable.frame_butterfly_thumb, 232.5f, 88.5f, 23.6f, 31.3f, 21.4f, 22.7f, 23.2f, 2.2f),
        FrameArt("f_inferno", "Inferno", intArrayOf(R.drawable.frame_inferno, R.drawable.frame_inferno_m, R.drawable.frame_inferno_s), intArrayOf(R.drawable.frame_inferno_glow, R.drawable.frame_inferno_m_glow, R.drawable.frame_inferno_s_glow), R.drawable.frame_inferno_thumb, 235.0f, 92.2f, 32.8f, 30.2f, 14.7f, 27.6f, 23.5f, 2.2f),
        FrameArt("f_tidal_koi", "Tidal koi", intArrayOf(R.drawable.frame_tidal_koi, R.drawable.frame_tidal_koi_m, R.drawable.frame_tidal_koi_s), intArrayOf(R.drawable.frame_tidal_koi_glow, R.drawable.frame_tidal_koi_m_glow, R.drawable.frame_tidal_koi_s_glow), R.drawable.frame_tidal_koi_thumb, 232.0f, 91.5f, 21.0f, 33.4f, 23.5f, 23.6f, 23.2f, 2.2f),
    )
    fun byId(id: String): FrameArt? = all.firstOrNull { it.id == id }
}
