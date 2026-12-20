package com.rustyneko.app.ui.screens.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.domain.usecase.ObserveLibraryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

data class GenreStat(val genre: String, val count: Int)
data class MonthlyStat(val label: String, val count: Int)

data class StatisticsUiState(
    val totalAnime: Int = 0,
    val completedAnime: Int = 0,
    val watchingAnime: Int = 0,
    val planningAnime: Int = 0,
    val onHoldAnime: Int = 0,
    val droppedAnime: Int = 0,
    val episodesWatched: Int = 0,
    val estimatedWatchHours: Int = 0,
    val averageRating: Double? = null,
    val favouriteGenres: List<GenreStat> = emptyList(),
    val monthlyActivity: List<MonthlyStat> = emptyList(),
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

            StatisticsUiState(
                totalAnime = items.size,
                completedAnime = items.count { it.entry.status == TrackingStatus.COMPLETED },
                watchingAnime = items.count { it.entry.status == TrackingStatus.WATCHING },
                planningAnime = items.count { it.entry.status == TrackingStatus.PLANNING },
                onHoldAnime = items.count { it.entry.status == TrackingStatus.ON_HOLD },
                droppedAnime = items.count { it.entry.status == TrackingStatus.DROPPED },
                episodesWatched = episodes,
                estimatedWatchHours = (episodes * 24) / 60,
                averageRating = avg,
                favouriteGenres = genreCounts,
                monthlyActivity = monthly,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatisticsUiState(),
        )
}
