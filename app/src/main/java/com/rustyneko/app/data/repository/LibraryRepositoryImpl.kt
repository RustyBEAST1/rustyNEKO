package com.rustyneko.app.data.repository

import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.ProviderException
import com.rustyneko.app.core.appCall
import com.rustyneko.app.data.local.dao.ConnectedAccountDao
import com.rustyneko.app.data.local.dao.EpisodeProgressDao
import com.rustyneko.app.data.local.dao.FavouriteDao
import com.rustyneko.app.data.local.dao.LibraryDao
import com.rustyneko.app.data.local.dao.SyncStateDao
import com.rustyneko.app.data.local.entity.EpisodeProgressEntity
import com.rustyneko.app.data.local.entity.FavouriteEntity
import com.rustyneko.app.data.local.entity.LibraryTombstoneEntity
import com.rustyneko.app.data.local.mapper.toDomain
import com.rustyneko.app.data.local.mapper.toEntity
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.EpisodeProgress
import com.rustyneko.app.domain.model.LibraryEntry
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.LibraryTombstone
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.domain.repository.LibraryRepository
import com.rustyneko.app.domain.repository.applyQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRepositoryImpl @Inject constructor(
    private val animeRepository: AnimeRepositoryImpl,
    private val libraryDao: LibraryDao,
    private val episodeProgressDao: EpisodeProgressDao,
    private val favouriteDao: FavouriteDao,
    private val connectedAccountDao: ConnectedAccountDao,
    private val syncStateDao: SyncStateDao,
) : LibraryRepository {

    private val mutationMutex = Mutex()

    override fun observeLibrary(query: LibraryQuery): Flow<List<LibraryItem>> =
        libraryDao.observeAllWithAnime()
            .map { list -> list.map { it.toDomain() }.applyQuery(query) }
            .flowOn(Dispatchers.Default)

    override fun observeEntry(animeId: Long): Flow<LibraryEntry?> =
        libraryDao.observeByAnimeId(animeId).map { it?.entry?.toDomain() }

    override suspend fun getEntry(animeId: Long): LibraryEntry? =
        libraryDao.getByAnimeId(animeId)?.toDomain()

    override suspend fun getAllEntries(): List<LibraryEntry> =
        libraryDao.getAll().map { it.toDomain() }

    override suspend fun getTombstones(): List<LibraryTombstone> =
        syncStateDao.getTombstones().map { it.toDomain() }

    override fun observeEpisodeProgress(animeId: Long): Flow<List<EpisodeProgress>> =
        episodeProgressDao.observeForAnime(animeId).map { list -> list.map { it.toDomain() } }

    override suspend fun addAnime(
        anime: Anime,
        status: TrackingStatus,
        currentEpisode: Int,
        rating: Double?,
        startDate: LocalDate?,
        finishDate: LocalDate?,
        notes: String,
        isFavourite: Boolean,
    ): AppResult<LibraryEntry> = appCall {
        val cached = animeRepository.cacheAnime(anime)
        val existing = libraryDao.getByAnimeId(cached.id)?.toDomain()
        if (existing != null) {
            return@appCall existing
        }
        val now = System.currentTimeMillis()
        val dirty = connectedDirtySet()
        val entry = LibraryEntry(
            animeId = cached.id,
            status = status,
            currentEpisode = if (status == TrackingStatus.COMPLETED && currentEpisode == 0) {
                cached.episodeCount ?: 0
            } else {
                currentEpisode
            },
            totalEpisodes = cached.episodeCount,
            personalRating = rating,
            isFavourite = isFavourite,
            startDate = startDate ?: if (status == TrackingStatus.WATCHING) LocalDate.now() else null,
            finishDate = finishDate ?: if (status == TrackingStatus.COMPLETED) LocalDate.now() else null,
            notes = notes,
            createdAt = now,
            updatedAt = now,
            dirtyProviders = dirty,
        )
        syncStateDao.deleteTombstone(cached.id)
        val rowId = libraryDao.upsert(entry.toEntity())
        if (entry.isFavourite) {
            favouriteDao.upsert(FavouriteEntity(animeId = cached.id, createdAt = now))
        }
        if (entry.currentEpisode > 0) {
            for (epNum in 1..entry.currentEpisode) {
                episodeProgressDao.insert(
                    EpisodeProgressEntity(
                        animeId = cached.id,
                        episodeNumber = epNum,
                        watchedAt = now,
                    ),
                )
            }
        }
        val finalId = if (entry.id != 0L) entry.id else rowId
        entry.copy(id = finalId)
    }

    override suspend fun removeAnime(animeId: Long): AppResult<Unit> = appCall {
        mutationMutex.withLock {
            val connected = connectedDirtySet()
            val baselines = connected.filter { provider ->
                syncStateDao.getBaseline(provider, animeId) != null
            }.toSet()

            if (baselines.isNotEmpty()) {
                syncStateDao.upsertTombstone(
                    LibraryTombstoneEntity(
                        animeId = animeId,
                        dirtyProviders = baselines,
                        deletedAt = System.currentTimeMillis(),
                    ),
                )
            }
            libraryDao.deleteByAnimeId(animeId)
            episodeProgressDao.deleteForAnime(animeId)
            favouriteDao.delete(animeId)
        }
    }

    override suspend fun updateStatus(animeId: Long, status: TrackingStatus): AppResult<LibraryEntry> =
        mutateEntry(animeId) { entry ->
            val total = entry.totalEpisodes
            val updatedEpisode = when {
                status == TrackingStatus.COMPLETED && total != null -> total
                else -> entry.currentEpisode
            }
            if (updatedEpisode > entry.currentEpisode) {
                val now = System.currentTimeMillis()
                for (epNum in (entry.currentEpisode + 1)..updatedEpisode) {
                    episodeProgressDao.insert(
                        EpisodeProgressEntity(
                            animeId = animeId,
                            episodeNumber = epNum,
                            watchedAt = now,
                        ),
                    )
                }
            }
            val start = entry.startDate ?: if (status == TrackingStatus.WATCHING) LocalDate.now() else null
            val finish = when (status) {
                TrackingStatus.COMPLETED -> entry.finishDate ?: LocalDate.now()
                else -> entry.finishDate
            }
            entry.copy(
                status = status,
                currentEpisode = updatedEpisode,
                startDate = start,
                finishDate = finish,
            )
        }

    override suspend fun setProgress(animeId: Long, episode: Int, autoComplete: Boolean): AppResult<LibraryEntry> =
        mutationMutex.withLock {
            mutateEntry(animeId) { entry ->
            val clamped = episode.coerceAtLeast(0).let { ep ->
                entry.totalEpisodes?.let { maxEp -> ep.coerceAtMost(maxEp) } ?: ep
            }
            val now = System.currentTimeMillis()
            if (clamped > entry.currentEpisode) {
                for (epNum in (entry.currentEpisode + 1)..clamped) {
                    episodeProgressDao.insert(
                        EpisodeProgressEntity(
                            animeId = animeId,
                            episodeNumber = epNum,
                            watchedAt = now,
                        ),
                    )
                }
            } else if (clamped < entry.currentEpisode) {
                episodeProgressDao.deleteAfter(animeId, clamped)
            }

            val autoCompleted = autoComplete && entry.totalEpisodes != null && clamped >= entry.totalEpisodes
            val nextStatus = when {
                autoCompleted -> TrackingStatus.COMPLETED
                clamped > 0 && entry.status == TrackingStatus.PLANNING -> TrackingStatus.WATCHING
                else -> entry.status
            }
            entry.copy(
                currentEpisode = clamped,
                status = nextStatus,
                startDate = entry.startDate ?: if (clamped > 0) LocalDate.now() else null,
                finishDate = if (autoCompleted) (entry.finishDate ?: LocalDate.now()) else entry.finishDate,
            )
        }
        }

    override suspend fun incrementEpisode(animeId: Long): AppResult<LibraryEntry> {
        val current = libraryDao.getByAnimeId(animeId)?.currentEpisode ?: 0
        return setProgress(animeId, current + 1)
    }

    override suspend fun decrementEpisode(animeId: Long): AppResult<LibraryEntry> {
        val current = libraryDao.getByAnimeId(animeId)?.currentEpisode ?: 0
        return setProgress(animeId, (current - 1).coerceAtLeast(0))
    }

    override suspend fun updateRating(animeId: Long, rating: Double?): AppResult<LibraryEntry> =
        mutateEntry(animeId) { entry ->
            val clamped = rating?.coerceIn(0.0, 10.0)
            entry.copy(personalRating = clamped)
        }

    override suspend fun setFavourite(animeId: Long, isFavourite: Boolean): AppResult<LibraryEntry> =
        mutateEntry(animeId) { entry ->
            if (isFavourite) {
                favouriteDao.upsert(FavouriteEntity(animeId = animeId, createdAt = System.currentTimeMillis()))
            } else {
                favouriteDao.delete(animeId)
            }
            entry.copy(isFavourite = isFavourite)
        }

    override suspend fun toggleFavourite(animeId: Long): AppResult<LibraryEntry> {
        val current = libraryDao.getByAnimeId(animeId)?.isFavourite ?: false
        return setFavourite(animeId, !current)
    }

    override suspend fun updateDates(
        animeId: Long,
        startDate: LocalDate?,
        finishDate: LocalDate?,
    ): AppResult<LibraryEntry> = mutateEntry(animeId) { entry ->
        entry.copy(startDate = startDate, finishDate = finishDate)
    }

    override suspend fun updateNotes(animeId: Long, notes: String): AppResult<LibraryEntry> =
        mutateEntry(animeId) { entry ->
            entry.copy(notes = notes)
        }

    private suspend fun mutateEntry(
        animeId: Long,
        transform: suspend (LibraryEntry) -> LibraryEntry,
    ): AppResult<LibraryEntry> = appCall {
        val existing = libraryDao.getByAnimeId(animeId)?.toDomain()
            ?: throw ProviderException(AppError.NotFound(detail = "Library entry for anime $animeId not found"))
        val dirty = connectedDirtySet()
        val now = System.currentTimeMillis()
        val updated = transform(existing).copy(
            updatedAt = now,
            dirtyProviders = existing.dirtyProviders + dirty,
        )
        libraryDao.upsert(updated.toEntity())
        updated
    }

    private suspend fun connectedDirtySet(): Set<Provider> =
        connectedAccountDao.getProviders().toSet()
}
