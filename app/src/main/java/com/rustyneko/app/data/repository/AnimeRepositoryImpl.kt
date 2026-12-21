package com.rustyneko.app.data.repository

import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.appCall
import com.rustyneko.app.data.artwork.BetterPosterUrl
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.mapper.toDomain
import com.rustyneko.app.data.local.mapper.toEntity
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimePage
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.repository.AnimeRepository
import com.rustyneko.app.domain.repository.ProviderDataSource
import com.rustyneko.app.domain.sync.AnimeMatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnimeRepositoryImpl @Inject constructor(
    private val animeDao: AnimeDao,
    private val dataSources: Map<Provider, @JvmSuppressWildcards ProviderDataSource>,
) : AnimeRepository {

    private fun source(provider: Provider): ProviderDataSource =
        dataSources[provider] ?: error("Missing ProviderDataSource for $provider")

    override fun observeAnime(id: Long): Flow<Anime?> =
        animeDao.observeById(id).map { it?.toDomain() }

    override suspend fun getAnime(id: Long): Anime? =
        animeDao.getById(id)?.toDomain()

    override suspend fun findLocalByProviderId(provider: Provider, remoteId: String): Anime? =
        when (provider) {
            Provider.ANILIST -> remoteId.toIntOrNull()?.let { animeDao.findByAniListId(it) }
            Provider.MYANIMELIST -> remoteId.toIntOrNull()?.let { animeDao.findByMalId(it) }
            Provider.KITSU -> animeDao.findByKitsuId(remoteId)
        }?.toDomain()

    override suspend fun search(query: String, provider: Provider, page: Int, perPage: Int): AppResult<AnimePage> =
        appCall {
            val result = source(provider).search(query, page, perPage)
            result.copy(items = cacheAll(result.items))
        }

    override suspend fun details(provider: Provider, remoteId: String): AppResult<Anime> =
        appCall {
            val fetched = source(provider).details(remoteId)
            cacheAnime(fetched)
        }

    override suspend fun refreshAnime(animeId: Long): AppResult<Anime> =
        appCall {
            val existing = animeDao.getById(animeId)?.toDomain()
                ?: throw com.rustyneko.app.core.ProviderException(AppError.NotFound(detail = "Anime $animeId not found"))
            val providerOrder = listOf(
                existing.sourceProvider,
                Provider.ANILIST,
                Provider.MYANIMELIST,
                Provider.KITSU,
            ).distinct()

            var lastError: Throwable? = null
            for (provider in providerOrder) {
                val remoteId = existing.remoteId(provider) ?: continue
                val result = runCatching { source(provider).details(remoteId) }
                if (result.isSuccess) {
                    return@appCall cacheAnime(result.getOrThrow().withLocalId(animeId))
                } else {
                    lastError = result.exceptionOrNull()
                }
            }
            if (lastError != null) throw lastError
            existing
        }

    override suspend fun trending(provider: Provider, page: Int, perPage: Int): AppResult<AnimePage> =
        appCall {
            val result = source(provider).trending(page, perPage)
            result.copy(items = cacheAll(result.items))
        }

    override suspend fun popular(provider: Provider, page: Int, perPage: Int): AppResult<AnimePage> =
        appCall {
            val result = source(provider).popular(page, perPage)
            result.copy(items = cacheAll(result.items))
        }

    override suspend fun seasonal(
        provider: Provider,
        year: Int,
        season: AnimeSeason,
        page: Int,
        perPage: Int,
    ): AppResult<AnimePage> = appCall {
        val result = source(provider).seasonal(year, season, page, perPage)
        result.copy(items = cacheAll(result.items))
    }

    override suspend fun genres(provider: Provider): AppResult<List<String>> =
        appCall { source(provider).genres() }

    override suspend fun tags(provider: Provider): AppResult<List<String>> =
        appCall { source(provider).tags() }

    suspend fun cacheAll(items: List<Anime>): List<Anime> =
        items.map { cacheAnime(it) }

    suspend fun cacheAnime(anime: Anime): Anime {
        val existing = findExisting(anime)
        val merged = if (existing != null) mergeAnime(existing, anime) else anime
        val now = System.currentTimeMillis()
        val entity = merged.copy(updatedAt = now).toEntity()
        val rowId = animeDao.upsert(entity)
        val finalId = if (entity.id != 0L) entity.id else rowId
        return merged.copy(id = finalId, updatedAt = now)
    }

    private suspend fun findExisting(anime: Anime): Anime? {
        if (anime.id != 0L) {
            animeDao.getById(anime.id)?.let { return it.toDomain() }
        }
        anime.anilistId?.let { animeDao.findByAniListId(it)?.let { found -> return found.toDomain() } }
        anime.malId?.let { animeDao.findByMalId(it)?.let { found -> return found.toDomain() } }
        anime.kitsuId?.let { animeDao.findByKitsuId(it)?.let { found -> return found.toDomain() } }
        val candidates = animeDao.findByTitle(anime.title)
        return candidates.map { it.toDomain() }.firstOrNull { AnimeMatcher.titlesMatch(it, anime) }
    }

    private fun mergeAnime(existing: Anime, incoming: Anime): Anime = existing.copy(
        anilistId = incoming.anilistId ?: existing.anilistId,
        malId = incoming.malId ?: existing.malId,
        kitsuId = incoming.kitsuId ?: existing.kitsuId,
        imdbId = incoming.imdbId ?: existing.imdbId,
        title = incoming.title.ifBlank { existing.title },
        englishTitle = incoming.englishTitle ?: existing.englishTitle,
        japaneseTitle = incoming.japaneseTitle ?: existing.japaneseTitle,
        alternativeTitles = (existing.alternativeTitles + incoming.alternativeTitles).distinct(),
        synopsis = incoming.synopsis ?: existing.synopsis,
        genres = incoming.genres.ifEmpty { existing.genres },
        tags = incoming.tags.ifEmpty { existing.tags },
        format = if (incoming.format != com.rustyneko.app.domain.model.AnimeFormat.UNKNOWN) incoming.format else existing.format,
        releaseYear = incoming.releaseYear ?: existing.releaseYear,
        season = if (incoming.season != AnimeSeason.UNKNOWN) incoming.season else existing.season,
        episodeCount = incoming.episodeCount ?: existing.episodeCount,
        airingStatus = if (incoming.airingStatus != com.rustyneko.app.domain.model.AiringStatus.UNKNOWN) incoming.airingStatus else existing.airingStatus,
        studios = incoming.studios.ifEmpty { existing.studios },
        averageRating = incoming.averageRating ?: existing.averageRating,
        coverImage = BetterPosterUrl.sanitized(incoming.coverImage) ?: BetterPosterUrl.sanitized(existing.coverImage),
        posterImage = BetterPosterUrl.sanitized(incoming.posterImage)
            ?: BetterPosterUrl.sanitized(existing.posterImage)
            ?: BetterPosterUrl.forImdb(incoming.imdbId ?: existing.imdbId),
        bannerImage = null,
        siteUrl = incoming.siteUrl ?: existing.siteUrl,
    )
}
