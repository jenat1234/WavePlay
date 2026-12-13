package com.waveplay.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.waveplay.app.data.preferences.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = WavePrimaryDark,
    onPrimary = WaveOnPrimaryDark,
    primaryContainer = WavePrimaryContainerDark,
    onPrimaryContainer = WaveOnPrimaryContainerDark,
    secondary = WaveSecondaryDark,
    onSecondary = WaveOnSecondaryDark,
    secondaryContainer = WaveSecondaryContainerDark,
    onSecondaryContainer = WaveOnSecondaryContainerDark,
    background = WaveBackgroundDark,
    onBackground = WaveOnSurfaceDark,
    surface = WaveSurfaceDark,
    onSurface = WaveOnSurfaceDark,
    surfaceVariant = WaveSurfaceVariantDark,
    onSurfaceVariant = WaveOnSurfaceVariantDark,
    outline = WaveOutlineDark
)

private val LightColorScheme = lightColorScheme(
    primary = WavePrimaryLight,
    onPrimary = WaveOnPrimaryLight,
    primaryContainer = WavePrimaryContainerLight,
    onPrimaryContainer = WaveOnPrimaryContainerLight,
    secondary = WaveSecondaryLight,
    onSecondary = WaveOnSecondaryLight,
    secondaryContainer = WaveSecondaryContainerLight,
    onSecondaryContainer = WaveOnSecondaryContainerLight,
    background = WaveBackgroundLight,
    onBackground = WaveOnSurfaceLight,
    surface = WaveSurfaceLight,
    onSurface = WaveOnSurfaceLight,
    surfaceVariant = WaveSurfaceVariantLight,
    onSurfaceVariant = WaveOnSurfaceVariantLight,
    outline = WaveOutlineLight
)

@Composable
fun WavePlayTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (useDark) DarkColorScheme else LightColorScheme,
        typography = WaveTypography,
        content = content
    )
}
