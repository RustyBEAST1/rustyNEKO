package com.rustyneko.app.ui.screens.home

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.data.artwork.BetterPosterUrl
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.LibrarySort
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.domain.recommendation.RecommendationEngine
import com.rustyneko.app.domain.recommendation.RecommendationItem
import com.rustyneko.app.domain.repository.LibraryRepository
import com.rustyneko.app.domain.repository.PreferencesRepository
import com.rustyneko.app.domain.usecase.GetHomeFeedUseCase
import com.rustyneko.app.domain.usecase.ObserveLibraryUseCase
import com.rustyneko.app.domain.usecase.ResolveArtworkUseCase
import com.rustyneko.app.domain.usecase.UpdateEpisodeProgressUseCase
import com.rustyneko.app.ui.theme.AnimeAtmosphere
import com.rustyneko.app.ui.theme.AtmosphereExtractor
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.time.LocalDate
import javax.inject.Inject

@Immutable
data class HomeUiState(
    val isLoading: Boolean = true,
    val provider: Provider = Provider.ANILIST,
    val featured: Anime? = null,
    val featuredItems: List<Anime> = emptyList(),
    val featuredAtmosphere: AnimeAtmosphere? = null,
    val trending: List<Anime> = emptyList(),
    val popular: List<Anime> = emptyList(),
    val seasonal: List<Anime> = emptyList(),
    val continueWatching: List<LibraryItem> = emptyList(),
    val recentlyUpdated: List<LibraryItem> = emptyList(),
    val recommendations: List<RecommendationItem> = emptyList(),
    val errorMessage: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val getHomeFeed: GetHomeFeedUseCase,
    observeLibrary: ObserveLibraryUseCase,
    private val updateEpisodeProgress: UpdateEpisodeProgressUseCase,
    private val preferencesRepository: PreferencesRepositoryImpl,
    private val libraryRepository: LibraryRepository,
    private val resolveArtwork: ResolveArtworkUseCase,
    private val recommendationEngine: RecommendationEngine,
) : ViewModel() {

    private val feedState = MutableStateFlow(FeedSnapshot())
    private val atmosphereState = MutableStateFlow<AnimeAtmosphere?>(null)
    private var refreshJob: Job? = null

    private data class FeedSnapshot(
        val isLoading: Boolean = true,
        val provider: Provider = Provider.ANILIST,
        val trending: List<Anime> = emptyList(),
        val popular: List<Anime> = emptyList(),
        val seasonal: List<Anime> = emptyList(),
        val errorMessage: String? = null,
    )

    val uiState: StateFlow<HomeUiState> = combine(
        feedState,
        atmosphereState,
        observeLibrary(LibraryQuery(sort = LibrarySort.UPDATED_DESC)),
        preferencesRepository.observeDismissedRecommendations(),
    ) { feed, atmosphere, allLibrary, dismissed ->
        val featuredList = feed.trending.ifEmpty { feed.popular }.take(6)
        val watching = allLibrary.filter { it.entry.status == TrackingStatus.WATCHING }.take(10)
        val candidates = (feed.trending + feed.popular + feed.seasonal).distinctBy { it.id }
        val recs = if (candidates.isEmpty()) {
            emptyList()
        } else {
            recommendationEngine.recommend(
                library = allLibrary,
                candidates = candidates,
                dismissedIds = dismissed,
                limit = 10,
            )
        }
        HomeUiState(
            isLoading = feed.isLoading,
            provider = feed.provider,
            featured = featuredList.firstOrNull(),
            featuredItems = featuredList,
            featuredAtmosphere = atmosphere,
            trending = feed.trending,
            popular = feed.popular,
            seasonal = feed.seasonal,
            continueWatching = watching,
            recentlyUpdated = allLibrary.take(10),
            recommendations = recs,
            errorMessage = feed.errorMessage,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val prefs = preferencesRepository.get()
            val provider = prefs.defaultCatalogProvider
            feedState.value = feedState.value.copy(isLoading = true, provider = provider, errorMessage = null)

            val now = LocalDate.now()
            val season = AnimeSeason.fromMonth(now.monthValue)
            val feed = getHomeFeed(provider, now.year, season)

            val trendingList = (feed.trending as? AppResult.Success)?.data?.items.orEmpty()
            val popularList = (feed.popular as? AppResult.Success)?.data?.items.orEmpty()
            val seasonalList = (feed.seasonal as? AppResult.Success)?.data?.items.orEmpty()

            val firstError = listOf(feed.trending, feed.popular, feed.seasonal)
                .filterIsInstance<AppResult.Failure>()
                .firstOrNull()
                ?.error
                ?.userMessage()

            val hasAnyContent = trendingList.isNotEmpty() || popularList.isNotEmpty() || seasonalList.isNotEmpty()
            feedState.value = FeedSnapshot(
                isLoading = false,
                provider = provider,
                trending = trendingList,
                popular = popularList,
                seasonal = seasonalList,
                errorMessage = if (hasAnyContent) null else firstError,
            )

            val hero = trendingList.firstOrNull() ?: popularList.firstOrNull()
            if (hero != null) {
                val resolvedHeroArt = (resolveArtwork(hero.id) as? AppResult.Success)?.data
                val resolvedUrl = BetterPosterUrl.sanitized(resolvedHeroArt?.poster?.url)
                    ?: BetterPosterUrl.forImdb(hero.imdbId)
                if (resolvedUrl != null) {
                    extractAtmosphere(resolvedUrl)
                }
            }

            // Lazily enrich top visible rail posters with BetterPosters using bounded concurrency
            val toEnrich = (trendingList.take(6) + seasonalList.take(6) + popularList.take(6))
                .filter { it.id > 0L && !BetterPosterUrl.isBetterPosterUrl(it.posterImage) }
                .distinctBy { it.id }
            if (toEnrich.isNotEmpty()) {
                val semaphore = Semaphore(4)
                val updates = coroutineScope {
                    toEnrich.map { anime ->
                        async {
                            semaphore.withPermit {
                                try {
                                    val res = (resolveArtwork(anime.id) as? AppResult.Success)?.data
                                    val newPoster = BetterPosterUrl.sanitized(res?.poster?.url)
                                    if (newPoster != null && newPoster != anime.posterImage) {
                                        anime.id to newPoster
                                    } else {
                                        null
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Throwable) {
                                    null
                                }
                            }
                        }
                    }.awaitAll().filterNotNull().toMap()
                }
                if (updates.isNotEmpty()) {
                    val current = feedState.value
                    feedState.value = current.copy(
                        trending = current.trending.map { updates[it.id]?.let { url -> it.copy(posterImage = url) } ?: it },
                        seasonal = current.seasonal.map { updates[it.id]?.let { url -> it.copy(posterImage = url) } ?: it },
                        popular = current.popular.map { updates[it.id]?.let { url -> it.copy(posterImage = url) } ?: it },
                    )
                }
            }
        }
    }

    fun incrementEpisode(animeId: Long) {
        viewModelScope.launch {
            updateEpisodeProgress.increment(animeId)
        }
    }

    fun quickAddToPlanning(anime: Anime) {
        viewModelScope.launch {
            libraryRepository.addAnime(anime, TrackingStatus.PLANNING)
        }
    }

    private fun extractAtmosphere(url: String) {
        AtmosphereExtractor.getCached(url)?.let {
            atmosphereState.value = it
            return
        }
        viewModelScope.launch {
            val loader = context.imageLoader
            val request = ImageRequest.Builder(context)
                .data(url)
                .allowHardware(false)
                .size(200)
                .build()
            val result = loader.execute(request)
            if (result is SuccessResult) {
                val bitmap = (result.drawable as? BitmapDrawable)?.bitmap
                if (bitmap != null) {
                    atmosphereState.value = AtmosphereExtractor.extract(url, bitmap)
                }
            }
        }
    }
}
