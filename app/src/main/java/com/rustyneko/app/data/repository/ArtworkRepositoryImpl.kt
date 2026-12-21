package com.rustyneko.app.data.repository

import android.util.Log
import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.ProviderException
import com.rustyneko.app.core.appCall
import com.rustyneko.app.data.artwork.BetterPosterProvider
import com.rustyneko.app.data.artwork.BetterPosterRepository
import com.rustyneko.app.data.artwork.BetterPosterUrl
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.CachedArtworkDao
import com.rustyneko.app.data.local.mapper.toDomain
import com.rustyneko.app.data.local.mapper.toEntity
import com.rustyneko.app.data.local.mapper.toSelection
import com.rustyneko.app.domain.artwork.ArtworkKind
import com.rustyneko.app.domain.artwork.ArtworkResolver
import com.rustyneko.app.domain.artwork.ResolvedArtwork
import com.rustyneko.app.domain.repository.ArtworkRepository
import com.rustyneko.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ArtworkRepositoryImpl @Inject constructor(
    private val animeDao: AnimeDao,
    private val cachedArtworkDao: CachedArtworkDao,
    private val preferencesRepository: PreferencesRepository,
    private val resolver: ArtworkResolver,
    private val betterPosterRepository: BetterPosterRepository,
    private val betterPosterProvider: BetterPosterProvider,
) : ArtworkRepository {

    override suspend fun resolve(animeId: Long, forceRefresh: Boolean): AppResult<ResolvedArtwork> = appCall {
        if (!forceRefresh) {
            val cached = cachedArtworkDao.getForAnime(animeId)
            val cachedPoster = cached.firstOrNull {
                it.kind == ArtworkKind.POSTER && it.isSelected && BetterPosterUrl.isExclusiveBetterPosterUrl(it.url)
            }?.toSelection()
            if (cachedPoster != null) {
                return@appCall ResolvedArtwork(
                    animeId = animeId,
                    poster = cachedPoster,
                    banner = null,
                    alternatives = emptyList(),
                    resolvedAt = cached.maxOfOrNull { it.lastCheckedAt } ?: 0L,
                )
            }
        }

        val anime = animeDao.getById(animeId)?.toDomain()
            ?: throw ProviderException(AppError.NotFound(detail = "Anime $animeId not found for artwork"))
        val prefs = preferencesRepository.get()
        val now = System.currentTimeMillis()

        val resolution = betterPosterRepository.resolvePoster(anime, forceRefresh = forceRefresh)
        val candidate = betterPosterProvider.toCandidate(anime, resolution)

        val resolved = resolver.resolve(
            anime = anime.copy(imdbId = resolution.imdbId ?: anime.imdbId),
            highQualityOnly = prefs.highQualityArtworkOnly,
            providerPriority = prefs.providerPriority,
            now = now,
            extraCandidates = listOfNotNull(candidate),
        )

        Log.d(
            TAG,
            "Resolved BetterPoster for '${anime.preferredTitle}' (id=$animeId, imdb=${resolution.imdbId}): " +
                "hasPoster=${resolved.poster != null}",
        )

        cachedArtworkDao.deleteForAnime(animeId)
        resolved.poster?.let { poster ->
            cachedArtworkDao.upsertAll(
                listOf(poster.toEntity(animeId, selected = true, verified = false, now = now)),
            )
        }
        resolved
    }

    override fun observeArtwork(animeId: Long): Flow<ResolvedArtwork?> =
        cachedArtworkDao.observeForAnime(animeId).map { entries ->
            val poster = entries.firstOrNull {
                it.kind == ArtworkKind.POSTER && it.isSelected && BetterPosterUrl.isExclusiveBetterPosterUrl(it.url)
            }?.toSelection() ?: return@map null
            ResolvedArtwork(
                animeId = animeId,
                poster = poster,
                banner = null,
                alternatives = emptyList(),
                resolvedAt = entries.maxOfOrNull { it.lastCheckedAt } ?: 0L,
            )
        }

    override suspend fun invalidate(animeId: Long) {
        betterPosterRepository.invalidate(animeId)
        cachedArtworkDao.deleteForAnime(animeId)
    }

    companion object {
        private const val TAG = "ArtworkRepository"
    }
}
