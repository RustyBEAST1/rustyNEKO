package com.rustyneko.app.data.artwork

import android.util.Log
import com.rustyneko.app.domain.model.Anime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PosterResolver @Inject constructor(
    private val cache: PosterCache,
    private val provider: BetterPosterProvider,
) {
    suspend fun resolve(anime: Anime, forceRefresh: Boolean = false): PosterResolution {
        val fallback = provider.verifiedFallbackUrl(anime)

        if (!forceRefresh) {
            cache.getCached(anime.id)?.let { cached ->
                val activePrimary = cached.primaryUrl?.takeUnless { cache.isUrlMarkedFailed(it) }
                return cached.copy(
                    primaryUrl = activePrimary,
                    fallbackUrl = cached.fallbackUrl ?: fallback,
                )
            }
        }

        return withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                val existingImdb = anime.imdbId?.takeIf(BetterPosterUrl::isValidImdbId)
                    ?: cache.getPersistedImdbId(anime.id)
                if (existingImdb != null) {
                    val url = BetterPosterUrl.forImdb(existingImdb)?.takeUnless { cache.isUrlMarkedFailed(it) }
                    val resolution = PosterResolution(
                        animeId = anime.id,
                        imdbId = existingImdb,
                        primaryUrl = url,
                        fallbackUrl = fallback,
                        resolvedAt = System.currentTimeMillis(),
                    )
                    cache.putCached(resolution)
                    return@withContext resolution
                }
            }

            val resolved = runCatching {
                provider.resolvePoster(anime, forceRefresh = forceRefresh)
            }.getOrElse { err ->
                Log.w(TAG, "Poster resolution failed for '${anime.preferredTitle}': ${err.message}")
                PosterResolution(
                    animeId = anime.id,
                    fallbackUrl = fallback,
                    resolvedAt = System.currentTimeMillis(),
                )
            }

            val activePrimary = BetterPosterUrl.sanitized(resolved.primaryUrl)
                ?.takeUnless { cache.isUrlMarkedFailed(it) }
            val finalResolution = resolved.copy(
                primaryUrl = activePrimary,
                fallbackUrl = resolved.fallbackUrl ?: fallback,
            )
            cache.putCached(finalResolution)
            finalResolution
        }
    }

    fun markBetterPosterFailed(url: String?) {
        cache.markUrlFailed(url)
    }

    companion object {
        private const val TAG = "PosterResolver"
    }
}
