package com.waveplay.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waveplay.app.data.local.entity.PlaylistEntity
import com.waveplay.app.data.model.AudioArtist
import com.waveplay.app.data.model.AudioFolder
import com.waveplay.app.data.model.AudioTrack
import com.waveplay.app.data.model.SortOption
import com.waveplay.app.data.preferences.UserPreferences
import com.waveplay.app.data.repository.AudioRepository
import com.waveplay.app.player.PlayerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PlaylistWithTracks(
    val playlist: PlaylistEntity,
    val tracks: List<AudioTrack>
)

class LibraryViewModel(
    private val repository: AudioRepository,
    private val preferences: UserPreferences,
    private val playerController: PlayerController
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    val sortOption: StateFlow<SortOption> = preferences.sortOption
    val sortAscending: StateFlow<Boolean> = preferences.sortAscending

    private val resolvedTracks: StateFlow<List<AudioTrack>> = combine(
        repository.tracks,
        repository.metadataOverrides
    ) { tracks, overrides ->
        if (overrides.isEmpty()) {
            tracks
        } else {
            val map = overrides.associateBy { it.trackId }
            tracks.map { track ->
                val ov = map[track.id]
                if (ov != null) {
                    track.copy(title = ov.title, artist = ov.artist, album = ov.album)
                } else {
                    track
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val playCountMap: StateFlow<Map<Long, Int>> = combine(
        repository.playStats,
        resolvedTracks
    ) { stats, _ ->
        stats.associate { it.trackId to it.playCount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val allTracks: StateFlow<List<AudioTrack>> = combine(
        resolvedTracks,
        _searchQuery,
        preferences.sortOption,
        preferences.sortAscending,
        playCountMap
    ) { tracks, query, sort, asc, counts ->
        val filtered = if (query.isBlank()) {
            tracks
        } else {
            val q = query.trim().lowercase()
            tracks.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q)
            }
        }
        sortTracks(filtered, sort, asc, counts)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val folders: StateFlow<List<AudioFolder>> = combine(
        resolvedTracks,
        preferences.sortOption,
        preferences.sortAscending,
        playCountMap
    ) { tracks, sort, asc, counts ->
        tracks.groupBy { it.folderPath }
            .map { (path, group) ->
                val sorted = sortTracks(group, sort, asc, counts)
                AudioFolder(
                    name = sorted.firstOrNull()?.folderName ?: "Audio",
                    path = path,
                    trackCount = sorted.size,
                    tracks = sorted
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val artists: StateFlow<List<AudioArtist>> = combine(
        resolvedTracks,
        preferences.sortOption,
        preferences.sortAscending,
        playCountMap
    ) { tracks, sort, asc, counts ->
        tracks.groupBy { it.artist }
            .map { (artistName, group) ->
                val sorted = sortTracks(group, sort, asc, counts)
                AudioArtist(
                    name = artistName,
                    trackCount = sorted.size,
                    tracks = sorted
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteIds: StateFlow<Set<Long>> = repository.favoriteIds
        .combine(resolvedTracks) { ids, _ -> ids.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val favoriteTracks: StateFlow<List<AudioTrack>> = combine(
        resolvedTracks,
        repository.favoriteIds
    ) { tracks, ids ->
        val map = tracks.associateBy { it.id }
        ids.mapNotNull { map[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentTracks: StateFlow<List<AudioTrack>> = combine(
        resolvedTracks,
        repository.recentTrackIds
    ) { tracks, ids ->
        val map = tracks.associateBy { it.id }
        ids.mapNotNull { map[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mostPlayedTracks: StateFlow<List<AudioTrack>> = combine(
        resolvedTracks,
        repository.mostPlayedTrackIds
    ) { tracks, ids ->
        val map = tracks.associateBy { it.id }
        ids.mapNotNull { map[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlistsWithTracks: StateFlow<List<PlaylistWithTracks>> = combine(
        repository.playlists,
        repository.playlistCrossRefs,
        resolvedTracks
    ) { playlists, refs, tracks ->
        val trackMap = tracks.associateBy { it.id }
        val refsByPlaylist = refs.groupBy { it.playlistId }
        playlists.map { pl ->
            val plTracks = refsByPlaylist[pl.playlistId].orEmpty()
                .sortedWith(compareBy({ it.sortOrder }, { it.addedAtMs }))
                .mapNotNull { trackMap[it.trackId] }
            PlaylistWithTracks(playlist = pl, tracks = plTracks)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun scanLibrary() {
        viewModelScope.launch {
            _isScanning.value = true
            val scanned = repository.scanDeviceAudio()
            playerController.updateTrackCatalog(scanned)
            _isScanning.value = false
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOption(option: SortOption) {
        preferences.setSortOption(option)
    }

    fun playFromList(tracks: List<AudioTrack>, index: Int) {
        playerController.playQueue(tracks, index)
    }

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch {
            repository.toggleFavorite(trackId)
        }
    }

    fun editTrackInfo(track: AudioTrack, title: String, artist: String, album: String) {
        viewModelScope.launch {
            repository.updateTrackMetadata(track, title, artist, album)
            playerController.updateTrackCatalog(resolvedTracks.value)
        }
    }

    fun removeTrackLocally(trackId: Long) {
        repository.removeTrackLocally(trackId)
    }

    fun createPlaylist(name: String, initialTrackId: Long? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            if (initialTrackId != null) {
                repository.addTrackToPlaylist(id, initialTrackId)
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, trackId)
        }
    }

    fun addTracksToPlaylist(playlistId: Long, trackIds: List<Long>) {
        if (trackIds.isEmpty()) return
        viewModelScope.launch {
            repository.addTracksToPlaylist(playlistId, trackIds)
        }
    }

    fun reorderPlaylistTracks(playlistId: Long, orderedTrackIds: List<Long>) {
        viewModelScope.launch {
            repository.reorderPlaylistTracks(playlistId, orderedTrackIds)
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId = playlistId, trackId = trackId)
        }
    }

    companion object {
        fun sortTracks(
            tracks: List<AudioTrack>,
            sort: SortOption,
            ascending: Boolean = true,
            playCounts: Map<Long, Int> = emptyMap()
        ): List<AudioTrack> {
            val sorted = when (sort) {
                SortOption.TITLE -> tracks.sortedBy { it.title.lowercase() }
                SortOption.ARTIST -> tracks.sortedBy { it.artist.lowercase() }
                SortOption.DURATION -> tracks.sortedBy { it.durationMs }
                SortOption.DATE_ADDED -> tracks.sortedBy { it.dateAddedSec }
                SortOption.MOST_PLAYED -> tracks.sortedBy { playCounts[it.id] ?: 0 }
            }
            return if (ascending) sorted else sorted.reversed()
        }
    }
}
