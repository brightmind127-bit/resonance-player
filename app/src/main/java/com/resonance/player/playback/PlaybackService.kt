package com.resonance.player.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.resonance.player.R
import com.resonance.player.data.MusicRepository
import com.resonance.player.data.Prefs
import com.resonance.player.data.UserStore
import com.resonance.player.ui.MainActivity
import com.resonance.player.widget.WidgetActions
import com.resonance.player.widget.WidgetRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlaybackService : MediaSessionService() {

    private lateinit var player: ExoPlayer
    private var session: MediaSession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null
    private var widgetJob: Job? = null
    private var pausedAt = 0L
    private var applyingSpeed = false
    private var lastBookId: String? = null
    private var tickCount = 0

    companion object {
        // Ids are chosen so the panel shows skip-back on the left and forward/close on the right.
        const val CMD_REWIND = "ripple.1_back"
        const val CMD_FORWARD = "ripple.2_forward"
        const val CMD_CLOSE = "ripple.2_close"
        private const val NOTIFICATION_ID = 1001
        private const val START_CHANNEL = "resonance_start"
    }

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(Prefs.skipBackSec.value * 1000L)
            .setSeekForwardIncrementMs(Prefs.skipFwdSec.value * 1000L)
            .build()
        player.skipSilenceEnabled = Prefs.skipSilence.value
        player.addListener(listener)

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val s = MediaSession.Builder(this, player)
            .setCallback(SessionCallback())
            .setSessionActivity(openApp)
            .build()
        s.setCustomLayout(customLayout())
        session = s
        PlaybackExtras.player = player

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().also { it.setSmallIcon(R.drawable.ic_stat_ripple) }
        )
        restoreQueue()
        AudioEffects.attach(player.audioSessionId)
        openSystemEffectSession()
        observeSettings()
        scheduleWidgetUpdate()
        scope.launch { runCatching { com.resonance.player.update.Updater.check(this@PlaybackService) } }
    }

    private fun customLayout(): List<CommandButton> {
        val back = CommandButton.Builder()
            .setDisplayName("Back ${Prefs.skipBackSec.value}s")
            .setIconResId(R.drawable.ic_w_rewind)
            .setSessionCommand(SessionCommand(CMD_REWIND, Bundle.EMPTY))
            .build()
        val second = if (Prefs.notifButtons.value == "back_forward") {
            CommandButton.Builder()
                .setDisplayName("Forward ${Prefs.skipFwdSec.value}s")
                .setIconResId(R.drawable.ic_w_forward)
                .setSessionCommand(SessionCommand(CMD_FORWARD, Bundle.EMPTY))
                .build()
        } else {
            CommandButton.Builder()
                .setDisplayName("Close")
                .setIconResId(R.drawable.ic_w_close)
                .setSessionCommand(SessionCommand(CMD_CLOSE, Bundle.EMPTY))
                .build()
        }
        return listOf(back, second)
    }

    private fun observeSettings() {
        scope.launch { Prefs.skipSilence.flow.collect { player.skipSilenceEnabled = it } }
        scope.launch {
            combine(Prefs.eqEnabled.flow, Prefs.eqBands.flow, Prefs.bassBoost.flow, Prefs.loudness.flow) { _, _, _, _ -> }
                .collect { AudioEffects.apply() }
        }
        scope.launch {
            combine(Prefs.keepPitch.flow, Prefs.pitch.flow) { keep, p -> if (keep) 1f else p }.drop(1).collect { pitch ->
                applyingSpeed = true
                player.playbackParameters = PlaybackParameters(player.playbackParameters.speed, pitch)
                applyingSpeed = false
            }
        }
        scope.launch {
            SleepTimer.endOfTrack.collect { player.pauseAtEndOfMediaItems = it }
        }
        scope.launch {
            combine(Prefs.skipBackSec.flow, Prefs.skipFwdSec.flow, Prefs.notifButtons.flow) { a, b, c -> "$a$b$c" }.drop(1).collect {
                session?.setCustomLayout(customLayout())
            }
        }
    }

    private fun restoreQueue() {
        if (!Prefs.resumeOnStart.value) return
        val saved = QueueStore.load(this) ?: return
        player.setMediaItems(saved.items, saved.index, saved.positionMs)
        player.shuffleModeEnabled = saved.shuffle
        player.repeatMode = saved.repeat
        PlaybackExtras.queueSource.value = saved.source
        player.prepare()
        applySpeedFor(player.currentMediaItem)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == WidgetActions.ACTION) {
            // Started from a home-screen widget: must be in the foreground right away.
            goForegroundNow()
            WidgetActions.handle(this, player, intent)
            // Make Media3 re-post its full notification over the temporary one.
            if (player.mediaItemCount > 0) session?.setCustomLayout(customLayout())
            scope.launch {
                delay(2500)
                if (!player.isPlaying && !player.playWhenReady) {
                    if (player.mediaItemCount == 0) {
                        ServiceCompat.stopForeground(this@PlaybackService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    } else {
                        ServiceCompat.stopForeground(this@PlaybackService, ServiceCompat.STOP_FOREGROUND_DETACH)
                        session?.setCustomLayout(customLayout())
                    }
                }
            }
            return START_NOT_STICKY
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun goForegroundNow() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(START_CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(START_CHANNEL, "Player", NotificationManager.IMPORTANCE_LOW))
        }
        val title = player.currentMediaItem?.mediaMetadata?.title ?: "Ripple"
        val n: Notification = NotificationCompat.Builder(this, START_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_ripple)
            .setContentTitle(title)
            .setSilent(true)
            .setOngoing(true)
            .build()
        runCatching {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, n,
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
            )
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        saveState(flush = true)
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        saveState(flush = true)
        closeSystemEffectSession()
        AudioEffects.release()
        PlaybackExtras.player = null
        scope.cancel()
        session?.run {
            release()
            session = null
        }
        player.removeListener(listener)
        player.release()
        WidgetRenderer.updateAll(this)
        super.onDestroy()
    }

    // ---------------------------------------------------------------- state saving

    private fun saveState(flush: Boolean) {
        saveBookProgress(flush)
        saveQueues()
        WidgetRenderer.saveSnapshot(this, player)
        if (flush) UserStore.saveNow()
    }

    private fun saveQueues() {
        QueueStore.save(this, player)
        MusicContext.save(this)
        PlaylistContext.save(this)
    }

    /** Notification ✕: stop everything and remove the player from the notification panel. */
    private fun closeEverything() {
        player.pause()
        saveState(flush = true)
        SleepTimer.cancel()
        PlaybackExtras.abLoop.value = null
        player.stop()
        player.clearMediaItems()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        runCatching { getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID) }
        WidgetRenderer.updateAll(this)
        stopSelf()
    }

    private fun saveBookProgress(flush: Boolean) {
        val (bookId, idx) = MediaIds.parseBook(player.currentMediaItem?.mediaId) ?: return
        UserStore.saveBookProgress(bookId, idx, player.currentPosition.coerceAtLeast(0), flush)
    }

    private fun applySpeedFor(item: MediaItem?) {
        val book = MediaIds.parseBook(item?.mediaId)?.let { UserStore.findBook(it.first) }
        val speed = book?.speed ?: Prefs.musicSpeed.value
        val pitch = if (Prefs.keepPitch.value) 1f else Prefs.pitch.value
        if (player.playbackParameters.speed != speed || player.playbackParameters.pitch != pitch) {
            applyingSpeed = true
            player.playbackParameters = PlaybackParameters(speed, pitch)
            applyingSpeed = false
        }
        lastBookId = book?.id
    }

    // ---------------------------------------------------------------- ticking

    private fun startTicker() {
        if (tickJob?.isActive == true) return
        tickJob = scope.launch {
            while (isActive) {
                val loop = PlaybackExtras.abLoop.value
                delay(if (loop != null) 100 else 1000)
                tick()
            }
        }
    }

    private fun tick() {
        tickCount++
        val loop = PlaybackExtras.abLoop.value
        val current = player.currentMediaItem
        if (loop != null && current?.mediaId == loop.mediaId && loop.endMs != null) {
            if (player.currentPosition >= loop.endMs) player.seekTo(loop.startMs)
        }
        SleepTimer.tick(player)
        if (tickCount % 10 == 0 || loop == null) saveBookProgress(flush = false)
        if (tickCount % 150 == 0) saveQueues() // ~every 15s with loop, else 150s
        if (tickCount % 1800 == 0) scope.launch { runCatching { com.resonance.player.update.Updater.check(this@PlaybackService, minIntervalMs = 10 * 60_000L) } }
        if (tickCount % 5 == 0) scheduleWidgetUpdate() // keeps the widget play bar and marker moving
    }

    private fun scheduleWidgetUpdate() {
        widgetJob?.cancel()
        widgetJob = scope.launch {
            delay(250)
            WidgetRenderer.updateAll(this@PlaybackService)
        }
    }

    // ---------------------------------------------------------------- listener

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                val book = MediaIds.parseBook(player.currentMediaItem?.mediaId)
                val rewind = Prefs.bookAutoRewindSec.value * 1000L
                if (book != null && pausedAt > 0 && rewind > 0 && System.currentTimeMillis() - pausedAt > 4000) {
                    player.seekTo((player.currentPosition - rewind).coerceAtLeast(0))
                }
                pausedAt = 0
                startTicker()
            } else {
                pausedAt = System.currentTimeMillis()
                tickJob?.cancel()
                saveState(flush = true)
            }
            scheduleWidgetUpdate()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            MediaIds.songKey(mediaItem)?.let { UserStore.recordPlay(it) }
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && SleepTimer.endOfTrack.value) {
                SleepTimer.consumeEndOfTrack()
            }
            val bookId = MediaIds.parseBook(mediaItem?.mediaId)?.first
            if (bookId != lastBookId || bookId == null) applySpeedFor(mediaItem)
            PlaybackExtras.abLoop.value?.let { if (it.mediaId != mediaItem?.mediaId) PlaybackExtras.abLoop.value = null }
            if (bookId != null) saveBookProgress(flush = true)
            saveQueues()
            scheduleWidgetUpdate()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                SleepTimer.consumeEndOfTrack()
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            if (applyingSpeed) return
            val book = MediaIds.parseBook(player.currentMediaItem?.mediaId)
            if (book != null) UserStore.setBookSpeed(book.first, playbackParameters.speed)
            else Prefs.musicSpeed.set(playbackParameters.speed)
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            AudioEffects.attach(audioSessionId)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = scheduleWidgetUpdate()
        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = scheduleWidgetUpdate()
    }

    private fun openSystemEffectSession() {
        runCatching {
            sendBroadcast(Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            })
        }
    }

    private fun closeSystemEffectSession() {
        runCatching {
            sendBroadcast(Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            })
        }
    }

    // ---------------------------------------------------------------- session callback

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_REWIND, Bundle.EMPTY))
                .add(SessionCommand(CMD_FORWARD, Bundle.EMPTY))
                .add(SessionCommand(CMD_CLOSE, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession, controller: MediaSession.ControllerInfo, customCommand: SessionCommand, args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                CMD_REWIND -> player.seekTo((player.currentPosition - Prefs.skipBackSec.value * 1000L).coerceAtLeast(0))
                CMD_FORWARD -> seekForward(player)
                CMD_CLOSE -> closeEverything()
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(mediaItems.map { MediaIds.resolve(it) }.toMutableList())

        override fun onPlaybackResumption(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val saved = QueueStore.load(this@PlaybackService)
            if (saved == null) {
                // Nothing saved yet: shuffle the whole collection.
                val songs = MusicRepository.library.value.songs
                if (songs.isEmpty()) return Futures.immediateFailedFuture(IllegalStateException("No queue"))
                val items = songs.shuffled().take(500).map { MediaIds.song(it) }
                return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(items, 0, 0))
            }
            PlaybackExtras.queueSource.value = saved.source
            return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(saved.items, saved.index, saved.positionMs))
        }
    }
}

fun seekForward(player: Player) {
    val target = player.currentPosition + Prefs.skipFwdSec.value * 1000L
    val dur = player.duration
    if (dur != C.TIME_UNSET && target >= dur) player.seekToNextMediaItem() else player.seekTo(target)
}

fun seekBackward(player: Player) {
    player.seekTo((player.currentPosition - Prefs.skipBackSec.value * 1000L).coerceAtLeast(0))
}
