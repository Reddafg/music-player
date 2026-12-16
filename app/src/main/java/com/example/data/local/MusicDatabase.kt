package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        FavoriteSongEntity::class,
        TrackStatsEntity::class,
        CustomLyricsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `songs` (
                        `id` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `titleSort` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `artistSort` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `albumSort` TEXT NOT NULL,
                        `albumId` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `dateAddedSec` INTEGER NOT NULL,
                        `dateModifiedSec` INTEGER NOT NULL,
                        `trackNumber` INTEGER NOT NULL,
                        `contentUri` TEXT NOT NULL,
                        `albumArtUri` TEXT NOT NULL,
                        `folderPath` TEXT NOT NULL,
                        `folderName` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `searchText` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_titleSort` ON `songs` (`titleSort`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_artistSort` ON `songs` (`artistSort`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_albumId` ON `songs` (`albumId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_albumSort_trackNumber_titleSort` ON `songs` (`albumSort`, `trackNumber`, `titleSort`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_dateAddedSec` ON `songs` (`dateAddedSec`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_durationMs` ON `songs` (`durationMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_folderPath` ON `songs` (`folderPath`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_artist` ON `songs` (`artist`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_searchText` ON `songs` (`searchText`)")
            }
        }

        fun create(context: Context): MusicDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                MusicDatabase::class.java,
                "pulse_music.db"
            )
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
