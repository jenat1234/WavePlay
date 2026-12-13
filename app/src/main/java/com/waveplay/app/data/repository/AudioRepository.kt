package com.waveplay.app.data.repository

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.waveplay.app.data.local.dao.AudioLibraryDao
import com.waveplay.app.data.local.entity.FavoriteEntity
import com.waveplay.app.data.local.entity.LyricsEntity
import com.waveplay.app.data.local.entity.PlaylistEntity
import com.waveplay.app.data.local.entity.PlaylistTrackCrossRef
import com.waveplay.app.data.local.entity.RecentPlayEntity
import com.waveplay.app.data.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

class AudioRepository(
    private val context: Context,
    private val dao: AudioLibraryDao
) {
    private val _tracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    val tracks: StateFlow<List<AudioTrack>> = _tracks.asStateFlow()

    val favoriteIds: Flow<List<Long>> = dao.observeFavoriteIds()
    val playlists: Flow<List<PlaylistEntity>> = dao.observePlaylists()
    val playlistCrossRefs: Flow<List<PlaylistTrackCrossRef>> = dao.observeAllPlaylistTrackCrossRefs()
    val recentTrackIds: Flow<List<Long>> = dao.observeRecentTrackIds()
    val mostPlayedTrackIds: Flow<List<Long>> = dao.observeMostPlayedTrackIds()

    suspend fun scanDeviceAudio(): List<AudioTrack> = withContext(Dispatchers.IO) {
        val result = mutableListOf<AudioTrack>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.SIZE
        )

        val selection = "${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf("1500")
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

                val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown Track"
                    val rawArtist = cursor.getString(artistCol)
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") {
                        "Unknown Artist"
                    } else {
                        rawArtist
                    }
                    val rawAlbum = cursor.getString(albumCol)
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") {
                        "Unknown Album"
                    } else {
                        rawAlbum
                    }
                    val albumId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val dataPath = cursor.getString(dataCol) ?: ""
                    val dateAddedSec = cursor.getLong(dateCol)
                    val sizeBytes = cursor.getLong(sizeCol)

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val albumArtUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBaseUri, albumId)
                    } else {
                        null
                    }

                    val parentFile = if (dataPath.isNotBlank()) File(dataPath).parentFile else null
                    val folderName = parentFile?.name?.takeIf { it.isNotBlank() } ?: "Audio"
                    val folderPath = parentFile?.absolutePath ?: "/Audio"

                    result.add(
                        AudioTrack(
                            id = id,
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = durationMs,
                            contentUri = contentUri,
                            albumArtUri = albumArtUri,
                            folderName = folderName,
                            folderPath = folderPath,
                            filePath = dataPath,
                            dateAddedSec = dateAddedSec,
                            sizeBytes = sizeBytes
                        )
                    )
                }
            }
        }

        _tracks.value = result
        result
    }

    suspend fun toggleFavorite(trackId: Long) {
        if (dao.isFavorite(trackId)) {
            dao.removeFavorite(trackId)
        } else {
            dao.addFavorite(FavoriteEntity(trackId = trackId))
        }
    }

    suspend fun createPlaylist(name: String): Long {
        return dao.createPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        dao.addTrackToPlaylist(PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId))
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        dao.removeTrackFromPlaylist(playlistId = playlistId, trackId = trackId)
    }

    suspend fun recordRecentPlay(trackId: Long) {
        if (trackId > 0L) {
            val existing = dao.getRecentPlay(trackId)
            val nextCount = (existing?.playCount ?: 0) + 1
            dao.upsertRecentPlay(
                RecentPlayEntity(
                    trackId = trackId,
                    playedAtMs = System.currentTimeMillis(),
                    playCount = nextCount
                )
            )
        }
    }

    fun observeSavedLyrics(trackId: Long): Flow<String?> = dao.observeLyrics(trackId)

    suspend fun saveLyrics(trackId: Long, text: String) {
        dao.upsertLyrics(LyricsEntity(trackId = trackId, lyricsText = text.trim()))
    }

    suspend fun findLocalLyricsFile(track: AudioTrack): String? = withContext(Dispatchers.IO) {
        if (track.filePath.isBlank()) return@withContext null
        val audioFile = File(track.filePath)
        val parent = audioFile.parentFile ?: return@withContext null
        val baseName = audioFile.nameWithoutExtension
        val candidates = listOf(
            File(parent, "$baseName.lrc"),
            File(parent, "$baseName.txt")
        )
        for (file in candidates) {
            if (file.exists() && file.canRead()) {
                val raw = runCatching { file.readText() }.getOrNull()
                if (!raw.isNullOrBlank()) {
                    return@withContext cleanLrcTimestamps(raw)
                }
            }
        }
        null
    }

    private fun cleanLrcTimestamps(raw: String): String {
        val lrcTagRegex = Regex("""\[(\d{1,2}:\d{2}(?:\.\d{1,3})?)]""")
        return raw.lines()
            .map { line -> line.replace(lrcTagRegex, "").trim() }
            .filter { it.isNotEmpty() && !it.startsWith("[ar:") && !it.startsWith("[ti:") && !it.startsWith("[al:") }
            .joinToString("\n")
    }
}
