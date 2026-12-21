package com.rustyneko.app.data.repository

import android.util.Log
import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.ProviderException
import com.rustyneko.app.core.appCall
import com.rustyneko.app.data.artwork.BetterPosterProvider
import com.rustyneko.app.data.artwork.BetterPosterRepository
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.CachedArtworkDao
import com.rustyneko.app.data.local.mapper.toDomain
import com.rustyneko.app.data.local.mapper.toEntity
import com.rustyneko.app.data.local.mapper.toSelection
import com.rustyneko.app.domain.artwork.ArtworkKind
import com.rustyneko.app.domain.artwork.ArtworkPolicy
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
            val poster = cached.firstOrNull {
                it.kind == ArtworkKind.POSTER && it.isSelected && ArtworkPolicy.isValidImageUrl(it.url)
            }?.toSelection()
            val banner = cached.firstOrNull {
                it.kind == ArtworkKind.BANNER && it.isSelected && ArtworkPolicy.isValidImageUrl(it.url)
            }?.toSelection()
            if (poster != null) {
                return@appCall ResolvedArtwork(
                    animeId = animeId,
                    poster = poster,
                    banner = banner,
                    alternatives = cached.filter { it.kind == ArtworkKind.ALTERNATIVE }.map { it.toSelection() },
                    resolvedAt = cached.maxOfOrNull { it.lastCheckedAt } ?: 0L,
                )
            }
        }

        val anime = animeDao.getById(animeId)?.toDomain()
            ?: throw ProviderException(AppError.NotFound(detail = "Anime $animeId not found for artwork"))
        val prefs = preferencesRepository.get()
        val now = System.currentTimeMillis()

        val resolution = betterPosterRepository.resolvePoster(anime, forceRefresh = forceRefresh)
        val betterCandidate = betterPosterProvider.toCandidate(anime, resolution)

        val resolved = resolver.resolve(
            anime = anime.copy(imdbId = resolution.imdbId ?: anime.imdbId),
            highQualityOnly = prefs.highQualityArtworkOnly,
            providerPriority = prefs.providerPriority,
            now = now,
            extraCandidates = listOfNotNull(betterCandidate),
        )

        Log.d(
            TAG,
            "Resolved artwork for '${anime.preferredTitle}' (id=$animeId, imdb=${resolution.imdbId}): " +
                "poster=${resolved.poster?.sourceLabel}",
        )

        val entities = buildList {
            resolved.poster?.let { add(it.toEntity(animeId, selected = true, verified = false, now = now)) }
            resolved.banner?.let { add(it.toEntity(animeId, selected = true, verified = false, now = now)) }
            resolved.alternatives.forEach { add(it.toEntity(animeId, selected = false, verified = false, now = now)) }
        }
        cachedArtworkDao.deleteForAnime(animeId)
        if (entities.isNotEmpty()) {
            cachedArtworkDao.upsertAll(entities)
        }
        resolved
    }

    override fun observeArtwork(animeId: Long): Flow<ResolvedArtwork?> =
        cachedArtworkDao.observeForAnime(animeId).map { entries ->
            val poster = entries.firstOrNull {
                it.kind == ArtworkKind.POSTER && it.isSelected && ArtworkPolicy.isValidImageUrl(it.url)
            }?.toSelection()
            val banner = entries.firstOrNull {
                it.kind == ArtworkKind.BANNER && it.isSelected && ArtworkPolicy.isValidImageUrl(it.url)
            }?.toSelection()
            if (poster == null && banner == null) return@map null
            ResolvedArtwork(
                animeId = animeId,
                poster = poster,
                banner = banner,
                alternatives = entries.filter { it.kind == ArtworkKind.ALTERNATIVE }.map { it.toSelection() },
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
