package com.rustyneko.app.domain.sync

import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.RemoteTrack
import java.text.Normalizer

/** Matches provider list entries to local catalog rows using external IDs first, then titles. */
object AnimeMatcher {
    fun matches(remote: RemoteTrack, local: Anime, provider: Provider): Boolean {
        if (sameProviderId(remote.remoteAnimeId, local.remoteId(provider))) return true
        val incoming = remote.anime ?: return false
        if (externalIdsOverlap(incoming, local)) return true
        return titlesMatch(incoming, local)
    }

    fun externalIdsOverlap(first: Anime, second: Anime): Boolean {
        if (first.anilistId != null && first.anilistId == second.anilistId) return true
        if (first.malId != null && first.malId == second.malId) return true
        if (!first.kitsuId.isNullOrBlank() && first.kitsuId == second.kitsuId) return true
        return false
    }

    fun titlesMatch(first: Anime, second: Anime): Boolean {
        val yearCompatible = first.releaseYear == null || second.releaseYear == null || first.releaseYear == second.releaseYear
        if (!yearCompatible) return false
        val firstTitles = first.allTitles.map(::normalizeTitle).filter { it.isNotBlank() }.distinct()
        val secondTitles = second.allTitles.map(::normalizeTitle).filter { it.isNotBlank() }.distinct()
        if (firstTitles.any { it in secondTitles }) return true
        // Conservative containment only when both years are known and equal, to avoid merging sequels.
        if (first.releaseYear != null && first.releaseYear == second.releaseYear) {
            return firstTitles.any { a -> secondTitles.any { b -> a.length >= 8 && b.length >= 8 && (a.contains(b) || b.contains(a)) } }
        }
        return false
    }

    fun normalizeTitle(raw: String): String {
        val folded = Normalizer.normalize(raw, Normalizer.Form.NFKD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace("&", " and ")
        return folded.replace(Regex("[^a-z0-9]+"), "")
    }

    fun normalizeTitleTokens(raw: String): String {
        val folded = Normalizer.normalize(raw, Normalizer.Form.NFKD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace("&", " and ")
        return folded.replace(Regex("[^a-z0-9]+"), " ").trim()
    }

    private fun sameProviderId(first: String?, second: String?): Boolean =
        !first.isNullOrBlank() && !second.isNullOrBlank() && first == second
}