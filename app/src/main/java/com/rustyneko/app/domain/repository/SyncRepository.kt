package com.rustyneko.app.domain.repository

import com.rustyneko.app.core.AppResult
import com.rustyneko.app.domain.model.ConflictResolution
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.SyncConflict
import com.rustyneko.app.domain.model.SyncOutcome
import com.rustyneko.app.domain.model.SyncRecord
import com.rustyneko.app.domain.model.SyncTrigger
import kotlinx.coroutines.flow.Flow

interface SyncRepository {
    fun observeHistory(provider: Provider?): Flow<List<SyncRecord>>
    fun observeConflicts(unresolvedOnly: Boolean): Flow<List<SyncConflict>>
    suspend fun getUnresolvedConflict(conflictId: Long): SyncConflict?

    /**
     * Imports and synchronizes the connected provider, or every connected provider in preference
     * order when [provider] is null. Manual sync is never destructive without the configured policy.
     */
    suspend fun sync(provider: Provider? = null, trigger: SyncTrigger = SyncTrigger.MANUAL): AppResult<SyncOutcome>
    suspend fun resolveConflict(conflictId: Long, resolution: ConflictResolution): AppResult<Unit>
}

interface ArtworkRepository {
    suspend fun resolve(animeId: Long, forceRefresh: Boolean = false): AppResult<com.rustyneko.app.domain.artwork.ResolvedArtwork>
    fun observeArtwork(animeId: Long): Flow<com.rustyneko.app.domain.artwork.ResolvedArtwork?>
    suspend fun invalidate(animeId: Long)
}

interface PreferencesRepository {
    val preferences: Flow<com.rustyneko.app.domain.model.UserPreferences>
    suspend fun get(): com.rustyneko.app.domain.model.UserPreferences
    suspend fun update(transform: (com.rustyneko.app.domain.model.UserPreferences) -> com.rustyneko.app.domain.model.UserPreferences): AppResult<com.rustyneko.app.domain.model.UserPreferences>
}