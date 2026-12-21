package com.rustyneko.app.ui.screens.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.repository.AnimeRepository
import com.rustyneko.app.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class DiscoverCategory(val label: String) {
    TRENDING("Trending"),
    POPULAR("Popular"),
    SEASONAL("Seasonal"),
}

enum class DiscoverSort(val label: String) {
    DEFAULT("Feed Order"),
    RATING_DESC("Highest Rated"),
    TITLE_ASC("Title A-Z"),
    YEAR_DESC("Newest"),
}

data class DiscoverUiState(
    val provider: Provider = Provider.ANILIST,
    val category: DiscoverCategory = DiscoverCategory.TRENDING,
    val selectedGenre: String? = null,
    val sort: DiscoverSort = DiscoverSort.DEFAULT,
    val genres: List<String> = emptyList(),
    val items: List<Anime> = emptyList(),
    val page: Int = 1,
    val hasNextPage: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
) {
    val visibleItems: List<Anime>
        get() {
            val filtered = if (selectedGenre == null) {
                items
            } else {
                items.filter { anime -> anime.genres.any { it.equals(selectedGenre, ignoreCase = true) } }
            }
            return when (sort) {
                DiscoverSort.DEFAULT -> filtered
                DiscoverSort.RATING_DESC -> filtered.sortedByDescending { it.averageRating ?: 0.0 }
                DiscoverSort.TITLE_ASC -> filtered.sortedBy { it.preferredTitle.lowercase() }
                DiscoverSort.YEAR_DESC -> filtered.sortedByDescending { it.releaseYear ?: 0 }
            }
        }
}

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val animeRepository: AnimeRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var activeRequestKey: String? = null

    init {
        viewModelScope.launch {
            val provider = preferencesRepository.get().defaultCatalogProvider
            _uiState.value = _uiState.value.copy(provider = provider)
            loadGenres(provider)
            loadPage(reset = true)
        }
    }

    fun selectProvider(provider: Provider) {
        if (provider == _uiState.value.provider) return
        _uiState.value = _uiState.value.copy(provider = provider, selectedGenre = null)
        loadGenres(provider)
        loadPage(reset = true)
    }

    fun selectCategory(category: DiscoverCategory) {
        if (category == _uiState.value.category) return
        _uiState.value = _uiState.value.copy(category = category)
        loadPage(reset = true)
    }

    fun selectGenre(genre: String?) {
        val next = if (_uiState.value.selectedGenre == genre) null else genre
        _uiState.value = _uiState.value.copy(selectedGenre = next)
    }

    fun selectSort(sort: DiscoverSort) {
        _uiState.value = _uiState.value.copy(sort = sort)
    }

    fun loadNextPage() {
        val current = _uiState.value
        if (current.isLoading || current.isLoadingMore || !current.hasNextPage) return
        loadPage(reset = false)
    }

    fun retry() = loadPage(reset = true)

    private fun loadGenres(provider: Provider) {
        viewModelScope.launch {
            val res = animeRepository.genres(provider)
            if (res is AppResult.Success) {
                _uiState.value = _uiState.value.copy(genres = res.data)
            }
        }
    }

    private fun loadPage(reset: Boolean) {
        val current = _uiState.value
        val targetPage = if (reset) 1 else current.page + 1
        val requestKey = "${current.provider}:${current.category}:$targetPage"
        if (!reset && requestKey == activeRequestKey) return
        if (reset) {
            loadJob?.cancel()
        }
        activeRequestKey = requestKey

        loadJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = reset,
                isLoadingMore = !reset,
                errorMessage = if (reset) null else _uiState.value.errorMessage,
            )

            val now = LocalDate.now()
            val result = when (current.category) {
                DiscoverCategory.TRENDING -> animeRepository.trending(current.provider, page = targetPage)
                DiscoverCategory.POPULAR -> animeRepository.popular(current.provider, page = targetPage)
                DiscoverCategory.SEASONAL -> animeRepository.seasonal(
                    provider = current.provider,
                    year = now.year,
                    season = AnimeSeason.fromMonth(now.monthValue),
                    page = targetPage,
                )
            }

            when (result) {
                is AppResult.Success -> {
                    val combined = if (reset) {
                        result.data.items
                    } else {
                        (current.items + result.data.items).distinctBy { it.id }
                    }
                    _uiState.value = _uiState.value.copy(
                        items = combined,
                        page = targetPage,
                        hasNextPage = result.data.hasNextPage,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }

                is AppResult.Failure -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = result.error.userMessage(),
                    )
                }
            }
            if (activeRequestKey == requestKey) {
                activeRequestKey = null
            }
        }
    }
}
