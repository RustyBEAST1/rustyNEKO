package com.rustyneko.app.domain.model

import java.time.LocalDate

data class RemoteTrack(
    val provider: Provider,
    val remoteAnimeId: String,
    val remoteEntryId: String? = null,
    val anime: Anime? = null,
    val status: TrackingStatus,
    val progress: Int = 0,
    val rating: Double? = null,
    val isFavourite: Boolean = false,
    val startDate: LocalDate? = null,
    val finishDate: LocalDate? = null,
    val notes: String = "",
    val updatedAt: Long? = null,
)

data class RemoteListUpdate(
    val status: TrackingStatus,
    val progress: Int,
    val rating: Double?,
    val startDate: LocalDate?,
    val finishDate: LocalDate?,
    val notes: String,
    /** Null means the provider does not support favourite writes. */
    val isFavourite: Boolean? = null,
)

enum class SyncTrigger { MANUAL, CONNECT, AUTO }

enum class SyncRunStatus { SUCCESS, PARTIAL, FAILED, CANCELLED }

data class SyncRecord(
    val id: Long = 0L,
    val provider: Provider,
    val trigger: SyncTrigger,
    val status: SyncRunStatus,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val importedCount: Int = 0,
    val pulledCount: Int = 0,
    val pushedCount: Int = 0,
    val deletedCount: Int = 0,
    val conflictCount: Int = 0,
    val skippedCount: Int = 0,
    val failedCount: Int = 0,
    val message: String? = null,
)

enum class SyncConflictReason(val label: String) {
    BOTH_CHANGED("Changed locally and on the provider"),
    REMOTE_DELETED("Removed on the provider"),
    REMOTE_DELETED_LOCALLY_CHANGED("Removed on the provider after a local edit"),
    LOCAL_DELETED_REMOTE_CHANGED("Deleted locally after a remote edit"),
    UNSUPPORTED_PROVIDER_MATCH("No matching anime ID on this provider"),
}

enum class ConflictResolution { USE_LOCAL, USE_REMOTE }

data class SyncConflict(
    val id: Long = 0L,
    val provider: Provider,
    val animeId: Long,
    val animeTitle: String,
    val remoteAnimeId: String? = null,
    val remoteEntryId: String? = null,
    val reason: SyncConflictReason,
    val localExists: Boolean,
    val remoteExists: Boolean,
    val localSnapshot: TrackState? = null,
    val remoteSnapshot: TrackState? = null,
    val conflictingFields: List<String> = emptyList(),
    val detectedAt: Long,
    val resolvedAt: Long? = null,
    val resolution: ConflictResolution? = null,
)

/** Serializable snapshot of user-controlled tracking fields. */
data class TrackState(
    val status: TrackingStatus,
    val progress: Int,
    val rating: Double?,
    val isFavourite: Boolean,
    val startDate: LocalDate?,
    val finishDate: LocalDate?,
    val notes: String,
)

data class SyncBaseline(
    val provider: Provider,
    val animeId: Long,
    val remoteEntryId: String?,
    val fingerprint: String,
    val syncedAt: Long,
)

data class SyncSummary(
    val provider: Provider,
    val record: SyncRecord,
    val conflicts: List<SyncConflict> = emptyList(),
)

data class SyncOutcome(
    val results: List<SyncSummary>,
    val cancelled: Boolean = false,
)

/** Provider-agnostic library operations used by the sync executor. */
interface RemoteLibraryDataSource {
    val provider: Provider
    suspend fun fetchCurrentAccount(accessToken: String): RemoteAccount
    suspend fun fetchUserLibrary(accessToken: String, remoteUserId: String): List<RemoteTrack>
    suspend fun pushEntry(
        accessToken: String,
        remoteAnimeId: String,
        remoteEntryId: String?,
        update: RemoteListUpdate,
    ): RemoteTrack
    suspend fun deleteEntry(accessToken: String, remoteAnimeId: String, remoteEntryId: String?)
}