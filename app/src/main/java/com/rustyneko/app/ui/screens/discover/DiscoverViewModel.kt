package com.rustyneko.app.ui.screens.discover

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.domain.model.AiringStatus
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.domain.recommendation.RecommendationEngine
import com.rustyneko.app.domain.recommendation.RecommendationItem
import com.rustyneko.app.domain.repository.AnimeRepository
import com.rustyneko.app.domain.usecase.AddToLibraryUseCase
import com.rustyneko.app.domain.usecase.ObserveLibraryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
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

@Immutable
data class DiscoverUiState(
    val provider: Provider = Provider.ANILIST,
    val query: String = "",
    val recentSearches: List<String> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val searchResults: List<Anime> = emptyList(),
    val searchPage: Int = 1,
    val searchHasNextPage: Boolean = false,
    val isSearching: Boolean = false,
    val isSearchingMore: Boolean = false,
    val searchError: String? = null,
    val selectedGenre: String? = null,
    val sort: DiscoverSort = DiscoverSort.DEFAULT,
    val genres: List<String> = emptyList(),
    val featured: Anime? = null,
    val personalized: List<RecommendationItem> = emptyList(),
    val trending: List<Anime> = emptyList(),
    val currentlyAiring: List<Anime> = emptyList(),
    val popular: List<Anime> = emptyList(),
    val topRated: List<Anime> = emptyList(),
    val seasonal: List<Anime> = emptyList(),
    val upcoming: List<Anime> = emptyList(),
    val allPool: List<Anime> = emptyList(),
    val genreItems: List<Anime> = emptyList(),
    val rouletteAnime: Anime? = null,
    val trackedIds: Set<Long> = emptySet(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
) {
    val isSearchMode: Boolean get() = query.isNotBlank()
    val isGenreMode: Boolean get() = !isSearchMode && selectedGenre != null
}

@OptIn(FlowPreview::class)
@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val animeRepository: AnimeRepository,
    private val preferencesRepository: PreferencesRepositoryImpl,
    private val observeLibrary: ObserveLibraryUseCase,
    private val addToLibrary: AddToLibraryUseCase,
    private val recommendationEngine: RecommendationEngine,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private val queryFlow = MutableStateFlow("")
    private var exploreJob: Job? = null
    private var searchJob: Job? = null
    private var librarySnapshot: List<com.rustyneko.app.domain.model.LibraryItem> = emptyList()

    init {
        viewModelScope.launch {
            preferencesRepository.loadExtras()
            val provider = preferencesRepository.get().defaultCatalogProvider
            _uiState.update { it.copy(provider = provider) }
            loadExploreHub(provider)
        }

        viewModelScope.launch {
            preferencesRepository.observeSearchHistory().collectLatest { history ->
                _uiState.update { it.copy(recentSearches = history) }
            }
        }

        viewModelScope.launch {
            observeLibrary(LibraryQuery()).collectLatest { items ->
                librarySnapshot = items
                val tracked = items.map { it.anime.id }.toSet()
                val recs = if (items.isNotEmpty() && _uiState.value.allPool.isNotEmpty()) {
                    recommendationEngine.recommend(
                        library = items,
                        candidates = _uiState.value.allPool,
                        dismissedIds = preferencesRepository.observeDismissedRecommendations().value,
                        limit = 12,
                    )
                } else {
                    emptyList()
                }
                _uiState.update { it.copy(trackedIds = tracked, personalized = recs) }
            }
        }

        viewModelScope.launch {
            queryFlow
                .map { it.trim() }
                .debounce(300L)
                .distinctUntilChanged()
                .collectLatest { trimmed ->
                    if (trimmed.isEmpty()) {
                        searchJob?.cancel()
                        _uiState.update {
                            it.copy(
                                searchResults = emptyList(),
                                isSearching = false,
                                isSearchingMore = false,
                                searchError = null,
                                suggestions = emptyList(),
                            )
                        }
                    } else {
                        performSearch(trimmed, reset = true)
                    }
                }
        }
    }

    fun selectProvider(provider: Provider) {
        if (provider == _uiState.value.provider) return
        _uiState.update { it.copy(provider = provider, selectedGenre = null) }
        if (_uiState.value.query.isNotBlank()) {
            performSearch(_uiState.value.query.trim(), reset = true)
        }
        loadExploreHub(provider)
    }

    fun onQueryChange(newQuery: String) {
        val trimmed = newQuery.trim()
        val suggestions = if (trimmed.length >= 2) {
            _uiState.value.allPool
                .asSequence()
                .map { it.preferredTitle }
                .filter { it.contains(trimmed, ignoreCase = true) }
                .distinct()
                .take(5)
                .toList()
        } else {
            emptyList()
        }
        _uiState.update { it.copy(query = newQuery, suggestions = suggestions) }
        queryFlow.value = newQuery
    }

    fun submitQuery(query: String = _uiState.value.query) {
        val trimmed = query.trim()
        _uiState.update { it.copy(query = trimmed, suggestions = emptyList()) }
        queryFlow.value = trimmed
        if (trimmed.isNotEmpty()) {
            performSearch(trimmed, reset = true)
        }
    }

    fun clearSearch() {
        onQueryChange("")
    }

    fun loadMoreSearch() {
        val current = _uiState.value
        val trimmed = current.query.trim()
        if (trimmed.isEmpty() || current.isSearching || current.isSearchingMore || !current.searchHasNextPage) return
        performSearch(trimmed, reset = false)
    }

    fun selectGenre(genre: String?) {
        val next = if (_uiState.value.selectedGenre == genre) null else genre
        _uiState.update { state ->
            state.copy(selectedGenre = next).withRecomputedGenreItems()
        }
    }

    fun selectSort(sort: DiscoverSort) {
        if (sort == _uiState.value.sort) return
        _uiState.update { it.copy(sort = sort).withRecomputedGenreItems() }
    }

    fun spinRoulette() {
        val current = _uiState.value
        val candidates = current.allPool.filter { anime ->
            anime.id !in current.trackedIds &&
                anime.id != current.rouletteAnime?.id &&
                (current.selectedGenre == null || anime.genres.any { it.equals(current.selectedGenre, ignoreCase = true) })
        }.ifEmpty {
            current.allPool.filter { it.id != current.rouletteAnime?.id }.ifEmpty { current.allPool }
        }
        val picked = candidates.randomOrNull()
        _uiState.update { it.copy(rouletteAnime = picked) }
    }

    fun dismissRoulette() {
        _uiState.update { it.copy(rouletteAnime = null) }
    }

    fun quickTrack(anime: Anime, status: TrackingStatus = TrackingStatus.PLANNING) {
        viewModelScope.launch {
            when (val res = addToLibrary(anime, status)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            trackedIds = it.trackedIds + anime.id,
                            statusMessage = "Added \"${anime.preferredTitle}\" to ${status.label}",
                        )
                    }
                }
                is AppResult.Failure -> {
                    _uiState.update { it.copy(statusMessage = res.error.userMessage()) }
                }
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun retry() {
        val current = _uiState.value
        if (current.isSearchMode) {
            performSearch(current.query.trim(), reset = true)
        } else {
            loadExploreHub(current.provider)
        }
    }

    private fun performSearch(trimmed: String, reset: Boolean) {
        val current = _uiState.value
        val targetPage = if (reset) 1 else current.searchPage + 1
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearching = reset,
                    isSearchingMore = !reset,
                    searchError = if (reset) null else it.searchError,
                )
            }
            if (reset) {
                preferencesRepository.addSearchQuery(trimmed)
            }
            when (val res = animeRepository.search(trimmed, current.provider, page = targetPage)) {
                is AppResult.Success -> {
                    val combined = if (reset) {
                        res.data.items
                    } else {
                        (_uiState.value.searchResults + res.data.items).distinctBy { it.id }
                    }
                    _uiState.update {
                        it.copy(
                            searchResults = combined,
                            searchPage = targetPage,
                            searchHasNextPage = res.data.hasNextPage,
                            isSearching = false,
                            isSearchingMore = false,
                            searchError = null,
                        )
                    }
                }
                is AppResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            isSearchingMore = false,
                            searchError = res.error.userMessage(),
                        )
                    }
                }
            }
        }
    }

    private fun loadExploreHub(provider: Provider) {
        exploreJob?.cancel()
        exploreJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val now = LocalDate.now()
            val currentSeason = AnimeSeason.fromMonth(now.monthValue)
            val (nextSeason, nextYear) = nextSeasonAndYear(currentSeason, now.year)

            val results = coroutineScope {
                val trendingDef = async { animeRepository.trending(provider, page = 1, perPage = 24) }
                val popularDef = async { animeRepository.popular(provider, page = 1, perPage = 24) }
                val seasonalDef = async { animeRepository.seasonal(provider, now.year, currentSeason, page = 1, perPage = 24) }
                val upcomingDef = async { animeRepository.seasonal(provider, nextYear, nextSeason, page = 1, perPage = 20) }
                val genresDef = async { animeRepository.genres(provider) }

                ExploreBundle(
                    trending = trendingDef.await(),
                    popular = popularDef.await(),
                    seasonal = seasonalDef.await(),
                    upcoming = upcomingDef.await(),
                    genres = genresDef.await(),
                )
            }

            val trendingList = (results.trending as? AppResult.Success)?.data?.items.orEmpty()
            val popularList = (results.popular as? AppResult.Success)?.data?.items.orEmpty()
            val seasonalList = (results.seasonal as? AppResult.Success)?.data?.items.orEmpty()
            val upcomingList = (results.upcoming as? AppResult.Success)?.data?.items.orEmpty()
            val genresList = (results.genres as? AppResult.Success)?.data.orEmpty()

            val fullPool = (trendingList + popularList + seasonalList + upcomingList).distinctBy { it.id }
            if (fullPool.isEmpty()) {
                val err = (results.trending as? AppResult.Failure)?.error?.userMessage()
                    ?: (results.popular as? AppResult.Failure)?.error?.userMessage()
                    ?: "Unable to load Discover catalog. Check your connection and try again."
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err,
                    )
                }
                return@launch
            }

            val usedIds = mutableSetOf<Long>()
            val featured = trendingList.firstOrNull { !it.synopsis.isNullOrBlank() } ?: trendingList.firstOrNull()
            featured?.let { usedIds.add(it.id) }

            val trendingRail = trendingList.filter { usedIds.add(it.id) }.take(12)
            val airingRail = fullPool.filter { it.airingStatus == AiringStatus.AIRING && usedIds.add(it.id) }.take(12)
            val popularRail = popularList.filter { usedIds.add(it.id) }.take(12)
            val topRatedRail = fullPool
                .filter { (it.averageRating ?: 0.0) >= 7.5 && it.id !in usedIds }
                .sortedByDescending { it.averageRating ?: 0.0 }
                .filter { usedIds.add(it.id) }
                .take(12)
            val seasonalRail = seasonalList.filter { usedIds.add(it.id) }.take(12)
            val upcomingRail = (upcomingList + fullPool.filter { it.airingStatus == AiringStatus.NOT_YET_AIRED })
                .distinctBy { it.id }
                .filter { usedIds.add(it.id) }
                .take(12)

            val recs = if (librarySnapshot.isNotEmpty()) {
                recommendationEngine.recommend(
                    library = librarySnapshot,
                    candidates = fullPool,
                    dismissedIds = preferencesRepository.observeDismissedRecommendations().value,
                    limit = 12,
                )
            } else {
                emptyList()
            }

            _uiState.update { state ->
                state.copy(
                    genres = genresList.ifEmpty {
                        fullPool.flatMap { it.genres }.distinct().sorted().take(18)
                    },
                    featured = featured,
                    personalized = recs,
                    trending = trendingRail,
                    currentlyAiring = airingRail,
                    popular = popularRail,
                    topRated = topRatedRail,
                    seasonal = seasonalRail,
                    upcoming = upcomingRail,
                    allPool = fullPool,
                    isLoading = false,
                    errorMessage = null,
                ).withRecomputedGenreItems()
            }
        }
    }

    private fun DiscoverUiState.withRecomputedGenreItems(): DiscoverUiState {
        val genre = selectedGenre ?: return copy(genreItems = emptyList())
        val filtered = allPool.filter { anime -> anime.genres.any { it.equals(genre, ignoreCase = true) } }
        val sorted = when (sort) {
            DiscoverSort.DEFAULT -> filtered
            DiscoverSort.RATING_DESC -> filtered.sortedByDescending { it.averageRating ?: 0.0 }
            DiscoverSort.TITLE_ASC -> filtered.sortedBy { it.preferredTitle.lowercase() }
            DiscoverSort.YEAR_DESC -> filtered.sortedByDescending { it.releaseYear ?: 0 }
        }
        return copy(genreItems = sorted)
    }

    private fun nextSeasonAndYear(current: AnimeSeason, year: Int): Pair<AnimeSeason, Int> = when (current) {
        AnimeSeason.WINTER -> AnimeSeason.SPRING to year
        AnimeSeason.SPRING -> AnimeSeason.SUMMER to year
        AnimeSeason.SUMMER -> AnimeSeason.FALL to year
        AnimeSeason.FALL, AnimeSeason.UNKNOWN -> AnimeSeason.WINTER to (year + 1)
    }

    private data class ExploreBundle(
        val trending: AppResult<com.rustyneko.app.domain.model.AnimePage>,
        val popular: AppResult<com.rustyneko.app.domain.model.AnimePage>,
        val seasonal: AppResult<com.rustyneko.app.domain.model.AnimePage>,
        val upcoming: AppResult<com.rustyneko.app.domain.model.AnimePage>,
        val genres: AppResult<List<String>>,
    )
}
