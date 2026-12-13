package com.waveplay.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_plays")
data class RecentPlayEntity(
    @PrimaryKey val trackId: Long,
    val playedAtMs: Long = System.currentTimeMillis(),
    val playCount: Int = 1
)
