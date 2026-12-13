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

    val allTracks: StateFlow<List<AudioTrack>> = combine(
        repository.tracks,
        _searchQuery,
        preferences.sortOption
    ) { tracks, query, sort ->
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
        sortTracks(filtered, sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val folders: StateFlow<List<AudioFolder>> = repository.tracks
        .combine(preferences.sortOption) { tracks, sort ->
            tracks.groupBy { it.folderPath }
                .map { (path, group) ->
                    val sorted = sortTracks(group, sort)
                    AudioFolder(
                        name = sorted.firstOrNull()?.folderName ?: "Audio",
                        path = path,
                        trackCount = sorted.size,
                        tracks = sorted
                    )
                }
                .sortedBy { it.name.lowercase() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val artists: StateFlow<List<AudioArtist>> = repository.tracks
        .combine(preferences.sortOption) { tracks, sort ->
            tracks.groupBy { it.artist }
                .map { (artistName, group) ->
                    val sorted = sortTracks(group, sort)
                    AudioArtist(
                        name = artistName,
                        trackCount = sorted.size,
                        tracks = sorted
                    )
                }
                .sortedBy { it.name.lowercase() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteIds: StateFlow<Set<Long>> = repository.favoriteIds
        .combine(repository.tracks) { ids, _ -> ids.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val favoriteTracks: StateFlow<List<AudioTrack>> = combine(
        repository.tracks,
        repository.favoriteIds
    ) { tracks, ids ->
        val map = tracks.associateBy { it.id }
        ids.mapNotNull { map[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentTracks: StateFlow<List<AudioTrack>> = combine(
        repository.tracks,
        repository.recentTrackIds
    ) { tracks, ids ->
        val map = tracks.associateBy { it.id }
        ids.mapNotNull { map[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mostPlayedTracks: StateFlow<List<AudioTrack>> = combine(
        repository.tracks,
        repository.mostPlayedTrackIds
    ) { tracks, ids ->
        val map = tracks.associateBy { it.id }
        ids.mapNotNull { map[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlistsWithTracks: StateFlow<List<PlaylistWithTracks>> = combine(
        repository.playlists,
        repository.playlistCrossRefs,
        repository.tracks
    ) { playlists, refs, tracks ->
        val trackMap = tracks.associateBy { it.id }
        val refsByPlaylist = refs.groupBy { it.playlistId }
        playlists.map { pl ->
            val plTracks = refsByPlaylist[pl.playlistId].orEmpty().mapNotNull { trackMap[it.trackId] }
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

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId = playlistId, trackId = trackId)
        }
    }

    companion object {
        fun sortTracks(tracks: List<AudioTrack>, sort: SortOption): List<AudioTrack> {
            return when (sort) {
                SortOption.TITLE -> tracks.sortedBy { it.title.lowercase() }
                SortOption.ARTIST -> tracks.sortedBy { it.artist.lowercase() }
                SortOption.DURATION -> tracks.sortedByDescending { it.durationMs }
                SortOption.DATE_ADDED -> tracks.sortedByDescending { it.dateAddedSec }
            }
        }
    }
}
