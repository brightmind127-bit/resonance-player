package com.resonance.player.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf

sealed interface Screen {
    data object Tabs : Screen
    data class AlbumDetail(val id: Long) : Screen
    data class ArtistDetail(val name: String) : Screen
    data class FolderDetail(val path: String) : Screen
    /** User playlist id, or one of the SMART_* ids. */
    data class PlaylistDetail(val id: String) : Screen
    data class LibraryDetail(val id: String) : Screen
    data class BookDetail(val id: String) : Screen
    data class SongPicker(val purpose: PickPurpose) : Screen
    data object Search : Screen
    data object Settings : Screen
    data object Equalizer : Screen
    data object ThemePicker : Screen
}

sealed interface PickPurpose {
    data class AddToPlaylist(val playlistId: String) : PickPurpose
    data class NewBook(val libraryId: String) : PickPurpose
}

const val SMART_FAVORITES = "smart:favorites"
const val SMART_RECENT_ADDED = "smart:recent_added"
const val SMART_MOST_PLAYED = "smart:most_played"
const val SMART_RECENT_PLAYED = "smart:recent_played"

enum class Tab(val label: String) { HOME("Home"), MUSIC("Music"), PLAYLISTS("Playlists"), LIBRARIES("Libraries"), SETTINGS("Settings") }

class Navigator {
    val stack = mutableStateListOf<Screen>(Screen.Tabs)
    val tab = mutableStateOf(Tab.HOME)
    val musicPage = mutableStateOf(0)
    val playerOpen = mutableStateOf(false)
    /** Incremented on every push so transitions know the direction. */
    var forward = true
        private set

    val current: Screen get() = stack.last()

    fun push(s: Screen) {
        forward = true
        stack.add(s)
    }

    fun pop(): Boolean {
        if (stack.size <= 1) return false
        forward = false
        stack.removeAt(stack.lastIndex)
        return true
    }

    fun home(tab: Tab) {
        forward = false
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        this.tab.value = tab
    }
}

val LocalNav = staticCompositionLocalOf { Navigator() }
