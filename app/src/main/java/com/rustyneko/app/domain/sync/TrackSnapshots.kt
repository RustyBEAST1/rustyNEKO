package com.rustyneko.app.domain.sync

import com.rustyneko.app.domain.model.LibraryEntry
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.ProviderCapabilitiesRegistry
import com.rustyneko.app.domain.model.RemoteTrack
import com.rustyneko.app.domain.model.TrackState
import java.security.MessageDigest
import kotlin.math.roundToInt

/** Converts tracking data between local and provider-normalized forms and fingerprints it. */
object TrackSnapshots {
    fun from(entry: LibraryEntry): TrackState = TrackState(
        status = entry.status,
        progress = entry.currentEpisode,
        rating = entry.personalRating,
        isFavourite = entry.isFavourite,
        startDate = entry.startDate,
        finishDate = entry.finishDate,
        notes = entry.notes,
    )

    fun from(remote: RemoteTrack): TrackState = TrackState(
        status = remote.status,
        progress = remote.progress,
        rating = remote.rating,
        isFavourite = remote.isFavourite,
        startDate = remote.startDate,
        finishDate = remote.finishDate,
        notes = remote.notes,
    )

    /**
     * Rounds or clears fields the provider cannot represent. This is the value that can actually
     * be written remotely and is therefore what sync fingerprints compare.
     */
    fun normalize(provider: Provider, state: TrackState): TrackState {
        val capabilities = ProviderCapabilitiesRegistry.of(provider)
        val rawRating = state.rating?.coerceIn(0.0, 10.0)
        val rating = when {
            rawRating == null || !capabilities.supportsRatingSync -> null
            provider == Provider.MYANIMELIST -> rawRating.roundToInt().coerceIn(1, 10).toDouble()
            provider == Provider.KITSU -> ((rawRating * 2.0).roundToInt().coerceIn(2, 20)) / 2.0
            else -> (rawRating * 10.0).roundToInt().coerceIn(0, 100) / 10.0
        }
        return state.copy(
            progress = state.progress.coerceAtLeast(0),
            rating = rating,
            isFavourite = if (capabilities.supportsFavouritesSync) state.isFavourite else false,
            startDate = state.startDate.takeIf { capabilities.supportsStartDateSync },
            finishDate = state.finishDate.takeIf { capabilities.supportsFinishDateSync },
            notes = if (capabilities.supportsNotesSync) state.notes.trim() else "",
        )
    }

    fun fingerprint(state: TrackState): String {
        val canonical = buildString {
            append(state.status.name).append('|')
            append(state.progress).append('|')
            append(state.rating?.let { "%.2f".format(java.util.Locale.US, it) } ?: "").append('|')
            append(state.isFavourite).append('|')
            append(state.startDate?.toString() ?: "").append('|')
            append(state.finishDate?.toString() ?: "").append('|')
            append(state.notes)
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun diffFields(first: TrackState, second: TrackState): List<String> = buildList {
        if (first.status != second.status) add("status")
        if (first.progress != second.progress) add("progress")
        if (first.rating != second.rating) add("rating")
        if (first.isFavourite != second.isFavourite) add("isFavourite")
        if (first.startDate != second.startDate) add("startDate")
        if (first.finishDate != second.finishDate) add("finishDate")
        if (first.notes.trim() != second.notes.trim()) add("notes")
    }
}