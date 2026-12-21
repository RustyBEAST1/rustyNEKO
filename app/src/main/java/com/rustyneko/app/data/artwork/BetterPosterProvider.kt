package com.rustyneko.app.data.artwork

import com.rustyneko.app.domain.artwork.ArtworkCandidate
import com.rustyneko.app.domain.artwork.ArtworkKind
import com.rustyneko.app.domain.artwork.ArtworkPolicy
import com.rustyneko.app.domain.model.Anime
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stremio Addon Protocol interface for BetterPosters (community.betterposters v1.0.0)
 * paired with the primary poster endpoint:
 * https://btttr.cc/poster-qa/imdb/poster-default/{imdb_id}.jpg
 */
interface BetterPosterApi {
    @GET("catalog/{type}/bp-search/search={query}.json")
    suspend fun search(
        @Path("type") type: String,
        @Path("query", encoded = true) encodedQuery: String,
    ): Response<JsonObject>

    @GET("meta/{type}/{id}.json")
    suspend fun meta(
        @Path("type") type: String,
        @Path("id") id: String,
    ): Response<JsonObject>

    @GET("catalog/series/tmdb-today-anime.json")
    suspend fun topAnime(): Response<JsonObject>

    @GET("catalog/series/tmdb-coming-anime.json")
    suspend fun comingAnime(): Response<JsonObject>
}

@Singleton
class BetterPosterProvider @Inject constructor(
    private val imdbIdResolver: ImdbIdResolver,
) {
    suspend fun resolvePoster(anime: Anime, forceRefresh: Boolean = false): PosterResolution {
        val imdbId = imdbIdResolver.resolveImdbId(anime, forceRefresh = forceRefresh)
        val primaryUrl = BetterPosterUrl.forImdb(imdbId)
        val fallbackUrl = verifiedFallbackUrl(anime)
        return PosterResolution(
            animeId = anime.id,
            imdbId = imdbId,
            primaryUrl = primaryUrl,
            fallbackUrl = fallbackUrl,
            resolvedAt = System.currentTimeMillis(),
        )
    }

    fun verifiedFallbackUrl(anime: Anime): String? =
        listOfNotNull(anime.posterImage, anime.coverImage, anime.bannerImage)
            .firstOrNull { ArtworkPolicy.isValidImageUrl(it) }

    fun toCandidate(anime: Anime, resolution: PosterResolution): ArtworkCandidate? {
        val url = BetterPosterUrl.sanitized(resolution.primaryUrl) ?: return null
        return ArtworkCandidate(
            url = url,
            kind = ArtworkKind.POSTER,
            source = anime.sourceProvider,
            width = 1000,
            height = 1500,
            label = "betterposter-qa",
        )
    }
}
