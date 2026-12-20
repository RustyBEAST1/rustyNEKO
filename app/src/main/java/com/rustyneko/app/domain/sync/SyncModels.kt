package com.rustyneko.app.domain.sync

import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.ConflictPolicy
import com.rustyneko.app.domain.model.LibraryEntry
import com.rustyneko.app.domain.model.LibraryTombstone
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.RemoteTrack
import com.rustyneko.app.domain.model.SyncBaseline
import com.rustyneko.app.domain.model.SyncConflictReason
import com.rustyneko.app.domain.model.TrackState

data class LocalSyncState(
    val anime: Anime,
    val entry: LibraryEntry,
)

data class TombstoneSyncState(
    val anime: Anime,
    val tombstone: LibraryTombstone,
)

data class SyncInput(
    val provider: Provider,
    val connectedProviders: Set<Provider>,
    val local: List<LocalSyncState>,
    val tombstones: List<TombstoneSyncState>,
    val remote: List<RemoteTrack>,
    val baselines: List<SyncBaseline>,
    val policy: ConflictPolicy,
    val providerPriority: List<Provider>,
    val now: Long,
    val remoteUpdatedAtById: Map<String, Long?> = emptyMap(),
)

sealed interface SyncAction {
    val provider: Provider
    val animeId: Long

    data class ImportRemote(
        override val provider: Provider,
        val anime: Anime,
        val remote: RemoteTrack,
        val baseline: SyncBaseline,
        val clearTombstone: Boolean = false,
    ) : SyncAction {
        override val animeId: Long get() = anime.id
    }

    data class PullRemote(
        override val provider: Provider,
        override val animeId: Long,
        val remote: RemoteTrack,
        val baseline: SyncBaseline,
    ) : SyncAction

    data class PushLocal(
        override val provider: Provider,
        override val animeId: Long,
        val animeTitle: String,
        val remoteAnimeId: String?,
        val remoteEntryId: String?,
        val targetState: TrackState,
        val remoteExists: Boolean,
    ) : SyncAction

    data class PushDeletion(
        override val provider: Provider,
        override val animeId: Long,
        val remoteAnimeId: String?,
        val remoteEntryId: String?,
    ) : SyncAction

    data class DeleteLocal(
        override val provider: Provider,
        override val animeId: Long,
        val otherConnectedProviders: Set<Provider>,
    ) : SyncAction

    data class ClearDirty(
        override val provider: Provider,
        override val animeId: Long,
        val baseline: SyncBaseline,
    ) : SyncAction

    data class FinishDeletion(
        override val provider: Provider,
        override val animeId: Long,
        val remainingDirtyProviders: Set<Provider>,
    ) : SyncAction

    data class NoOp(
        override val provider: Provider,
        override val animeId: Long,
        val baseline: SyncBaseline?,
    ) : SyncAction

    data class Conflict(
        override val provider: Provider,
        override val animeId: Long,
        val animeTitle: String,
        val remoteAnimeId: String?,
        val remoteEntryId: String?,
        val reason: SyncConflictReason,
        val localExists: Boolean,
        val remoteExists: Boolean,
        val localState: TrackState?,
        val remoteState: TrackState?,
        val conflictingFields: List<String>,
    ) : SyncAction
}
