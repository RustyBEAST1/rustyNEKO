package com.rustyneko.app.ui.screens.home

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.data.artwork.BetterPosterUrl
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.LibrarySort
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.TrackingStatus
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = true,
    val provider: Provider = Provider.ANILIST,
    val featured: Anime? = null,
    val featuredAtmosphere: AnimeAtmosphere? = null,
    val trending: List<Anime> = emptyList(),
    val popular: List<Anime> = emptyList(),
    val seasonal: List<Anime> = emptyList(),
    val continueWatching: List<LibraryItem> = emptyList(),
    val recentlyUpdated: List<LibraryItem> = emptyList(),
    val errorMessage: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val getHomeFeed: GetHomeFeedUseCase,
    observeLibrary: ObserveLibraryUseCase,
    private val updateEpisodeProgress: UpdateEpisodeProgressUseCase,
    private val preferencesRepository: PreferencesRepository,
    private val libraryRepository: LibraryRepository,
    private val resolveArtwork: ResolveArtworkUseCase,
) : ViewModel() {

    private val feedState = MutableStateFlow(FeedSnapshot())
    private val atmosphereState = MutableStateFlow<AnimeAtmosphere?>(null)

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
        observeLibrary(LibraryQuery(status = TrackingStatus.WATCHING, sort = LibrarySort.UPDATED_DESC)),
        observeLibrary(LibraryQuery(sort = LibrarySort.UPDATED_DESC)),
    ) { feed, atmosphere, watching, allLibrary ->
        HomeUiState(
            isLoading = feed.isLoading,
            provider = feed.provider,
            featured = feed.trending.firstOrNull() ?: feed.popular.firstOrNull(),
            featuredAtmosphere = atmosphere,
            trending = feed.trending,
            popular = feed.popular,
            seasonal = feed.seasonal,
            continueWatching = watching.take(10),
            recentlyUpdated = allLibrary.take(10),
            errorMessage = feed.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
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
                if (resolvedUrl != null) {
                    val updatedHero = hero.copy(posterImage = resolvedUrl)
                    feedState.value = feedState.value.copy(
                        trending = trendingList.map { if (it.id == hero.id) updatedHero else it },
                    )
                    extractAtmosphere(resolvedUrl)
                }
            }

            // Lazily enrich top visible rail posters with BetterPosters in the background
            val toEnrich = (trendingList.take(6) + seasonalList.take(6) + popularList.take(6)).distinctBy { it.id }
            for (anime in toEnrich) {
                if (anime.id == 0L) continue
                val res = (resolveArtwork(anime.id) as? AppResult.Success)?.data ?: continue
                val newPoster = BetterPosterUrl.sanitized(res.poster?.url) ?: continue
                if (newPoster != anime.posterImage) {
                    feedState.value = feedState.value.copy(
                        trending = feedState.value.trending.map { if (it.id == anime.id) it.copy(posterImage = newPoster) else it },
                        seasonal = feedState.value.seasonal.map { if (it.id == anime.id) it.copy(posterImage = newPoster) else it },
                        popular = feedState.value.popular.map { if (it.id == anime.id) it.copy(posterImage = newPoster) else it },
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
            val loader = ImageLoader(context)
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
