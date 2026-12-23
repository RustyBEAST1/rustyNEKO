package com.rustyneko.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rustyneko.app.data.local.dao.AchievementDao
import com.rustyneko.app.data.local.dao.AiringScheduleDao
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.CollectionDao
import com.rustyneko.app.data.local.dao.JournalDao
import com.rustyneko.app.data.local.dao.CachedArtworkDao
import com.rustyneko.app.data.local.dao.ConnectedAccountDao
import com.rustyneko.app.data.local.dao.EpisodeProgressDao
import com.rustyneko.app.data.local.dao.FavouriteDao
import com.rustyneko.app.data.local.dao.LibraryDao
import com.rustyneko.app.data.local.dao.SyncConflictDao
import com.rustyneko.app.data.local.dao.SyncHistoryDao
import com.rustyneko.app.data.local.dao.SyncStateDao
import com.rustyneko.app.data.local.dao.UserPreferencesDao
import com.rustyneko.app.data.local.entity.AchievementEntity
import com.rustyneko.app.data.local.entity.AiringScheduleEntity
import com.rustyneko.app.data.local.entity.AnimeCollectionEntity
import com.rustyneko.app.data.local.entity.AnimeEntity
import com.rustyneko.app.data.local.entity.AnimeJournalEntity
import com.rustyneko.app.data.local.entity.CollectionEntryEntity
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
        AiringScheduleEntity::class,
        AnimeCollectionEntity::class,
        CollectionEntryEntity::class,
        AnimeJournalEntity::class,
        AchievementEntity::class,
    ],
    version = 6,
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
    abstract fun airingScheduleDao(): AiringScheduleDao
    abstract fun collectionDao(): CollectionDao
    abstract fun journalDao(): JournalDao
    abstract fun achievementDao(): AchievementDao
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

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `airing_schedule_cache` (
                    `id` TEXT NOT NULL PRIMARY KEY,
                    `anime_id` INTEGER NOT NULL,
                    `episode` INTEGER NOT NULL,
                    `airing_at` INTEGER NOT NULL,
                    `fetched_at` INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_airing_schedule_cache_airing_at` ON `airing_schedule_cache` (`airing_at`)")
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `anime_collections` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `collection_entries` (
                    `collection_id` INTEGER NOT NULL,
                    `anime_id` INTEGER NOT NULL,
                    `position` INTEGER NOT NULL,
                    `added_at` INTEGER NOT NULL,
                    PRIMARY KEY(`collection_id`, `anime_id`)
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_collection_entries_anime_id` ON `collection_entries` (`anime_id`)")
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `anime_journal_entries` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `anime_id` INTEGER NOT NULL,
                    `review` TEXT NOT NULL,
                    `private_notes` TEXT NOT NULL,
                    `personal_rating` REAL,
                    `favourite_characters` TEXT NOT NULL,
                    `memorable_moments` TEXT NOT NULL,
                    `favourite_episodes` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_anime_journal_entries_anime_id` ON `anime_journal_entries` (`anime_id`)")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `achievements` (
                    `id` TEXT NOT NULL PRIMARY KEY,
                    `title` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `unlocked_at` INTEGER,
                    `progress` INTEGER NOT NULL,
                    `target` INTEGER NOT NULL
                )
                """.trimIndent(),
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
}