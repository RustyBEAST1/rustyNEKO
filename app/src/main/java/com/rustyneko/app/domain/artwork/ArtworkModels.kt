package com.rustyneko.app.domain.artwork

import com.rustyneko.app.data.artwork.BetterPosterUrl
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.Provider

enum class ArtworkKind { POSTER, BANNER, ALTERNATIVE }

data class ArtworkCandidate(
    val url: String,
    val kind: ArtworkKind,
    val source: Provider,
    val width: Int? = null,
    val height: Int? = null,
    val label: String? = null,
) {
    val aspectRatio: Double? get() = if (width != null && height != null && height > 0) width.toDouble() / height else null
}

data class ArtworkSelection(
    val url: String,
    val kind: ArtworkKind,
    val source: Provider,
    val width: Int?,
    val height: Int?,
    val aspectRatio: Double?,
    val score: Double,
    val isLowResolutionFallback: Boolean,
    val sourceLabel: String = source.displayName,
    val matchConfidence: Double? = null,
    val matchedId: String? = null,
)

data class ResolvedArtwork(
    val animeId: Long,
    val poster: ArtworkSelection?,
    val banner: ArtworkSelection?,
    val alternatives: List<ArtworkSelection> = emptyList(),
    /** UI shows R.drawable.artwork_fallback whenever the matching selection is null. */
    val usePosterFallback: Boolean = poster == null,
    val useBannerFallback: Boolean = banner == null,
    val resolvedAt: Long = 0L,
) {
    val primaryImageUrl: String? get() = poster?.url
}

object ArtworkPolicy {
    const val MIN_POSTER_WIDTH = 250
    const val MIN_BANNER_WIDTH = 800
    const val POSTER_TARGET_RATIO = 2.0 / 3.0
    const val BANNER_TARGET_RATIO = 16.0 / 9.0

    private val trustedHostSuffixes = listOf(
        "btttr.cc",
        "anilist.co",
        "myanimelist.net",
        "kitsu.io",
        "kitsu.app",
        "image.tmdb.org",
    )

    /**
     * Validates an image URL without performing network I/O. Only HTTPS URLs on trusted
     * artwork CDNs (BetterPosters primary + verified catalog providers) are accepted.
     */
    fun isValidImageUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val parsed = runCatching { java.net.URI(url.trim()) }.getOrNull() ?: return false
        if (!parsed.scheme.equals("https", ignoreCase = true)) return false
        val host = parsed.host?.lowercase() ?: return false
        if (parsed.userInfo != null || parsed.port !in listOf(-1, 443)) return false
        if (host == "localhost" || host.endsWith(".local")) return false
        return trustedHostSuffixes.any { suffix -> host == suffix || host.endsWith(".$suffix") }
    }

    fun normalizeUrl(url: String): String = url.trim().substringBefore('#')
}

/** Pure artwork selection logic shared by the repository and unit tests. */
class ArtworkResolver {
    fun candidates(anime: Anime): List<ArtworkCandidate> = buildList {
        BetterPosterUrl.forImdb(anime.imdbId)?.let { bpUrl ->
            add(ArtworkCandidate(bpUrl, ArtworkKind.POSTER, anime.sourceProvider, 1000, 1500, "betterposter-qa"))
        }
        val cover = anime.coverImage?.takeIf(ArtworkPolicy::isValidImageUrl)
        val poster = anime.posterImage?.takeIf(ArtworkPolicy::isValidImageUrl)
        val banner = anime.bannerImage?.takeIf(ArtworkPolicy::isValidImageUrl)

        if (cover != null) {
            inferPortraitDimensions(cover, anime.sourceProvider)?.let { (w, h) ->
                add(ArtworkCandidate(cover, ArtworkKind.POSTER, anime.sourceProvider, w, h, "cover"))
            } ?: add(ArtworkCandidate(cover, ArtworkKind.POSTER, anime.sourceProvider, null, null, "cover"))
        }
        if (poster != null && poster != cover) {
            inferPortraitDimensions(poster, anime.sourceProvider)?.let { (w, h) ->
                add(ArtworkCandidate(poster, ArtworkKind.POSTER, anime.sourceProvider, w, h, "poster"))
            } ?: add(ArtworkCandidate(poster, ArtworkKind.POSTER, anime.sourceProvider, null, null, "poster"))
        }
        if (banner != null) {
            val dims = when (anime.sourceProvider) {
                Provider.KITSU -> 3360 to 800
                Provider.ANILIST -> 1900 to 400
                Provider.MYANIMELIST -> null
            }
            add(ArtworkCandidate(banner, ArtworkKind.BANNER, anime.sourceProvider, dims?.first, dims?.second, "banner"))
        }
    }

    fun resolve(
        anime: Anime,
        highQualityOnly: Boolean = true,
        providerPriority: List<Provider> = listOf(Provider.ANILIST, Provider.MYANIMELIST, Provider.KITSU),
        now: Long = System.currentTimeMillis(),
        extraCandidates: List<ArtworkCandidate> = emptyList(),
    ): ResolvedArtwork {
        val unique = (extraCandidates + candidates(anime))
            .distinctBy { ArtworkPolicy.normalizeUrl(it.url) }
        val poster = pick(unique, ArtworkKind.POSTER, highQualityOnly, providerPriority)
        val banner = pick(unique, ArtworkKind.BANNER, highQualityOnly, providerPriority)
        val alternatives = unique
            .filter { it.kind == ArtworkKind.ALTERNATIVE }
            .map { scoreCandidate(it, providerPriority) }
            .sortedByDescending { it.score }
        return ResolvedArtwork(
            animeId = anime.id,
            poster = poster,
            banner = banner,
            alternatives = alternatives,
            usePosterFallback = poster == null,
            useBannerFallback = banner == null,
            resolvedAt = now,
        )
    }

    private fun pick(
        candidates: List<ArtworkCandidate>,
        kind: ArtworkKind,
        highQualityOnly: Boolean,
        providerPriority: List<Provider>,
    ): ArtworkSelection? {
        val targetRatio = if (kind == ArtworkKind.BANNER) ArtworkPolicy.BANNER_TARGET_RATIO else ArtworkPolicy.POSTER_TARGET_RATIO
        val minWidth = if (kind == ArtworkKind.BANNER) ArtworkPolicy.MIN_BANNER_WIDTH else ArtworkPolicy.MIN_POSTER_WIDTH
        val forKind = candidates.filter { it.kind == kind }
        if (forKind.isEmpty()) return null

        val preferred = forKind.filter { c ->
            c.width == null || c.width >= minWidth
        }
        val pool = when {
            !highQualityOnly -> forKind
            preferred.isNotEmpty() -> preferred
            // No candidate reaches the preferred width: use the largest available, clearly flagged as low-res.
            else -> forKind
        }
        val selected = pool.maxByOrNull { scoreCandidate(it, providerPriority).score } ?: return null
        val lowRes = selected.width != null && selected.width < minWidth
        return scoreCandidate(selected, providerPriority).copy(
            aspectRatio = selected.aspectRatio ?: targetRatio,
            isLowResolutionFallback = lowRes,
        )
    }

    private fun scoreCandidate(candidate: ArtworkCandidate, priority: List<Provider>): ArtworkSelection {
        val targetRatio = if (candidate.kind == ArtworkKind.BANNER) ArtworkPolicy.BANNER_TARGET_RATIO else ArtworkPolicy.POSTER_TARGET_RATIO
        val width = candidate.width
        val resolutionScore = when {
            width == null -> 0.55
            candidate.kind == ArtworkKind.BANNER && width >= 1600 -> 1.0
            candidate.kind == ArtworkKind.BANNER && width >= 1000 -> 0.85
            candidate.kind == ArtworkKind.BANNER && width >= 800 -> 0.7
            candidate.kind == ArtworkKind.BANNER -> 0.25
            width >= 800 -> 1.0
            width >= 500 -> 0.9
            width >= 300 -> 0.78
            width >= 250 -> 0.62
            else -> 0.25
        }
        val ratio = candidate.aspectRatio
        val ratioScore = if (ratio == null) 0.65 else (1.0 - (kotlin.math.abs(ratio - targetRatio) / targetRatio)).coerceIn(0.0, 1.0)
        val priorityIndex = priority.indexOf(candidate.source).let { if (it < 0) priority.size else it }
        val priorityScore = if (priority.isEmpty()) 0.5 else 1.0 - (priorityIndex.toDouble() / priority.size)
        val isBetterPoster = candidate.label?.startsWith("betterposter") == true
        val sourceBoost = if (isBetterPoster) 0.35 else 0.0
        val score = resolutionScore * 0.65 + ratioScore * 0.25 + priorityScore * 0.10 + sourceBoost
        return ArtworkSelection(
            url = ArtworkPolicy.normalizeUrl(candidate.url),
            kind = candidate.kind,
            source = candidate.source,
            width = candidate.width,
            height = candidate.height,
            aspectRatio = ratio,
            score = score,
            isLowResolutionFallback = false,
            sourceLabel = if (isBetterPoster) "BetterPosters" else candidate.source.displayName,
        )
    }

    private fun inferPortraitDimensions(url: String, provider: Provider): Pair<Int, Int>? = when (provider) {
        Provider.ANILIST -> if (url.contains("/cover/large/") || url.contains("extraLarge")) 460 to 650 else 230 to 320
        Provider.KITSU -> 550 to 780
        Provider.MYANIMELIST -> 400 to 600
    }
}