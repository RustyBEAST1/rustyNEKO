package com.rustyneko.app.data.artwork

import android.util.Log
import com.rustyneko.app.data.remote.arr
import com.rustyneko.app.data.remote.obj
import com.rustyneko.app.data.remote.objOrNull
import com.rustyneko.app.data.remote.str
import com.rustyneko.app.data.remote.stringOrNull
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeFormat
import com.rustyneko.app.domain.sync.AnimeMatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Secondary Stremio Cinemeta lookup used strictly for resolving verified IMDb IDs
 * when BetterPosters search/catalog does not return an IMDb ID directly.
 */
interface CinemetaApi {
    @GET("catalog/{type}/top/search={query}.json")
    suspend fun search(
        @Path("type") type: String,
        @Path("query", encoded = true) encodedQuery: String,
    ): Response<JsonObject>
}

@Singleton
class ImdbIdResolver @Inject constructor(
    private val api: BetterPosterApi,
    private val cinemetaApi: CinemetaApi?,
    private val cache: PosterCache,
) {
    @Volatile
    private var catalogMetas: List<JsonObject>? = null

    @Volatile
    private var lastCatalogAttemptAt: Long = 0L

    private val catalogMutex = Mutex()
    private val lookupSemaphore = Semaphore(3)

    suspend fun resolveImdbId(anime: Anime, forceRefresh: Boolean = false): String? {
        anime.imdbId?.takeIf(BetterPosterUrl::isValidImdbId)?.let { return it }
        if (!forceRefresh && anime.id > 0L) {
            cache.getPersistedImdbId(anime.id)?.let { return it }
        }
        externalKeys(anime).firstNotNullOfOrNull { cache.getImdbByKey(it) }?.let { imdb ->
            if (anime.id > 0L) cache.persistImdbId(anime.id, imdb)
            return imdb
        }
        val negKey = negativeKey(anime)
        if (!forceRefresh && cache.isNegativelyCached(negKey)) {
            return null
        }

        val stremioType = if (anime.format == AnimeFormat.MOVIE) "movie" else "series"

        return lookupSemaphore.withPermit {
            if (!forceRefresh && cache.isNegativelyCached(negKey)) {
                return@withPermit null
            }
            var hadNetworkFailure = false

            // 1. Check BetterPosters curated anime catalogs first for series
            if (stremioType == "series") {
                val catalog = getOrFetchAnimeCatalog()
                val catalogMatch = bestMatch(anime, catalog)
                if (catalogMatch != null) {
                    val imdb = extractImdbFromMetaOrFetch(stremioType, catalogMatch.first)
                    if (imdb != null) {
                        persistMapping(anime, imdb, catalogMatch.second, "betterposters-catalog")
                        return@withPermit imdb
                    }
                }
            }

            val queries = (listOfNotNull(anime.englishTitle, anime.title) + anime.alternativeTitles)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(3)

            // 2. Query BetterPosters bp-search + meta enrichment
            for (query in queries) {
                val encoded = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
                val response = runCatching { api.search(stremioType, encoded) }.getOrElse { err ->
                    hadNetworkFailure = true
                    Log.w(TAG, "BetterPosters search failed for '${anime.title}': ${err.message}")
                    null
                } ?: continue
                if (!response.isSuccessful) {
                    hadNetworkFailure = true
                    continue
                }

                val metas = response.body()?.arr("metas").orEmpty().mapNotNull { it.objOrNull() }
                val match = bestMatch(anime, metas) ?: continue
                val imdb = extractImdbFromMetaOrFetch(stremioType, match.first)
                if (imdb != null) {
                    persistMapping(anime, imdb, match.second, "betterposters-search")
                    return@withPermit imdb
                }
            }

            // 3. Fallback IMDb lookup via Cinemeta (verified by title, year, and Animation genre)
            val cinemeta = cinemetaApi
            if (cinemeta != null) {
                for (query in queries.take(2)) {
                    val encoded = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
                    val response = runCatching { cinemeta.search(stremioType, encoded) }.getOrElse {
                        hadNetworkFailure = true
                        null
                    } ?: continue
                    if (!response.isSuccessful) {
                        hadNetworkFailure = true
                        continue
                    }

                    val metas = response.body()?.arr("metas").orEmpty().mapNotNull { it.objOrNull() }
                    val match = bestMatch(anime, metas) ?: continue
                    val imdb = extractImdbDirectly(match.first)
                    if (imdb != null) {
                        persistMapping(anime, imdb, match.second, "cinemeta")
                        return@withPermit imdb
                    }
                }
            }

            if (!hadNetworkFailure) {
                cache.markUnresolved(negKey)
            }
            null
        }
    }

    private fun negativeKey(anime: Anime): String =
        externalKeys(anime).firstOrNull()
            ?: "${anime.format.name}:${anime.releaseYear ?: 0}:${AnimeMatcher.normalizeTitle(anime.preferredTitle)}"

    private suspend fun extractImdbFromMetaOrFetch(stremioType: String, summaryMeta: JsonObject): String? {
        extractImdbDirectly(summaryMeta)?.let { return it }
        val remoteId = summaryMeta.str("id") ?: return null
        val detailResponse = runCatching { api.meta(stremioType, remoteId) }.getOrNull() ?: return null
        if (!detailResponse.isSuccessful) return null
        val fullMeta = detailResponse.body()?.obj("meta") ?: return null
        return extractImdbDirectly(fullMeta)
    }

    internal fun extractImdbDirectly(meta: JsonObject): String? {
        BetterPosterUrl.extractImdbId(meta.str("id"))?.let { return it }
        meta.arr("links").orEmpty().forEach { el ->
            val link = el.objOrNull() ?: return@forEach
            if (link.str("category").equals("imdb", ignoreCase = true)) {
                BetterPosterUrl.extractImdbId(link.str("url"))?.let { return it }
            }
        }
        BetterPosterUrl.extractImdbId(meta.str("poster"))?.let { return it }
        meta.arr("videos").orEmpty().firstOrNull()?.objOrNull()?.str("id")?.let { videoId ->
            BetterPosterUrl.extractImdbId(videoId)?.let { return it }
        }
        return null
    }

    internal fun scoreMatch(anime: Anime, meta: JsonObject): Double {
        val candidateName = meta.str("name")?.trim() ?: return 0.0
        val normalizedCandidate = AnimeMatcher.normalizeTitle(candidateName)
        if (normalizedCandidate.isEmpty()) return 0.0

        val animeTitles = anime.allTitles.map { AnimeMatcher.normalizeTitle(it) }.filter { it.isNotEmpty() }
        if (animeTitles.isEmpty()) return 0.0

        val candidateTokens = AnimeMatcher.normalizeTitleTokens(candidateName)
        val animeTokenTitles = anime.allTitles.map { AnimeMatcher.normalizeTitleTokens(it) }.filter { it.isNotEmpty() }

        val titleScore = when {
            normalizedCandidate in animeTitles -> 0.72
            animeTitles.any { it.contains(normalizedCandidate) || normalizedCandidate.contains(it) } -> 0.56
            else -> (animeTokenTitles.maxOfOrNull { tokenOverlapScore(it, candidateTokens) } ?: 0.0) * 0.55
        }
        if (titleScore < 0.40) return 0.0

        val metaYear = meta.str("year")?.take(4)?.toIntOrNull()
            ?: meta.str("releaseInfo")?.take(4)?.toIntOrNull()
        val yearBonus = when {
            anime.releaseYear == null || metaYear == null -> 0.08
            anime.releaseYear == metaYear -> 0.18
            abs(anime.releaseYear - metaYear) == 1 -> 0.10
            else -> -0.25
        }

        val genres = meta.arr("genres").orEmpty().mapNotNull { it.stringOrNull()?.lowercase() }
        val animeGenreBonus = if ("animation" in genres || "anime" in genres) 0.10 else 0.0

        return (titleScore + yearBonus + animeGenreBonus).coerceIn(0.0, 1.0)
    }

    private fun bestMatch(anime: Anime, metas: List<JsonObject>): Pair<JsonObject, Double>? =
        metas.mapNotNull { meta ->
            val score = scoreMatch(anime, meta)
            if (score >= MIN_CONFIDENCE) meta to score else null
        }.maxByOrNull { it.second }

    private suspend fun getOrFetchAnimeCatalog(): List<JsonObject> {
        catalogMetas?.let { return it }
        return catalogMutex.withLock {
            catalogMetas?.let { return@withLock it }
            val now = System.currentTimeMillis()
            if (lastCatalogAttemptAt > 0L && now - lastCatalogAttemptAt < CATALOG_RETRY_COOLDOWN_MS) {
                return@withLock emptyList()
            }
            lastCatalogAttemptAt = now
            val collected = buildList {
                runCatching { api.topAnime() }.getOrNull()
                    ?.takeIf { it.isSuccessful }
                    ?.body()?.arr("metas").orEmpty()
                    .mapNotNull { it.objOrNull() }
                    .let(::addAll)
                runCatching { api.comingAnime() }.getOrNull()
                    ?.takeIf { it.isSuccessful }
                    ?.body()?.arr("metas").orEmpty()
                    .mapNotNull { it.objOrNull() }
                    .let(::addAll)
            }.distinctBy { it.str("id") }
            if (collected.isNotEmpty()) {
                catalogMetas = collected
            }
            collected
        }
    }

    private suspend fun persistMapping(anime: Anime, imdbId: String, confidence: Double, via: String) {
        externalKeys(anime).forEach { cache.putImdbByKey(it, imdbId) }
        if (anime.id > 0L) {
            cache.persistImdbId(anime.id, imdbId)
        }
        Log.d(TAG, "Resolved IMDb ID for '${anime.preferredTitle}' -> $imdbId (confidence=${"%.2f".format(confidence)}, via=$via)")
    }

    private fun externalKeys(anime: Anime): List<String> = buildList {
        anime.anilistId?.let { add("anilist:$it") }
        anime.malId?.let { add("mal:$it") }
        anime.kitsuId?.let { add("kitsu:$it") }
    }

    private fun tokenOverlapScore(a: String, b: String): Double {
        val tokensA = a.split(" ").filter { it.length > 1 }.toSet()
        val tokensB = b.split(" ").filter { it.length > 1 }.toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
        val intersection = tokensA.intersect(tokensB).size.toDouble()
        val union = tokensA.union(tokensB).size.toDouble()
        return intersection / union
    }

    companion object {
        private const val TAG = "ImdbIdResolver"
        const val MIN_CONFIDENCE = 0.72
        private const val CATALOG_RETRY_COOLDOWN_MS = 60_000L
    }
}
