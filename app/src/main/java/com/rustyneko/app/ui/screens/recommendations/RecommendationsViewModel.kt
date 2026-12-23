package com.rustyneko.app.ui.screens.recommendations

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.recommendation.RecommendationCategory
import com.rustyneko.app.domain.recommendation.RecommendationEngine
import com.rustyneko.app.domain.recommendation.RecommendationItem
import com.rustyneko.app.domain.usecase.GetHomeFeedUseCase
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
import java.time.LocalDate
import javax.inject.Inject

@Immutable
data class RecommendationsUiState(
    val selectedCategory: RecommendationCategory? = null,
    val items: List<RecommendationItem> = emptyList(),
    val visibleItems: List<RecommendationItem> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class RecommendationsViewModel @Inject constructor(
    private val getHomeFeed: GetHomeFeedUseCase,
    observeLibrary: ObserveLibraryUseCase,
    private val preferencesRepository: PreferencesRepositoryImpl,
    private val engine: RecommendationEngine,
) : ViewModel() {

    private val candidatesState = MutableStateFlow<List<Anime>>(emptyList())
    private val categoryState = MutableStateFlow<RecommendationCategory?>(null)
    private val loadingState = MutableStateFlow(true)

    val uiState: StateFlow<RecommendationsUiState> = combine(
        observeLibrary(LibraryQuery()),
        candidatesState,
        preferencesRepository.observeDismissedRecommendations(),
        categoryState,
        loadingState,
    ) { library, candidates, dismissed, selectedCategory, isLoading ->
        val recs = engine.recommend(library = library, candidates = candidates, dismissedIds = dismissed)
        val visible = if (selectedCategory == null) recs else recs.filter { it.category == selectedCategory }
        RecommendationsUiState(
            selectedCategory = selectedCategory,
            items = recs,
            visibleItems = visible,
            isLoading = isLoading && candidates.isEmpty(),
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RecommendationsUiState(),
        )

    init {
        refresh()
    }

    fun selectCategory(category: RecommendationCategory?) {
        categoryState.value = if (categoryState.value == category) null else category
    }

    fun dismiss(animeId: Long) {
        viewModelScope.launch {
            preferencesRepository.dismissRecommendation(animeId)
        }
    }

    fun resetDismissed() {
        viewModelScope.launch {
            preferencesRepository.clearDismissedRecommendations()
        }
    }

    fun refresh() {
        viewModelScope.launch {
            loadingState.value = true
            val provider = preferencesRepository.get().defaultCatalogProvider
            val now = LocalDate.now()
            val feed = getHomeFeed(provider, now.year, AnimeSeason.fromMonth(now.monthValue))
            val combined = buildList {
                (feed.trending as? AppResult.Success)?.data?.items?.let(::addAll)
                (feed.popular as? AppResult.Success)?.data?.items?.let(::addAll)
                (feed.seasonal as? AppResult.Success)?.data?.items?.let(::addAll)
            }.distinctBy { it.id }
            if (combined.isNotEmpty()) {
                candidatesState.value = combined
            }
            loadingState.value = false
        }
    }
}
