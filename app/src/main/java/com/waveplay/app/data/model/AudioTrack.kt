package com.waveplay.app.data.model

import android.net.Uri

data class AudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val contentUri: Uri,
    val albumArtUri: Uri?,
    val folderName: String,
    val folderPath: String,
    val filePath: String = "",
    val dateAddedSec: Long,
    val sizeBytes: Long
) {
    val contentUriString: String get() = contentUri.toString()
}

data class AudioFolder(
    val name: String,
    val path: String,
    val trackCount: Int,
    val tracks: List<AudioTrack>
)

data class AudioArtist(
    val name: String,
    val trackCount: Int,
    val tracks: List<AudioTrack>
)

enum class SortOption {
    DATE_ADDED,
    MOST_PLAYED,
    TITLE,
    ARTIST,
    DURATION
}
