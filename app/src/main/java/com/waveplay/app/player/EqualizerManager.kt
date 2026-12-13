package com.waveplay.app.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.waveplay.app.data.preferences.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqualizerState(
    val isAvailable: Boolean = false,
    val isEnabled: Boolean = false,
    val minBandLevel: Short = -1500,
    val maxBandLevel: Short = 1500,
    val bandLabelsHz: List<String> = emptyList(),
    val bandLevels: List<Short> = emptyList(),
    val presets: List<String> = emptyList(),
    val selectedPresetIndex: Int = -1,
    val bassBoostStrength: Short = 0
)

class EqualizerManager(
    private val preferences: UserPreferences
) {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var boundSessionId: Int = 0

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    fun bindToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == boundSessionId) return
        release()
        boundSessionId = audioSessionId

        runCatching {
            val eq = Equalizer(0, audioSessionId)
            val bass = runCatching { BassBoost(0, audioSessionId) }.getOrNull()

            equalizer = eq
            bassBoost = bass

            val enabled = preferences.isEqualizerEnabled()
            eq.enabled = enabled
            bass?.enabled = enabled

            val numBands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minLevel = range[0]
            val maxLevel = range[1]

            val labels = (0 until numBands).map { band ->
                val hz = eq.getCenterFreq(band.toShort()) / 1000
                if (hz >= 1000) "${hz / 1000}kHz" else "${hz}Hz"
            }

            val presetCount = eq.numberOfPresets.toInt()
            val presetNames = (0 until presetCount).map { idx ->
                eq.getPresetName(idx.toShort())
            }

            val savedPreset = preferences.getEqualizerPreset()
            if (savedPreset in 0 until presetCount) {
                eq.usePreset(savedPreset.toShort())
            } else {
                for (band in 0 until numBands) {
                    val savedLevel = preferences.getBandLevel(band, 0).coerceIn(minLevel, maxLevel)
                    eq.setBandLevel(band.toShort(), savedLevel)
                }
            }

            val levels = (0 until numBands).map { band ->
                eq.getBandLevel(band.toShort())
            }

            val savedBass = preferences.getBassBoostStrength().coerceIn(0, 1000)
            if (bass != null && bass.strengthSupported) {
                runCatching { bass.setStrength(savedBass) }
            }

            _state.value = EqualizerState(
                isAvailable = true,
                isEnabled = enabled,
                minBandLevel = minLevel,
                maxBandLevel = maxLevel,
                bandLabelsHz = labels,
                bandLevels = levels,
                presets = presetNames,
                selectedPresetIndex = savedPreset,
                bassBoostStrength = savedBass
            )
        }.onFailure {
            release()
        }
    }

    fun setEnabled(enabled: Boolean) {
        preferences.setEqualizerEnabled(enabled)
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled }
        _state.value = _state.value.copy(isEnabled = enabled)
    }

    fun selectPreset(index: Int) {
        val eq = equalizer ?: return
        if (index !in 0 until eq.numberOfPresets.toInt()) return
        runCatching {
            eq.usePreset(index.toShort())
            preferences.setEqualizerPreset(index)
            val levels = (0 until eq.numberOfBands.toInt()).map { band ->
                val lvl = eq.getBandLevel(band.toShort())
                preferences.setBandLevel(band, lvl)
                lvl
            }
            _state.value = _state.value.copy(
                selectedPresetIndex = index,
                bandLevels = levels
            )
        }
    }

    fun setBandLevel(band: Int, level: Short) {
        val eq = equalizer ?: return
        val current = _state.value
        val clamped = level.coerceIn(current.minBandLevel, current.maxBandLevel)
        runCatching {
            eq.setBandLevel(band.toShort(), clamped)
            preferences.setEqualizerPreset(-1)
            preferences.setBandLevel(band, clamped)
            val updated = current.bandLevels.toMutableList()
            if (band in updated.indices) {
                updated[band] = clamped
            }
            _state.value = current.copy(
                selectedPresetIndex = -1,
                bandLevels = updated
            )
        }
    }

    fun setBassBoost(strength: Short) {
        val clamped = strength.coerceIn(0, 1000)
        preferences.setBassBoostStrength(clamped)
        runCatching {
            bassBoost?.let {
                if (it.strengthSupported) {
                    it.setStrength(clamped)
                }
            }
        }
        _state.value = _state.value.copy(bassBoostStrength = clamped)
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        boundSessionId = 0
        _state.value = EqualizerState(isAvailable = false)
    }
}
