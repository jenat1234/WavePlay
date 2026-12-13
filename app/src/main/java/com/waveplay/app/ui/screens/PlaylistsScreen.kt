package com.waveplay.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.waveplay.app.R
import com.waveplay.app.data.model.AudioTrack
import com.waveplay.app.ui.components.CreatePlaylistDialog
import com.waveplay.app.ui.components.TrackItemRow
import com.waveplay.app.ui.viewmodel.PlaylistWithTracks

private enum class SmartCollection {
    FAVORITES,
    RECENT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen(
    favoriteTracks: List<AudioTrack>,
    recentTracks: List<AudioTrack>,
    playlists: List<PlaylistWithTracks>,
    currentTrackId: Long?,
    favoriteIds: Set<Long>,
    onTrackClick: (List<AudioTrack>, Int) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onAddToPlaylistClick: (AudioTrack) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (Long, Long) -> Unit
) {
    var selectedSmart by remember { mutableStateOf<SmartCollection?>(null) }
    var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val activePlaylist = playlists.firstOrNull { it.playlist.playlistId == selectedPlaylistId }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onCreate = onCreatePlaylist,
            onDismiss = { showCreateDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val titleText = when {
                        selectedSmart == SmartCollection.FAVORITES -> stringResource(R.string.favorites_title)
                        selectedSmart == SmartCollection.RECENT -> stringResource(R.string.recently_played_title)
                        activePlaylist != null -> activePlaylist.playlist.name
                        else -> stringResource(R.string.nav_playlists)
                    }
                    Text(titleText)
                },
                navigationIcon = {
                    if (selectedSmart != null || activePlaylist != null) {
                        IconButton(
                            onClick = {
                                selectedSmart = null
                                selectedPlaylistId = null
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (selectedSmart == null && activePlaylist == null) {
                FloatingActionButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.new_playlist))
                }
            }
        }
    ) { innerPadding ->
        when {
            selectedSmart == SmartCollection.FAVORITES -> {
                TrackListSection(
                    tracks = favoriteTracks,
                    currentTrackId = currentTrackId,
                    favoriteIds = favoriteIds,
                    modifier = Modifier.padding(innerPadding),
                    onTrackClick = onTrackClick,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylistClick = onAddToPlaylistClick
                )
            }

            selectedSmart == SmartCollection.RECENT -> {
                TrackListSection(
                    tracks = recentTracks,
                    currentTrackId = currentTrackId,
                    favoriteIds = favoriteIds,
                    modifier = Modifier.padding(innerPadding),
                    onTrackClick = onTrackClick,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylistClick = onAddToPlaylistClick
                )
            }

            activePlaylist != null -> {
                val removeLabel = stringResource(R.string.delete)
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    itemsIndexed(activePlaylist.tracks, key = { _, t -> t.id }) { index, track ->
                        TrackItemRow(
                            track = track,
                            isPlayingCurrent = track.id == currentTrackId,
                            isFavorite = favoriteIds.contains(track.id),
                            onClick = { onTrackClick(activePlaylist.tracks, index) },
                            onToggleFavorite = { onToggleFavorite(track.id) },
                            onAddToPlaylist = { onAddToPlaylistClick(track) },
                            extraMenuActionLabel = removeLabel,
                            onExtraMenuAction = {
                                onRemoveFromPlaylist(activePlaylist.playlist.playlistId, track.id)
                            }
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    item {
                        CollectionCard(
                            title = stringResource(R.string.favorites_title),
                            subtitle = stringResource(R.string.tracks_count, favoriteTracks.size),
                            icon = {
                                Icon(
                                    Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            },
                            onClick = { selectedSmart = SmartCollection.FAVORITES }
                        )
                    }

                    item {
                        CollectionCard(
                            title = stringResource(R.string.recently_played_title),
                            subtitle = stringResource(R.string.tracks_count, recentTracks.size),
                            icon = {
                                Icon(
                                    Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = { selectedSmart = SmartCollection.RECENT }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.custom_playlists_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    if (playlists.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.no_playlists),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                            )
                        }
                    } else {
                        items(playlists, key = { it.playlist.playlistId }) { item ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedPlaylistId = item.playlist.playlistId },
                                tonalElevation = 2.dp,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlaylistPlay,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.playlist.name,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = stringResource(R.string.tracks_count, item.tracks.size),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeletePlaylist(item.playlist.playlistId) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.delete),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionCard(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        tonalElevation = 3.dp,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TrackListSection(
    tracks: List<AudioTrack>,
    currentTrackId: Long?,
    favoriteIds: Set<Long>,
    modifier: Modifier = Modifier,
    onTrackClick: (List<AudioTrack>, Int) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onAddToPlaylistClick: (AudioTrack) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = modifier.fillMaxSize()
    ) {
        itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
            TrackItemRow(
                track = track,
                isPlayingCurrent = track.id == currentTrackId,
                isFavorite = favoriteIds.contains(track.id),
                onClick = { onTrackClick(tracks, index) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onAddToPlaylist = { onAddToPlaylistClick(track) }
            )
        }
    }
}
