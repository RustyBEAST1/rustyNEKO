package com.rustyneko.app.data.artwork

import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.mapper.toDomain
import com.rustyneko.app.domain.model.Anime
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of truth for resolving BetterPoster artwork across the entire application.
 * Deduplicates concurrent requests for the same anime and enforces exclusive BetterPoster URLs.
 */
@Singleton
class BetterPosterRepository @Inject constructor(
    private val animeDao: AnimeDao,
    private val posterCache: PosterCache,
    private val posterResolver: PosterResolver,
) {
    private val inFlight = ConcurrentHashMap<Long, CompletableDeferred<PosterResolution>>()

    suspend fun resolvePoster(anime: Anime, forceRefresh: Boolean = false): PosterResolution {
        if (!forceRefresh && anime.id > 0L) {
            posterCache.getCached(anime.id)?.let { cached ->
                val activePrimary = cached.primaryUrl?.takeUnless { posterCache.isUrlMarkedFailed(it) }
                return cached.copy(primaryUrl = activePrimary)
            }
            inFlight[anime.id]?.let { pending ->
                return runCatching { pending.await() }.getOrDefault(PosterResolution(anime.id))
            }
        }

        if (anime.id <= 0L) {
            return posterResolver.resolve(anime, forceRefresh)
        }

        val deferred = CompletableDeferred<PosterResolution>()
        val existing = inFlight.putIfAbsent(anime.id, deferred)
        if (existing != null) {
            return runCatching { existing.await() }.getOrDefault(PosterResolution(anime.id))
        }

        return try {
            val result = posterResolver.resolve(anime, forceRefresh)
            deferred.complete(result)
            result
        } catch (t: Throwable) {
            val empty = PosterResolution(anime.id)
            deferred.complete(empty)
            empty
        } finally {
            inFlight.remove(anime.id, deferred)
        }
    }

    suspend fun resolvePosterById(animeId: Long, forceRefresh: Boolean = false): PosterResolution {
        if (!forceRefresh) {
            posterCache.getCached(animeId)?.let { return it }
        }
        val anime = animeDao.getById(animeId)?.toDomain() ?: return PosterResolution(animeId)
        return resolvePoster(anime, forceRefresh)
    }

    fun invalidate(animeId: Long) {
        posterCache.invalidate(animeId)
    }

    fun markBetterPosterFailed(url: String?) {
        posterResolver.markBetterPosterFailed(url)
    }

    fun isUrlMarkedFailed(url: String?): Boolean = posterCache.isUrlMarkedFailed(url)
}
