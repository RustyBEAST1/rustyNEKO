package com.rustyneko.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.rustyneko.app.domain.artwork.ArtworkKind
import com.rustyneko.app.domain.model.AiringStatus
import com.rustyneko.app.domain.model.AnimeFormat
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.ConflictPolicy
import com.rustyneko.app.domain.model.ConflictResolution
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.SyncConflictReason
import com.rustyneko.app.domain.model.SyncRunStatus
import com.rustyneko.app.domain.model.SyncTrigger
import com.rustyneko.app.domain.model.ThemeMode
import com.rustyneko.app.domain.model.TrackingStatus
import java.time.LocalDate

@Entity(
    tableName = "anime",
    indices = [
        Index(value = ["anilist_id"], unique = true),
        Index(value = ["mal_id"], unique = true),
        Index(value = ["kitsu_id"], unique = true),
        Index(value = ["title"]),
    ],
)
data class AnimeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "anilist_id") val anilistId: Int? = null,
    @ColumnInfo(name = "mal_id") val malId: Int? = null,
    @ColumnInfo(name = "kitsu_id") val kitsuId: String? = null,
    @ColumnInfo(name = "imdb_id") val imdbId: String? = null,
    val title: String,
    @ColumnInfo(name = "english_title") val englishTitle: String? = null,
    @ColumnInfo(name = "japanese_title") val japaneseTitle: String? = null,
    @ColumnInfo(name = "alternative_titles") val alternativeTitles: List<String> = emptyList(),
    val synopsis: String? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val format: AnimeFormat = AnimeFormat.UNKNOWN,
    @ColumnInfo(name = "release_year") val releaseYear: Int? = null,
    val season: AnimeSeason = AnimeSeason.UNKNOWN,
    @ColumnInfo(name = "episode_count") val episodeCount: Int? = null,
    @ColumnInfo(name = "airing_status") val airingStatus: AiringStatus = AiringStatus.UNKNOWN,
    val studios: List<String> = emptyList(),
    @ColumnInfo(name = "average_rating") val averageRating: Double? = null,
    @ColumnInfo(name = "cover_image") val coverImage: String? = null,
    @ColumnInfo(name = "poster_image") val posterImage: String? = null,
    @ColumnInfo(name = "banner_image") val bannerImage: String? = null,
    @ColumnInfo(name = "source_provider") val sourceProvider: Provider,
    @ColumnInfo(name = "site_url") val siteUrl: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "library_entries",
    foreignKeys = [
        ForeignKey(
            entity = AnimeEntity::class,
            parentColumns = ["id"],
            childColumns = ["anime_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["anime_id"], unique = true), Index(value = ["status"])],
)
data class LibraryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "anime_id") val animeId: Long,
    val status: TrackingStatus,
    @ColumnInfo(name = "current_episode") val currentEpisode: Int = 0,
    @ColumnInfo(name = "total_episodes") val totalEpisodes: Int? = null,
    @ColumnInfo(name = "personal_rating") val personalRating: Double? = null,
    @ColumnInfo(name = "is_favourite") val isFavourite: Boolean = false,
    @ColumnInfo(name = "start_date") val startDate: LocalDate? = null,
    @ColumnInfo(name = "finish_date") val finishDate: LocalDate? = null,
    val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = 0L,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0L,
    @ColumnInfo(name = "dirty_providers") val dirtyProviders: Set<Provider> = emptySet(),
    @ColumnInfo(name = "last_modified_provider") val lastModifiedProvider: Provider? = null,
)

data class LibraryEntryWithAnime(
    @Embedded val entry: LibraryEntryEntity,
    @Relation(parentColumn = "anime_id", entityColumn = "id") val anime: AnimeEntity,
)

@Entity(
    tableName = "episode_progress",
    foreignKeys = [
        ForeignKey(
            entity = AnimeEntity::class,
            parentColumns = ["id"],
            childColumns = ["anime_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["anime_id", "episode_number"], unique = true)],
)
data class EpisodeProgressEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "anime_id") val animeId: Long,
    @ColumnInfo(name = "episode_number") val episodeNumber: Int,
    @ColumnInfo(name = "watched_at") val watchedAt: Long,
)

@Entity(
    tableName = "favourites",
    foreignKeys = [
        ForeignKey(
            entity = AnimeEntity::class,
            parentColumns = ["id"],
            childColumns = ["anime_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class FavouriteEntity(
    @PrimaryKey @ColumnInfo(name = "anime_id") val animeId: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "default_catalog_provider") val defaultCatalogProvider: Provider = Provider.ANILIST,
    @ColumnInfo(name = "default_library_provider") val defaultLibraryProvider: Provider = Provider.ANILIST,
    @ColumnInfo(name = "conflict_policy") val conflictPolicy: ConflictPolicy = ConflictPolicy.ASK,
    @ColumnInfo(name = "provider_priority") val providerPriority: List<Provider> =
        listOf(Provider.ANILIST, Provider.MYANIMELIST, Provider.KITSU),
    @ColumnInfo(name = "auto_sync_on_connect") val autoSyncOnConnect: Boolean = true,
    @ColumnInfo(name = "theme_mode") val themeMode: ThemeMode = ThemeMode.SYSTEM,
    @ColumnInfo(name = "high_quality_artwork_only") val highQualityArtworkOnly: Boolean = true,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0L,
)

/** Account metadata only. Access and refresh tokens live exclusively in the encrypted token vault. */
@Entity(tableName = "connected_accounts")
data class ConnectedAccountEntity(
    @PrimaryKey val provider: Provider,
    @ColumnInfo(name = "remote_user_id") val remoteUserId: String,
    val username: String,
    @ColumnInfo(name = "avatar_url") val avatarUrl: String? = null,
    @ColumnInfo(name = "token_expires_at") val tokenExpiresAt: Long? = null,
    @ColumnInfo(name = "connected_at") val connectedAt: Long,
    val scopes: List<String> = emptyList(),
)

@Entity(
    tableName = "sync_history",
    indices = [Index(value = ["provider", "started_at"])],
)
data class SyncHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val provider: Provider,
    val trigger: SyncTrigger,
    val status: SyncRunStatus,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "finished_at") val finishedAt: Long? = null,
    @ColumnInfo(name = "imported_count") val importedCount: Int = 0,
    @ColumnInfo(name = "pulled_count") val pulledCount: Int = 0,
    @ColumnInfo(name = "pushed_count") val pushedCount: Int = 0,
    @ColumnInfo(name = "deleted_count") val deletedCount: Int = 0,
    @ColumnInfo(name = "conflict_count") val conflictCount: Int = 0,
    @ColumnInfo(name = "skipped_count") val skippedCount: Int = 0,
    @ColumnInfo(name = "failed_count") val failedCount: Int = 0,
    val message: String? = null,
)

@Entity(
    tableName = "cached_artwork",
    foreignKeys = [
        ForeignKey(
            entity = AnimeEntity::class,
            parentColumns = ["id"],
            childColumns = ["anime_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["anime_id", "url"], unique = true)],
)
data class CachedArtworkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "anime_id") val animeId: Long,
    val provider: Provider,
    val kind: ArtworkKind,
    val url: String,
    val width: Int? = null,
    val height: Int? = null,
    @ColumnInfo(name = "aspect_ratio") val aspectRatio: Double? = null,
    @ColumnInfo(name = "quality_score") val qualityScore: Double,
    @ColumnInfo(name = "is_low_resolution") val isLowResolution: Boolean = false,
    @ColumnInfo(name = "is_verified") val isVerified: Boolean = false,
    @ColumnInfo(name = "is_selected") val isSelected: Boolean = false,
    @ColumnInfo(name = "last_checked_at") val lastCheckedAt: Long,
)

@Entity(
    tableName = "sync_baselines",
    primaryKeys = ["provider", "anime_id"],
)
data class SyncBaselineEntity(
    val provider: Provider,
    @ColumnInfo(name = "anime_id") val animeId: Long,
    @ColumnInfo(name = "remote_entry_id") val remoteEntryId: String? = null,
    val fingerprint: String,
    @ColumnInfo(name = "synced_at") val syncedAt: Long,
)

@Entity(
    tableName = "sync_conflicts",
    indices = [Index(value = ["resolved_at"])],
)
data class SyncConflictEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val provider: Provider,
    @ColumnInfo(name = "anime_id") val animeId: Long,
    @ColumnInfo(name = "anime_title") val animeTitle: String,
    @ColumnInfo(name = "remote_anime_id") val remoteAnimeId: String? = null,
    @ColumnInfo(name = "remote_entry_id") val remoteEntryId: String? = null,
    val reason: SyncConflictReason,
    @ColumnInfo(name = "local_exists") val localExists: Boolean,
    @ColumnInfo(name = "remote_exists") val remoteExists: Boolean,
    @ColumnInfo(name = "local_payload") val localPayload: String? = null,
    @ColumnInfo(name = "remote_payload") val remotePayload: String? = null,
    @ColumnInfo(name = "conflicting_fields") val conflictingFields: List<String> = emptyList(),
    @ColumnInfo(name = "detected_at") val detectedAt: Long,
    @ColumnInfo(name = "resolved_at") val resolvedAt: Long? = null,
    val resolution: ConflictResolution? = null,
)

@Entity(tableName = "library_tombstones")
data class LibraryTombstoneEntity(
    @PrimaryKey @ColumnInfo(name = "anime_id") val animeId: Long,
    @ColumnInfo(name = "dirty_providers") val dirtyProviders: Set<Provider>,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long,
)

@Entity(
    tableName = "airing_schedule_cache",
    indices = [Index(value = ["airing_at"])],
)
data class AiringScheduleEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "anime_id") val animeId: Long,
    val episode: Int,
    @ColumnInfo(name = "airing_at") val airingAt: Long,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)

@Entity(tableName = "anime_collections")
data class AnimeCollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "collection_entries",
    primaryKeys = ["collection_id", "anime_id"],
    indices = [Index(value = ["anime_id"])],
)
data class CollectionEntryEntity(
    @ColumnInfo(name = "collection_id") val collectionId: Long,
    @ColumnInfo(name = "anime_id") val animeId: Long,
    val position: Int,
    @ColumnInfo(name = "added_at") val addedAt: Long,
)

@Entity(
    tableName = "anime_journal_entries",
    indices = [Index(value = ["anime_id"])],
)
data class AnimeJournalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "anime_id") val animeId: Long,
    val review: String = "",
    @ColumnInfo(name = "private_notes") val privateNotes: String = "",
    @ColumnInfo(name = "personal_rating") val personalRating: Double? = null,
    @ColumnInfo(name = "favourite_characters") val favouriteCharacters: String = "",
    @ColumnInfo(name = "memorable_moments") val memorableMoments: String = "",
    @ColumnInfo(name = "favourite_episodes") val favouriteEpisodes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    @ColumnInfo(name = "unlocked_at") val unlockedAt: Long? = null,
    val progress: Int = 0,
    val target: Int = 1,
)