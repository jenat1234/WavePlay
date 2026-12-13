package com.waveplay.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.waveplay.app.R
import com.waveplay.app.data.model.AudioTrack
import com.waveplay.app.ui.components.AlbumArtImage
import com.waveplay.app.ui.components.CreatePlaylistDialog
import com.waveplay.app.ui.components.TrackItemRow
import com.waveplay.app.ui.viewmodel.PlaylistWithTracks

private enum class SmartCollection {
    FAVORITES,
    RECENT,
    MOST_PLAYED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen(
    allTracks: List<AudioTrack>,
    favoriteTracks: List<AudioTrack>,
    recentTracks: List<AudioTrack>,
    mostPlayedTracks: List<AudioTrack>,
    playlists: List<PlaylistWithTracks>,
    currentTrackId: Long?,
    favoriteIds: Set<Long>,
    onTrackClick: (List<AudioTrack>, Int) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onAddToPlaylistClick: (AudioTrack) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onAddTracksToPlaylist: (Long, List<Long>) -> Unit,
    onRemoveFromPlaylist: (Long, Long) -> Unit,
    onEditTrackClick: (AudioTrack) -> Unit,
    onDeleteTrackClick: (AudioTrack) -> Unit
) {
    var selectedSmart by remember { mutableStateOf<SmartCollection?>(null) }
    var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showAddSongsSheet by remember { mutableStateOf(false) }

    val activePlaylist = playlists.firstOrNull { it.playlist.playlistId == selectedPlaylistId }

    BackHandler(enabled = selectedSmart != null || activePlaylist != null) {
        selectedSmart = null
        selectedPlaylistId = null
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onCreate = onCreatePlaylist,
            onDismiss = { showCreateDialog = false }
        )
    }

    if (showAddSongsSheet && activePlaylist != null) {
        val existingIds = remember(activePlaylist.tracks) {
            activePlaylist.tracks.map { it.id }.toSet()
        }
        var selectedIds by remember(activePlaylist.playlist.playlistId) {
            mutableStateOf(emptySet<Long>())
        }
        var pickerQuery by remember { mutableStateOf("") }
        val availableTracks = remember(allTracks, existingIds, pickerQuery) {
            val notInPlaylist = allTracks.filterNot { existingIds.contains(it.id) }
            if (pickerQuery.isBlank()) {
                notInPlaylist
            } else {
                val q = pickerQuery.trim().lowercase()
                notInPlaylist.filter {
                    it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
                }
            }
        }

        ModalBottomSheet(onDismissRequest = { showAddSongsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.add_songs),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        enabled = selectedIds.isNotEmpty(),
                        onClick = {
                            onAddTracksToPlaylist(
                                activePlaylist.playlist.playlistId,
                                selectedIds.toList()
                            )
                            showAddSongsSheet = false
                        }
                    ) {
                        Text(stringResource(R.string.add_selected_count, selectedIds.size))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = pickerQuery,
                    onValueChange = { pickerQuery = it },
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                ) {
                    items(availableTracks, key = { it.id }) { track ->
                        val checked = selectedIds.contains(track.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedIds = if (checked) {
                                        selectedIds - track.id
                                    } else {
                                        selectedIds + track.id
                                    }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedIds = if (isChecked) {
                                        selectedIds + track.id
                                    } else {
                                        selectedIds - track.id
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AlbumArtImage(
                                trackId = track.id,
                                albumArtUri = track.albumArtUri,
                                contentUri = track.contentUri,
                                modifier = Modifier.size(44.dp),
                                cornerRadius = 8.dp,
                                iconSize = 20.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedSmart != null || activePlaylist != null) {
        val titleText = when {
            selectedSmart == SmartCollection.FAVORITES -> stringResource(R.string.favorites_title)
            selectedSmart == SmartCollection.RECENT -> stringResource(R.string.recently_played_title)
            selectedSmart == SmartCollection.MOST_PLAYED -> stringResource(R.string.most_played_title)
            activePlaylist != null -> activePlaylist.playlist.name
            else -> stringResource(R.string.nav_playlists)
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        selectedSmart = null
                        selectedPlaylistId = null
                    }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                }
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (activePlaylist != null) {
                    FilledTonalButton(
                        onClick = { showAddSongsSheet = true },
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.add_songs))
                    }
                }
            }

            when {
                selectedSmart == SmartCollection.FAVORITES -> TrackListSection(
                    tracks = favoriteTracks,
                    currentTrackId = currentTrackId,
                    favoriteIds = favoriteIds,
                    onTrackClick = onTrackClick,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylistClick = onAddToPlaylistClick,
                    onEditTrackClick = onEditTrackClick,
                    onDeleteTrackClick = onDeleteTrackClick
                )

                selectedSmart == SmartCollection.RECENT -> TrackListSection(
                    tracks = recentTracks,
                    currentTrackId = currentTrackId,
                    favoriteIds = favoriteIds,
                    onTrackClick = onTrackClick,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylistClick = onAddToPlaylistClick,
                    onEditTrackClick = onEditTrackClick,
                    onDeleteTrackClick = onDeleteTrackClick
                )

                selectedSmart == SmartCollection.MOST_PLAYED -> TrackListSection(
                    tracks = mostPlayedTracks,
                    currentTrackId = currentTrackId,
                    favoriteIds = favoriteIds,
                    onTrackClick = onTrackClick,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylistClick = onAddToPlaylistClick,
                    onEditTrackClick = onEditTrackClick,
                    onDeleteTrackClick = onDeleteTrackClick
                )

                activePlaylist != null -> {
                    if (activePlaylist.tracks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = stringResource(R.string.no_playlists),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(onClick = { showAddSongsSheet = true }) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.add_songs))
                                }
                            }
                        }
                    } else {
                        val removeLabel = stringResource(R.string.delete)
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(activePlaylist.tracks, key = { _, t -> t.id }) { index, track ->
                                TrackItemRow(
                                    track = track,
                                    isPlayingCurrent = track.id == currentTrackId,
                                    isFavorite = favoriteIds.contains(track.id),
                                    onClick = { onTrackClick(activePlaylist.tracks, index) },
                                    onToggleFavorite = { onToggleFavorite(track.id) },
                                    onAddToPlaylist = { onAddToPlaylistClick(track) },
                                    onEditTrack = { onEditTrackClick(track) },
                                    onDeleteTrack = { onDeleteTrackClick(track) },
                                    extraMenuActionLabel = removeLabel,
                                    onExtraMenuAction = {
                                        onRemoveFromPlaylist(activePlaylist.playlist.playlistId, track.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { showCreateDialog = true },
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.new_playlist),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            SmartCollectionCard(
                title = stringResource(R.string.favorites_title),
                subtitle = if (favoriteTracks.isEmpty()) {
                    stringResource(R.string.no_playlists)
                } else {
                    stringResource(R.string.tracks_count, favoriteTracks.size)
                },
                icon = Icons.Rounded.Favorite,
                iconTint = Color(0xFFEF5350),
                onClick = { selectedSmart = SmartCollection.FAVORITES }
            )
        }

        item {
            SmartCollectionCard(
                title = stringResource(R.string.recently_played_title),
                subtitle = if (recentTracks.isEmpty()) {
                    stringResource(R.string.no_playlists)
                } else {
                    stringResource(R.string.tracks_count, recentTracks.size)
                },
                icon = Icons.Rounded.History,
                iconTint = MaterialTheme.colorScheme.onSurface,
                onClick = { selectedSmart = SmartCollection.RECENT }
            )
        }

        item {
            SmartCollectionCard(
                title = stringResource(R.string.most_played_title),
                subtitle = if (mostPlayedTracks.isEmpty()) {
                    stringResource(R.string.no_playlists)
                } else {
                    stringResource(R.string.tracks_count, mostPlayedTracks.size)
                },
                icon = Icons.Rounded.LocalFireDepartment,
                iconTint = Color(0xFFFFA726),
                onClick = { selectedSmart = SmartCollection.MOST_PLAYED }
            )
        }

        if (playlists.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.custom_playlists_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            items(playlists, key = { it.playlist.playlistId }) { item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { selectedPlaylistId = item.playlist.playlistId },
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlaylistPlay,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.playlist.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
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

@Composable
private fun SmartCollectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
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
    onTrackClick: (List<AudioTrack>, Int) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onAddToPlaylistClick: (AudioTrack) -> Unit,
    onEditTrackClick: (AudioTrack) -> Unit,
    onDeleteTrackClick: (AudioTrack) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
            TrackItemRow(
                track = track,
                isPlayingCurrent = track.id == currentTrackId,
                isFavorite = favoriteIds.contains(track.id),
                onClick = { onTrackClick(tracks, index) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onAddToPlaylist = { onAddToPlaylistClick(track) },
                onEditTrack = { onEditTrackClick(track) },
                onDeleteTrack = { onDeleteTrackClick(track) }
            )
        }
    }
}
