package com.rustyneko.app.domain.model

import androidx.compose.runtime.Immutable

enum class AnimeFormat(val label: String) {
    TV("TV"),
    TV_SHORT("TV Short"),
    MOVIE("Movie"),
    OVA("OVA"),
    ONA("ONA"),
    SPECIAL("Special"),
    MUSIC("Music"),
    UNKNOWN("Unknown");

    companion object {
        fun fromLabel(raw: String?): AnimeFormat = when (raw?.trim()?.lowercase()?.replace("_", "")?.replace(" ", "")) {
            "tv", "tvseries" -> TV
            "tvshort", "specialtv" -> TV_SHORT
            "movie", "film" -> MOVIE
            "ova" -> OVA
            "ona" -> ONA
            "special" -> SPECIAL
            "music" -> MUSIC
            else -> UNKNOWN
        }
    }
}

enum class AnimeSeason(val label: String) {
    WINTER("Winter"),
    SPRING("Spring"),
    SUMMER("Summer"),
    FALL("Fall"),
    UNKNOWN("Unknown");

    companion object {
        fun fromKey(raw: String?): AnimeSeason = when (raw?.trim()?.lowercase()) {
            "winter" -> WINTER
            "spring" -> SPRING
            "summer" -> SUMMER
            "fall", "autumn" -> FALL
            else -> UNKNOWN
        }

        fun fromMonth(month: Int): AnimeSeason = when (month) {
            1, 2, 3 -> WINTER
            4, 5, 6 -> SPRING
            7, 8, 9 -> SUMMER
            10, 11, 12 -> FALL
            else -> UNKNOWN
        }
    }
}

enum class AiringStatus(val label: String) {
    AIRING("Airing"),
    FINISHED("Finished"),
    NOT_YET_AIRED("Not yet aired"),
    CANCELLED("Cancelled"),
    HIATUS("Hiatus"),
    UNKNOWN("Unknown");

    companion object {
        fun fromLabel(raw: String?): AiringStatus = when (raw?.trim()?.lowercase()?.replace("_", "")?.replace(" ", "")) {
            "airing", "currentlyairing", "current", "releasing" -> AIRING
            "finished", "finishedairing", "complete", "completed" -> FINISHED
            "notyetairing", "notyetared", "notyetaired", "upcoming", "tba" -> NOT_YET_AIRED
            "cancelled", "canceled" -> CANCELLED
            "hiatus", "onhold" -> HIATUS
            else -> UNKNOWN
        }
    }
}

/**
 * Provider-neutral anime model. UI code only consumes this type (or its Room-backed persistence).
 * `id` is the local Room identity and is 0 before the anime is persisted.
 */
@Immutable
data class Anime(
    val id: Long = 0L,
    val anilistId: Int? = null,
    val malId: Int? = null,
    val kitsuId: String? = null,
    val imdbId: String? = null,
    val title: String,
    val englishTitle: String? = null,
    val japaneseTitle: String? = null,
    val alternativeTitles: List<String> = emptyList(),
    val synopsis: String? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val format: AnimeFormat = AnimeFormat.UNKNOWN,
    val releaseYear: Int? = null,
    val season: AnimeSeason = AnimeSeason.UNKNOWN,
    val episodeCount: Int? = null,
    val airingStatus: AiringStatus = AiringStatus.UNKNOWN,
    val studios: List<String> = emptyList(),
    /** Normalized to a 0..10 scale, regardless of provider (AniList 100, MAL 10, Kitsu 100). */
    val averageRating: Double? = null,
    /** Portrait cover art, preferably at least 300px wide. */
    val coverImage: String? = null,
    /** Portrait poster fallback/alternative. */
    val posterImage: String? = null,
    /** Wide banner/cover art. Kitsu calls this field `coverImage`; it is mapped here. */
    val bannerImage: String? = null,
    val sourceProvider: Provider = Provider.ANILIST,
    val siteUrl: String? = null,
    val updatedAt: Long = 0L,
) {
    fun remoteId(provider: Provider): String? = when (provider) {
        Provider.ANILIST -> anilistId?.toString()
        Provider.MYANIMELIST -> malId?.toString()
        Provider.KITSU -> kitsuId
    }

    /** A display title suitable for matching and list rows. */
    val preferredTitle: String get() = title.ifBlank { englishTitle ?: japaneseTitle ?: "Untitled" }

    val allTitles: List<String>
        get() = listOfNotNull(title, englishTitle, japaneseTitle).plus(alternativeTitles)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }

    fun withLocalId(localId: Long): Anime = copy(id = localId)
}

@Immutable
data class AnimePage(
    val items: List<Anime>,
    val page: Int,
    val hasNextPage: Boolean,
    val total: Int? = null,
)

@Immutable
data class AnimeRelation(
    val relationType: String,
    val anime: Anime,
)

@Immutable
data class AnimeStaffMember(
    val id: Int?,
    val name: String,
    val role: String,
    val imageUrl: String? = null,
)

@Immutable
data class AnimeCharacterEntry(
    val id: Int?,
    val name: String,
    val role: String,
    val imageUrl: String? = null,
    val voiceActor: AnimeStaffMember? = null,
)

@Immutable
data class StaffWork(
    val role: String,
    val anime: Anime,
    val isNotable: Boolean = false,
)

@Immutable
data class StaffProfile(
    val id: Int,
    val name: String,
    val nativeName: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val primaryOccupations: List<String> = emptyList(),
    val notableWorks: List<StaffWork> = emptyList(),
)

@Immutable
data class AnimeTrailer(
    val id: String,
    val site: String,
    val thumbnailUrl: String?,
    val watchUrl: String,
)

@Immutable
data class AnimeExtras(
    val staff: List<AnimeStaffMember> = emptyList(),
    val characters: List<AnimeCharacterEntry> = emptyList(),
    val trailer: AnimeTrailer? = null,
)

@Immutable
data class AiringScheduleItem(
    val anime: Anime,
    val episode: Int,
    val airingAtEpochSec: Long,
)