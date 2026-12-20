package com.rustyneko.app.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.domain.model.Anime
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

data class SearchUiState(
    val query: String = "",
    val provider: Provider = Provider.ANILIST,
    val selectedGenre: String? = null,
    val results: List<Anime> = emptyList(),
    val history: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val errorMessage: String? = null,
) {
    val visibleResults: List<Anime>
        get() = if (selectedGenre == null) {
            results
        } else {
            results.filter { anime -> anime.genres.any { it.equals(selectedGenre, ignoreCase = true) } }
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
            if (newQuery.isBlank()) {
                _uiState.value = _uiState.value.copy(
                    results = emptyList(),
                    hasSearched = false,
                    isLoading = false,
                    errorMessage = null,
                )
            }
            return
        }
        debounceJob = viewModelScope.launch {
            delay(350L)
            executeSearch(newQuery.trim(), saveHistory = false)
        }
    }

    fun submitSearch() {
        val q = _uiState.value.query.trim()
        if (q.isEmpty()) return
        debounceJob?.cancel()
        viewModelScope.launch {
            executeSearch(q, saveHistory = true)
        }
    }

    fun selectHistory(term: String) {
        _uiState.value = _uiState.value.copy(query = term)
        debounceJob?.cancel()
        viewModelScope.launch {
            executeSearch(term, saveHistory = true)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            preferencesRepository.clearSearchHistory()
        }
    }

    fun selectProvider(provider: Provider) {
        if (provider == _uiState.value.provider) return
        _uiState.value = _uiState.value.copy(provider = provider)
        val q = _uiState.value.query.trim()
        if (q.length >= 2) {
            viewModelScope.launch { executeSearch(q, saveHistory = false) }
        }
    }

    fun selectGenre(genre: String?) {
        val next = if (_uiState.value.selectedGenre == genre) null else genre
        _uiState.value = _uiState.value.copy(selectedGenre = next)
    }

    private suspend fun executeSearch(query: String, saveHistory: Boolean) {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        if (saveHistory) {
            preferencesRepository.addSearchQuery(query)
        }
        when (val result = searchAnime(query, _uiState.value.provider)) {
            is AppResult.Success -> {
                _uiState.value = _uiState.value.copy(
                    results = result.data.items,
                    isLoading = false,
                    hasSearched = true,
                    errorMessage = null,
                )
            }

            is AppResult.Failure -> {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    hasSearched = true,
                    errorMessage = result.error.userMessage(),
                )
            }
        }
    }
}
