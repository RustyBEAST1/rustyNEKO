package com.rustyneko.app.domain.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate

enum class TrackingStatus(val label: String) {
    WATCHING("Watching"),
    COMPLETED("Completed"),
    PLANNING("Planning"),
    ON_HOLD("On hold"),
    DROPPED("Dropped"),
}

enum class LibrarySort(val label: String) {
    UPDATED_DESC("Recently updated"),
    TITLE_ASC("Title A-Z"),
    TITLE_DESC("Title Z-A"),
    RATING_DESC("Highest rated"),
    PROGRESS_DESC("Most progress"),
    START_DATE_DESC("Recently started"),
}

@Immutable
data class LibraryQuery(
    val status: TrackingStatus? = null,
    val sort: LibrarySort = LibrarySort.UPDATED_DESC,
    val search: String = "",
    val favouritesOnly: Boolean = false,
)

/**
 * Local tracking state for one anime. `dirtyProviders` lists connected providers that still need
 * this local value pushed; it is empty for an entry that came from a remote list and has not changed.
 */
@Immutable
data class LibraryEntry(
    val id: Long = 0L,
    val animeId: Long,
    val status: TrackingStatus,
    val currentEpisode: Int = 0,
    val totalEpisodes: Int? = null,
    /** Personal score on a 0.0..10.0 scale, or null when unrated. */
    val personalRating: Double? = null,
    val isFavourite: Boolean = false,
    val startDate: LocalDate? = null,
    val finishDate: LocalDate? = null,
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val dirtyProviders: Set<Provider> = emptySet(),
    /** Provider whose remote value last wrote this entry. Null means a direct local edit. */
    val lastModifiedProvider: Provider? = null,
) {
    val progressFraction: Float?
        get() = totalEpisodes?.takeIf { it > 0 }?.let { (currentEpisode.toFloat() / it).coerceIn(0f, 1f) }
}

@Immutable
data class LibraryItem(
    val entry: LibraryEntry,
    val anime: Anime,
    val primaryArtwork: String? = null,
    val bannerArtwork: String? = null,
)

data class EpisodeProgress(
    val id: Long = 0L,
    val animeId: Long,
    val episodeNumber: Int,
    val watchedAt: Long,
)

/** Queued local deletion so a later sync can remove the remote entry without silently losing the action. */
data class LibraryTombstone(
    val animeId: Long,
    val dirtyProviders: Set<Provider>,
    val deletedAt: Long,
)