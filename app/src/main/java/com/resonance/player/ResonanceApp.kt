package com.resonance.player

import android.app.Application
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.Prefs
import com.resonance.player.data.UserStore
import com.resonance.player.widget.WidgetRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class ResonanceApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        UserStore.init(this)
        com.resonance.player.data.CoverStore.init(this)
        MusicRepository.init(this)
        runCatching { com.resonance.player.update.UpdateWorker.schedule(this) }

        // Refresh widgets when libraries, books or playlists are added, renamed or removed,
        // so a widget whose item was removed shows "Tap to choose" right away.
        scope.launch {
            UserStore.data
                .map { d ->
                    d.libraries.joinToString("|") { l -> l.id + l.name + l.books.joinToString(",") { it.id + it.name } } +
                        "#" + d.playlists.joinToString("|") { it.id + it.name + it.items.size }
                }
                .distinctUntilChanged()
                .drop(1)
                .collect { WidgetRenderer.updateAll(this@ResonanceApp) }
        }
    }
}
