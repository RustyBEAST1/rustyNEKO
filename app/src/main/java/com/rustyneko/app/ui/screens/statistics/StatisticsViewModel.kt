package com.rustyneko.app.ui.screens.statistics

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.domain.usecase.ObserveLibraryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

data class GenreStat(val genre: String, val count: Int)
data class MonthlyStat(val label: String, val count: Int)

@Immutable
data class RatedAnimeStat(val anime: Anime, val rating: Double)

@Immutable
data class StatisticsUiState(
    val isLoading: Boolean = true,
    val totalAnime: Int = 0,
    val completedAnime: Int = 0,
    val watchingAnime: Int = 0,
    val planningAnime: Int = 0,
    val onHoldAnime: Int = 0,
    val droppedAnime: Int = 0,
    val episodesWatched: Int = 0,
    val estimatedWatchHours: Int = 0,
    val estimatedWatchDays: Double = 0.0,
    val averageRating: Double? = null,
    val favouriteGenres: List<GenreStat> = emptyList(),
    val favouriteStudios: List<GenreStat> = emptyList(),
    val highestRatedAnime: List<RatedAnimeStat> = emptyList(),
    val monthlyActivity: List<MonthlyStat> = emptyList(),
    val yearlyActivity: List<MonthlyStat> = emptyList(),
)

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    observeLibrary: ObserveLibraryUseCase,
) : ViewModel() {

    val uiState: StateFlow<StatisticsUiState> = observeLibrary(LibraryQuery())
        .map { items ->
            val episodes = items.sumOf { it.entry.currentEpisode }
            val rated = items.mapNotNull { it.entry.personalRating }.filter { it > 0.0 }
            val avg = if (rated.isNotEmpty()) rated.average() else null

            val genreCounts = items.flatMap { it.anime.genres }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(6)
                .map { GenreStat(it.key, it.value) }

            val studioCounts = items.flatMap { it.anime.studios }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(6)
                .map { GenreStat(it.key, it.value) }

            val topRated = items
                .mapNotNull { item ->
                    val score = item.entry.personalRating?.takeIf { it > 0.0 } ?: return@mapNotNull null
                    RatedAnimeStat(anime = item.anime, rating = score)
                }
                .sortedByDescending { it.rating }
                .take(10)

            val zone = ZoneId.systemDefault()
            val monthly = items
                .groupBy { item ->
                    val instant = java.time.Instant.ofEpochMilli(item.entry.updatedAt)
                    YearMonth.from(instant.atZone(zone))
                }
                .entries
                .sortedByDescending { it.key }
                .take(6)
                .reversed()
                .map { MonthlyStat("${it.key.month.name.take(3)} ${it.key.year % 100}", it.value.size) }

            val yearly = items
                .groupBy { item ->
                    java.time.Instant.ofEpochMilli(item.entry.updatedAt).atZone(zone).year
                }
                .entries
                .sortedBy { it.key }
                .takeLast(5)
                .map { MonthlyStat(it.key.toString(), it.value.size) }

            val hours = (episodes * 24) / 60

            StatisticsUiState(
                isLoading = false,
                totalAnime = items.size,
                completedAnime = items.count { it.entry.status == TrackingStatus.COMPLETED },
                watchingAnime = items.count { it.entry.status == TrackingStatus.WATCHING },
                planningAnime = items.count { it.entry.status == TrackingStatus.PLANNING },
                onHoldAnime = items.count { it.entry.status == TrackingStatus.ON_HOLD },
                droppedAnime = items.count { it.entry.status == TrackingStatus.DROPPED },
                episodesWatched = episodes,
                estimatedWatchHours = hours,
                estimatedWatchDays = hours / 24.0,
                averageRating = avg,
                favouriteGenres = genreCounts,
                favouriteStudios = studioCounts,
                highestRatedAnime = topRated,
                monthlyActivity = monthly,
                yearlyActivity = yearly,
            )
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatisticsUiState(),
        )
}
