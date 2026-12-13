package com.waveplay.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waveplay.app.data.model.AudioTrack
import com.waveplay.app.data.repository.AudioRepository
import com.waveplay.app.player.EqualizerManager
import com.waveplay.app.player.EqualizerState
import com.waveplay.app.player.PlayerController
import com.waveplay.app.player.PlayerUiState
import com.waveplay.app.player.SleepTimerManager
import com.waveplay.app.player.SleepTimerState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class PlayerViewModel(
    private val playerController: PlayerController,
    private val sleepTimerManager: SleepTimerManager,
    private val equalizerManager: EqualizerManager,
    private val repository: AudioRepository
) : ViewModel() {

    val playerState: StateFlow<PlayerUiState> = playerController.uiState
    val sleepTimerState: StateFlow<SleepTimerState> = sleepTimerManager.state
    val equalizerState: StateFlow<EqualizerState> = equalizerManager.state

    fun togglePlayPause() = playerController.togglePlayPause()
    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)
    fun skipNext() = playerController.skipNext()
    fun skipPrevious() = playerController.skipPrevious()
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float) = playerController.setPlaybackSpeed(speed)

    fun startSleepCountdown(minutes: Int) = sleepTimerManager.startCountdown(minutes)
    fun startSleepEndOfTrack() = sleepTimerManager.startEndOfTrack()
    fun cancelSleepTimer() = sleepTimerManager.cancel()

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch {
            repository.toggleFavorite(trackId)
        }
    }

    fun observeLyricsForTrack(track: AudioTrack?): Flow<String?> {
        if (track == null) return flow { emit(null) }
        return repository.observeSavedLyrics(track.id).map { saved ->
            if (!saved.isNullOrBlank()) {
                saved
            } else {
                repository.findLocalLyricsFile(track)
            }
        }
    }

    fun saveLyrics(trackId: Long, text: String) {
        viewModelScope.launch {
            repository.saveLyrics(trackId, text)
        }
    }
}
