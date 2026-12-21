package com.rustyneko.app.data.artwork

import androidx.compose.runtime.Immutable

object BetterPosterUrl {
    const val ENDPOINT_PREFIX = "https://btttr.cc/poster-qa/imdb/poster-default/"
    private val IMDB_REGEX = Regex("""^tt\d{5,}$""")
    private val IMDB_EMBEDDED_REGEX = Regex("""\b(tt\d{5,})\b""")
    private val EXCLUSIVE_URL_REGEX = Regex("""^https://btttr\.cc/poster-qa/imdb/poster-default/tt\d{5,}\.jpg$""")

    fun isValidImdbId(imdbId: String?): Boolean =
        !imdbId.isNullOrBlank() && IMDB_REGEX.matches(imdbId.trim())

    fun extractImdbId(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return IMDB_EMBEDDED_REGEX.find(raw)?.groupValues?.getOrNull(1)
    }

    fun forImdb(imdbId: String?): String? {
        val clean = imdbId?.trim()?.takeIf(::isValidImdbId) ?: return null
        return "${ENDPOINT_PREFIX}${clean}.jpg"
    }

    fun isBetterPosterUrl(url: String?): Boolean =
        !url.isNullOrBlank() && EXCLUSIVE_URL_REGEX.matches(url.trim())

    fun sanitized(url: String?): String? =
        url?.trim()?.takeIf(::isBetterPosterUrl)
}

@Immutable
data class PosterResolution(
    val animeId: Long,
    val imdbId: String? = null,
    val primaryUrl: String? = null,
    val fallbackUrl: String? = null,
    val resolvedAt: Long = 0L,
) {
    val posterUrl: String? get() = primaryUrl ?: fallbackUrl
    val hasPoster: Boolean get() = posterUrl != null
}
