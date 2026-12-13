package com.waveplay.app.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.waveplay.app.MainActivity
import com.waveplay.app.WavePlayApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var playtimeJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as WavePlayApplication

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                app.equalizerManager.bindToAudioSession(audioSessionId)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && exoPlayer.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    app.equalizerManager.bindToAudioSession(exoPlayer.audioSessionId)
                }
                if (playbackState == Player.STATE_ENDED) {
                    app.sleepTimerManager.onTrackEndedOrTransitioned()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    val pausedBySleep = app.sleepTimerManager.onTrackEndedOrTransitioned()
                    if (pausedBySleep) return
                }
                val trackId = mediaItem?.mediaId?.toLongOrNull() ?: return
                serviceScope.launch {
                    app.repository.recordRecentPlay(trackId)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    startPlaytimeTracker(app)
                } else {
                    playtimeJob?.cancel()
                    playtimeJob = null
                }
            }
        })

        app.sleepTimerManager.onFadeVolume = { vol ->
            exoPlayer.volume = vol
        }
        app.sleepTimerManager.onSleepTriggered = {
            exoPlayer.pause()
            exoPlayer.volume = 1f
        }

        val sessionActivityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            sessionActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(pendingIntent)
            .build()

        player = exoPlayer
    }

    private fun startPlaytimeTracker(app: WavePlayApplication) {
        playtimeJob?.cancel()
        playtimeJob = serviceScope.launch {
            while (isActive) {
                delay(5_000L)
                app.preferences.addPlaytimeSeconds(5L)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        playtimeJob?.cancel()
        val app = application as WavePlayApplication
        app.sleepTimerManager.onFadeVolume = null
        app.sleepTimerManager.onSleepTriggered = null
        app.equalizerManager.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        player = null
        serviceScope.cancel()
        super.onDestroy()
    }
}
