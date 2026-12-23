package com.rustyneko.app.ui.screens.details

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.data.artwork.BetterPosterUrl
import com.rustyneko.app.data.repository.AnimeCollectionSummary
import com.rustyneko.app.data.repository.CollectionRepository
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.domain.artwork.ResolvedArtwork
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeExtras
import com.rustyneko.app.domain.model.AnimeRelation
import com.rustyneko.app.domain.model.LibraryEntry
import com.rustyneko.app.domain.model.StaffProfile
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

@Immutable
data class AnimeDetailsUiState(
    val anime: Anime? = null,
    val libraryEntry: LibraryEntry? = null,
    val resolvedArtwork: ResolvedArtwork? = null,
    val atmosphere: AnimeAtmosphere? = null,
    val relations: List<AnimeRelation> = emptyList(),
    val extras: AnimeExtras = AnimeExtras(),
    val showTrailers: Boolean = true,
    val selectedStaffProfile: StaffProfile? = null,
    val isLoadingStaff: Boolean = false,
    val collections: List<AnimeCollectionSummary> = emptyList(),
    val animeCollectionIds: Set<Long> = emptySet(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class AnimeDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val animeRepository: AnimeRepository,
    private val libraryRepository: LibraryRepository,
    private val collectionRepository: CollectionRepository,
    private val preferencesRepository: PreferencesRepositoryImpl,
    private val addToLibrary: AddToLibraryUseCase,
    private val updateEpisodeProgress: UpdateEpisodeProgressUseCase,
    private val resolveArtwork: ResolveArtworkUseCase,
) : ViewModel() {

    private val animeId: Long = savedStateHandle.get<Long>("animeId") ?: 0L
    private val atmosphereState = MutableStateFlow<AnimeAtmosphere?>(null)
    private val artworkState = MutableStateFlow<ResolvedArtwork?>(null)
    private val loadingState = MutableStateFlow(true)
    private val relationsState = MutableStateFlow<List<AnimeRelation>>(emptyList())
    private val extrasState = MutableStateFlow(AnimeExtras())
    private val staffProfileState = MutableStateFlow<StaffProfile?>(null)
    private val loadingStaffState = MutableStateFlow(false)
    private val errorState = MutableStateFlow<String?>(null)
    private val messageState = MutableStateFlow<String?>(null)
    private var openingRelated = false

    val uiState: StateFlow<AnimeDetailsUiState> = combine(
        combine(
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
            )
        },
        combine(relationsState, extrasState, preferencesRepository.observeShowTrailers(), ::Triple),
        combine(staffProfileState, loadingStaffState, errorState, messageState) { staff, loadingStaff, error, message ->
            listOf(staff, loadingStaff, error, message)
        },
        combine(
            collectionRepository.observeCollections(),
            collectionRepository.observeAnimeCollectionIds(animeId),
            ::Pair,
        ),
    ) { base, (relations, extras, showTrailers), extraList, (collections, memberIds) ->
        val staff = extraList[0] as? StaffProfile
        val loadingStaff = extraList[1] as Boolean
        val error = extraList[2] as? String
        val message = extraList[3] as? String
        base.copy(
            relations = relations,
            extras = extras,
            showTrailers = showTrailers,
            selectedStaffProfile = staff,
            isLoadingStaff = loadingStaff,
            collections = collections,
            animeCollectionIds = memberIds,
            errorMessage = if (base.anime == null) error else null,
            statusMessage = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AnimeDetailsUiState(),
    )

    init {
        loadDetails()
    }

    fun retry() {
        loadDetails()
    }

    fun clearStatusMessage() {
        messageState.value = null
    }

    private fun loadDetails() {
        viewModelScope.launch {
            if (animeId <= 0L) {
                loadingState.value = false
                errorState.value = "Invalid anime identifier."
                return@launch
            }
            loadingState.value = true
            errorState.value = null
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
                loadRelations()
                loadExtras()
            } else if (refreshed is AppResult.Failure) {
                errorState.value = refreshed.error.userMessage()
            } else {
                errorState.value = "Unable to load anime details."
            }
            loadingState.value = false
        }
    }

    private fun loadRelations() {
        viewModelScope.launch {
            val res = animeRepository.getRelatedAnime(animeId)
            if (res is AppResult.Success) {
                relationsState.value = res.data
            }
        }
    }

    private fun loadExtras() {
        viewModelScope.launch {
            val res = animeRepository.getAnimeExtras(animeId)
            if (res is AppResult.Success) {
                extrasState.value = res.data
            }
        }
    }

    fun openStaffProfile(staffId: Int) {
        viewModelScope.launch {
            loadingStaffState.value = true
            staffProfileState.value = null
            when (val res = animeRepository.getStaffProfile(staffId)) {
                is AppResult.Success -> {
                    if (res.data != null) {
                        staffProfileState.value = res.data
                    } else {
                        messageState.value = "Profile unavailable for this contributor."
                    }
                }
                is AppResult.Failure -> {
                    messageState.value = res.error.userMessage()
                }
            }
            loadingStaffState.value = false
        }
    }

    fun dismissStaffProfile() {
        staffProfileState.value = null
        loadingStaffState.value = false
    }

    fun toggleCollectionMembership(collectionId: Long) {
        viewModelScope.launch {
            if (collectionId in uiState.value.animeCollectionIds) {
                collectionRepository.removeAnime(collectionId, animeId)
            } else {
                collectionRepository.addAnime(collectionId, animeId)
            }
        }
    }

    fun createAndAddToCollection(name: String) {
        viewModelScope.launch {
            val newId = collectionRepository.createCollection(name)
            if (newId > 0L) {
                collectionRepository.addAnime(newId, animeId)
                messageState.value = "Added to \"$name\""
            }
        }
    }

    fun openRelatedAnime(anime: Anime, onNavigate: (Long) -> Unit) {
        if (anime.id > 0L) {
            onNavigate(anime.id)
            return
        }
        if (openingRelated) return
        openingRelated = true
        viewModelScope.launch {
            try {
                when (val res = animeRepository.ensureLocalAnime(anime)) {
                    is AppResult.Success -> if (res.data.id > 0L) {
                        onNavigate(res.data.id)
                    } else {
                        messageState.value = "Unable to open related anime."
                    }
                    is AppResult.Failure -> {
                        messageState.value = res.error.userMessage()
                    }
                }
            } finally {
                openingRelated = false
            }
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
        val url = artworkState.value?.poster?.url?.let(BetterPosterUrl::sanitized)
            ?: BetterPosterUrl.forImdb(anime.imdbId)
            ?: return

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
