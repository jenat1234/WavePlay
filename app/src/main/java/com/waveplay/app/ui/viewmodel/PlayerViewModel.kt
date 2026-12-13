package com.waveplay.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waveplay.app.data.repository.AudioRepository
import com.waveplay.app.player.EqualizerManager
import com.waveplay.app.player.EqualizerState
import com.waveplay.app.player.PlayerController
import com.waveplay.app.player.PlayerUiState
import com.waveplay.app.player.SleepTimerManager
import com.waveplay.app.player.SleepTimerState
import kotlinx.coroutines.flow.StateFlow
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

    fun setEqualizerEnabled(enabled: Boolean) = equalizerManager.setEnabled(enabled)
    fun selectEqualizerPreset(index: Int) = equalizerManager.selectPreset(index)
    fun setBandLevel(band: Int, level: Short) = equalizerManager.setBandLevel(band, level)
    fun setBassBoost(strength: Short) = equalizerManager.setBassBoost(strength)

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch {
            repository.toggleFavorite(trackId)
        }
    }
}
