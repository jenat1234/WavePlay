package com.waveplay.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.waveplay.app.data.local.dao.AudioLibraryDao
import com.waveplay.app.data.local.entity.FavoriteEntity
import com.waveplay.app.data.local.entity.PlaylistEntity
import com.waveplay.app.data.local.entity.PlaylistTrackCrossRef
import com.waveplay.app.data.local.entity.RecentPlayEntity

@Database(
    entities = [
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        RecentPlayEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class WavePlayDatabase : RoomDatabase() {
    abstract fun audioLibraryDao(): AudioLibraryDao

    companion object {
        @Volatile
        private var INSTANCE: WavePlayDatabase? = null

        fun getInstance(context: Context): WavePlayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WavePlayDatabase::class.java,
                    "waveplay_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
