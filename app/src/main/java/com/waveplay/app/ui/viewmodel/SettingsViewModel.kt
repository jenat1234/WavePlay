package com.waveplay.app.ui.viewmodel

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import com.waveplay.app.data.preferences.ThemeMode
import com.waveplay.app.data.preferences.UserPreferences
import kotlinx.coroutines.flow.StateFlow

class SettingsViewModel(
    private val preferences: UserPreferences
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = preferences.themeMode
    val languageTag: StateFlow<String> = preferences.languageTag
    val playtimeSeconds: StateFlow<Long> = preferences.playtimeSeconds

    fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    fun setLanguage(tag: String) {
        preferences.setLanguageTag(tag)
        val locales = if (tag == "system") {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }
}
