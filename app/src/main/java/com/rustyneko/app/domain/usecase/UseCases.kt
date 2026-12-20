package com.rustyneko.app.domain.usecase

import com.rustyneko.app.core.AppResult
import com.rustyneko.app.domain.artwork.ResolvedArtwork
import com.rustyneko.app.domain.model.AnimePage
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.ConflictResolution
import com.rustyneko.app.domain.model.LibraryEntry
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.SyncOutcome
import com.rustyneko.app.domain.model.SyncTrigger
import com.rustyneko.app.domain.repository.AnimeRepository
import com.rustyneko.app.domain.repository.ArtworkRepository
import com.rustyneko.app.domain.repository.LibraryRepository
import com.rustyneko.app.domain.repository.SyncRepository
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class SearchAnimeUseCase(private val repository: AnimeRepository) {
    suspend operator fun invoke(query: String, provider: Provider, page: Int = 1): AppResult<AnimePage> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return AppResult.Failure(com.rustyneko.app.core.AppError.Validation("query", "Enter a title to search for."))
        return repository.search(trimmed, provider, page)
    }
}

data class DiscoveryFeed(
    val provider: Provider,
    val season: AnimeSeason,
    val year: Int,
    val trending: AppResult<AnimePage>,
    val popular: AppResult<AnimePage>,
    val seasonal: AppResult<AnimePage>,
)

class GetHomeFeedUseCase(private val repository: AnimeRepository) {
    suspend operator fun invoke(provider: Provider, year: Int, season: AnimeSeason): DiscoveryFeed = DiscoveryFeed(
        provider = provider,
        season = season,
        year = year,
        trending = repository.trending(provider),
        popular = repository.popular(provider),
        seasonal = repository.seasonal(provider, year, season),
    )
}

class ObserveLibraryUseCase(private val repository: LibraryRepository) {
    operator fun invoke(query: LibraryQuery): Flow<List<LibraryItem>> = repository.observeLibrary(query)
}

class AddToLibraryUseCase(private val repository: LibraryRepository) {
    suspend operator fun invoke(anime: com.rustyneko.app.domain.model.Anime, status: com.rustyneko.app.domain.model.TrackingStatus): AppResult<LibraryEntry> =
        repository.addAnime(anime, status)
}

class UpdateEpisodeProgressUseCase(private val repository: LibraryRepository) {
    suspend operator fun invoke(animeId: Long, episode: Int): AppResult<LibraryEntry> = repository.setProgress(animeId, episode)
    suspend fun increment(animeId: Long): AppResult<LibraryEntry> = repository.incrementEpisode(animeId)
    suspend fun decrement(animeId: Long): AppResult<LibraryEntry> = repository.decrementEpisode(animeId)
}

class ResolveArtworkUseCase(private val repository: ArtworkRepository) {
    suspend operator fun invoke(animeId: Long, forceRefresh: Boolean = false): AppResult<ResolvedArtwork> = repository.resolve(animeId, forceRefresh)
}

class SyncProviderUseCase(private val repository: SyncRepository) {
    suspend operator fun invoke(provider: Provider? = null, trigger: SyncTrigger = SyncTrigger.MANUAL): AppResult<SyncOutcome> =
        repository.sync(provider, trigger)
}

class ResolveSyncConflictUseCase(private val repository: SyncRepository) {
    suspend operator fun invoke(conflictId: Long, resolution: ConflictResolution): AppResult<Unit> =
        repository.resolveConflict(conflictId, resolution)
}