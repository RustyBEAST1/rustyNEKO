package com.rustyneko.app.ui.screens.search

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeFormat
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.usecase.SearchAnimeUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SearchSort(val label: String) {
    RELEVANCE("Relevance"),
    RATING_DESC("Highest Rated"),
    YEAR_DESC("Newest"),
    TITLE_ASC("Title A-Z"),
}

@Immutable
data class SearchUiState(
    val query: String = "",
    val provider: Provider = Provider.ANILIST,
    val selectedGenre: String? = null,
    val selectedFormat: AnimeFormat? = null,
    val sort: SearchSort = SearchSort.RELEVANCE,
    val results: List<Anime> = emptyList(),
    val visibleResults: List<Anime> = emptyList(),
    val page: Int = 1,
    val hasNextPage: Boolean = false,
    val history: List<String> = emptyList(),
    val suggestions: List<String> = listOf("Frieren", "Attack on Titan", "Jujutsu Kaisen", "Cowboy Bebop", "Steins;Gate", "Chainsaw Man"),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasSearched: Boolean = false,
    val errorMessage: String? = null,
) {
    fun withRecomputedVisible(): SearchUiState {
        val genreFiltered = if (selectedGenre == null) {
            results
        } else {
            results.filter { anime -> anime.genres.any { it.equals(selectedGenre, ignoreCase = true) } }
        }
        val formatFiltered = if (selectedFormat == null) {
            genreFiltered
        } else {
            genreFiltered.filter { it.format == selectedFormat }
        }
        val sorted = when (sort) {
            SearchSort.RELEVANCE -> formatFiltered
            SearchSort.RATING_DESC -> formatFiltered.sortedByDescending { it.averageRating ?: 0.0 }
            SearchSort.YEAR_DESC -> formatFiltered.sortedByDescending { it.releaseYear ?: 0 }
            SearchSort.TITLE_ASC -> formatFiltered.sortedBy { it.preferredTitle.lowercase() }
        }
        return copy(visibleResults = sorted)
    }
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchAnime: SearchAnimeUseCase,
    private val preferencesRepository: PreferencesRepositoryImpl,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var debounceJob: Job? = null
    private var searchJob: Job? = null
    private var activeRequestKey: String? = null

    init {
        preferencesRepository.observeSearchHistory()
            .onEach { history ->
                _uiState.value = _uiState.value.copy(history = history)
            }
            .launchIn(viewModelScope)

        viewModelScope.launch {
            val defaultProvider = preferencesRepository.get().defaultCatalogProvider
            _uiState.value = _uiState.value.copy(provider = defaultProvider)
        }
    }

    fun onQueryChange(newQuery: String) {
        _uiState.value = _uiState.value.copy(query = newQuery)
        debounceJob?.cancel()
        if (newQuery.trim().length < 2) {
            searchJob?.cancel()
            activeRequestKey = null
            if (newQuery.isBlank()) {
                _uiState.value = _uiState.value.copy(
                    results = emptyList(),
                    visibleResults = emptyList(),
                    page = 1,
                    hasNextPage = false,
                    hasSearched = false,
                    isLoading = false,
                    isLoadingMore = false,
                    errorMessage = null,
                )
            }
            return
        }
        debounceJob = viewModelScope.launch {
            delay(350L)
            launchSearch(newQuery.trim(), page = 1, saveHistory = false)
        }
    }

    fun submitSearch() {
        val q = _uiState.value.query.trim()
        if (q.isEmpty()) return
        debounceJob?.cancel()
        launchSearch(q, page = 1, saveHistory = true)
    }

    fun loadNextPage() {
        val s = _uiState.value
        val q = s.query.trim()
        if (q.length < 2 || s.isLoading || s.isLoadingMore || !s.hasNextPage) return
        launchSearch(q, page = s.page + 1, saveHistory = false)
    }

    fun selectHistory(term: String) {
        _uiState.value = _uiState.value.copy(query = term, selectedGenre = null)
        debounceJob?.cancel()
        launchSearch(term, page = 1, saveHistory = true)
    }

    fun clearHistory() {
        viewModelScope.launch {
            preferencesRepository.clearSearchHistory()
        }
    }

    fun selectProvider(provider: Provider) {
        if (provider == _uiState.value.provider) return
        debounceJob?.cancel()
        searchJob?.cancel()
        activeRequestKey = null
        _uiState.value = _uiState.value.copy(
            provider = provider,
            selectedGenre = null,
            results = emptyList(),
            visibleResults = emptyList(),
            page = 1,
            hasNextPage = false,
            errorMessage = null,
        )
        val q = _uiState.value.query.trim()
        if (q.length >= 2) {
            launchSearch(q, page = 1, saveHistory = false)
        }
    }

    fun selectGenre(genre: String?) {
        val next = if (_uiState.value.selectedGenre == genre) null else genre
        _uiState.value = _uiState.value.copy(selectedGenre = next).withRecomputedVisible()
    }

    fun selectFormat(format: AnimeFormat?) {
        val next = if (_uiState.value.selectedFormat == format) null else format
        _uiState.value = _uiState.value.copy(selectedFormat = next).withRecomputedVisible()
    }

    fun selectSort(sort: SearchSort) {
        if (sort == _uiState.value.sort) return
        _uiState.value = _uiState.value.copy(sort = sort).withRecomputedVisible()
    }

    fun clearFilters() {
        _uiState.value = _uiState.value.copy(
            selectedGenre = null,
            selectedFormat = null,
            sort = SearchSort.RELEVANCE,
        ).withRecomputedVisible()
    }

    private fun launchSearch(query: String, page: Int, saveHistory: Boolean) {
        val provider = _uiState.value.provider
        val key = "$provider:$query:$page"
        if (page > 1 && key == activeRequestKey) return
        if (page == 1) {
            searchJob?.cancel()
        }
        activeRequestKey = key

        searchJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = page == 1,
                isLoadingMore = page > 1,
                errorMessage = if (page == 1) null else _uiState.value.errorMessage,
            )
            if (saveHistory) {
                preferencesRepository.addSearchQuery(query)
            }
            when (val result = searchAnime(query, provider, page)) {
                is AppResult.Success -> {
                    val combined = if (page == 1) {
                        result.data.items
                    } else {
                        (_uiState.value.results + result.data.items).distinctBy { "${it.id}:${it.title}" }
                    }
                    _uiState.value = _uiState.value.copy(
                        results = combined,
                        page = page,
                        hasNextPage = result.data.hasNextPage,
                        isLoading = false,
                        isLoadingMore = false,
                        hasSearched = true,
                        errorMessage = null,
                    ).withRecomputedVisible()
                }

                is AppResult.Failure -> {
                    Log.w(TAG, "Search failed for provider=$provider query='$query': ${result.error.userMessage()}")
                    val friendly = when (result.error) {
                        is AppError.Configuration ->
                            "${provider.displayName} search is currently unavailable on this build. Try AniList or Kitsu."
                        is AppError.Unauthorized ->
                            "${provider.displayName} session expired. Please reconnect in Settings."
                        else -> result.error.userMessage()
                    }
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        hasSearched = true,
                        errorMessage = if (page == 1) friendly else _uiState.value.errorMessage,
                    )
                }
            }
            if (activeRequestKey == key) {
                activeRequestKey = null
            }
        }
    }

    companion object {
        private const val TAG = "SearchViewModel"
    }
}
