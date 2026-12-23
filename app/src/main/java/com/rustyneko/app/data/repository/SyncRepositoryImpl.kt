package com.rustyneko.app.data.repository

import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.ProviderException
import com.rustyneko.app.core.appCall
import com.rustyneko.app.core.getOrThrow
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.FavouriteDao
import com.rustyneko.app.data.local.dao.LibraryDao
import com.rustyneko.app.data.local.dao.SyncConflictDao
import com.rustyneko.app.data.local.dao.SyncHistoryDao
import com.rustyneko.app.data.local.dao.SyncStateDao
import com.rustyneko.app.data.local.entity.FavouriteEntity
import com.rustyneko.app.data.local.entity.SyncConflictEntity
import com.rustyneko.app.data.local.mapper.toDomain
import com.rustyneko.app.data.local.mapper.toEntity
import com.rustyneko.app.data.local.mapper.toPayloadJson
import com.rustyneko.app.domain.model.ConflictResolution
import com.rustyneko.app.domain.model.LibraryEntry
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.RemoteLibraryDataSource
import com.rustyneko.app.domain.model.RemoteListUpdate
import com.rustyneko.app.domain.model.SyncBaseline
import com.rustyneko.app.domain.model.SyncConflict
import com.rustyneko.app.domain.model.SyncOutcome
import com.rustyneko.app.domain.model.SyncRecord
import com.rustyneko.app.domain.model.SyncRunStatus
import com.rustyneko.app.domain.model.SyncSummary
import com.rustyneko.app.domain.model.SyncTrigger
import com.rustyneko.app.domain.model.TrackState
import com.rustyneko.app.domain.repository.AuthRepository
import com.rustyneko.app.domain.repository.PreferencesRepository
import com.rustyneko.app.domain.repository.SyncRepository
import com.rustyneko.app.domain.sync.LocalSyncState
import com.rustyneko.app.domain.sync.SyncAction
import com.rustyneko.app.domain.sync.SyncInput
import com.rustyneko.app.domain.sync.SyncPlanner
import com.rustyneko.app.domain.sync.TombstoneSyncState
import com.rustyneko.app.domain.sync.TrackSnapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncRepositoryImpl @Inject constructor(
    private val animeRepository: AnimeRepositoryImpl,
    private val animeDao: AnimeDao,
    private val libraryDao: LibraryDao,
    private val favouriteDao: FavouriteDao,
    private val syncStateDao: SyncStateDao,
    private val syncConflictDao: SyncConflictDao,
    private val syncHistoryDao: SyncHistoryDao,
    private val authRepository: AuthRepository,
    private val preferencesRepository: PreferencesRepository,
    private val remoteSources: Map<Provider, @JvmSuppressWildcards RemoteLibraryDataSource>,
    private val planner: SyncPlanner,
) : SyncRepository {

    override fun observeHistory(provider: Provider?): Flow<List<SyncRecord>> =
        (if (provider == null) syncHistoryDao.observeAll() else syncHistoryDao.observeForProvider(provider))
            .map { list -> list.map { it.toDomain() } }

    override fun observeConflicts(unresolvedOnly: Boolean): Flow<List<SyncConflict>> =
        (if (unresolvedOnly) syncConflictDao.observeUnresolved() else syncConflictDao.observeAll())
            .map { list -> list.map { it.toDomain() } }

    override suspend fun getUnresolvedConflict(conflictId: Long): SyncConflict? =
        syncConflictDao.getById(conflictId)?.toDomain()?.takeIf { it.resolvedAt == null }

    override suspend fun sync(provider: Provider?, trigger: SyncTrigger): AppResult<SyncOutcome> = appCall {
        val connected = authRepository.getConnectedProviders()
        val targets = if (provider != null) listOf(provider) else connected.toList()
        if (targets.isEmpty()) {
            return@appCall SyncOutcome(results = emptyList())
        }

        val summaries = mutableListOf<SyncSummary>()
        for (target in targets) {
            if (target !in connected) continue
            summaries += syncSingleProvider(target, connected, trigger)
        }
        SyncOutcome(results = summaries)
    }

    override suspend fun resolveConflict(conflictId: Long, resolution: ConflictResolution): AppResult<Unit> = appCall {
        val conflictEntity = syncConflictDao.getById(conflictId)
            ?: throw ProviderException(AppError.NotFound(detail = "Conflict $conflictId not found"))
        if (conflictEntity.resolvedAt != null) {
            return@appCall
        }
        val conflict = conflictEntity.toDomain()
        val provider = conflict.provider
        val source = remoteSources[provider]
            ?: throw ProviderException(AppError.Configuration(provider, "Missing remote source"))
        val accessToken = authRepository.getAccessToken(provider).getOrThrow()
        val now = System.currentTimeMillis()

        when (resolution) {
            ConflictResolution.USE_LOCAL -> {
                val localEntry = libraryDao.getByAnimeId(conflict.animeId)?.toDomain()
                if (localEntry != null) {
                    val anime = animeDao.getById(conflict.animeId)?.toDomain()
                        ?: throw ProviderException(AppError.NotFound(detail = "Anime ${conflict.animeId} missing"))
                    val remoteAnimeId = conflict.remoteAnimeId ?: anime.remoteId(provider)
                        ?: throw ProviderException(AppError.Validation("remoteAnimeId", "Missing remote ID for $provider"))
                    val pushed = source.pushEntry(
                        accessToken = accessToken,
                        remoteAnimeId = remoteAnimeId,
                        remoteEntryId = conflict.remoteEntryId,
                        update = RemoteListUpdate(
                            status = localEntry.status,
                            progress = localEntry.currentEpisode,
                            rating = localEntry.personalRating,
                            startDate = localEntry.startDate,
                            finishDate = localEntry.finishDate,
                            notes = localEntry.notes,
                            isFavourite = localEntry.isFavourite,
                        ),
                    )
                    libraryDao.upsert(
                        localEntry.copy(dirtyProviders = localEntry.dirtyProviders - provider).toEntity(),
                    )
                    upsertBaseline(provider, conflict.animeId, pushed.remoteEntryId, TrackSnapshots.from(localEntry), now)
                } else {
                    val remoteAnimeId = conflict.remoteAnimeId
                    if (remoteAnimeId != null) {
                        source.deleteEntry(accessToken, remoteAnimeId, conflict.remoteEntryId)
                    }
                    syncStateDao.deleteTombstone(conflict.animeId)
                    syncStateDao.deleteBaseline(provider, conflict.animeId)
                }
            }

            ConflictResolution.USE_REMOTE -> {
                val remoteState = conflict.remoteSnapshot
                if (remoteState != null && conflict.remoteExists) {
                    val existing = libraryDao.getByAnimeId(conflict.animeId)?.toDomain()
                    val anime = animeDao.getById(conflict.animeId)?.toDomain()
                    val updated = LibraryEntry(
                        id = existing?.id ?: 0L,
                        animeId = conflict.animeId,
                        status = remoteState.status,
                        currentEpisode = remoteState.progress,
                        totalEpisodes = anime?.episodeCount ?: existing?.totalEpisodes,
                        personalRating = remoteState.rating,
                        isFavourite = remoteState.isFavourite,
                        startDate = remoteState.startDate,
                        finishDate = remoteState.finishDate,
                        notes = remoteState.notes,
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now,
                        dirtyProviders = (existing?.dirtyProviders.orEmpty() - provider),
                        lastModifiedProvider = provider,
                    )
                    libraryDao.upsert(updated.toEntity())
                    syncFavouriteTable(conflict.animeId, updated.isFavourite, now)
                    syncStateDao.deleteTombstone(conflict.animeId)
                    upsertBaseline(provider, conflict.animeId, conflict.remoteEntryId, remoteState, now)
                } else {
                    libraryDao.deleteByAnimeId(conflict.animeId)
                    favouriteDao.delete(conflict.animeId)
                    syncStateDao.deleteTombstone(conflict.animeId)
                    syncStateDao.deleteBaseline(provider, conflict.animeId)
                }
            }
        }

        syncConflictDao.markResolved(conflictId, now, resolution)
    }

    private suspend fun syncSingleProvider(
        provider: Provider,
        connected: Set<Provider>,
        trigger: SyncTrigger,
    ): SyncSummary {
        val startedAt = System.currentTimeMillis()
        var imported = 0
        var pulled = 0
        var pushed = 0
        var deleted = 0
        var conflicts = 0
        var skipped = 0
        var failed = 0
        val createdConflicts = mutableListOf<SyncConflict>()

        return try {
            val source = remoteSources[provider]
                ?: throw ProviderException(AppError.Configuration(provider, "Missing remote source"))
            val accessToken = authRepository.getAccessToken(provider).getOrThrow()
            val account = authRepository.getAccount(provider)
                ?: throw ProviderException(AppError.Unauthorized(provider))
            val prefs = preferencesRepository.get()

            val remoteTracks = source.fetchUserLibrary(accessToken, account.remoteUserId)
            val localEntries = libraryDao.getAll().mapNotNull { entry ->
                val anime = animeDao.getById(entry.animeId)?.toDomain() ?: return@mapNotNull null
                LocalSyncState(anime = anime, entry = entry.toDomain())
            }
            val tombstones = syncStateDao.getTombstones().mapNotNull { tomb ->
                val anime = animeDao.getById(tomb.animeId)?.toDomain() ?: return@mapNotNull null
                TombstoneSyncState(anime = anime, tombstone = tomb.toDomain())
            }
            val baselines = syncStateDao.getBaselines(provider).map { it.toDomain() }

            val actions = planner.plan(
                SyncInput(
                    provider = provider,
                    connectedProviders = connected,
                    local = localEntries,
                    tombstones = tombstones,
                    remote = remoteTracks,
                    baselines = baselines,
                    policy = prefs.conflictPolicy,
                    providerPriority = prefs.providerPriority,
                    now = startedAt,
                ),
            )

            for (action in actions) {
                runCatching {
                    when (action) {
                        is SyncAction.ImportRemote -> {
                            val cachedAnime = animeRepository.cacheAnime(action.anime)
                            val entry = LibraryEntry(
                                animeId = cachedAnime.id,
                                status = action.remote.status,
                                currentEpisode = action.remote.progress,
                                totalEpisodes = cachedAnime.episodeCount,
                                personalRating = action.remote.rating,
                                isFavourite = action.remote.isFavourite,
                                startDate = action.remote.startDate,
                                finishDate = action.remote.finishDate,
                                notes = action.remote.notes,
                                createdAt = startedAt,
                                updatedAt = action.remote.updatedAt ?: startedAt,
                                dirtyProviders = emptySet(),
                                lastModifiedProvider = provider,
                            )
                            libraryDao.upsert(entry.toEntity())
                            syncFavouriteTable(cachedAnime.id, entry.isFavourite, startedAt)
                            if (action.clearTombstone) {
                                syncStateDao.deleteTombstone(cachedAnime.id)
                            }
                            syncStateDao.upsertBaseline(action.baseline.copy(animeId = cachedAnime.id).toEntity())
                            imported++
                        }

                        is SyncAction.PullRemote -> {
                            val existing = libraryDao.getByAnimeId(action.animeId)?.toDomain()
                            val anime = action.remote.anime?.let {
                                animeRepository.cacheAnime(it.withLocalId(action.animeId))
                            }
                            if (existing != null) {
                                val updated = existing.copy(
                                    status = action.remote.status,
                                    currentEpisode = action.remote.progress,
                                    totalEpisodes = anime?.episodeCount ?: existing.totalEpisodes,
                                    personalRating = action.remote.rating,
                                    isFavourite = action.remote.isFavourite,
                                    startDate = action.remote.startDate ?: existing.startDate,
                                    finishDate = action.remote.finishDate ?: existing.finishDate,
                                    notes = action.remote.notes,
                                    updatedAt = action.remote.updatedAt ?: startedAt,
                                    dirtyProviders = existing.dirtyProviders - provider,
                                    lastModifiedProvider = provider,
                                )
                                libraryDao.upsert(updated.toEntity())
                                syncFavouriteTable(action.animeId, updated.isFavourite, startedAt)
                                syncStateDao.upsertBaseline(action.baseline.toEntity())
                                pulled++
                            }
                        }

                        is SyncAction.PushLocal -> {
                            val remoteAnimeId = action.remoteAnimeId
                                ?: throw ProviderException(AppError.Validation("remoteAnimeId", "Missing remote ID"))
                            val pushedTrack = source.pushEntry(
                                accessToken = accessToken,
                                remoteAnimeId = remoteAnimeId,
                                remoteEntryId = action.remoteEntryId,
                                update = RemoteListUpdate(
                                    status = action.targetState.status,
                                    progress = action.targetState.progress,
                                    rating = action.targetState.rating,
                                    startDate = action.targetState.startDate,
                                    finishDate = action.targetState.finishDate,
                                    notes = action.targetState.notes,
                                    isFavourite = action.targetState.isFavourite,
                                ),
                            )
                            libraryDao.getByAnimeId(action.animeId)?.toDomain()?.let { entry ->
                                libraryDao.upsert(entry.copy(dirtyProviders = entry.dirtyProviders - provider).toEntity())
                            }
                            upsertBaseline(
                                provider,
                                action.animeId,
                                pushedTrack.remoteEntryId,
                                action.targetState,
                                startedAt,
                            )
                            pushed++
                        }

                        is SyncAction.PushDeletion -> {
                            val remoteAnimeId = action.remoteAnimeId
                                ?: throw ProviderException(AppError.Validation("remoteAnimeId", "Missing remote ID"))
                            source.deleteEntry(accessToken, remoteAnimeId, action.remoteEntryId)
                            syncStateDao.deleteBaseline(provider, action.animeId)
                            val tomb = syncStateDao.getTombstone(action.animeId)
                            if (tomb != null) {
                                val remaining = tomb.dirtyProviders - provider
                                if (remaining.isEmpty()) {
                                    syncStateDao.deleteTombstone(action.animeId)
                                } else {
                                    syncStateDao.upsertTombstone(tomb.copy(dirtyProviders = remaining))
                                }
                            }
                            deleted++
                        }

                        is SyncAction.DeleteLocal -> {
                            libraryDao.deleteByAnimeId(action.animeId)
                            syncStateDao.deleteBaseline(provider, action.animeId)
                            deleted++
                        }

                        is SyncAction.ClearDirty -> {
                            libraryDao.getByAnimeId(action.animeId)?.toDomain()?.let { entry ->
                                libraryDao.upsert(entry.copy(dirtyProviders = entry.dirtyProviders - provider).toEntity())
                            }
                            syncStateDao.upsertBaseline(action.baseline.toEntity())
                            skipped++
                        }

                        is SyncAction.FinishDeletion -> {
                            syncStateDao.deleteBaseline(provider, action.animeId)
                            if (action.remainingDirtyProviders.isEmpty()) {
                                syncStateDao.deleteTombstone(action.animeId)
                            } else {
                                syncStateDao.getTombstone(action.animeId)?.let { tomb ->
                                    syncStateDao.upsertTombstone(tomb.copy(dirtyProviders = action.remainingDirtyProviders))
                                }
                            }
                            skipped++
                        }

                        is SyncAction.NoOp -> {
                            action.baseline?.let { syncStateDao.upsertBaseline(it.toEntity()) }
                            skipped++
                        }

                        is SyncAction.Conflict -> {
                            val existingId = syncConflictDao.findUnresolved(provider, action.animeId)?.id ?: 0L
                            val entity = SyncConflictEntity(
                                id = existingId,
                                provider = provider,
                                animeId = action.animeId,
                                animeTitle = action.animeTitle,
                                remoteAnimeId = action.remoteAnimeId,
                                remoteEntryId = action.remoteEntryId,
                                reason = action.reason,
                                localExists = action.localExists,
                                remoteExists = action.remoteExists,
                                localPayload = action.localState?.toPayloadJson(),
                                remotePayload = action.remoteState?.toPayloadJson(),
                                conflictingFields = action.conflictingFields,
                                detectedAt = startedAt,
                            )
                            val id = syncConflictDao.upsert(entity)
                            val finalId = if (existingId != 0L) existingId else id
                            createdConflicts += entity.copy(id = finalId).toDomain()
                            conflicts++
                        }
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    failed++
                }
            }

            val status = when {
                failed > 0 && (imported + pulled + pushed + deleted) == 0 -> SyncRunStatus.FAILED
                failed > 0 || conflicts > 0 -> SyncRunStatus.PARTIAL
                else -> SyncRunStatus.SUCCESS
            }
            val record = SyncRecord(
                provider = provider,
                trigger = trigger,
                status = status,
                startedAt = startedAt,
                finishedAt = System.currentTimeMillis(),
                importedCount = imported,
                pulledCount = pulled,
                pushedCount = pushed,
                deletedCount = deleted,
                conflictCount = conflicts,
                skippedCount = skipped,
                failedCount = failed,
                message = "Imported $imported • Pulled $pulled • Pushed $pushed • Conflicts $conflicts",
            )
            val id = syncHistoryDao.insert(record.toEntity())
            SyncSummary(provider = provider, record = record.copy(id = id), conflicts = createdConflicts)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val message = (t as? ProviderException)?.error?.userMessage() ?: t.message ?: "Sync failed"
            val record = SyncRecord(
                provider = provider,
                trigger = trigger,
                status = SyncRunStatus.FAILED,
                startedAt = startedAt,
                finishedAt = System.currentTimeMillis(),
                failedCount = 1,
                message = message,
            )
            val id = syncHistoryDao.insert(record.toEntity())
            SyncSummary(provider = provider, record = record.copy(id = id))
        }
    }

    private suspend fun syncFavouriteTable(animeId: Long, isFavourite: Boolean, now: Long) {
        if (isFavourite) {
            favouriteDao.upsert(FavouriteEntity(animeId = animeId, createdAt = now))
        } else {
            favouriteDao.delete(animeId)
        }
    }

    private suspend fun upsertBaseline(
        provider: Provider,
        animeId: Long,
        remoteEntryId: String?,
        snapshot: TrackState,
        syncedAt: Long,
    ) {
        val normalized = TrackSnapshots.normalize(provider, snapshot)
        syncStateDao.upsertBaseline(
            SyncBaseline(
                provider = provider,
                animeId = animeId,
                remoteEntryId = remoteEntryId,
                fingerprint = TrackSnapshots.fingerprint(normalized),
                syncedAt = syncedAt,
            ).toEntity(),
        )
    }
}
