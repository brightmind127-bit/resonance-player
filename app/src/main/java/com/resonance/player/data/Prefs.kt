package com.resonance.player.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A single persisted setting exposed as a StateFlow. */
class Pref<T>(
    private val key: String,
    private val default: T,
    private val read: SharedPreferences.(String, T) -> T,
    private val write: SharedPreferences.Editor.(String, T) -> Unit,
) {
    private lateinit var sp: SharedPreferences
    private val _flow = MutableStateFlow(default)
    val flow: StateFlow<T> get() = _flow.asStateFlow()
    val value: T get() = _flow.value

    fun attach(prefs: SharedPreferences) {
        sp = prefs
        _flow.value = prefs.read(key, default)
    }

    fun set(v: T) {
        _flow.value = v
        if (::sp.isInitialized) {
            val e = sp.edit()
            e.write(key, v)
            e.apply()
        }
    }
}

private fun boolPref(k: String, d: Boolean) = Pref<Boolean>(k, d, { key, def -> getBoolean(key, def) }, { key, v -> putBoolean(key, v) })
private fun intPref(k: String, d: Int) = Pref<Int>(k, d, { key, def -> getInt(key, def) }, { key, v -> putInt(key, v) })
private fun floatPref(k: String, d: Float) = Pref<Float>(k, d, { key, def -> getFloat(key, def) }, { key, v -> putFloat(key, v) })
private fun strPref(k: String, d: String) = Pref<String>(k, d, { key, def -> getString(key, def) ?: def }, { key, v -> putString(key, v) })
private fun setPref(k: String) = Pref<Set<String>>(k, emptySet(),
    { key, def -> getStringSet(key, def)?.toSet() ?: def }, { key, v -> putStringSet(key, v) })

object Prefs {
    val themeId = strPref("theme", "midnight")
    val darkMode = strPref("dark_mode", "system") // system | light | dark
    val amoled = boolPref("amoled", false)
    val artTint = boolPref("art_tint", true) // tint Now Playing with album colours

    val skipBackSec = intPref("skip_back", 10)
    val skipFwdSec = intPref("skip_fwd", 10)
    val bookAutoRewindSec = intPref("book_rewind", 3)
    val musicSpeed = floatPref("music_speed", 1f)
    val keepPitch = boolPref("keep_pitch", true)
    val pitch = floatPref("pitch", 1f)
    val skipSilence = boolPref("skip_silence", false)
    val resumeOnStart = boolPref("resume_on_start", true)
    val pauseOnZeroVolume = boolPref("pause_zero_vol", false)
    val swipeMiniPlayer = boolPref("swipe_mini", true)
    val doubleTapSeek = boolPref("double_tap_seek", true)
    val haptics = boolPref("haptics", true)
    val showVisualizer = boolPref("visualizer", true)
    val vinylArt = boolPref("vinyl_art", false)

    val minDurationSec = intPref("min_duration", 10)
    val excludedFolders = setPref("excluded_folders")
    val songSort = strPref("song_sort", SongSort.TITLE.name)
    val albumGrid = boolPref("album_grid", true)

    val eqEnabled = boolPref("eq_enabled", false)
    val eqPreset = intPref("eq_preset", -1)
    val eqBands = strPref("eq_bands", "")
    val bassBoost = intPref("bass_boost", 0) // 0..1000
    val loudness = intPref("loudness", 0) // millibels 0..1500

    val sleepFadeOut = boolPref("sleep_fade", true)
    val notifButtons = strPref("notif_buttons", "back_close") // back_close | back_forward

    private val all = listOf(
        themeId, darkMode, amoled, artTint, skipBackSec, skipFwdSec, bookAutoRewindSec, musicSpeed, keepPitch,
        pitch, skipSilence, resumeOnStart, pauseOnZeroVolume, swipeMiniPlayer, doubleTapSeek, haptics,
        showVisualizer, vinylArt, minDurationSec, excludedFolders, songSort, albumGrid, eqEnabled, eqPreset,
        eqBands, bassBoost, loudness, sleepFadeOut, notifButtons,
    )

    fun init(context: Context) {
        val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        all.forEach { it.attach(sp) }
    }
}
