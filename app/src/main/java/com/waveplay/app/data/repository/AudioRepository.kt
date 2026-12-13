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
import android.content.ContentValues
import com.waveplay.app.data.local.entity.RecentPlayEntity
import com.waveplay.app.data.local.entity.TrackMetadataEntity
import com.waveplay.app.data.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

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
    val playStats: Flow<List<RecentPlayEntity>> = dao.observeAllRecentPlays()
    val metadataOverrides: Flow<List<TrackMetadataEntity>> = dao.observeAllMetadata()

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
        val nextOrder = dao.getMaxPlaylistSortOrder(playlistId) + 1
        dao.addTrackToPlaylist(
            PlaylistTrackCrossRef(
                playlistId = playlistId,
                trackId = trackId,
                sortOrder = nextOrder
            )
        )
    }

    suspend fun addTracksToPlaylist(playlistId: Long, trackIds: List<Long>) {
        var nextOrder = dao.getMaxPlaylistSortOrder(playlistId) + 1
        trackIds.forEach { trackId ->
            dao.addTrackToPlaylist(
                PlaylistTrackCrossRef(
                    playlistId = playlistId,
                    trackId = trackId,
                    sortOrder = nextOrder++
                )
            )
        }
    }

    suspend fun reorderPlaylistTracks(playlistId: Long, orderedTrackIds: List<Long>) {
        dao.reorderPlaylistTracks(playlistId, orderedTrackIds)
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


    suspend fun updateTrackMetadata(
        track: AudioTrack,
        newTitle: String,
        newArtist: String,
        newAlbum: String
    ) {
        val title = newTitle.trim().ifBlank { track.title }
        val artist = newArtist.trim().ifBlank { track.artist }
        val album = newAlbum.trim().ifBlank { track.album }
        dao.upsertMetadata(
            TrackMetadataEntity(
                trackId = track.id,
                title = title,
                artist = artist,
                album = album
            )
        )
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.TITLE, title)
                put(MediaStore.Audio.Media.ARTIST, artist)
                put(MediaStore.Audio.Media.ALBUM, album)
            }
            context.contentResolver.update(track.contentUri, values, null, null)
        }
    }

    fun removeTrackLocally(trackId: Long) {
        _tracks.value = _tracks.value.filterNot { it.id == trackId }
    }

    fun observeSavedLyrics(trackId: Long): Flow<String?> = dao.observeLyrics(trackId)

    suspend fun saveLyrics(trackId: Long, text: String) {
        dao.upsertLyrics(LyricsEntity(trackId = trackId, lyricsText = text.trim()))
    }

    suspend fun findTrackLyrics(track: AudioTrack): String? = withContext(Dispatchers.IO) {
        extractEmbeddedLyrics(track)?.takeIf { it.isNotBlank() }
            ?: findLocalLyricsFile(track)?.takeIf { it.isNotBlank() }
    }

    private fun extractEmbeddedLyrics(track: AudioTrack): String? {
        return runCatching {
            context.contentResolver.openInputStream(track.contentUri)?.use { input ->
                val maxRead = 1024 * 1024 // Read up to 1 MB of metadata header
                val buffer = ByteArray(maxRead)
                var totalRead = 0
                while (totalRead < maxRead) {
                    val read = input.read(buffer, totalRead, maxRead - totalRead)
                    if (read <= 0) break
                    totalRead += read
                }
                if (totalRead < 16) return null
                val data = buffer.copyOf(totalRead)

                // 1. Check ID3v2 (MP3)
                if (data[0] == 'I'.code.toByte() && data[1] == 'D'.code.toByte() && data[2] == '3'.code.toByte()) {
                    parseId3v2Uslt(data)?.let { return it }
                }

                // 2. Check MP4/M4A (©lyr atom)
                parseMp4Lyrics(data)?.let { return it }

                // 3. Check FLAC/OGG Vorbis comments (LYRICS= or UNSYNCEDLYRICS=)
                parseVorbisLyrics(data)?.let { return it }

                null
            }
        }.getOrNull()
    }

    private fun parseId3v2Uslt(data: ByteArray): String? {
        if (data.size < 10) return null
        val majorVersion = data[3].toInt() and 0xFF
        if (majorVersion < 3 || majorVersion > 4) return null

        val flags = data[5].toInt() and 0xFF
        val tagSize = syncsafeToInt(data, 6)
        val tagEnd = minOf(10 + tagSize, data.size)
        var pos = 10

        // Skip extended header if present
        if ((flags and 0x40) != 0 && pos + 4 <= tagEnd) {
            val extSize = if (majorVersion == 4) syncsafeToInt(data, pos) else bigEndianToInt(data, pos)
            pos += extSize
        }

        while (pos + 10 <= tagEnd) {
            val frameId = String(data, pos, 4, StandardCharsets.US_ASCII)
            if (frameId[0] == '\u0000') break
            val frameSize = if (majorVersion == 4) {
                syncsafeToInt(data, pos + 4)
            } else {
                bigEndianToInt(data, pos + 4)
            }
            pos += 10
            if (frameSize <= 0 || pos + frameSize > tagEnd) break

            if (frameId == "USLT") {
                val decoded = decodeUsltFrame(data, pos, frameSize)
                if (!decoded.isNullOrBlank()) return cleanLrcTimestamps(decoded)
            }
            pos += frameSize
        }
        return null
    }

    private fun decodeUsltFrame(data: ByteArray, start: Int, length: Int): String? {
        if (length < 5) return null
        val encoding = data[start].toInt() and 0xFF
        // Bytes start+1 .. start+3 are 3-char language code
        var cursor = start + 4
        val end = start + length
        val charset: Charset = when (encoding) {
            0 -> Charset.forName("ISO-8859-1")
            1 -> StandardCharsets.UTF_16
            2 -> StandardCharsets.UTF_16BE
            3 -> StandardCharsets.UTF_8
            else -> StandardCharsets.UTF_8
        }

        // Skip null-terminated content descriptor
        val isTwoByte = encoding == 1 || encoding == 2
        if (isTwoByte) {
            while (cursor + 1 < end) {
                if (data[cursor].toInt() == 0 && data[cursor + 1].toInt() == 0) {
                    cursor += 2
                    break
                }
                cursor += 2
            }
        } else {
            while (cursor < end) {
                if (data[cursor].toInt() == 0) {
                    cursor += 1
                    break
                }
                cursor += 1
            }
        }

        if (cursor >= end) return null
        return String(data, cursor, end - cursor, charset).trim('\u0000', ' ', '\n', '\r')
    }

    private fun parseMp4Lyrics(data: ByteArray): String? {
        // Look for ©lyr (0xA9 'l' 'y' 'r') followed by 'data' atom
        for (i in 0 until data.size - 24) {
            if (data[i] == 0xA9.toByte() &&
                data[i + 1] == 'l'.code.toByte() &&
                data[i + 2] == 'y'.code.toByte() &&
                data[i + 3] == 'r'.code.toByte()
            ) {
                val dataAtomPos = i + 4
                val atomLen = bigEndianToInt(data, dataAtomPos)
                if (atomLen > 16 && dataAtomPos + atomLen <= data.size &&
                    data[dataAtomPos + 4] == 'd'.code.toByte() &&
                    data[dataAtomPos + 5] == 'a'.code.toByte() &&
                    data[dataAtomPos + 6] == 't'.code.toByte() &&
                    data[dataAtomPos + 7] == 'a'.code.toByte()
                ) {
                    val textStart = dataAtomPos + 16
                    val textLen = atomLen - 16
                    val text = String(data, textStart, textLen, StandardCharsets.UTF_8).trim()
                    if (text.isNotBlank()) return cleanLrcTimestamps(text)
                }
            }
        }
        return null
    }

    private fun parseVorbisLyrics(data: ByteArray): String? {
        val text = String(data, StandardCharsets.UTF_8)
        val keys = listOf("LYRICS=", "UNSYNCEDLYRICS=")
        for (key in keys) {
            val idx = text.indexOf(key, ignoreCase = true)
            if (idx >= 4) {
                // Vorbis comment length is 4-byte little-endian right before key
                val byteIdx = text.substring(0, idx).toByteArray(StandardCharsets.UTF_8).size
                if (byteIdx >= 4 && byteIdx <= data.size) {
                    val len = (data[byteIdx - 4].toInt() and 0xFF) or
                        ((data[byteIdx - 3].toInt() and 0xFF) shl 8) or
                        ((data[byteIdx - 2].toInt() and 0xFF) shl 16) or
                        ((data[byteIdx - 1].toInt() and 0xFF) shl 24)
                    val start = byteIdx + key.length
                    val valueLen = len - key.length
                    if (valueLen > 0 && start + valueLen <= data.size) {
                        val raw = String(data, start, valueLen, StandardCharsets.UTF_8).trim()
                        if (raw.isNotBlank()) return cleanLrcTimestamps(raw)
                    }
                }
            }
        }
        return null
    }

    private fun syncsafeToInt(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0x7F) shl 21) or
            ((data[offset + 1].toInt() and 0x7F) shl 14) or
            ((data[offset + 2].toInt() and 0x7F) shl 7) or
            (data[offset + 3].toInt() and 0x7F)
    }

    private fun bigEndianToInt(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
    }

    private fun findLocalLyricsFile(track: AudioTrack): String? {
        if (track.filePath.isBlank()) return null
        val audioFile = File(track.filePath)
        val parent = audioFile.parentFile ?: return null
        val baseName = audioFile.nameWithoutExtension
        val candidates = listOf(
            File(parent, "$baseName.lrc"),
            File(parent, "$baseName.txt")
        )
        for (file in candidates) {
            if (file.exists() && file.canRead()) {
                val raw = runCatching { file.readText() }.getOrNull()
                if (!raw.isNullOrBlank()) {
                    return cleanLrcTimestamps(raw)
                }
            }
        }
        return null
    }

    private fun cleanLrcTimestamps(raw: String): String {
        val lrcTagRegex = Regex("""\[(\d{1,2}:\d{2}(?:\.\d{1,3})?)]""")
        return raw.lines()
            .map { line -> line.replace(lrcTagRegex, "").trim() }
            .filter { it.isNotEmpty() && !it.startsWith("[ar:") && !it.startsWith("[ti:") && !it.startsWith("[al:") }
            .joinToString("\n")
    }
}
