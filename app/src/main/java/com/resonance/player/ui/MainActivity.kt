package com.resonance.player.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.Prefs
import com.resonance.player.playback.PlayerConnection
import com.resonance.player.ui.components.EmptyState
import com.resonance.player.ui.components.LocalUi
import com.resonance.player.ui.components.MiniPlayer
import com.resonance.player.ui.components.NowPlayingScreen
import com.resonance.player.ui.components.UiHost
import com.resonance.player.ui.components.rememberUiActions
import com.resonance.player.ui.screens.AlbumDetailScreen
import com.resonance.player.ui.screens.ArtistDetailScreen
import com.resonance.player.ui.screens.BookDetailScreen
import com.resonance.player.ui.screens.EqualizerScreen
import com.resonance.player.ui.screens.FolderDetailScreen
import com.resonance.player.ui.screens.HomeScreen
import com.resonance.player.ui.screens.LibrariesTab
import com.resonance.player.ui.screens.LibraryDetailScreen
import com.resonance.player.ui.screens.MusicTab
import com.resonance.player.ui.screens.PlaylistDetailScreen
import com.resonance.player.ui.screens.PlaylistsTab
import com.resonance.player.ui.screens.SearchScreen
import com.resonance.player.ui.screens.SettingsScreen
import com.resonance.player.ui.screens.SongPickerScreen
import com.resonance.player.ui.screens.ThemePickerScreen
import com.resonance.player.ui.theme.ResonanceTheme
import com.resonance.player.util.FileMeta
import com.resonance.player.update.Updater
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_PLAYER = "open_player"
        const val EXTRA_SHOW_UPDATE = "show_update"
    }

    private val nav = Navigator()
    private val hasAudioPermission = mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        checkPermission()
    }

    private val audioPermission =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        PlayerConnection.connect(this)
        checkPermission()
        if (!hasAudioPermission.value) requestPermissions()
        // New app session: show the update popup again unless that version was skipped for good.
        Updater.closedThisSession.value = null
        lifecycleScope.launch { Updater.check(this@MainActivity, minIntervalMs = 0) } // right away on launch
        handleIntent(intent)

        setContent {
            val themeId by Prefs.themeId.flow.collectAsState()
            val darkMode by Prefs.darkMode.flow.collectAsState()
            val amoled by Prefs.amoled.flow.collectAsState()
            ResonanceTheme(themeId, darkMode, amoled) {
                val ui = rememberUiActions()
                CompositionLocalProvider(LocalNav provides nav, LocalUi provides ui) {
                    AppRoot(hasAudioPermission.value) { requestPermissions() }
                }
            }
        }
    }

    private fun requestPermissions() {
        val perms = mutableListOf(audioPermission)
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        permissionLauncher.launch(perms.toTypedArray())
    }

    private fun checkPermission() {
        val granted = ContextCompat.checkSelfPermission(this, audioPermission) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission.value = granted
        if (granted) {
            MusicRepository.refresh()
            MusicRepository.watchChanges()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_OPEN_PLAYER, false)) nav.playerOpen.value = true
        if (intent.getBooleanExtra(EXTRA_SHOW_UPDATE, false)) {
            Updater.closedThisSession.value = null
            lifecycleScope.launch { Updater.check(this@MainActivity, force = true, notify = false) }
        }
        if (intent.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            val name = runCatching { FileMeta.displayName(this, uri).substringBeforeLast('.') }.getOrDefault("Audio")
            val meta = runCatching { FileMeta.read(this, uri) }.getOrNull()
            PlayerConnection.playUri(this, uri, meta?.title ?: name, meta?.artist)
            nav.playerOpen.value = true
        }
    }

    override fun onStart() {
        super.onStart()
        // Also check whenever you come back to the app (at most every 2 minutes).
        lifecycleScope.launch { Updater.check(this@MainActivity) }
    }

    override fun onStop() {
        super.onStop()
        com.resonance.player.data.UserStore.saveNow()
    }
}

@Composable
private fun AppRoot(hasPermission: Boolean, onRequestPermission: () -> Unit) {
    val nav = LocalNav.current
    val ui = LocalUi.current
    val state by PlayerConnection.state.collectAsState()
    val playerOpen = nav.playerOpen.value
    val atRoot = nav.stack.size == 1

    val selecting = ui.selected.isNotEmpty()
    LaunchedEffect(nav.current, nav.tab.value, playerOpen) { ui.clearSelection() }
    BackHandler(enabled = selecting || playerOpen || !atRoot || nav.tab.value != Tab.HOME) {
        when {
            selecting -> ui.clearSelection()
            playerOpen -> nav.playerOpen.value = false
            !atRoot -> nav.pop()
            else -> nav.tab.value = Tab.HOME
        }
    }
    LaunchedEffect(state.current == null) { if (state.current == null) nav.playerOpen.value = false }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
      // Content and bottom bars are stacked, so the bars never cover the list underneath.
      Column(Modifier.fillMaxSize()) {
       Box(Modifier.weight(1f).fillMaxWidth()) {
        AnimatedContent(
            targetState = nav.current,
            transitionSpec = {
                val fwd = nav.forward
                (slideInHorizontally(tween(320)) { if (fwd) it / 3 else -it / 3 } + fadeIn(tween(320))) togetherWith
                    (slideOutHorizontally(tween(320)) { if (fwd) -it / 4 else it / 4 } + fadeOut(tween(200)))
            },
            label = "screens",
        ) { screen ->
            when (screen) {
                Screen.Tabs -> Tabs(hasPermission, onRequestPermission)
                is Screen.AlbumDetail -> AlbumDetailScreen(screen.id)
                is Screen.ArtistDetail -> ArtistDetailScreen(screen.name)
                is Screen.FolderDetail -> FolderDetailScreen(screen.path)
                is Screen.PlaylistDetail -> PlaylistDetailScreen(screen.id)
                is Screen.LibraryDetail -> LibraryDetailScreen(screen.id)
                is Screen.BookDetail -> BookDetailScreen(screen.id)
                is Screen.SongPicker -> SongPickerScreen(screen.purpose)
                Screen.Search -> SearchScreen()
                Screen.Settings -> SettingsScreen()
                Screen.Equalizer -> EqualizerScreen()
                Screen.ThemePicker -> ThemePickerScreen()
            }
        }
        SnackbarHost(ui.snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
       }

        Column(Modifier.fillMaxWidth()) {
            val miniVisible = state.current != null && !playerOpen && !selecting
            AnimatedVisibility(
                miniVisible,
                enter = slideInVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                MiniPlayer(if (atRoot) Modifier else Modifier.navigationBarsPadding()) { nav.playerOpen.value = true }
            }
            AnimatedVisibility(selecting, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                com.resonance.player.ui.components.SelectionBar()
            }
            AnimatedVisibility(atRoot && !selecting, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f)) {
                    Tab.entries.forEach { t ->
                        val icon: ImageVector = when (t) {
                            Tab.HOME -> Icons.Rounded.Home
                            Tab.MUSIC -> Icons.Rounded.LibraryMusic
                            Tab.PLAYLISTS -> Icons.AutoMirrored.Rounded.QueueMusic
                            Tab.LIBRARIES -> Icons.Rounded.AutoStories
                            Tab.SETTINGS -> Icons.Rounded.Settings
                        }
                        NavigationBarItem(
                            selected = nav.tab.value == t,
                            onClick = { nav.tab.value = t },
                            icon = { Icon(icon, t.label) },
                            label = { Text(t.label, maxLines = 1, softWrap = false) },
                            alwaysShowLabel = true,
                        )
                    }
                }
            }
            // Detail screens with nothing at the bottom still keep clear of the gesture/nav bar.
            if (!atRoot && !miniVisible && !selecting) Spacer(Modifier.navigationBarsPadding())
        }
      }

        AnimatedVisibility(
            playerOpen && state.current != null,
            enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(),
            exit = slideOutVertically(tween(280)) { it } + fadeOut(tween(280)),
        ) {
            NowPlayingScreen(onClose = { nav.playerOpen.value = false })
        }
        UiHost()
        com.resonance.player.ui.components.UpdatePopupHost()
    }
}

@Composable
private fun Tabs(hasPermission: Boolean, onRequestPermission: () -> Unit) {
    val nav = LocalNav.current
    if (!hasPermission) {
        Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
            EmptyState(Icons.Rounded.LockOpen, "Let Ripple see your music",
                "Allow access to audio files so your songs, albums and audiobooks show up. Nothing leaves your phone.") {
                Button(onClick = onRequestPermission) { Text("Allow access") }
            }
        }
        return
    }
    AnimatedContent(
        nav.tab.value,
        transitionSpec = { (fadeIn(tween(220)) + scaleIn(initialScale = 0.98f)) togetherWith (fadeOut(tween(150)) + scaleOut(targetScale = 1.02f)) },
        label = "tabs",
    ) { tab ->
        when (tab) {
            Tab.HOME -> HomeScreen()
            Tab.MUSIC -> MusicTab()
            Tab.PLAYLISTS -> PlaylistsTab()
            Tab.LIBRARIES -> LibrariesTab()
            Tab.SETTINGS -> SettingsScreen(showBack = false)
        }
    }
}
