package com.rustyneko.app.domain.repository

import com.rustyneko.app.core.AppResult
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.EpisodeProgress
import com.rustyneko.app.domain.model.LibraryEntry
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.LibrarySort
import com.rustyneko.app.domain.model.LibraryTombstone
import com.rustyneko.app.domain.model.TrackingStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface LibraryRepository {
    fun observeLibrary(query: LibraryQuery): Flow<List<LibraryItem>>
    fun observeEntry(animeId: Long): Flow<LibraryEntry?>
    suspend fun getEntry(animeId: Long): LibraryEntry?
    suspend fun getAllEntries(): List<LibraryEntry>
    suspend fun getTombstones(): List<LibraryTombstone>
    fun observeEpisodeProgress(animeId: Long): Flow<List<EpisodeProgress>>

    /** Adds an anime to the library. If it already exists, its existing tracking data is returned unchanged. */
    suspend fun addAnime(
        anime: Anime,
        status: TrackingStatus = TrackingStatus.PLANNING,
        currentEpisode: Int = 0,
        rating: Double? = null,
        startDate: LocalDate? = null,
        finishDate: LocalDate? = null,
        notes: String = "",
        isFavourite: Boolean = false,
    ): AppResult<LibraryEntry>

    /** Removes the local entry and queues remote deletion for every connected provider. */
    suspend fun removeAnime(animeId: Long): AppResult<Unit>
    suspend fun updateStatus(animeId: Long, status: TrackingStatus): AppResult<LibraryEntry>
    suspend fun setProgress(animeId: Long, episode: Int, autoComplete: Boolean = true): AppResult<LibraryEntry>
    suspend fun incrementEpisode(animeId: Long): AppResult<LibraryEntry>
    suspend fun decrementEpisode(animeId: Long): AppResult<LibraryEntry>
    suspend fun updateRating(animeId: Long, rating: Double?): AppResult<LibraryEntry>
    suspend fun setFavourite(animeId: Long, isFavourite: Boolean): AppResult<LibraryEntry>
    suspend fun toggleFavourite(animeId: Long): AppResult<LibraryEntry>
    suspend fun updateDates(animeId: Long, startDate: LocalDate?, finishDate: LocalDate?): AppResult<LibraryEntry>
    suspend fun updateNotes(animeId: Long, notes: String): AppResult<LibraryEntry>
}

interface LibraryCounts {
    val total: Int
    val watching: Int
    val completed: Int
    val planning: Int
    val onHold: Int
    val dropped: Int
    val favourites: Int
}

fun List<LibraryItem>.counts(): LibraryCounts = object : LibraryCounts {
    override val total = size
    override val watching = count { it.entry.status == TrackingStatus.WATCHING }
    override val completed = count { it.entry.status == TrackingStatus.COMPLETED }
    override val planning = count { it.entry.status == TrackingStatus.PLANNING }
    override val onHold = count { it.entry.status == TrackingStatus.ON_HOLD }
    override val dropped = count { it.entry.status == TrackingStatus.DROPPED }
    override val favourites = count { it.entry.isFavourite }
}

/** Applies status, favourites, search, and sort rules in one testable place. */
fun List<LibraryItem>.applyQuery(query: LibraryQuery): List<LibraryItem> {
    val needle = query.search.trim().lowercase()
    val filtered = filter { item ->
        (query.status == null || item.entry.status == query.status) &&
            (!query.favouritesOnly || item.entry.isFavourite) &&
            (needle.isEmpty() || item.anime.allTitles.any { it.lowercase().contains(needle) } ||
                item.anime.studios.any { it.lowercase().contains(needle) } ||
                item.anime.genres.any { it.lowercase().contains(needle) })
    }
    return when (query.sort) {
        LibrarySort.UPDATED_DESC -> filtered.sortedByDescending { it.entry.updatedAt }
        LibrarySort.TITLE_ASC -> filtered.sortedBy { it.anime.preferredTitle.lowercase() }
        LibrarySort.TITLE_DESC -> filtered.sortedByDescending { it.anime.preferredTitle.lowercase() }
        LibrarySort.RATING_DESC -> filtered.sortedWith(
            compareByDescending<LibraryItem> { it.entry.personalRating ?: -1.0 }
                .thenByDescending { it.entry.updatedAt },
        )
        LibrarySort.PROGRESS_DESC -> filtered.sortedByDescending { it.entry.currentEpisode }
        LibrarySort.START_DATE_DESC -> filtered.sortedByDescending { it.entry.startDate?.toEpochDay() ?: Long.MIN_VALUE }
    }
}