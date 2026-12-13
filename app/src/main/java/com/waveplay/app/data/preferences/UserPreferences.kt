package com.waveplay.app.data.preferences

import android.content.Context
import com.waveplay.app.data.model.SortOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

class UserPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("waveplay_prefs", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _languageTag = MutableStateFlow(prefs.getString(KEY_LANGUAGE, "system") ?: "system")
    val languageTag: StateFlow<String> = _languageTag.asStateFlow()

    private val _sortOption = MutableStateFlow(loadSortOption())
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _sortAscending = MutableStateFlow(prefs.getBoolean(KEY_SORT_ASC, false))
    val sortAscending: StateFlow<Boolean> = _sortAscending.asStateFlow()

    private val _playtimeSeconds = MutableStateFlow(prefs.getLong(KEY_PLAYTIME_SECONDS, 0L))
    val playtimeSeconds: StateFlow<Long> = _playtimeSeconds.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    fun setLanguageTag(tag: String) {
        prefs.edit().putString(KEY_LANGUAGE, tag).apply()
        _languageTag.value = tag
    }

    fun setSortOption(option: SortOption) {
        if (_sortOption.value == option) {
            val next = !_sortAscending.value
            prefs.edit().putBoolean(KEY_SORT_ASC, next).apply()
            _sortAscending.value = next
        } else {
            val defaultAsc = option == SortOption.TITLE || option == SortOption.ARTIST
            prefs.edit().putString(KEY_SORT, option.name).putBoolean(KEY_SORT_ASC, defaultAsc).apply()
            _sortOption.value = option
            _sortAscending.value = defaultAsc
        }
    }

    fun addPlaytimeSeconds(deltaSec: Long) {
        if (deltaSec <= 0L) return
        val updated = _playtimeSeconds.value + deltaSec
        prefs.edit().putLong(KEY_PLAYTIME_SECONDS, updated).apply()
        _playtimeSeconds.value = updated
    }

    fun isEqualizerEnabled(): Boolean = prefs.getBoolean(KEY_EQ_ENABLED, false)

    fun setEqualizerEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_EQ_ENABLED, enabled).apply()
    }

    fun getEqualizerPreset(): Int = prefs.getInt(KEY_EQ_PRESET, -1)

    fun setEqualizerPreset(preset: Int) {
        prefs.edit().putInt(KEY_EQ_PRESET, preset).apply()
    }

    fun getBandLevel(band: Int, defaultLevel: Short = 0): Short {
        return prefs.getInt("${KEY_EQ_BAND_PREFIX}$band", defaultLevel.toInt()).toShort()
    }

    fun setBandLevel(band: Int, level: Short) {
        prefs.edit().putInt("${KEY_EQ_BAND_PREFIX}$band", level.toInt()).apply()
    }

    fun getBassBoostStrength(): Short = prefs.getInt(KEY_BASS_STRENGTH, 0).toShort()

    fun setBassBoostStrength(strength: Short) {
        prefs.edit().putInt(KEY_BASS_STRENGTH, strength.toInt()).apply()
    }

    private fun loadThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME, ThemeMode.DARK.name) ?: ThemeMode.DARK.name
        return runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.DARK)
    }

    private fun loadSortOption(): SortOption {
        val raw = prefs.getString(KEY_SORT, SortOption.TITLE.name) ?: SortOption.TITLE.name
        return runCatching { SortOption.valueOf(raw) }.getOrDefault(SortOption.TITLE)
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_LANGUAGE = "language_tag"
        private const val KEY_SORT = "sort_option"
        private const val KEY_SORT_ASC = "sort_ascending"
        private const val KEY_PLAYTIME_SECONDS = "playtime_seconds"
        private const val KEY_EQ_ENABLED = "eq_enabled"
        private const val KEY_EQ_PRESET = "eq_preset"
        private const val KEY_EQ_BAND_PREFIX = "eq_band_"
        private const val KEY_BASS_STRENGTH = "bass_strength"
    }
}
