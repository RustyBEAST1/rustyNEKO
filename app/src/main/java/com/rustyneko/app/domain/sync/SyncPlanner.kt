package com.rustyneko.app.domain.sync

import com.rustyneko.app.domain.model.ConflictPolicy
import com.rustyneko.app.domain.model.ConflictResolution
import com.rustyneko.app.domain.model.LibraryEntry
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.RemoteTrack
import com.rustyneko.app.domain.model.SyncBaseline
import com.rustyneko.app.domain.model.SyncConflictReason
import com.rustyneko.app.domain.model.TrackState
import java.time.Instant

/**
 * Pure three-way sync planner.
 *
 * Every comparison uses a baseline of the last successfully synchronized value, so local edits,
 * remote edits, and deletions can be distinguished. The default ASK policy never overwrites:
 * ambiguous cases become [SyncAction.Conflict] rows for the user to resolve.
 */
class SyncPlanner {
    private data class Target(
        val anime: com.rustyneko.app.domain.model.Anime,
        val local: LocalSyncState?,
        val tombstone: TombstoneSyncState?,
    )

    fun plan(input: SyncInput): List<SyncAction> {
        val provider = input.provider
        val actions = mutableListOf<SyncAction>()
        val targets = input.local.map { Target(it.anime, it, null) } +
            input.tombstones.map { Target(it.anime, null, it) }
        val available = targets.toMutableList()
        val usedLocalIds = mutableSetOf<Long>()
        val usedTombstoneIds = mutableSetOf<Long>()

        for (remote in input.remote) {
            val index = available.indexOfFirst { AnimeMatcher.matches(remote, it.anime, provider) }
            if (index >= 0) {
                val target = available.removeAt(index)
                target.local?.let { usedLocalIds += it.anime.id }
                target.tombstone?.let { usedTombstoneIds += it.tombstone.animeId }
                planWithRemote(input, target, remote, actions)
            } else {
                planUnmatchedRemote(input, remote, actions)
            }
        }

        for (local in input.local) {
            if (local.anime.id !in usedLocalIds) planWithoutRemote(input, local, actions)
        }
        for (tombstone in input.tombstones) {
            if (tombstone.anime.id !in usedTombstoneIds) planDeletedWithoutRemote(input, tombstone, actions)
        }
        return actions
    }

    private fun planWithRemote(
        input: SyncInput,
        target: Target,
        remote: RemoteTrack,
        actions: MutableList<SyncAction>,
    ) {
        val provider = input.provider
        val baseline = input.baselines.firstOrNull { it.animeId == target.anime.id }
        val remoteState = TrackSnapshots.normalize(provider, TrackSnapshots.from(remote))
        val remoteFingerprint = TrackSnapshots.fingerprint(remoteState)
        val remoteChanged = baseline == null || baseline.fingerprint != remoteFingerprint
        val newBaseline = SyncBaseline(provider, target.anime.id, remote.remoteEntryId, remoteFingerprint, input.now)

        val tombstone = target.tombstone
        if (tombstone != null) {
            val dirty = provider in tombstone.tombstone.dirtyProviders
            if (!dirty) {
                actions += SyncAction.NoOp(provider, target.anime.id, baseline)
                return
            }
            if (!remoteChanged) {
                actions += SyncAction.PushDeletion(provider, target.anime.id, remote.remoteAnimeId, remote.remoteEntryId ?: baseline?.remoteEntryId)
                return
            }
            val resolution = resolve(
                input = input,
                reason = SyncConflictReason.LOCAL_DELETED_REMOTE_CHANGED,
                localModifiedAt = tombstone.tombstone.deletedAt,
                remoteModifiedAt = remote.updatedAt,
                localEditOrigin = null,
                localIsDeletion = true,
            )
            when (resolution) {
                ConflictResolution.USE_LOCAL -> actions += SyncAction.PushDeletion(
                    provider, target.anime.id, remote.remoteAnimeId, remote.remoteEntryId ?: baseline?.remoteEntryId,
                )
                ConflictResolution.USE_REMOTE -> actions += SyncAction.ImportRemote(
                    provider, remote.anime ?: target.anime, remote, newBaseline, clearTombstone = true,
                )
                null -> actions += SyncAction.Conflict(
                    provider = provider,
                    animeId = target.anime.id,
                    animeTitle = target.anime.preferredTitle,
                    remoteAnimeId = remote.remoteAnimeId,
                    remoteEntryId = remote.remoteEntryId ?: baseline?.remoteEntryId,
                    reason = SyncConflictReason.LOCAL_DELETED_REMOTE_CHANGED,
                    localExists = false,
                    remoteExists = true,
                    localState = null,
                    remoteState = remoteState,
                    conflictingFields = listOf("entry"),
                )
            }
            return
        }

        val local = target.local ?: return
        val localState = TrackSnapshots.normalize(provider, TrackSnapshots.from(local.entry))
        val localFingerprint = TrackSnapshots.fingerprint(localState)
        val dirty = provider in local.entry.dirtyProviders
        val remoteEntryId = remote.remoteEntryId ?: baseline?.remoteEntryId

        if (dirty) {
            when {
                localFingerprint == remoteFingerprint -> actions += SyncAction.ClearDirty(provider, local.anime.id, newBaseline)
                !remoteChanged -> actions += SyncAction.PushLocal(
                    provider, local.anime.id, local.anime.preferredTitle, remote.remoteAnimeId, remoteEntryId, localState, remoteExists = true,
                )
                else -> resolveAndAct(
                    input = input,
                    local = local,
                    remote = remote,
                    baseline = baseline,
                    localState = localState,
                    remoteState = remoteState,
                    newBaseline = newBaseline,
                    remoteEntryId = remoteEntryId,
                    reason = SyncConflictReason.BOTH_CHANGED,
                    actions = actions,
                )
            }
            return
        }

        when {
            baseline == null && localFingerprint == remoteFingerprint ->
                actions += SyncAction.ClearDirty(provider, local.anime.id, newBaseline)
            baseline == null -> resolveAndAct(
                input = input,
                local = local,
                remote = remote,
                baseline = null,
                localState = localState,
                remoteState = remoteState,
                newBaseline = newBaseline,
                remoteEntryId = remoteEntryId,
                reason = SyncConflictReason.BOTH_CHANGED,
                actions = actions,
            )
            remoteChanged -> actions += SyncAction.PullRemote(provider, local.anime.id, remote.copy(remoteEntryId = remoteEntryId), newBaseline)
            else -> actions += SyncAction.NoOp(provider, local.anime.id, baseline)
        }
    }

    private fun planUnmatchedRemote(input: SyncInput, remote: RemoteTrack, actions: MutableList<SyncAction>) {
        val provider = input.provider
        val anime = remote.anime
        if (anime == null) {
            actions += SyncAction.Conflict(
                provider = provider,
                animeId = 0L,
                animeTitle = "Unknown anime (${remote.remoteAnimeId})",
                remoteAnimeId = remote.remoteAnimeId,
                remoteEntryId = remote.remoteEntryId,
                reason = SyncConflictReason.UNSUPPORTED_PROVIDER_MATCH,
                localExists = false,
                remoteExists = true,
                localState = null,
                remoteState = TrackSnapshots.normalize(provider, TrackSnapshots.from(remote)),
                conflictingFields = emptyList(),
            )
            return
        }
        val remoteState = TrackSnapshots.normalize(provider, TrackSnapshots.from(remote))
        val baseline = SyncBaseline(provider, anime.id, remote.remoteEntryId, TrackSnapshots.fingerprint(remoteState), input.now)
        actions += SyncAction.ImportRemote(provider, anime, remote, baseline)
    }

    private fun planWithoutRemote(input: SyncInput, local: LocalSyncState, actions: MutableList<SyncAction>) {
        val provider = input.provider
        val baseline = input.baselines.firstOrNull { it.animeId == local.anime.id }
        val localState = TrackSnapshots.normalize(provider, TrackSnapshots.from(local.entry))
        val dirty = provider in local.entry.dirtyProviders
        val remoteAnimeId = local.anime.remoteId(provider)

        // Never synced before: a local-only entry is pushed when the provider has a matching anime ID.
        if (baseline == null) {
            if (remoteAnimeId == null) {
                actions += SyncAction.Conflict(
                    provider, local.anime.id, local.anime.preferredTitle, null, null,
                    SyncConflictReason.UNSUPPORTED_PROVIDER_MATCH, true, false,
                    localState, null, listOf("providerId"),
                )
            } else {
                actions += SyncAction.PushLocal(
                    provider, local.anime.id, local.anime.preferredTitle, remoteAnimeId, null, localState, remoteExists = false,
                )
            }
            return
        }

        val reason = if (dirty) SyncConflictReason.REMOTE_DELETED_LOCALLY_CHANGED else SyncConflictReason.REMOTE_DELETED
        val resolution = if (!dirty) {
            when (input.policy) {
                ConflictPolicy.ASK, ConflictPolicy.NEWEST_WINS -> null
                ConflictPolicy.PREFER_LOCAL -> ConflictResolution.USE_LOCAL
                ConflictPolicy.PREFER_REMOTE, ConflictPolicy.PROVIDER_PRIORITY -> ConflictResolution.USE_REMOTE
            }
        } else {
            resolve(input, reason, local.entry.updatedAt, null, local.entry.lastModifiedProvider, localIsDeletion = false)
        }

        when (resolution) {
            ConflictResolution.USE_LOCAL -> {
                if (remoteAnimeId == null) {
                    actions += SyncAction.Conflict(
                        provider, local.anime.id, local.anime.preferredTitle, null, baseline.remoteEntryId,
                        SyncConflictReason.UNSUPPORTED_PROVIDER_MATCH, true, false, localState, null, listOf("providerId"),
                    )
                } else {
                    actions += SyncAction.PushLocal(
                        provider, local.anime.id, local.anime.preferredTitle, remoteAnimeId, baseline.remoteEntryId, localState, remoteExists = false,
                    )
                }
            }
            ConflictResolution.USE_REMOTE -> actions += SyncAction.DeleteLocal(
                provider, local.anime.id, input.connectedProviders - provider,
            )
            null -> actions += SyncAction.Conflict(
                provider = provider,
                animeId = local.anime.id,
                animeTitle = local.anime.preferredTitle,
                remoteAnimeId = remoteAnimeId,
                remoteEntryId = baseline.remoteEntryId,
                reason = reason,
                localExists = true,
                remoteExists = false,
                localState = localState,
                remoteState = null,
                conflictingFields = listOf("entry"),
            )
        }
    }

    private fun planDeletedWithoutRemote(input: SyncInput, state: TombstoneSyncState, actions: MutableList<SyncAction>) {
        val provider = input.provider
        // The remote entry is already gone. Acknowledge the deletion for this provider.
        actions += SyncAction.FinishDeletion(
            provider = provider,
            animeId = state.anime.id,
            remainingDirtyProviders = state.tombstone.dirtyProviders - provider,
        )
    }

    private fun resolveAndAct(
        input: SyncInput,
        local: LocalSyncState,
        remote: RemoteTrack,
        baseline: SyncBaseline?,
        localState: TrackState,
        remoteState: TrackState,
        newBaseline: SyncBaseline,
        remoteEntryId: String?,
        reason: SyncConflictReason,
        actions: MutableList<SyncAction>,
    ) {
        val provider = input.provider
        val resolution = resolve(
            input = input,
            reason = reason,
            localModifiedAt = local.entry.updatedAt,
            remoteModifiedAt = remote.updatedAt,
            localEditOrigin = local.entry.lastModifiedProvider,
            localIsDeletion = false,
        )
        when (resolution) {
            ConflictResolution.USE_LOCAL -> {
                if (local.anime.remoteId(provider) == null) {
                    actions += SyncAction.Conflict(
                        provider, local.anime.id, local.anime.preferredTitle, remote.remoteAnimeId, remoteEntryId,
                        SyncConflictReason.UNSUPPORTED_PROVIDER_MATCH, true, true, localState, remoteState, listOf("providerId"),
                    )
                } else {
                    actions += SyncAction.PushLocal(
                        provider, local.anime.id, local.anime.preferredTitle, remote.remoteAnimeId, remoteEntryId, localState, remoteExists = true,
                    )
                }
            }
            ConflictResolution.USE_REMOTE -> actions += SyncAction.PullRemote(
                provider, local.anime.id, remote.copy(remoteEntryId = remoteEntryId), newBaseline,
            )
            null -> actions += SyncAction.Conflict(
                provider = provider,
                animeId = local.anime.id,
                animeTitle = local.anime.preferredTitle,
                remoteAnimeId = remote.remoteAnimeId,
                remoteEntryId = remoteEntryId,
                reason = reason,
                localExists = true,
                remoteExists = true,
                localState = localState,
                remoteState = remoteState,
                conflictingFields = TrackSnapshots.diffFields(localState, remoteState),
            )
        }
    }

    private fun resolve(
        input: SyncInput,
        reason: SyncConflictReason,
        localModifiedAt: Long,
        remoteModifiedAt: Long?,
        localEditOrigin: Provider?,
        localIsDeletion: Boolean,
    ): ConflictResolution? = when (input.policy) {
        ConflictPolicy.ASK -> null
        ConflictPolicy.PREFER_LOCAL -> ConflictResolution.USE_LOCAL
        ConflictPolicy.PREFER_REMOTE -> ConflictResolution.USE_REMOTE
        ConflictPolicy.NEWEST_WINS -> when {
            localIsDeletion -> if (remoteModifiedAt == null) null else if (remoteModifiedAt > localModifiedAt) ConflictResolution.USE_REMOTE else ConflictResolution.USE_LOCAL
            reason == SyncConflictReason.REMOTE_DELETED || reason == SyncConflictReason.REMOTE_DELETED_LOCALLY_CHANGED -> null
            remoteModifiedAt == null -> null
            remoteModifiedAt > localModifiedAt -> ConflictResolution.USE_REMOTE
            else -> ConflictResolution.USE_LOCAL
        }
        ConflictPolicy.PROVIDER_PRIORITY -> when {
            localIsDeletion -> ConflictResolution.USE_LOCAL
            // A direct user edit has the highest priority.
            localEditOrigin == null -> ConflictResolution.USE_LOCAL
            priorityIndex(input.providerPriority, localEditOrigin) < priorityIndex(input.providerPriority, input.provider) ->
                ConflictResolution.USE_LOCAL
            else -> ConflictResolution.USE_REMOTE
        }
    }

    private fun priorityIndex(priority: List<Provider>, provider: Provider): Int =
        priority.indexOf(provider).let { if (it < 0) priority.size else it }

    /** Compares remote deletion/change timestamps with a tombstone's deletion time. */
    fun latestRemoteTimestamp(remote: RemoteTrack): Long? = remote.updatedAt ?: remote.startDate?.let {
        Instant.EPOCH.plusSeconds(it.toEpochDay() * 86_400L).toEpochMilli()
    }
}