package com.waveplay.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.waveplay.app.R
import com.waveplay.app.data.model.AudioTrack
import com.waveplay.app.ui.components.AddToPlaylistDialog
import com.waveplay.app.ui.components.MiniPlayerBar
import com.waveplay.app.ui.components.SleepTimerSheet
import com.waveplay.app.ui.screens.EqualizerScreen
import com.waveplay.app.ui.screens.FoldersScreen
import com.waveplay.app.ui.screens.NowPlayingScreen
import com.waveplay.app.ui.screens.PlaylistsScreen
import com.waveplay.app.ui.screens.SettingsScreen
import com.waveplay.app.ui.screens.SongsScreen
import com.waveplay.app.ui.viewmodel.LibraryViewModel
import com.waveplay.app.ui.viewmodel.PlayerViewModel
import com.waveplay.app.ui.viewmodel.SettingsViewModel

private sealed class WaveTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
) {
    data object Songs : WaveTab("songs", R.string.nav_songs, Icons.Rounded.MusicNote)
    data object Folders : WaveTab("folders", R.string.nav_folders, Icons.Rounded.Folder)
    data object Playlists : WaveTab("playlists", R.string.nav_playlists, Icons.Rounded.PlaylistPlay)
    data object Equalizer : WaveTab("equalizer", R.string.nav_equalizer, Icons.Rounded.GraphicEq)
    data object Settings : WaveTab("settings", R.string.nav_settings, Icons.Rounded.Settings)
}

@Composable
fun WavePlayAppRoot(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    settingsViewModel: SettingsViewModel
) {
    val navController = rememberNavController()
    val tabs = listOf(
        WaveTab.Songs,
        WaveTab.Folders,
        WaveTab.Playlists,
        WaveTab.Equalizer,
        WaveTab.Settings
    )

    val allTracks by libraryViewModel.allTracks.collectAsStateWithLifecycle()
    val folders by libraryViewModel.folders.collectAsStateWithLifecycle()
    val favoriteIds by libraryViewModel.favoriteIds.collectAsStateWithLifecycle()
    val favoriteTracks by libraryViewModel.favoriteTracks.collectAsStateWithLifecycle()
    val recentTracks by libraryViewModel.recentTracks.collectAsStateWithLifecycle()
    val playlists by libraryViewModel.playlistsWithTracks.collectAsStateWithLifecycle()
    val searchQuery by libraryViewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOption by libraryViewModel.sortOption.collectAsStateWithLifecycle()
    val isScanning by libraryViewModel.isScanning.collectAsStateWithLifecycle()

    val playerState by playerViewModel.playerState.collectAsStateWithLifecycle()
    val sleepTimerState by playerViewModel.sleepTimerState.collectAsStateWithLifecycle()
    val equalizerState by playerViewModel.equalizerState.collectAsStateWithLifecycle()

    val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()
    val languageTag by settingsViewModel.languageTag.collectAsStateWithLifecycle()

    var showNowPlaying by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var trackForPlaylist by remember { mutableStateOf<AudioTrack?>(null) }

    if (showSleepSheet) {
        SleepTimerSheet(
            sleepTimerState = sleepTimerState,
            onSelectMinutes = playerViewModel::startSleepCountdown,
            onSelectEndOfTrack = playerViewModel::startSleepEndOfTrack,
            onTurnOff = playerViewModel::cancelSleepTimer,
            onDismiss = { showSleepSheet = false }
        )
    }

    trackForPlaylist?.let { targetTrack ->
        AddToPlaylistDialog(
            playlists = playlists,
            onSelectPlaylist = { playlistId ->
                libraryViewModel.addTrackToPlaylist(playlistId, targetTrack.id)
            },
            onCreateNewPlaylist = { name ->
                libraryViewModel.createPlaylist(name, targetTrack.id)
            },
            onDismiss = { trackForPlaylist = null }
        )
    }

    if (showNowPlaying && playerState.currentTrack != null) {
        val currentId = playerState.currentTrack?.id
        NowPlayingScreen(
            playerState = playerState,
            sleepTimerState = sleepTimerState,
            isFavorite = currentId != null && favoriteIds.contains(currentId),
            onBack = { showNowPlaying = false },
            onTogglePlayPause = playerViewModel::togglePlayPause,
            onSeekTo = playerViewModel::seekTo,
            onSkipNext = playerViewModel::skipNext,
            onSkipPrevious = playerViewModel::skipPrevious,
            onToggleShuffle = playerViewModel::toggleShuffle,
            onCycleRepeat = playerViewModel::cycleRepeatMode,
            onSpeedChange = playerViewModel::setPlaybackSpeed,
            onToggleFavorite = { currentId?.let(playerViewModel::toggleFavorite) },
            onAddToPlaylist = { playerState.currentTrack?.let { trackForPlaylist = it } },
            onOpenSleepTimer = { showSleepSheet = true }
        )
        return
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            Column {
                MiniPlayerBar(
                    playerState = playerState,
                    sleepTimerState = sleepTimerState,
                    onOpenNowPlaying = { showNowPlaying = true },
                    onTogglePlayPause = playerViewModel::togglePlayPause,
                    onSkipNext = playerViewModel::skipNext
                )
                NavigationBar {
                    tabs.forEach { tab ->
                        val label = stringResource(tab.labelRes)
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = label) },
                            label = {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = WaveTab.Songs.route
            ) {
                composable(WaveTab.Songs.route) {
                    SongsScreen(
                        tracks = allTracks,
                        currentTrackId = playerState.currentTrack?.id,
                        favoriteIds = favoriteIds,
                        searchQuery = searchQuery,
                        sortOption = sortOption,
                        isScanning = isScanning,
                        sleepTimerState = sleepTimerState,
                        onSearchQueryChange = libraryViewModel::updateSearchQuery,
                        onSortChange = libraryViewModel::setSortOption,
                        onRescan = libraryViewModel::scanLibrary,
                        onOpenSleepTimer = { showSleepSheet = true },
                        onTrackClick = libraryViewModel::playFromList,
                        onShufflePlay = { list ->
                            if (list.isNotEmpty()) {
                                val randomIndex = list.indices.random()
                                libraryViewModel.playFromList(list, randomIndex)
                            }
                        },
                        onToggleFavorite = libraryViewModel::toggleFavorite,
                        onAddToPlaylistClick = { trackForPlaylist = it }
                    )
                }

                composable(WaveTab.Folders.route) {
                    FoldersScreen(
                        folders = folders,
                        currentTrackId = playerState.currentTrack?.id,
                        favoriteIds = favoriteIds,
                        onTrackClick = libraryViewModel::playFromList,
                        onToggleFavorite = libraryViewModel::toggleFavorite,
                        onAddToPlaylistClick = { trackForPlaylist = it }
                    )
                }

                composable(WaveTab.Playlists.route) {
                    PlaylistsScreen(
                        favoriteTracks = favoriteTracks,
                        recentTracks = recentTracks,
                        playlists = playlists,
                        currentTrackId = playerState.currentTrack?.id,
                        favoriteIds = favoriteIds,
                        onTrackClick = libraryViewModel::playFromList,
                        onToggleFavorite = libraryViewModel::toggleFavorite,
                        onAddToPlaylistClick = { trackForPlaylist = it },
                        onCreatePlaylist = { name -> libraryViewModel.createPlaylist(name) },
                        onDeletePlaylist = libraryViewModel::deletePlaylist,
                        onRemoveFromPlaylist = libraryViewModel::removeTrackFromPlaylist
                    )
                }

                composable(WaveTab.Equalizer.route) {
                    EqualizerScreen(
                        equalizerState = equalizerState,
                        onToggleEnabled = playerViewModel::setEqualizerEnabled,
                        onSelectPreset = playerViewModel::selectEqualizerPreset,
                        onBandLevelChange = playerViewModel::setBandLevel,
                        onBassBoostChange = playerViewModel::setBassBoost
                    )
                }

                composable(WaveTab.Settings.route) {
                    SettingsScreen(
                        themeMode = themeMode,
                        languageTag = languageTag,
                        onThemeChange = settingsViewModel::setThemeMode,
                        onLanguageChange = settingsViewModel::setLanguage
                    )
                }
            }
        }
    }
}
