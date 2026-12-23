package com.rustyneko.app.ui.screens.journal

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.LibraryDao
import com.rustyneko.app.data.local.entity.AnimeJournalEntity
import com.rustyneko.app.data.local.mapper.toDomain
import com.rustyneko.app.data.repository.JournalRepository
import com.rustyneko.app.domain.model.Anime
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class JournalEntryItem(
    val entry: AnimeJournalEntity,
    val anime: Anime?,
)

@Immutable
data class JournalUiState(
    val isLoading: Boolean = true,
    val filterAnimeId: Long? = null,
    val filterAnimeTitle: String? = null,
    val entries: List<JournalEntryItem> = emptyList(),
    val availableAnime: List<Anime> = emptyList(),
    val message: String? = null,
)

@HiltViewModel
class JournalViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val journalRepository: JournalRepository,
    private val animeDao: AnimeDao,
    private val libraryDao: LibraryDao,
) : ViewModel() {

    private val rawAnimeId: Long = savedStateHandle.get<Long>("animeId") ?: -1L
    private val filterAnimeId: Long? = rawAnimeId.takeIf { it > 0L }

    private val _uiState = MutableStateFlow(JournalUiState(filterAnimeId = filterAnimeId))
    val uiState: StateFlow<JournalUiState> = _uiState.asStateFlow()

    init {
        loadAvailableAnime()
        observeEntries()
    }

    private fun loadAvailableAnime() {
        viewModelScope.launch {
            val libraryAnime = libraryDao.getAll()
                .mapNotNull { animeDao.getById(it.animeId) }
            val allAnime = (libraryAnime + animeDao.getAll())
                .distinctBy { it.id }
                .map { it.toDomain() }
                .sortedBy { it.title.lowercase() }
            val filterTitle = filterAnimeId?.let { id ->
                animeDao.getById(id)?.title
            }
            _uiState.update {
                it.copy(
                    availableAnime = allAnime,
                    filterAnimeTitle = filterTitle,
                )
            }
        }
    }

    private fun observeEntries() {
        viewModelScope.launch {
            val flow = if (filterAnimeId != null) {
                journalRepository.observeForAnime(filterAnimeId)
            } else {
                journalRepository.observeAll()
            }
            flow.collectLatest { rawEntries ->
                val animeMap = animeDao.getAll().associate { it.id to it.toDomain() }
                val items = rawEntries.map { entry ->
                    JournalEntryItem(
                        entry = entry,
                        anime = animeMap[entry.animeId],
                    )
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        entries = items,
                    )
                }
            }
        }
    }

    fun saveEntry(
        id: Long = 0L,
        animeId: Long,
        review: String,
        privateNotes: String,
        personalRating: Double?,
        favouriteCharacters: String,
        memorableMoments: String,
        favouriteEpisodes: String,
    ) {
        viewModelScope.launch {
            journalRepository.upsert(
                id = id,
                animeId = animeId,
                review = review,
                privateNotes = privateNotes,
                personalRating = personalRating,
                favouriteCharacters = favouriteCharacters,
                memorableMoments = memorableMoments,
                favouriteEpisodes = favouriteEpisodes,
            )
            _uiState.update { it.copy(message = if (id > 0L) "Journal entry updated" else "Journal entry saved") }
        }
    }

    fun deleteEntry(id: Long) {
        viewModelScope.launch {
            journalRepository.delete(id)
            _uiState.update { it.copy(message = "Journal entry deleted") }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
