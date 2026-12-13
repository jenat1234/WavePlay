package com.waveplay.app.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.waveplay.app.data.model.AudioTrack
import com.waveplay.app.util.ArtworkBytesHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlayerUiState(
    val currentTrack: AudioTrack? = null,
    val queue: List<AudioTrack> = emptyList(),
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f
)

class PlayerController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var artworkJob: Job? = null
    private var currentTrackMap: Map<Long, AudioTrack> = emptyMap()

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    fun connect() {
        if (controller != null) return
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        future.addListener(
            {
                runCatching {
                    val mc = future.get()
                    controller = mc
                    attachListener(mc)
                    syncFromController(mc)
                    startProgressLoop()
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun updateTrackCatalog(tracks: List<AudioTrack>) {
        currentTrackMap = tracks.associateBy { it.id }
        val activeId = controller?.currentMediaItem?.mediaId?.toLongOrNull()
        if (activeId != null) {
            _uiState.value = _uiState.value.copy(currentTrack = currentTrackMap[activeId])
        }
    }

    fun playQueue(tracks: List<AudioTrack>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        currentTrackMap = (currentTrackMap + tracks.associateBy { it.id })

        val mc = controller ?: run {
            connect()
            return
        }

        artworkJob?.cancel()
        artworkJob = scope.launch {
            val activeTrack = tracks[safeIndex]
            val activeArtBytes = withContext(Dispatchers.IO) {
                ArtworkBytesHelper.loadNotificationArtworkBytes(context, activeTrack.contentUri)
            }

            val mediaItems = tracks.mapIndexed { idx, track ->
                val metaBuilder = MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)

                if (idx == safeIndex) {
                    metaBuilder.setArtworkData(activeArtBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                }

                MediaItem.Builder()
                    .setMediaId(track.id.toString())
                    .setUri(track.contentUri)
                    .setMediaMetadata(metaBuilder.build())
                    .build()
            }

            mc.setMediaItems(mediaItems, safeIndex, 0L)
            mc.prepare()
            mc.play()
            _uiState.value = _uiState.value.copy(
                queue = tracks,
                currentTrack = activeTrack,
                durationMs = activeTrack.durationMs,
                currentPositionMs = 0L,
                isPlaying = true
            )
        }
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) {
            mc.pause()
        } else {
            if (mc.playbackState == Player.STATE_IDLE && mc.mediaItemCount > 0) {
                mc.prepare()
            }
            mc.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val mc = controller ?: return
        val safePos = positionMs.coerceIn(0L, mc.duration.coerceAtLeast(0L))
        mc.seekTo(safePos)
        _uiState.value = _uiState.value.copy(currentPositionMs = safePos)
    }

    fun skipNext() {
        val mc = controller ?: return
        if (mc.hasNextMediaItem()) {
            mc.seekToNextMediaItem()
        } else if (mc.mediaItemCount > 0) {
            mc.seekTo(0, 0L)
        }
    }

    fun skipPrevious() {
        val mc = controller ?: return
        if (mc.currentPosition > 3_000L) {
            mc.seekTo(0L)
        } else if (mc.hasPreviousMediaItem()) {
            mc.seekToPreviousMediaItem()
        } else {
            mc.seekTo(0L)
        }
    }

    fun toggleShuffle() {
        val mc = controller ?: return
        mc.shuffleModeEnabled = !mc.shuffleModeEnabled
        _uiState.value = _uiState.value.copy(shuffleEnabled = mc.shuffleModeEnabled)
    }

    fun cycleRepeatMode() {
        val mc = controller ?: return
        mc.repeatMode = when (mc.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        _uiState.value = _uiState.value.copy(repeatMode = mc.repeatMode)
    }

    fun setPlaybackSpeed(speed: Float) {
        val mc = controller ?: return
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mc.setPlaybackSpeed(clamped)
        _uiState.value = _uiState.value.copy(playbackSpeed = clamped)
    }

    private fun attachListener(mc: MediaController) {
        mc.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncFromController(mc)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncFromController(mc)
                if (mediaItem != null && mediaItem.mediaMetadata.artworkData == null) {
                    val idx = mc.currentMediaItemIndex
                    val uri = mediaItem.localConfiguration?.uri
                    scope.launch {
                        val bytes = withContext(Dispatchers.IO) {
                            ArtworkBytesHelper.loadNotificationArtworkBytes(context, uri)
                        }
                        if (mc.currentMediaItemIndex == idx) {
                            val updatedMeta = mediaItem.mediaMetadata.buildUpon()
                                .setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                                .build()
                            mc.replaceMediaItem(
                                idx,
                                mediaItem.buildUpon().setMediaMetadata(updatedMeta).build()
                            )
                        }
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                syncFromController(mc)
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _uiState.value = _uiState.value.copy(shuffleEnabled = shuffleModeEnabled)
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                _uiState.value = _uiState.value.copy(repeatMode = repeatMode)
            }
        })
    }

    private fun syncFromController(mc: MediaController) {
        val mediaId = mc.currentMediaItem?.mediaId?.toLongOrNull()
        val resolvedTrack = mediaId?.let { currentTrackMap[it] } ?: _uiState.value.currentTrack
        val duration = mc.duration.takeIf { it > 0L } ?: resolvedTrack?.durationMs ?: 0L
        _uiState.value = _uiState.value.copy(
            currentTrack = resolvedTrack,
            isPlaying = mc.isPlaying,
            currentPositionMs = mc.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
            shuffleEnabled = mc.shuffleModeEnabled,
            repeatMode = mc.repeatMode,
            playbackSpeed = mc.playbackParameters.speed
        )
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null && mc.isPlaying) {
                    val dur = mc.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
                    _uiState.value = _uiState.value.copy(
                        currentPositionMs = mc.currentPosition.coerceAtLeast(0L),
                        durationMs = dur
                    )
                }
                delay(400L)
            }
        }
    }

    fun release() {
        artworkJob?.cancel()
        progressJob?.cancel()
        progressJob = null
        controller?.release()
        controller = null
    }
}
