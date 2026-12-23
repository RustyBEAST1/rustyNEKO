package com.rustyneko.app.ui.screens.library

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.LibrarySort
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.domain.repository.LibraryCounts
import com.rustyneko.app.domain.repository.LibraryRepository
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

@Immutable
data class LibraryUiState(
    val query: LibraryQuery = LibraryQuery(),
    val isGridView: Boolean = true,
    val items: List<LibraryItem> = emptyList(),
    val counts: LibraryCounts? = null,
    val isSelectionMode: Boolean = false,
    val selectedAnimeIds: Set<Long> = emptySet(),
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val observeLibrary: ObserveLibraryUseCase,
    private val updateEpisodeProgress: UpdateEpisodeProgressUseCase,
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    private val queryFlow = MutableStateFlow(LibraryQuery())
    private val gridViewFlow = MutableStateFlow(true)
    private val selectionModeFlow = MutableStateFlow(false)
    private val selectedIdsFlow = MutableStateFlow<Set<Long>>(emptySet())

    private val allItemsFlow = observeLibrary(LibraryQuery())
    private val filteredItemsFlow = queryFlow.flatMapLatest { q -> observeLibrary(q) }

    val uiState: StateFlow<LibraryUiState> = combine(
        queryFlow,
        gridViewFlow,
        filteredItemsFlow,
        allItemsFlow,
        combine(selectionModeFlow, selectedIdsFlow) { mode, ids -> mode to ids },
    ) { query, isGrid, filtered, all, (selectionMode, selectedIds) ->
        LibraryUiState(
            query = query,
            isGridView = isGrid,
            items = filtered,
            counts = all.counts(),
            isSelectionMode = selectionMode,
            selectedAnimeIds = selectedIds,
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

    fun toggleSelectionMode() {
        val next = !selectionModeFlow.value
        selectionModeFlow.value = next
        if (!next) selectedIdsFlow.value = emptySet()
    }

    fun toggleSelected(animeId: Long) {
        val current = selectedIdsFlow.value
        selectedIdsFlow.value = if (animeId in current) current - animeId else current + animeId
    }

    fun bulkUpdateStatus(status: TrackingStatus) {
        val ids = selectedIdsFlow.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { id -> libraryRepository.updateStatus(id, status) }
            selectionModeFlow.value = false
            selectedIdsFlow.value = emptySet()
        }
    }

    fun bulkRemove() {
        val ids = selectedIdsFlow.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { id -> libraryRepository.removeAnime(id) }
            selectionModeFlow.value = false
            selectedIdsFlow.value = emptySet()
        }
    }

    fun clearFilters() {
        queryFlow.value = queryFlow.value.copy(
            status = null,
            search = "",
            favouritesOnly = false,
        )
    }

    fun incrementEpisode(animeId: Long) {
        viewModelScope.launch {
            updateEpisodeProgress.increment(animeId)
        }
    }
}
