package com.waveplay.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 2,
    exportSchema = true
)
abstract class WavePlayDatabase : RoomDatabase() {
    abstract fun audioLibraryDao(): AudioLibraryDao

    companion object {
        @Volatile
        private var INSTANCE: WavePlayDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recent_plays ADD COLUMN playCount INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun getInstance(context: Context): WavePlayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WavePlayDatabase::class.java,
                    "waveplay_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
