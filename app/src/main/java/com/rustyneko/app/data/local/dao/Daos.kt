package com.rustyneko.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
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
import com.rustyneko.app.data.local.entity.LibraryEntryWithAnime
import com.rustyneko.app.data.local.entity.LibraryTombstoneEntity
import com.rustyneko.app.data.local.entity.SyncBaselineEntity
import com.rustyneko.app.data.local.entity.SyncConflictEntity
import com.rustyneko.app.data.local.entity.SyncHistoryEntity
import com.rustyneko.app.data.local.entity.UserPreferencesEntity
import com.rustyneko.app.domain.model.Provider
import kotlinx.coroutines.flow.Flow

@Dao
interface AnimeDao {
    @Query("SELECT * FROM anime WHERE id = :id")
    fun observeById(id: Long): Flow<AnimeEntity?>

    @Query("SELECT * FROM anime WHERE id = :id")
    suspend fun getById(id: Long): AnimeEntity?

    @Query("SELECT * FROM anime")
    suspend fun getAll(): List<AnimeEntity>

    @Query("SELECT * FROM anime WHERE anilist_id = :anilistId LIMIT 1")
    suspend fun findByAniListId(anilistId: Int): AnimeEntity?

    @Query("SELECT * FROM anime WHERE mal_id = :malId LIMIT 1")
    suspend fun findByMalId(malId: Int): AnimeEntity?

    @Query("SELECT * FROM anime WHERE kitsu_id = :kitsuId LIMIT 1")
    suspend fun findByKitsuId(kitsuId: String): AnimeEntity?

    @Query("SELECT * FROM anime WHERE imdb_id = :imdbId LIMIT 1")
    suspend fun findByImdbId(imdbId: String): AnimeEntity?

    @Query("UPDATE anime SET imdb_id = :imdbId WHERE id = :animeId")
    suspend fun updateImdbId(animeId: Long, imdbId: String)

    @Query(
        "SELECT * FROM anime WHERE LOWER(title) = LOWER(:title) " +
            "OR LOWER(COALESCE(english_title, '')) = LOWER(:title) " +
            "OR LOWER(COALESCE(japanese_title, '')) = LOWER(:title) LIMIT 5",
    )
    suspend fun findByTitle(title: String): List<AnimeEntity>

    @Upsert
    suspend fun upsert(entity: AnimeEntity): Long
}

@Dao
interface LibraryDao {
    @Transaction
    @Query("SELECT * FROM library_entries")
    fun observeAllWithAnime(): Flow<List<LibraryEntryWithAnime>>

    @Transaction
    @Query("SELECT * FROM library_entries WHERE anime_id = :animeId LIMIT 1")
    fun observeByAnimeId(animeId: Long): Flow<LibraryEntryWithAnime?>

    @Query("SELECT * FROM library_entries WHERE anime_id = :animeId LIMIT 1")
    suspend fun getByAnimeId(animeId: Long): LibraryEntryEntity?

    @Query("SELECT * FROM library_entries")
    suspend fun getAll(): List<LibraryEntryEntity>

    @Query("SELECT * FROM library_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LibraryEntryEntity?

    @Upsert
    suspend fun upsert(entry: LibraryEntryEntity): Long

    @Query("DELETE FROM library_entries WHERE anime_id = :animeId")
    suspend fun deleteByAnimeId(animeId: Long)

    @Query("DELETE FROM library_entries WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface EpisodeProgressDao {
    @Query("SELECT * FROM episode_progress WHERE anime_id = :animeId ORDER BY episode_number")
    fun observeForAnime(animeId: Long): Flow<List<EpisodeProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(progress: EpisodeProgressEntity)

    @Query("DELETE FROM episode_progress WHERE anime_id = :animeId AND episode_number = :episodeNumber")
    suspend fun deleteEpisode(animeId: Long, episodeNumber: Int)

    @Query("DELETE FROM episode_progress WHERE anime_id = :animeId AND episode_number > :episodeNumber")
    suspend fun deleteAfter(animeId: Long, episodeNumber: Int)

    @Query("DELETE FROM episode_progress WHERE anime_id = :animeId")
    suspend fun deleteForAnime(animeId: Long)
}

@Dao
interface FavouriteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(favourite: FavouriteEntity)

    @Query("DELETE FROM favourites WHERE anime_id = :animeId")
    suspend fun delete(animeId: Long)

    @Query("SELECT anime_id FROM favourites")
    fun observeIds(): Flow<List<Long>>
}

@Dao
interface UserPreferencesDao {
    @Query("SELECT * FROM user_preferences WHERE id = 1")
    fun observe(): Flow<UserPreferencesEntity?>

    @Query("SELECT * FROM user_preferences WHERE id = 1")
    suspend fun get(): UserPreferencesEntity?

    @Upsert
    suspend fun upsert(entity: UserPreferencesEntity)
}

@Dao
interface ConnectedAccountDao {
    @Query("SELECT * FROM connected_accounts ORDER BY connected_at")
    fun observeAll(): Flow<List<ConnectedAccountEntity>>

    @Query("SELECT * FROM connected_accounts WHERE provider = :provider LIMIT 1")
    suspend fun get(provider: Provider): ConnectedAccountEntity?

    @Query("SELECT provider FROM connected_accounts")
    suspend fun getProviders(): List<Provider>

    @Upsert
    suspend fun upsert(entity: ConnectedAccountEntity)

    @Query("DELETE FROM connected_accounts WHERE provider = :provider")
    suspend fun delete(provider: Provider)
}

@Dao
interface SyncHistoryDao {
    @Query("SELECT * FROM sync_history ORDER BY started_at DESC")
    fun observeAll(): Flow<List<SyncHistoryEntity>>

    @Query("SELECT * FROM sync_history WHERE provider = :provider ORDER BY started_at DESC")
    fun observeForProvider(provider: Provider): Flow<List<SyncHistoryEntity>>

    @Insert
    suspend fun insert(entity: SyncHistoryEntity): Long

    @Query("SELECT * FROM sync_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SyncHistoryEntity?
}

@Dao
interface CachedArtworkDao {
    @Query("SELECT * FROM cached_artwork WHERE anime_id = :animeId ORDER BY kind, quality_score DESC")
    fun observeForAnime(animeId: Long): Flow<List<CachedArtworkEntity>>

    @Query("SELECT * FROM cached_artwork WHERE anime_id = :animeId ORDER BY kind, quality_score DESC")
    suspend fun getForAnime(animeId: Long): List<CachedArtworkEntity>

    @Upsert
    suspend fun upsertAll(entries: List<CachedArtworkEntity>)

    @Query("DELETE FROM cached_artwork WHERE anime_id = :animeId")
    suspend fun deleteForAnime(animeId: Long)
}

@Dao
interface SyncStateDao {
    @Query("SELECT * FROM sync_baselines WHERE provider = :provider")
    suspend fun getBaselines(provider: Provider): List<SyncBaselineEntity>

    @Query("SELECT * FROM sync_baselines WHERE provider = :provider AND anime_id = :animeId LIMIT 1")
    suspend fun getBaseline(provider: Provider, animeId: Long): SyncBaselineEntity?

    @Upsert
    suspend fun upsertBaseline(entity: SyncBaselineEntity)

    @Query("DELETE FROM sync_baselines WHERE provider = :provider AND anime_id = :animeId")
    suspend fun deleteBaseline(provider: Provider, animeId: Long)

    @Query("DELETE FROM sync_baselines WHERE anime_id = :animeId")
    suspend fun deleteBaselinesForAnime(animeId: Long)

    @Query("SELECT * FROM library_tombstones")
    suspend fun getTombstones(): List<LibraryTombstoneEntity>

    @Query("SELECT * FROM library_tombstones WHERE anime_id = :animeId LIMIT 1")
    suspend fun getTombstone(animeId: Long): LibraryTombstoneEntity?

    @Upsert
    suspend fun upsertTombstone(entity: LibraryTombstoneEntity)

    @Query("DELETE FROM library_tombstones WHERE anime_id = :animeId")
    suspend fun deleteTombstone(animeId: Long)
}

@Dao
interface SyncConflictDao {
    @Query("SELECT * FROM sync_conflicts WHERE resolved_at IS NULL ORDER BY detected_at DESC")
    fun observeUnresolved(): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts ORDER BY detected_at DESC")
    fun observeAll(): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts WHERE provider = :provider AND resolved_at IS NULL ORDER BY detected_at DESC")
    fun observeUnresolvedForProvider(provider: Provider): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SyncConflictEntity?

    @Query("SELECT * FROM sync_conflicts WHERE provider = :provider AND anime_id = :animeId AND resolved_at IS NULL LIMIT 1")
    suspend fun findUnresolved(provider: Provider, animeId: Long): SyncConflictEntity?

    @Upsert
    suspend fun upsert(entity: SyncConflictEntity): Long

    @Query("UPDATE sync_conflicts SET resolved_at = :resolvedAt, resolution = :resolution WHERE id = :id")
    suspend fun markResolved(id: Long, resolvedAt: Long, resolution: com.rustyneko.app.domain.model.ConflictResolution)
}

@Dao
interface AiringScheduleDao {
    @Query("SELECT * FROM airing_schedule_cache WHERE airing_at BETWEEN :startEpochSec AND :endEpochSec ORDER BY airing_at ASC")
    suspend fun getRange(startEpochSec: Long, endEpochSec: Long): List<AiringScheduleEntity>

    @Upsert
    suspend fun upsertAll(entries: List<AiringScheduleEntity>)

    @Query("DELETE FROM airing_schedule_cache WHERE airing_at < :cutoffEpochSec")
    suspend fun deleteBefore(cutoffEpochSec: Long)
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM anime_collections ORDER BY updated_at DESC")
    fun observeAllCollections(): Flow<List<AnimeCollectionEntity>>

    @Query("SELECT * FROM anime_collections ORDER BY updated_at DESC")
    suspend fun getAllCollections(): List<AnimeCollectionEntity>

    @Query("SELECT * FROM anime_collections WHERE id = :id LIMIT 1")
    suspend fun getCollection(id: Long): AnimeCollectionEntity?

    @Upsert
    suspend fun upsertCollection(entity: AnimeCollectionEntity): Long

    @Query("DELETE FROM anime_collections WHERE id = :id")
    suspend fun deleteCollection(id: Long)

    @Query("SELECT * FROM collection_entries WHERE collection_id = :collectionId ORDER BY position ASC, added_at ASC")
    fun observeEntries(collectionId: Long): Flow<List<CollectionEntryEntity>>

    @Query("SELECT * FROM collection_entries ORDER BY position ASC, added_at ASC")
    fun observeAllEntries(): Flow<List<CollectionEntryEntity>>

    @Query("SELECT * FROM collection_entries WHERE collection_id = :collectionId ORDER BY position ASC, added_at ASC")
    suspend fun getEntries(collectionId: Long): List<CollectionEntryEntity>

    @Query("SELECT * FROM collection_entries")
    suspend fun getAllEntries(): List<CollectionEntryEntity>

    @Upsert
    suspend fun upsertEntry(entry: CollectionEntryEntity)

    @Query("DELETE FROM collection_entries WHERE collection_id = :collectionId AND anime_id = :animeId")
    suspend fun deleteEntry(collectionId: Long, animeId: Long)

    @Query("DELETE FROM collection_entries WHERE collection_id = :collectionId")
    suspend fun deleteEntriesForCollection(collectionId: Long)
}

@Dao
interface JournalDao {
    @Query("SELECT * FROM anime_journal_entries ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<AnimeJournalEntity>>

    @Query("SELECT * FROM anime_journal_entries WHERE anime_id = :animeId ORDER BY updated_at DESC")
    fun observeForAnime(animeId: Long): Flow<List<AnimeJournalEntity>>

    @Query("SELECT * FROM anime_journal_entries ORDER BY updated_at DESC")
    suspend fun getAll(): List<AnimeJournalEntity>

    @Query("SELECT * FROM anime_journal_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AnimeJournalEntity?

    @Upsert
    suspend fun upsert(entity: AnimeJournalEntity): Long

    @Query("DELETE FROM anime_journal_entries WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements ORDER BY unlocked_at DESC, id ASC")
    fun observeAll(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAll(): List<AchievementEntity>

    @Upsert
    suspend fun upsertAll(entries: List<AchievementEntity>)
}