package com.rustyneko.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.CachedArtworkDao
import com.rustyneko.app.data.local.dao.ConnectedAccountDao
import com.rustyneko.app.data.local.dao.EpisodeProgressDao
import com.rustyneko.app.data.local.dao.FavouriteDao
import com.rustyneko.app.data.local.dao.LibraryDao
import com.rustyneko.app.data.local.dao.SyncConflictDao
import com.rustyneko.app.data.local.dao.SyncHistoryDao
import com.rustyneko.app.data.local.dao.SyncStateDao
import com.rustyneko.app.data.local.dao.UserPreferencesDao
import com.rustyneko.app.data.local.entity.AnimeEntity
import com.rustyneko.app.data.local.entity.CachedArtworkEntity
import com.rustyneko.app.data.local.entity.ConnectedAccountEntity
import com.rustyneko.app.data.local.entity.EpisodeProgressEntity
import com.rustyneko.app.data.local.entity.FavouriteEntity
import com.rustyneko.app.data.local.entity.LibraryEntryEntity
import com.rustyneko.app.data.local.entity.LibraryTombstoneEntity
import com.rustyneko.app.data.local.entity.SyncBaselineEntity
import com.rustyneko.app.data.local.entity.SyncConflictEntity
import com.rustyneko.app.data.local.entity.SyncHistoryEntity
import com.rustyneko.app.data.local.entity.UserPreferencesEntity

@Database(
    entities = [
        AnimeEntity::class,
        LibraryEntryEntity::class,
        EpisodeProgressEntity::class,
        FavouriteEntity::class,
        UserPreferencesEntity::class,
        ConnectedAccountEntity::class,
        SyncHistoryEntity::class,
        CachedArtworkEntity::class,
        SyncBaselineEntity::class,
        SyncConflictEntity::class,
        LibraryTombstoneEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class RustyNekoDatabase : RoomDatabase() {
    abstract fun animeDao(): AnimeDao
    abstract fun libraryDao(): LibraryDao
    abstract fun episodeProgressDao(): EpisodeProgressDao
    abstract fun favouriteDao(): FavouriteDao
    abstract fun userPreferencesDao(): UserPreferencesDao
    abstract fun connectedAccountDao(): ConnectedAccountDao
    abstract fun syncHistoryDao(): SyncHistoryDao
    abstract fun cachedArtworkDao(): CachedArtworkDao
    abstract fun syncStateDao(): SyncStateDao
    abstract fun syncConflictDao(): SyncConflictDao
}

/**
 * Explicit migrations. Version 1 was the initial internal schema (without the conflict queue);
 * version 2 adds the durable conflict table. Never use destructive fallback in production.
 */
object DatabaseMigrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `sync_conflicts` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `provider` TEXT NOT NULL,
                    `anime_id` INTEGER NOT NULL,
                    `anime_title` TEXT NOT NULL,
                    `remote_anime_id` TEXT,
                    `remote_entry_id` TEXT,
                    `reason` TEXT NOT NULL,
                    `local_exists` INTEGER NOT NULL,
                    `remote_exists` INTEGER NOT NULL,
                    `local_payload` TEXT,
                    `remote_payload` TEXT,
                    `conflicting_fields` TEXT NOT NULL,
                    `detected_at` INTEGER NOT NULL,
                    `resolved_at` INTEGER,
                    `resolution` TEXT
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_conflicts_resolved_at` ON `sync_conflicts` (`resolved_at`)")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `anime` ADD COLUMN `imdb_id` TEXT")
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}