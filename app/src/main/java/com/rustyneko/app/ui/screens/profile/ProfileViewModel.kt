package com.rustyneko.app.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.domain.model.ConnectedAccount
import com.rustyneko.app.domain.model.ConflictResolution
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.SyncConflict
import com.rustyneko.app.domain.model.SyncRecord
import com.rustyneko.app.domain.model.SyncTrigger
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.domain.repository.AuthRepository
import com.rustyneko.app.domain.repository.SyncRepository
import com.rustyneko.app.domain.usecase.ObserveLibraryUseCase
import com.rustyneko.app.domain.usecase.ResolveSyncConflictUseCase
import com.rustyneko.app.domain.usecase.SyncProviderUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val accounts: List<ConnectedAccount> = emptyList(),
    val favourites: List<LibraryItem> = emptyList(),
    val totalAnime: Int = 0,
    val completedAnime: Int = 0,
    val episodesWatched: Int = 0,
    val conflicts: List<SyncConflict> = emptyList(),
    val syncHistory: List<SyncRecord> = emptyList(),
    val isSyncing: Boolean = false,
    val syncMessage: String? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    authRepository: AuthRepository,
    observeLibrary: ObserveLibraryUseCase,
    syncRepository: SyncRepository,
    private val syncProvider: SyncProviderUseCase,
    private val resolveSyncConflict: ResolveSyncConflictUseCase,
) : ViewModel() {

    private val syncingState = MutableStateFlow(false)
    private val messageState = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ProfileUiState> = combine(
        authRepository.observeAccounts(),
        observeLibrary(LibraryQuery()),
        syncRepository.observeConflicts(unresolvedOnly = true),
        syncRepository.observeHistory(provider = null),
        combine(syncingState, messageState) { s, m -> s to m },
    ) { accounts, items, conflicts, history, (isSyncing, msg) ->
        ProfileUiState(
            accounts = accounts,
            favourites = items.filter { it.entry.isFavourite },
            totalAnime = items.size,
            completedAnime = items.count { it.entry.status == TrackingStatus.COMPLETED },
            episodesWatched = items.sumOf { it.entry.currentEpisode },
            conflicts = conflicts,
            syncHistory = history.take(10),
            isSyncing = isSyncing,
            syncMessage = msg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(),
    )

    fun syncAll() {
        viewModelScope.launch {
            syncingState.value = true
            messageState.value = null
            when (val res = syncProvider(provider = null, trigger = SyncTrigger.MANUAL)) {
                is AppResult.Success -> {
                    val count = res.data.results.size
                    messageState.value = if (count == 0) {
                        "No connected accounts to sync."
                    } else {
                        res.data.results.joinToString("\n") { "${it.provider.displayName}: ${it.record.message}" }
                    }
                }

                is AppResult.Failure -> {
                    messageState.value = res.error.userMessage()
                }
            }
            syncingState.value = false
        }
    }

    fun resolveConflict(conflictId: Long, resolution: ConflictResolution) {
        viewModelScope.launch {
            resolveSyncConflict(conflictId, resolution)
        }
    }
}
