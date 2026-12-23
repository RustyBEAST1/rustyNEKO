package com.rustyneko.app.data.backup

import android.content.Context
import com.rustyneko.app.data.local.dao.AchievementDao
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.CollectionDao
import com.rustyneko.app.data.local.dao.JournalDao
import com.rustyneko.app.data.local.dao.LibraryDao
import com.rustyneko.app.data.local.entity.AchievementEntity
import com.rustyneko.app.data.local.entity.AnimeCollectionEntity
import com.rustyneko.app.data.local.entity.AnimeEntity
import com.rustyneko.app.data.local.entity.AnimeJournalEntity
import com.rustyneko.app.data.local.entity.CollectionEntryEntity
import com.rustyneko.app.data.local.entity.LibraryEntryEntity
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.domain.model.AiringStatus
import com.rustyneko.app.domain.model.AnimeFormat
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.AppearanceSettings
import com.rustyneko.app.domain.model.ConflictPolicy
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.ThemeMode
import com.rustyneko.app.domain.model.TrackingStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupEnvelope(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long,
    val sha256: String,
    val payload: BackupPayload,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

@Serializable
data class BackupPayload(
    val anime: List<BackupAnime> = emptyList(),
    val libraryEntries: List<BackupLibraryEntry> = emptyList(),
    val collections: List<BackupCollection> = emptyList(),
    val journalEntries: List<BackupJournalEntry> = emptyList(),
    val achievements: List<BackupAchievement> = emptyList(),
    val preferences: BackupPreferences? = null,
)

@Serializable
data class BackupAnime(
    val originalId: Long,
    val anilistId: Int? = null,
    val malId: Int? = null,
    val kitsuId: String? = null,
    val imdbId: String? = null,
    val title: String,
    val englishTitle: String? = null,
    val japaneseTitle: String? = null,
    val genres: List<String> = emptyList(),
    val format: String = AnimeFormat.UNKNOWN.name,
    val releaseYear: Int? = null,
    val season: String = AnimeSeason.UNKNOWN.name,
    val episodeCount: Int? = null,
    val airingStatus: String = AiringStatus.UNKNOWN.name,
    val studios: List<String> = emptyList(),
    val averageRating: Double? = null,
    val sourceProvider: String = Provider.ANILIST.name,
)

@Serializable
data class BackupLibraryEntry(
    val originalAnimeId: Long,
    val status: String,
    val currentEpisode: Int = 0,
    val totalEpisodes: Int? = null,
    val personalRating: Double? = null,
    val isFavourite: Boolean = false,
    val startDateIso: String? = null,
    val finishDateIso: String? = null,
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class BackupCollection(
    val name: String,
    val description: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val items: List<BackupCollectionItem> = emptyList(),
)

@Serializable
data class BackupCollectionItem(
    val originalAnimeId: Long,
    val position: Int = 0,
    val addedAt: Long = 0L,
)

@Serializable
data class BackupJournalEntry(
    val originalAnimeId: Long,
    val review: String = "",
    val privateNotes: String = "",
    val personalRating: Double? = null,
    val favouriteCharacters: String = "",
    val memorableMoments: String = "",
    val favouriteEpisodes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class BackupAchievement(
    val id: String,
    val title: String,
    val description: String,
    val unlockedAt: Long? = null,
    val progress: Int = 0,
    val target: Int = 1,
)

@Serializable
data class BackupPreferences(
    val defaultCatalogProvider: String = Provider.ANILIST.name,
    val conflictPolicy: String = ConflictPolicy.ASK.name,
    val autoSyncOnConnect: Boolean = true,
    val showTrailers: Boolean = true,
    val autoBackupEnabled: Boolean = false,
    val themeMode: String = ThemeMode.DARK.name,
    val appearance: AppearanceSettings? = null,
)

data class RestoreSummary(
    val libraryCount: Int,
    val collectionCount: Int,
    val journalCount: Int,
    val achievementCount: Int,
)

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val animeDao: AnimeDao,
    private val libraryDao: LibraryDao,
    private val collectionDao: CollectionDao,
    private val journalDao: JournalDao,
    private val achievementDao: AchievementDao,
    private val preferencesRepository: PreferencesRepositoryImpl,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val prettyJson = Json(json) {
        prettyPrint = true
    }

    suspend fun exportToJson(): String {
        val libraryEntries = libraryDao.getAll()
        val collections = collectionDao.getAllCollections()
        val collectionEntries = collectionDao.getAllEntries()
        val journalEntries = journalDao.getAll()
        val achievements = achievementDao.getAll()

        val referencedAnimeIds = buildSet {
            libraryEntries.forEach { add(it.animeId) }
            collectionEntries.forEach { add(it.animeId) }
            journalEntries.forEach { add(it.animeId) }
        }
        val animeList = referencedAnimeIds.mapNotNull { animeDao.getById(it) }

        val prefs = preferencesRepository.get()
        preferencesRepository.loadExtras()
        val appearance = preferencesRepository.observeAppearance().value
        val showTrailers = preferencesRepository.observeShowTrailers().value
        val autoBackup = preferencesRepository.observeAutoBackupEnabled().value

        val payload = BackupPayload(
            anime = animeList.map { a ->
                BackupAnime(
                    originalId = a.id,
                    anilistId = a.anilistId,
                    malId = a.malId,
                    kitsuId = a.kitsuId,
                    imdbId = a.imdbId,
                    title = a.title,
                    englishTitle = a.englishTitle,
                    japaneseTitle = a.japaneseTitle,
                    genres = a.genres,
                    format = a.format.name,
                    releaseYear = a.releaseYear,
                    season = a.season.name,
                    episodeCount = a.episodeCount,
                    airingStatus = a.airingStatus.name,
                    studios = a.studios,
                    averageRating = a.averageRating,
                    sourceProvider = a.sourceProvider.name,
                )
            },
            libraryEntries = libraryEntries.map { e ->
                BackupLibraryEntry(
                    originalAnimeId = e.animeId,
                    status = e.status.name,
                    currentEpisode = e.currentEpisode,
                    totalEpisodes = e.totalEpisodes,
                    personalRating = e.personalRating,
                    isFavourite = e.isFavourite,
                    startDateIso = e.startDate?.toString(),
                    finishDateIso = e.finishDate?.toString(),
                    notes = e.notes,
                    createdAt = e.createdAt,
                    updatedAt = e.updatedAt,
                )
            },
            collections = collections.map { c ->
                val items = collectionEntries
                    .filter { it.collectionId == c.id }
                    .sortedBy { it.position }
                    .map { item ->
                        BackupCollectionItem(
                            originalAnimeId = item.animeId,
                            position = item.position,
                            addedAt = item.addedAt,
                        )
                    }
                BackupCollection(
                    name = c.name,
                    description = c.description,
                    createdAt = c.createdAt,
                    updatedAt = c.updatedAt,
                    items = items,
                )
            },
            journalEntries = journalEntries.map { j ->
                BackupJournalEntry(
                    originalAnimeId = j.animeId,
                    review = j.review,
                    privateNotes = j.privateNotes,
                    personalRating = j.personalRating,
                    favouriteCharacters = j.favouriteCharacters,
                    memorableMoments = j.memorableMoments,
                    favouriteEpisodes = j.favouriteEpisodes,
                    createdAt = j.createdAt,
                    updatedAt = j.updatedAt,
                )
            },
            achievements = achievements.map { a ->
                BackupAchievement(
                    id = a.id,
                    title = a.title,
                    description = a.description,
                    unlockedAt = a.unlockedAt,
                    progress = a.progress,
                    target = a.target,
                )
            },
            preferences = BackupPreferences(
                defaultCatalogProvider = prefs.defaultCatalogProvider.name,
                conflictPolicy = prefs.conflictPolicy.name,
                autoSyncOnConnect = prefs.autoSyncOnConnect,
                showTrailers = showTrailers,
                autoBackupEnabled = autoBackup,
                themeMode = prefs.themeMode.name,
                appearance = appearance,
            ),
        )

        val canonicalPayload = json.encodeToString(payload)
        val envelope = BackupEnvelope(
            schemaVersion = BackupEnvelope.CURRENT_SCHEMA_VERSION,
            exportedAt = System.currentTimeMillis(),
            sha256 = sha256Hex(canonicalPayload),
            payload = payload,
        )
        return prettyJson.encodeToString(envelope)
    }

    fun parseAndValidate(rawJson: String): Result<BackupPayload> = runCatching {
        val envelope = prettyJson.decodeFromString<BackupEnvelope>(rawJson)
        require(envelope.schemaVersion in 1..BackupEnvelope.CURRENT_SCHEMA_VERSION) {
            "Unsupported backup schema version: ${envelope.schemaVersion}"
        }
        val expectedHash = sha256Hex(json.encodeToString(envelope.payload))
        require(envelope.sha256.equals(expectedHash, ignoreCase = true)) {
            "Backup checksum verification failed (file may be corrupted or modified)."
        }
        envelope.payload
    }

    suspend fun restoreFromJson(
        rawJson: String,
        overwriteExisting: Boolean,
    ): Result<RestoreSummary> = runCatching {
        val payload = parseAndValidate(rawJson).getOrThrow()

        // 1. Resolve/insert anime without creating duplicates
        val idMapping = mutableMapOf<Long, Long>()
        for (backupAnime in payload.anime) {
            val existing = backupAnime.anilistId?.let { animeDao.findByAniListId(it) }
                ?: backupAnime.malId?.let { animeDao.findByMalId(it) }
                ?: backupAnime.kitsuId?.let { animeDao.findByKitsuId(it) }
                ?: animeDao.findByTitle(backupAnime.title).firstOrNull()

            val localId = if (existing != null) {
                existing.id
            } else {
                animeDao.upsert(
                    AnimeEntity(
                        anilistId = backupAnime.anilistId,
                        malId = backupAnime.malId,
                        kitsuId = backupAnime.kitsuId,
                        imdbId = backupAnime.imdbId,
                        title = backupAnime.title,
                        englishTitle = backupAnime.englishTitle,
                        japaneseTitle = backupAnime.japaneseTitle,
                        genres = backupAnime.genres,
                        format = enumOrDefault(backupAnime.format, AnimeFormat.UNKNOWN),
                        releaseYear = backupAnime.releaseYear,
                        season = enumOrDefault(backupAnime.season, AnimeSeason.UNKNOWN),
                        episodeCount = backupAnime.episodeCount,
                        airingStatus = enumOrDefault(backupAnime.airingStatus, AiringStatus.UNKNOWN),
                        studios = backupAnime.studios,
                        averageRating = backupAnime.averageRating,
                        sourceProvider = enumOrDefault(backupAnime.sourceProvider, Provider.ANILIST),
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
            idMapping[backupAnime.originalId] = localId
        }

        // 2. Restore library entries (prevent duplicates via anime_id lookup)
        var restoredLibrary = 0
        for (entry in payload.libraryEntries) {
            val localAnimeId = idMapping[entry.originalAnimeId] ?: continue
            val existing = libraryDao.getByAnimeId(localAnimeId)
            if (existing == null || overwriteExisting) {
                libraryDao.upsert(
                    LibraryEntryEntity(
                        id = existing?.id ?: 0L,
                        animeId = localAnimeId,
                        status = enumOrDefault(entry.status, TrackingStatus.PLANNING),
                        currentEpisode = entry.currentEpisode.coerceAtLeast(0),
                        totalEpisodes = entry.totalEpisodes,
                        personalRating = entry.personalRating,
                        isFavourite = entry.isFavourite,
                        startDate = entry.startDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                        finishDate = entry.finishDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                        notes = entry.notes,
                        createdAt = existing?.createdAt ?: entry.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        updatedAt = entry.updatedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    ),
                )
                restoredLibrary++
            }
        }

        // 3. Restore collections (deduplicate by collection name)
        var restoredCollections = 0
        val existingCollections = collectionDao.getAllCollections().associateBy { it.name.lowercase() }
        for (col in payload.collections) {
            val existingCol = existingCollections[col.name.lowercase()]
            val colId = if (existingCol != null) {
                if (overwriteExisting) {
                    collectionDao.upsertCollection(
                        existingCol.copy(
                            description = col.description,
                            updatedAt = System.currentTimeMillis(),
                        ),
                    )
                }
                existingCol.id
            } else {
                collectionDao.upsertCollection(
                    AnimeCollectionEntity(
                        name = col.name,
                        description = col.description,
                        createdAt = col.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        updatedAt = col.updatedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    ),
                )
            }
            for (item in col.items) {
                val localAnimeId = idMapping[item.originalAnimeId] ?: continue
                collectionDao.upsertEntry(
                    CollectionEntryEntity(
                        collectionId = colId,
                        animeId = localAnimeId,
                        position = item.position,
                        addedAt = item.addedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    ),
                )
            }
            restoredCollections++
        }

        // 4. Restore journal entries (deduplicate by animeId + updatedAt + review)
        var restoredJournals = 0
        val existingJournals = journalDao.getAll()
        for (j in payload.journalEntries) {
            val localAnimeId = idMapping[j.originalAnimeId] ?: continue
            val isDuplicate = existingJournals.any {
                it.animeId == localAnimeId &&
                    it.review == j.review &&
                    it.privateNotes == j.privateNotes &&
                    it.createdAt == j.createdAt
            }
            if (!isDuplicate) {
                journalDao.upsert(
                    AnimeJournalEntity(
                        animeId = localAnimeId,
                        review = j.review,
                        privateNotes = j.privateNotes,
                        personalRating = j.personalRating,
                        favouriteCharacters = j.favouriteCharacters,
                        memorableMoments = j.memorableMoments,
                        favouriteEpisodes = j.favouriteEpisodes,
                        createdAt = j.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        updatedAt = j.updatedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    ),
                )
                restoredJournals++
            }
        }

        // 5. Restore achievements (preserve earliest unlock timestamp)
        var restoredAchievements = 0
        if (payload.achievements.isNotEmpty()) {
            val existingMap = achievementDao.getAll().associateBy { it.id }
            val merged = payload.achievements.map { b ->
                val ex = existingMap[b.id]
                val unlocked = listOfNotNull(ex?.unlockedAt, b.unlockedAt).minOrNull()
                AchievementEntity(
                    id = b.id,
                    title = b.title,
                    description = b.description,
                    unlockedAt = unlocked,
                    progress = maxOf(ex?.progress ?: 0, b.progress),
                    target = b.target.coerceAtLeast(1),
                )
            }
            achievementDao.upsertAll(merged)
            restoredAchievements = merged.size
        }

        // 6. Restore preferences (never touches OAuth tokens)
        payload.preferences?.let { bp ->
            preferencesRepository.update { current ->
                current.copy(
                    defaultCatalogProvider = enumOrDefault(bp.defaultCatalogProvider, current.defaultCatalogProvider),
                    conflictPolicy = enumOrDefault(bp.conflictPolicy, current.conflictPolicy),
                    autoSyncOnConnect = bp.autoSyncOnConnect,
                    themeMode = enumOrDefault(bp.themeMode, current.themeMode),
                )
            }
            preferencesRepository.setShowTrailers(bp.showTrailers)
            preferencesRepository.setAutoBackupEnabled(bp.autoBackupEnabled)
            bp.appearance?.let { preferencesRepository.updateAppearance { it } }
        }

        RestoreSummary(
            libraryCount = restoredLibrary,
            collectionCount = restoredCollections,
            journalCount = restoredJournals,
            achievementCount = restoredAchievements,
        )
    }

    suspend fun saveAutoBackupSnapshot(): File {
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val file = File(dir, AUTO_BACKUP_FILENAME)
        file.writeText(exportToJson())
        return file
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(default)

    companion object {
        const val AUTO_BACKUP_FILENAME = "rustyneko-auto-backup.json"
    }
}
