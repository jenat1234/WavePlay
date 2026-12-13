package com.waveplay.app.ui.navigation

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waveplay.app.R
import com.waveplay.app.data.model.AudioTrack
import com.waveplay.app.data.model.SortOption
import com.waveplay.app.ui.components.AddToPlaylistDialog
import com.waveplay.app.ui.components.DeleteTrackConfirmDialog
import com.waveplay.app.ui.components.DeleteTrackResult
import com.waveplay.app.ui.components.EditTrackInfoDialog
import com.waveplay.app.ui.components.MiniPlayerBar
import com.waveplay.app.ui.components.SleepTimerSheet
import com.waveplay.app.ui.components.requestDeleteTrackFromDevice
import com.waveplay.app.ui.screens.ArtistsScreen
import com.waveplay.app.ui.screens.FoldersScreen
import com.waveplay.app.ui.screens.NowPlayingScreen
import com.waveplay.app.ui.screens.PlaylistsScreen
import com.waveplay.app.ui.screens.SettingsScreen
import com.waveplay.app.ui.screens.SongsScreen
import com.waveplay.app.ui.viewmodel.LibraryViewModel
import com.waveplay.app.ui.viewmodel.PlayerViewModel
import com.waveplay.app.ui.viewmodel.SettingsViewModel

private enum class WavePillTab(val labelRes: Int) {
    SONGS(R.string.nav_songs),
    PLAYLISTS(R.string.nav_playlists),
    FOLDERS(R.string.nav_folders),
    ARTISTS(R.string.nav_artists)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WavePlayAppRoot(
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    settingsViewModel: SettingsViewModel
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(WavePillTab.SONGS) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var trackForPlaylist by remember { mutableStateOf<AudioTrack?>(null) }
    var trackToEdit by remember { mutableStateOf<AudioTrack?>(null) }
    var trackToDelete by remember { mutableStateOf<AudioTrack?>(null) }
    var pendingDeleteTrackId by remember { mutableStateOf<Long?>(null) }

    val deleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pendingDeleteTrackId?.let { libraryViewModel.removeTrackLocally(it) }
            libraryViewModel.scanLibrary()
        }
        pendingDeleteTrackId = null
    }

    val performDeviceDelete: (AudioTrack) -> Unit = { track ->
        when (val res = requestDeleteTrackFromDevice(context, track)) {
            DeleteTrackResult.Deleted -> {
                libraryViewModel.removeTrackLocally(track.id)
                libraryViewModel.scanLibrary()
            }
            is DeleteTrackResult.NeedsPermission -> {
                pendingDeleteTrackId = track.id
                deleteLauncher.launch(IntentSenderRequest.Builder(res.intentSender).build())
            }
            DeleteTrackResult.Failed -> Unit
        }
    }

    val allTracks by libraryViewModel.allTracks.collectAsStateWithLifecycle()
    val folders by libraryViewModel.folders.collectAsStateWithLifecycle()
    val artists by libraryViewModel.artists.collectAsStateWithLifecycle()
    val favoriteIds by libraryViewModel.favoriteIds.collectAsStateWithLifecycle()
    val favoriteTracks by libraryViewModel.favoriteTracks.collectAsStateWithLifecycle()
    val recentTracks by libraryViewModel.recentTracks.collectAsStateWithLifecycle()
    val mostPlayedTracks by libraryViewModel.mostPlayedTracks.collectAsStateWithLifecycle()
    val playlists by libraryViewModel.playlistsWithTracks.collectAsStateWithLifecycle()
    val searchQuery by libraryViewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOption by libraryViewModel.sortOption.collectAsStateWithLifecycle()
    val isScanning by libraryViewModel.isScanning.collectAsStateWithLifecycle()

    val playerState by playerViewModel.playerState.collectAsStateWithLifecycle()
    val sleepTimerState by playerViewModel.sleepTimerState.collectAsStateWithLifecycle()
    val currentLyrics by remember(playerState.currentTrack?.id) {
        playerViewModel.observeLyricsForTrack(playerState.currentTrack)
    }.collectAsStateWithLifecycle(initialValue = null)

    val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()
    val languageTag by settingsViewModel.languageTag.collectAsStateWithLifecycle()
    val playtimeSeconds by settingsViewModel.playtimeSeconds.collectAsStateWithLifecycle()

    val playAndRiseNowPlaying: (List<AudioTrack>, Int) -> Unit = { list, index ->
        libraryViewModel.playFromList(list, index)
        showNowPlaying = true
    }

    if (showSortSheet) {
        ModalBottomSheet(onDismissRequest = { showSortSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = stringResource(R.string.songs_sort_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(14.dp))

                val options = listOf(
                    SortOption.DATE_ADDED to R.string.sort_newest,
                    SortOption.MOST_PLAYED to R.string.sort_most_played,
                    SortOption.TITLE to R.string.sort_a_to_z,
                    SortOption.ARTIST to R.string.sort_artist,
                    SortOption.DURATION to R.string.sort_longest_duration
                )

                options.forEach { (option, labelRes) ->
                    val isSelected = sortOption == option
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                libraryViewModel.setSortOption(option)
                                showSortSheet = false
                            }
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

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

    trackToEdit?.let { targetTrack ->
        EditTrackInfoDialog(
            track = targetTrack,
            onSave = { title, artist, album ->
                libraryViewModel.editTrackInfo(targetTrack, title, artist, album)
            },
            onDismiss = { trackToEdit = null }
        )
    }

    trackToDelete?.let { targetTrack ->
        DeleteTrackConfirmDialog(
            track = targetTrack,
            onConfirmDelete = { performDeviceDelete(targetTrack) },
            onDismiss = { trackToDelete = null }
        )
    }

    BackHandler(enabled = showSearchBar || activeTab != WavePillTab.SONGS) {
        if (showSearchBar) {
            showSearchBar = false
            libraryViewModel.updateSearchQuery("")
        } else {
            activeTab = WavePillTab.SONGS
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )

                        IconButton(
                            onClick = {
                                activeTab = WavePillTab.SONGS
                                showSearchBar = !showSearchBar
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.search_hint)
                            )
                        }

                        IconButton(onClick = { showSortSheet = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Sort,
                                contentDescription = stringResource(R.string.sort_by)
                            )
                        }

                        IconButton(onClick = { showSleepSheet = true }) {
                            BadgedBox(
                                badge = {
                                    if (sleepTimerState.isActive) {
                                        Badge { Text("•") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = stringResource(R.string.sleep_timer),
                                    tint = if (sleepTimerState.isActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }

                        IconButton(onClick = { showSettings = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.nav_settings)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WavePillTab.entries.forEach { tab ->
                            val isSelected = activeTab == tab
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { activeTab = tab }
                            ) {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                Box(modifier = Modifier.navigationBarsPadding()) {
                    MiniPlayerBar(
                        playerState = playerState,
                        sleepTimerState = sleepTimerState,
                        onOpenNowPlaying = { showNowPlaying = true },
                        onTogglePlayPause = playerViewModel::togglePlayPause,
                        onSkipNext = playerViewModel::skipNext
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (activeTab) {
                    WavePillTab.SONGS -> SongsScreen(
                        tracks = allTracks,
                        currentTrackId = playerState.currentTrack?.id,
                        favoriteIds = favoriteIds,
                        searchQuery = searchQuery,
                        showSearchBar = showSearchBar,
                        isScanning = isScanning,
                        onSearchQueryChange = libraryViewModel::updateSearchQuery,
                        onRescan = libraryViewModel::scanLibrary,
                        onTrackClick = playAndRiseNowPlaying,
                        onShufflePlay = { list ->
                            if (list.isNotEmpty()) {
                                playAndRiseNowPlaying(list, list.indices.random())
                            }
                        },
                        onToggleFavorite = libraryViewModel::toggleFavorite,
                        onAddToPlaylistClick = { trackForPlaylist = it },
                        onEditTrackClick = { trackToEdit = it },
                        onDeleteTrackClick = { trackToDelete = it }
                    )

                    WavePillTab.PLAYLISTS -> PlaylistsScreen(
                        allTracks = allTracks,
                        favoriteTracks = favoriteTracks,
                        recentTracks = recentTracks,
                        mostPlayedTracks = mostPlayedTracks,
                        playlists = playlists,
                        currentTrackId = playerState.currentTrack?.id,
                        favoriteIds = favoriteIds,
                        onTrackClick = playAndRiseNowPlaying,
                        onToggleFavorite = libraryViewModel::toggleFavorite,
                        onAddToPlaylistClick = { trackForPlaylist = it },
                        onCreatePlaylist = { name -> libraryViewModel.createPlaylist(name) },
                        onDeletePlaylist = libraryViewModel::deletePlaylist,
                        onAddTracksToPlaylist = libraryViewModel::addTracksToPlaylist,
                        onReorderPlaylistTracks = libraryViewModel::reorderPlaylistTracks,
                        onRemoveFromPlaylist = libraryViewModel::removeTrackFromPlaylist,
                        onEditTrackClick = { trackToEdit = it },
                        onDeleteTrackClick = { trackToDelete = it }
                    )

                    WavePillTab.FOLDERS -> FoldersScreen(
                        folders = folders,
                        currentTrackId = playerState.currentTrack?.id,
                        favoriteIds = favoriteIds,
                        onTrackClick = playAndRiseNowPlaying,
                        onToggleFavorite = libraryViewModel::toggleFavorite,
                        onAddToPlaylistClick = { trackForPlaylist = it },
                        onEditTrackClick = { trackToEdit = it },
                        onDeleteTrackClick = { trackToDelete = it }
                    )

                    WavePillTab.ARTISTS -> ArtistsScreen(
                        artists = artists,
                        currentTrackId = playerState.currentTrack?.id,
                        favoriteIds = favoriteIds,
                        onTrackClick = playAndRiseNowPlaying,
                        onToggleFavorite = libraryViewModel::toggleFavorite,
                        onAddToPlaylistClick = { trackForPlaylist = it },
                        onEditTrackClick = { trackToEdit = it },
                        onDeleteTrackClick = { trackToDelete = it }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showSettings,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            BackHandler { showSettings = false }
            SettingsScreen(
                themeMode = themeMode,
                languageTag = languageTag,
                playtimeSeconds = playtimeSeconds,
                sleepTimerState = sleepTimerState,
                onBack = { showSettings = false },
                onOpenSleepTimer = { showSleepSheet = true },
                onThemeChange = settingsViewModel::setThemeMode,
                onLanguageChange = settingsViewModel::setLanguage
            )
        }

        AnimatedVisibility(
            visible = showNowPlaying && playerState.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            BackHandler { showNowPlaying = false }
            val currentId = playerState.currentTrack?.id
            NowPlayingScreen(
                playerState = playerState,
                sleepTimerState = sleepTimerState,
                lyricsText = currentLyrics,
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
                onOpenSleepTimer = { showSleepSheet = true },
                onSaveLyrics = playerViewModel::saveLyrics,
                onEditTrack = { playerState.currentTrack?.let { trackToEdit = it } },
                onDeleteTrack = { playerState.currentTrack?.let { trackToDelete = it } }
            )
        }
    }
}
