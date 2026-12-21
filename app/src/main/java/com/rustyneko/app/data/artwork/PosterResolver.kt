package com.rustyneko.app.data.artwork

import android.util.Log
import com.rustyneko.app.domain.model.Anime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PosterResolver @Inject constructor(
    private val cache: PosterCache,
    private val provider: BetterPosterProvider,
) {
    suspend fun resolve(anime: Anime, forceRefresh: Boolean = false): PosterResolution {
        if (!forceRefresh) {
            cache.getCached(anime.id)?.let { return it }
            val existingImdb = anime.imdbId?.takeIf(BetterPosterUrl::isValidImdbId)
                ?: cache.getPersistedImdbId(anime.id)
            if (existingImdb != null) {
                val url = BetterPosterUrl.forImdb(existingImdb)
                if (url != null) {
                    val resolution = PosterResolution(
                        animeId = anime.id,
                        imdbId = existingImdb,
                        posterUrl = url,
                        resolvedAt = System.currentTimeMillis(),
                    )
                    cache.putCached(resolution)
                    return resolution
                }
            }
        }

        val resolved = runCatching {
            provider.resolvePoster(anime, forceRefresh = forceRefresh)
        }.getOrElse { err ->
            Log.w(TAG, "Poster resolution failed for '${anime.preferredTitle}': ${err.message}")
            PosterResolution(animeId = anime.id, resolvedAt = System.currentTimeMillis())
        }

        val sanitized = resolved.copy(posterUrl = BetterPosterUrl.sanitized(resolved.posterUrl))
        cache.putCached(sanitized)
        return sanitized
    }

    companion object {
        private const val TAG = "PosterResolver"
    }
}
