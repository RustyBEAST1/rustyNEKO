package com.rustyneko.app.domain.recommendation

import androidx.compose.runtime.Immutable
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeFormat
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.TrackingStatus
import javax.inject.Inject
import javax.inject.Singleton

enum class RecommendationCategory(val label: String) {
    BASED_ON_TASTE("Based on Your Taste"),
    SIMILAR("Similar Anime"),
    HIDDEN_GEMS("Hidden Gems"),
}

@Immutable
data class RecommendationItem(
    val anime: Anime,
    val category: RecommendationCategory,
    val score: Double,
    val reason: String,
)

@Singleton
class RecommendationEngine @Inject constructor() {

    fun recommend(
        library: List<LibraryItem>,
        candidates: List<Anime>,
        dismissedIds: Set<Long> = emptySet(),
        limit: Int = 24,
    ): List<RecommendationItem> {
        val excludedLocalIds = library
            .filter { it.entry.status == TrackingStatus.COMPLETED || it.entry.status == TrackingStatus.DROPPED }
            .map { it.anime.id }
            .toSet() + dismissedIds

        val trackedAnilistIds = library.mapNotNull { it.anime.anilistId }.toSet()
        val trackedMalIds = library.mapNotNull { it.anime.malId }.toSet()

        val positiveEntries = library.filter {
            it.entry.status == TrackingStatus.COMPLETED ||
                it.entry.isFavourite ||
                (it.entry.personalRating ?: 0.0) >= 7.0
        }

        val genreWeights = mutableMapOf<String, Double>()
        val studioWeights = mutableMapOf<String, Double>()
        val formatWeights = mutableMapOf<AnimeFormat, Double>()

        for (item in positiveEntries) {
            val ratingBoost = ((item.entry.personalRating ?: 7.5) / 10.0).coerceIn(0.4, 1.2)
            val favBoost = if (item.entry.isFavourite) 1.35 else 1.0
            val w = ratingBoost * favBoost
            item.anime.genres.forEach { g -> genreWeights[g] = (genreWeights[g] ?: 0.0) + w }
            item.anime.studios.forEach { s -> studioWeights[s] = (studioWeights[s] ?: 0.0) + w * 1.4 }
            if (item.anime.format != AnimeFormat.UNKNOWN) {
                formatWeights[item.anime.format] = (formatWeights[item.anime.format] ?: 0.0) + w * 0.4
            }
        }

        val anchor = positiveEntries
            .sortedWith(compareByDescending<LibraryItem> { it.entry.personalRating ?: 0.0 }.thenByDescending { it.entry.isFavourite })
            .firstOrNull()

        val maxGenre = genreWeights.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val maxStudio = studioWeights.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0

        return candidates
            .asSequence()
            .filter { it.id > 0L && it.id !in excludedLocalIds }
            .filter { it.anilistId == null || it.anilistId !in trackedAnilistIds }
            .filter { it.malId == null || it.malId !in trackedMalIds }
            .distinctBy { it.id }
            .mapNotNull { candidate ->
                val matchedGenres = candidate.genres.filter { (genreWeights[it] ?: 0.0) > 0.0 }
                val matchedStudios = candidate.studios.filter { (studioWeights[it] ?: 0.0) > 0.0 }

                val genreScore = matchedGenres.sumOf { (genreWeights[it] ?: 0.0) / maxGenre }
                val studioScore = matchedStudios.sumOf { (studioWeights[it] ?: 0.0) / maxStudio }
                val ratingScore = ((candidate.averageRating ?: 7.0) / 10.0).coerceIn(0.0, 1.0)
                val formatBonus = ((formatWeights[candidate.format] ?: 0.0) / maxGenre).coerceAtMost(0.3)

                val totalScore = if (positiveEntries.isEmpty()) {
                    ratingScore
                } else {
                    genreScore * 0.50 + studioScore * 0.25 + ratingScore * 0.20 + formatBonus * 0.05
                }

                if (positiveEntries.isNotEmpty() && matchedGenres.isEmpty() && matchedStudios.isEmpty() && ratingScore < 0.78) {
                    return@mapNotNull null
                }

                val anchorOverlap = anchor?.anime?.genres?.intersect(candidate.genres.toSet())?.size ?: 0
                val isHiddenGem = (candidate.averageRating ?: 0.0) in 7.5..8.35 && matchedGenres.isNotEmpty()
                val category = when {
                    anchor != null && anchorOverlap >= 2 -> RecommendationCategory.SIMILAR
                    isHiddenGem -> RecommendationCategory.HIDDEN_GEMS
                    else -> RecommendationCategory.BASED_ON_TASTE
                }

                val reason = when (category) {
                    RecommendationCategory.SIMILAR -> {
                        val shared = anchor!!.anime.genres.intersect(candidate.genres.toSet()).take(2).joinToString(", ")
                        "Similar to ${anchor.anime.preferredTitle} • $shared"
                    }
                    RecommendationCategory.HIDDEN_GEMS -> {
                        val g = matchedGenres.take(2).joinToString(", ").ifEmpty { candidate.genres.take(2).joinToString(", ") }
                        "Hidden Gem • $g"
                    }
                    RecommendationCategory.BASED_ON_TASTE -> {
                        val parts = buildList {
                            if (matchedGenres.isNotEmpty()) add(matchedGenres.take(2).joinToString(", "))
                            if (matchedStudios.isNotEmpty()) add(matchedStudios.first())
                        }
                        if (parts.isNotEmpty()) "Matches ${parts.joinToString(" • ")}"
                        else "Highly rated (${candidate.averageRating ?: "N/A"})"
                    }
                }

                RecommendationItem(
                    anime = candidate,
                    category = category,
                    score = totalScore,
                    reason = reason,
                )
            }
            .sortedByDescending { it.score }
            .take(limit)
            .toList()
    }
}
