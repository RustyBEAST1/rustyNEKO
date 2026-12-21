package com.rustyneko.app.ui.screens.details

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.data.artwork.BetterPosterUrl
import com.rustyneko.app.domain.artwork.ResolvedArtwork
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.LibraryEntry
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.domain.repository.AnimeRepository
import com.rustyneko.app.domain.repository.LibraryRepository
import com.rustyneko.app.domain.usecase.AddToLibraryUseCase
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
import javax.inject.Inject

data class AnimeDetailsUiState(
    val anime: Anime? = null,
    val libraryEntry: LibraryEntry? = null,
    val resolvedArtwork: ResolvedArtwork? = null,
    val atmosphere: AnimeAtmosphere? = null,
    val isLoading: Boolean = true,
    val statusMessage: String? = null,
)

@HiltViewModel
class AnimeDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val animeRepository: AnimeRepository,
    private val libraryRepository: LibraryRepository,
    private val addToLibrary: AddToLibraryUseCase,
    private val updateEpisodeProgress: UpdateEpisodeProgressUseCase,
    private val resolveArtwork: ResolveArtworkUseCase,
) : ViewModel() {

    private val animeId: Long = savedStateHandle.get<Long>("animeId") ?: 0L
    private val atmosphereState = MutableStateFlow<AnimeAtmosphere?>(null)
    private val artworkState = MutableStateFlow<ResolvedArtwork?>(null)
    private val loadingState = MutableStateFlow(true)
    private val messageState = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AnimeDetailsUiState> = combine(
        animeRepository.observeAnime(animeId),
        libraryRepository.observeEntry(animeId),
        artworkState,
        atmosphereState,
        loadingState,
    ) { anime, libraryItem, artwork, atmosphere, isLoading ->
        AnimeDetailsUiState(
            anime = anime,
            libraryEntry = libraryItem,
            resolvedArtwork = artwork,
            atmosphere = atmosphere,
            isLoading = isLoading && anime == null,
            statusMessage = messageState.value,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AnimeDetailsUiState(),
    )

    init {
        loadDetails()
    }

    private fun loadDetails() {
        viewModelScope.launch {
            loadingState.value = true
            val local = animeRepository.getAnime(animeId)
            if (local != null) {
                extractAtmosphereFor(local)
            }
            val refreshed = animeRepository.refreshAnime(animeId)
            val resolved = resolveArtwork(animeId)
            if (resolved is AppResult.Success) {
                artworkState.value = resolved.data
            }
            val targetAnime = (refreshed as? AppResult.Success)?.data ?: local
            if (targetAnime != null) {
                extractAtmosphereFor(targetAnime)
            }
            loadingState.value = false
        }
    }

    fun addOrUpdateStatus(status: TrackingStatus) {
        val anime = uiState.value.anime ?: return
        viewModelScope.launch {
            if (uiState.value.libraryEntry == null) {
                addToLibrary(anime, status)
            } else {
                libraryRepository.updateStatus(anime.id, status)
            }
        }
    }

    fun removeFromLibrary() {
        viewModelScope.launch {
            libraryRepository.removeAnime(animeId)
        }
    }

    fun incrementEpisode() {
        viewModelScope.launch {
            updateEpisodeProgress.increment(animeId)
        }
    }

    fun decrementEpisode() {
        viewModelScope.launch {
            updateEpisodeProgress.decrement(animeId)
        }
    }

    fun setEpisode(episode: Int) {
        viewModelScope.launch {
            updateEpisodeProgress(animeId, episode)
        }
    }

    fun updateRating(rating: Double?) {
        viewModelScope.launch {
            libraryRepository.updateRating(animeId, rating)
        }
    }

    fun toggleFavourite() {
        viewModelScope.launch {
            libraryRepository.toggleFavourite(animeId)
        }
    }

    fun updateNotes(notes: String) {
        viewModelScope.launch {
            libraryRepository.updateNotes(animeId, notes)
        }
    }

    private fun extractAtmosphereFor(anime: Anime) {
        val url = artworkState.value?.poster?.url
            ?: BetterPosterUrl.forImdb(anime.imdbId)
            ?: anime.posterImage
            ?: anime.coverImage
            ?: anime.bannerImage
            ?: return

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
