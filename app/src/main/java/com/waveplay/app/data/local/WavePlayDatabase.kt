package com.waveplay.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.waveplay.app.data.local.dao.AudioLibraryDao
import com.waveplay.app.data.local.entity.FavoriteEntity
import com.waveplay.app.data.local.entity.LyricsEntity
import com.waveplay.app.data.local.entity.PlaylistEntity
import com.waveplay.app.data.local.entity.PlaylistTrackCrossRef
import com.waveplay.app.data.local.entity.RecentPlayEntity
import com.waveplay.app.data.local.entity.TrackMetadataEntity

@Database(
    entities = [
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        RecentPlayEntity::class,
        LyricsEntity::class,
        TrackMetadataEntity::class
    ],
    version = 5,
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

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `lyrics` (`trackId` INTEGER NOT NULL, `lyricsText` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`trackId`))"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `track_metadata` (`trackId` INTEGER NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`trackId`))"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE playlist_tracks ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    UPDATE playlist_tracks
                    SET sortOrder = (
                        SELECT COUNT(*) FROM playlist_tracks AS p2
                        WHERE p2.playlistId = playlist_tracks.playlistId
                          AND (p2.addedAtMs < playlist_tracks.addedAtMs
                               OR (p2.addedAtMs = playlist_tracks.addedAtMs AND p2.trackId < playlist_tracks.trackId))
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): WavePlayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WavePlayDatabase::class.java,
                    "waveplay_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
