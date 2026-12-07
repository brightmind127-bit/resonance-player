package com.resonance.player

import android.app.Application
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.Prefs
import com.resonance.player.data.UserStore

class ResonanceApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        UserStore.init(this)
        com.resonance.player.data.CoverStore.init(this)
        MusicRepository.init(this)
    }
}
