package com.rustyneko.app.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.domain.repository.LibraryCounts
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.LibrarySort
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.domain.repository.counts
import com.rustyneko.app.domain.usecase.ObserveLibraryUseCase
import com.rustyneko.app.domain.usecase.UpdateEpisodeProgressUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryUiState(
    val query: LibraryQuery = LibraryQuery(),
    val isGridView: Boolean = true,
    val items: List<LibraryItem> = emptyList(),
    val counts: LibraryCounts? = null,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val observeLibrary: ObserveLibraryUseCase,
    private val updateEpisodeProgress: UpdateEpisodeProgressUseCase,
) : ViewModel() {

    private val queryFlow = MutableStateFlow(LibraryQuery())
    private val gridViewFlow = MutableStateFlow(true)

    private val allItemsFlow = observeLibrary(LibraryQuery())
    private val filteredItemsFlow = queryFlow.flatMapLatest { q -> observeLibrary(q) }

    val uiState: StateFlow<LibraryUiState> = combine(
        queryFlow,
        gridViewFlow,
        filteredItemsFlow,
        allItemsFlow,
    ) { query, isGrid, filtered, all ->
        LibraryUiState(
            query = query,
            isGridView = isGrid,
            items = filtered,
            counts = all.counts(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(),
    )

    fun selectStatus(status: TrackingStatus?) {
        queryFlow.value = queryFlow.value.copy(status = status)
    }

    fun updateSearch(search: String) {
        queryFlow.value = queryFlow.value.copy(search = search)
    }

    fun toggleFavouritesOnly() {
        queryFlow.value = queryFlow.value.copy(favouritesOnly = !queryFlow.value.favouritesOnly)
    }

    fun selectSort(sort: LibrarySort) {
        queryFlow.value = queryFlow.value.copy(sort = sort)
    }

    fun toggleViewMode() {
        gridViewFlow.value = !gridViewFlow.value
    }

    fun incrementEpisode(animeId: Long) {
        viewModelScope.launch {
            updateEpisodeProgress.increment(animeId)
        }
    }
}
