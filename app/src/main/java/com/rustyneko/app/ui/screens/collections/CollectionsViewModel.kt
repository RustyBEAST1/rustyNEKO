package com.rustyneko.app.ui.screens.collections

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.data.repository.AnimeCollectionSummary
import com.rustyneko.app.data.repository.CollectionEntryUi
import com.rustyneko.app.data.repository.CollectionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class CollectionsUiState(
    val collections: List<AnimeCollectionSummary> = emptyList(),
    val selectedCollection: AnimeCollectionSummary? = null,
    val selectedEntries: List<CollectionEntryUi> = emptyList(),
    val suggestedTemplates: List<String> = listOf(
        "Favourite Anime",
        "Must Watch",
        "Hidden Gems",
        "Comfort Anime",
        "Best Villains",
        "Best Romance",
        "Personal Top 10",
    ),
)

@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val collectionRepository: CollectionRepository,
) : ViewModel() {

    private val selectedIdFlow = MutableStateFlow<Long?>(null)

    private val selectedEntriesFlow = selectedIdFlow.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else collectionRepository.observeCollectionItems(id)
    }

    val uiState: StateFlow<CollectionsUiState> = combine(
        collectionRepository.observeCollections(),
        selectedIdFlow,
        selectedEntriesFlow,
    ) { collections, selectedId, entries ->
        val selected = selectedId?.let { id -> collections.firstOrNull { it.id == id } }
        CollectionsUiState(
            collections = collections,
            selectedCollection = selected,
            selectedEntries = entries,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CollectionsUiState(),
    )

    fun selectCollection(id: Long?) {
        selectedIdFlow.value = id
    }

    fun createCollection(name: String, description: String = "") {
        viewModelScope.launch {
            collectionRepository.createCollection(name, description)
        }
    }

    fun renameCollection(id: Long, name: String, description: String) {
        viewModelScope.launch {
            collectionRepository.renameCollection(id, name, description)
        }
    }

    fun deleteCollection(id: Long) {
        viewModelScope.launch {
            if (selectedIdFlow.value == id) {
                selectedIdFlow.value = null
            }
            collectionRepository.deleteCollection(id)
        }
    }

    fun removeFromCollection(collectionId: Long, animeId: Long) {
        viewModelScope.launch {
            collectionRepository.removeAnime(collectionId, animeId)
        }
    }

    fun moveEntry(collectionId: Long, animeId: Long, delta: Int) {
        viewModelScope.launch {
            collectionRepository.moveEntry(collectionId, animeId, delta)
        }
    }
}
