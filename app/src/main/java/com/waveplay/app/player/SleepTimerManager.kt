package com.waveplay.app.player

import android.os.SystemClock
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

enum class SleepTimerMode {
    OFF,
    COUNTDOWN,
    END_OF_TRACK
}

data class SleepTimerState(
    val mode: SleepTimerMode = SleepTimerMode.OFF,
    val remainingSeconds: Long = 0L,
    val totalMinutes: Int = 0
) {
    val isActive: Boolean get() = mode != SleepTimerMode.OFF
}

class SleepTimerManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var fadeJob: Job? = null
    private var endElapsedMs: Long = 0L

    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    var onFadeVolume: ((Float) -> Unit)? = null
    var onSleepTriggered: (() -> Unit)? = null

    fun startCountdown(minutes: Int) {
        if (minutes <= 0) {
            cancel()
            return
        }
        cancelInternal(resetVolume = true)
        val durationMs = minutes * 60_000L
        endElapsedMs = SystemClock.elapsedRealtime() + durationMs
        _state.value = SleepTimerState(
            mode = SleepTimerMode.COUNTDOWN,
            remainingSeconds = minutes * 60L,
            totalMinutes = minutes
        )

        timerJob = scope.launch {
            while (isActive) {
                val remainingMs = endElapsedMs - SystemClock.elapsedRealtime()
                if (remainingMs <= 0L) {
                    _state.value = SleepTimerState(mode = SleepTimerMode.OFF)
                    triggerFadeAndPause()
                    break
                }

                // Smooth 3-second fade-out right before sleep triggers
                if (remainingMs <= 3_000L) {
                    val volume = (remainingMs / 3_000f).coerceIn(0.05f, 1f)
                    onFadeVolume?.invoke(volume)
                }

                val sec = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
                if (_state.value.remainingSeconds != sec) {
                    _state.value = _state.value.copy(remainingSeconds = sec)
                }
                delay(250L)
            }
        }
    }

    fun startEndOfTrack() {
        cancelInternal(resetVolume = true)
        _state.value = SleepTimerState(
            mode = SleepTimerMode.END_OF_TRACK,
            remainingSeconds = 0L,
            totalMinutes = 0
        )
    }

    fun onTrackEndedOrTransitioned(): Boolean {
        if (_state.value.mode == SleepTimerMode.END_OF_TRACK) {
            _state.value = SleepTimerState(mode = SleepTimerMode.OFF)
            triggerFadeAndPause()
            return true
        }
        return false
    }

    fun cancel() {
        cancelInternal(resetVolume = true)
        _state.value = SleepTimerState(mode = SleepTimerMode.OFF)
    }

    private fun cancelInternal(resetVolume: Boolean) {
        timerJob?.cancel()
        timerJob = null
        fadeJob?.cancel()
        fadeJob = null
        if (resetVolume) {
            onFadeVolume?.invoke(1f)
        }
    }

    private fun triggerFadeAndPause() {
        fadeJob?.cancel()
        fadeJob = scope.launch {
            val steps = 10
            for (i in steps downTo 1) {
                onFadeVolume?.invoke((i / steps.toFloat()).coerceIn(0.05f, 1f))
                delay(60L)
            }
            onSleepTriggered?.invoke()
            delay(100L)
            onFadeVolume?.invoke(1f)
        }
    }
}
