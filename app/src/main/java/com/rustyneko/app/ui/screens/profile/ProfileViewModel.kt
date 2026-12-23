package com.rustyneko.app.ui.screens.profile

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.userMessage
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.data.repository.UserProfile
import com.rustyneko.app.domain.model.ConnectedAccount
import com.rustyneko.app.domain.model.ConflictResolution
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.LibraryQuery
import com.rustyneko.app.domain.model.Provider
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
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@Immutable
data class ProfileUiState(
    val isLoading: Boolean = true,
    val userProfile: UserProfile = UserProfile(),
    val accounts: List<ConnectedAccount> = emptyList(),
    val favourites: List<LibraryItem> = emptyList(),
    val totalAnime: Int = 0,
    val watchingCount: Int = 0,
    val completedAnime: Int = 0,
    val planningCount: Int = 0,
    val onHoldCount: Int = 0,
    val droppedCount: Int = 0,
    val episodesWatched: Int = 0,
    val estimatedWatchHours: Int = 0,
    val averageRating: Double? = null,
    val ratedCount: Int = 0,
    val favouriteGenres: List<Pair<String, Int>> = emptyList(),
    val conflicts: List<SyncConflict> = emptyList(),
    val syncHistory: List<SyncRecord> = emptyList(),
    val isSyncing: Boolean = false,
    val syncMessage: String? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    authRepository: AuthRepository,
    observeLibrary: ObserveLibraryUseCase,
    syncRepository: SyncRepository,
    private val preferencesRepository: PreferencesRepositoryImpl,
    private val syncProvider: SyncProviderUseCase,
    private val resolveSyncConflict: ResolveSyncConflictUseCase,
) : ViewModel() {

    private val syncingState = MutableStateFlow(false)
    private val messageState = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            preferencesRepository.loadExtras()
        }
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        authRepository.observeAccounts(),
        observeLibrary(LibraryQuery()),
        syncRepository.observeConflicts(unresolvedOnly = true),
        syncRepository.observeHistory(provider = null),
        combine(
            preferencesRepository.observeUserProfile(),
            syncingState,
            messageState,
            ::Triple,
        ),
    ) { accounts, items, conflicts, history, (profile, isSyncing, msg) ->
        val episodes = items.sumOf { it.entry.currentEpisode.coerceAtLeast(0) }
        val rated = items.mapNotNull { it.entry.personalRating }
        val avgRating = if (rated.isNotEmpty()) rated.average() else null
        val genreCounts = items
            .flatMap { it.anime.genres }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key to it.value }

        ProfileUiState(
            isLoading = false,
            userProfile = profile,
            accounts = accounts,
            favourites = items.filter { it.entry.isFavourite },
            totalAnime = items.size,
            watchingCount = items.count { it.entry.status == TrackingStatus.WATCHING },
            completedAnime = items.count { it.entry.status == TrackingStatus.COMPLETED },
            planningCount = items.count { it.entry.status == TrackingStatus.PLANNING },
            onHoldCount = items.count { it.entry.status == TrackingStatus.ON_HOLD },
            droppedCount = items.count { it.entry.status == TrackingStatus.DROPPED },
            episodesWatched = episodes,
            estimatedWatchHours = (episodes * 24) / 60,
            averageRating = avgRating,
            ratedCount = rated.size,
            favouriteGenres = genreCounts,
            conflicts = conflicts,
            syncHistory = history.take(10),
            isSyncing = isSyncing,
            syncMessage = msg,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProfileUiState(),
        )

    fun updateProfile(displayName: String, username: String, bio: String) {
        viewModelScope.launch {
            preferencesRepository.updateUserProfile { current ->
                current.copy(
                    displayName = displayName.trim(),
                    username = username.trim().removePrefix("@"),
                    bio = bio.trim(),
                )
            }
            messageState.value = "Profile updated"
        }
    }

    fun setProfileAvatar(uri: Uri) {
        copyProfileImage(uri, "avatar.jpg") { localUri ->
            preferencesRepository.updateUserProfile { it.copy(avatarUri = localUri) }
            messageState.value = "Profile picture updated"
        }
    }

    fun setProfileBanner(uri: Uri) {
        copyProfileImage(uri, "banner.jpg") { localUri ->
            preferencesRepository.updateUserProfile { it.copy(bannerUri = localUri) }
            messageState.value = "Profile banner updated"
        }
    }

    fun resetProfileImages() {
        viewModelScope.launch {
            preferencesRepository.updateUserProfile { it.copy(avatarUri = null, bannerUri = null) }
            messageState.value = "Profile images reset"
        }
    }

    private fun copyProfileImage(uri: Uri, filename: String, onSaved: suspend (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val dir = File(context.filesDir, "profile").apply { mkdirs() }
                    val target = File(dir, "${System.currentTimeMillis()}_$filename")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Unable to read selected image")
                    Uri.fromFile(target).toString()
                }
            }.onSuccess { savedUri ->
                onSaved(savedUri)
            }.onFailure { err ->
                messageState.value = "Image update failed: ${err.message}"
            }
        }
    }

    fun syncAll() {
        syncSingle(provider = null)
    }

    fun syncProviderAccount(provider: Provider) {
        syncSingle(provider = provider)
    }

    private fun syncSingle(provider: Provider?) {
        viewModelScope.launch {
            syncingState.value = true
            messageState.value = null
            when (val res = syncProvider(provider = provider, trigger = SyncTrigger.MANUAL)) {
                is AppResult.Success -> {
                    val count = res.data.results.size
                    messageState.value = if (count == 0) {
                        "No connected accounts to sync."
                    } else {
                        "Synced $count provider(s)."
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
