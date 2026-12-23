package com.rustyneko.app.ui.screens.calendar

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.domain.model.AiringScheduleItem
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.domain.repository.AnimeRepository
import com.rustyneko.app.domain.usecase.ObserveLibraryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

enum class CalendarViewMode(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
}

@Immutable
data class CalendarEntryUi(
    val item: AiringScheduleItem,
    val localDate: LocalDate,
    val isWatching: Boolean,
)

@Immutable
data class CalendarUiState(
    val viewMode: CalendarViewMode = CalendarViewMode.DAILY,
    val selectedDate: LocalDate = LocalDate.now(),
    val days: List<LocalDate> = (0L..6L).map { LocalDate.now().plusDays(it) },
    val entries: List<CalendarEntryUi> = emptyList(),
    val visibleEntries: List<CalendarEntryUi> = emptyList(),
    val watchingOnly: Boolean = false,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val animeRepository: AnimeRepository,
    observeLibrary: ObserveLibraryUseCase,
) : ViewModel() {

    private val scheduleState = MutableStateFlow<List<AiringScheduleItem>>(emptyList())
    private val viewModeState = MutableStateFlow(CalendarViewMode.DAILY)
    private val selectedDateState = MutableStateFlow(LocalDate.now())
    private val watchingOnlyState = MutableStateFlow(false)
    private val loadingState = MutableStateFlow(true)
    private val errorState = MutableStateFlow<String?>(null)

    private val days: List<LocalDate> = (0L..6L).map { LocalDate.now().plusDays(it) }

    val uiState: StateFlow<CalendarUiState> = combine(
        combine(scheduleState, viewModeState, selectedDateState, watchingOnlyState) { schedule, mode, date, watchingOnly ->
            listOf(schedule, mode, date, watchingOnly)
        },
        observeLibrary(LibraryQuery(status = TrackingStatus.WATCHING)),
        combine(loadingState, errorState, ::Pair),
    ) { values, watchingItems, (isLoading, error) ->
        @Suppress("UNCHECKED_CAST")
        val schedule = values[0] as List<AiringScheduleItem>
        val mode = values[1] as CalendarViewMode
        val selectedDate = values[2] as LocalDate
        val watchingOnly = values[3] as Boolean

        val watchingAnimeIds = watchingItems.map { it.anime.id }.toSet()
        val watchingAnilistIds = watchingItems.mapNotNull { it.anime.anilistId }.toSet()
        val zone = ZoneId.systemDefault()

        val allEntries = schedule.map { item ->
            val localDate = Instant.ofEpochSecond(item.airingAtEpochSec).atZone(zone).toLocalDate()
            val isWatching = item.anime.id in watchingAnimeIds ||
                (item.anime.anilistId != null && item.anime.anilistId in watchingAnilistIds)
            CalendarEntryUi(item = item, localDate = localDate, isWatching = isWatching)
        }
        val filtered = allEntries
            .filter { !watchingOnly || it.isWatching }
            .filter { mode == CalendarViewMode.WEEKLY || it.localDate == selectedDate }

        CalendarUiState(
            viewMode = mode,
            selectedDate = selectedDate,
            days = days,
            entries = allEntries,
            visibleEntries = filtered,
            watchingOnly = watchingOnly,
            isLoading = isLoading,
            errorMessage = error,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CalendarUiState(days = days),
        )

    init {
        loadSchedule(forceRefresh = false)
    }

    fun selectViewMode(mode: CalendarViewMode) {
        viewModeState.value = mode
    }

    fun selectDate(date: LocalDate) {
        selectedDateState.value = date
    }

    fun toggleWatchingOnly() {
        watchingOnlyState.value = !watchingOnlyState.value
    }

    fun refresh() = loadSchedule(forceRefresh = true)

    private fun loadSchedule(forceRefresh: Boolean) {
        viewModelScope.launch {
            loadingState.value = true
            errorState.value = null
            val zone = ZoneId.systemDefault()
            val start = LocalDate.now().atStartOfDay(zone).toEpochSecond()
            val end = LocalDate.now().plusDays(7).atStartOfDay(zone).toEpochSecond()
            when (val res = animeRepository.getAiringSchedule(start, end, forceRefresh)) {
                is AppResult.Success -> {
                    scheduleState.value = res.data
                }
                is AppResult.Failure -> {
                    if (scheduleState.value.isEmpty()) {
                        errorState.value = res.error.userMessage()
                    }
                }
            }
            loadingState.value = false
        }
    }
}
