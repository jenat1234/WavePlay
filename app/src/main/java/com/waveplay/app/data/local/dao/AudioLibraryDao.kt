package com.waveplay.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.waveplay.app.data.local.entity.FavoriteEntity
import com.waveplay.app.data.local.entity.LyricsEntity
import com.waveplay.app.data.local.entity.PlaylistEntity
import com.waveplay.app.data.local.entity.PlaylistTrackCrossRef
import com.waveplay.app.data.local.entity.RecentPlayEntity
import com.waveplay.app.data.local.entity.TrackMetadataEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AudioLibraryDao {

    @Query("SELECT trackId FROM favorites ORDER BY addedAtMs DESC")
    fun observeFavoriteIds(): Flow<List<Long>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE trackId = :trackId)")
    suspend fun isFavorite(trackId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE trackId = :trackId")
    suspend fun removeFavorite(trackId: Long)

    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE playlistId = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrackToPlaylist(crossRef: PlaylistTrackCrossRef)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getMaxPlaylistSortOrder(playlistId: Long): Int

    @Query("UPDATE playlist_tracks SET sortOrder = :sortOrder WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun updatePlaylistTrackOrder(playlistId: Long, trackId: Long, sortOrder: Int)

    @Transaction
    suspend fun reorderPlaylistTracks(playlistId: Long, orderedTrackIds: List<Long>) {
        orderedTrackIds.forEachIndexed { index, trackId ->
            updatePlaylistTrackOrder(playlistId, trackId, index)
        }
    }

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, sortOrder ASC, addedAtMs ASC")
    fun observeAllPlaylistTrackCrossRefs(): Flow<List<PlaylistTrackCrossRef>>

    @Query("SELECT * FROM recent_plays WHERE trackId = :trackId LIMIT 1")
    suspend fun getRecentPlay(trackId: Long): RecentPlayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentPlay(recent: RecentPlayEntity)

    @Query("SELECT trackId FROM recent_plays ORDER BY playedAtMs DESC LIMIT 40")
    fun observeRecentTrackIds(): Flow<List<Long>>

    @Query("SELECT * FROM recent_plays")
    fun observeAllRecentPlays(): Flow<List<RecentPlayEntity>>

    @Query("SELECT trackId FROM recent_plays ORDER BY playCount DESC, playedAtMs DESC LIMIT 40")
    fun observeMostPlayedTrackIds(): Flow<List<Long>>

    @Query("SELECT lyricsText FROM lyrics WHERE trackId = :trackId LIMIT 1")
    fun observeLyrics(trackId: Long): Flow<String?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(lyrics: LyricsEntity)

    @Query("SELECT * FROM track_metadata")
    fun observeAllMetadata(): Flow<List<TrackMetadataEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetadata(metadata: TrackMetadataEntity)
}
