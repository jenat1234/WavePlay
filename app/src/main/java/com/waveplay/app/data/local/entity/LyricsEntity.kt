package com.waveplay.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lyrics")
data class LyricsEntity(
    @PrimaryKey val trackId: Long,
    val lyricsText: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)
