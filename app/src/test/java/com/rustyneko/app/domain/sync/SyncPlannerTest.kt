package com.rustyneko.app.domain.sync

import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.ConflictPolicy
import com.rustyneko.app.domain.model.LibraryEntry
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.RemoteTrack
import com.rustyneko.app.domain.model.SyncBaseline
import com.rustyneko.app.domain.model.SyncConflictReason
import com.rustyneko.app.domain.model.TrackingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPlannerTest {

    private val planner = SyncPlanner()

    private fun sampleAnime(id: Long = 1L, anilistId: Int = 100, malId: Int = 200): Anime = Anime(
        id = id,
        anilistId = anilistId,
        malId = malId,
        title = "Frieren: Beyond Journey's End",
        episodeCount = 28,
        sourceProvider = Provider.ANILIST,
    )

    private fun sampleRemoteTrack(
        anime: Anime = sampleAnime(id = 0L),
        status: TrackingStatus = TrackingStatus.WATCHING,
        progress: Int = 12,
        rating: Double? = 9.0,
    ): RemoteTrack = RemoteTrack(
        provider = Provider.ANILIST,
        remoteAnimeId = "100",
        remoteEntryId = "entry-100",
        anime = anime,
        status = status,
        progress = progress,
        rating = rating,
        updatedAt = 2_000L,
    )

    @Test
    fun `imports remote entry when not present locally`() {
        val actions = planner.plan(
            SyncInput(
                provider = Provider.ANILIST,
                connectedProviders = setOf(Provider.ANILIST),
                local = emptyList(),
                tombstones = emptyList(),
                remote = listOf(sampleRemoteTrack()),
                baselines = emptyList(),
                policy = ConflictPolicy.ASK,
                providerPriority = listOf(Provider.ANILIST),
                now = 3_000L,
            ),
        )

        assertEquals(1, actions.size)
        assertTrue(actions.first() is SyncAction.ImportRemote)
    }

    @Test
    fun `pushes local dirty entry when remote has not changed`() {
        val anime = sampleAnime()
        val baselineState = TrackSnapshots.from(
            LibraryEntry(animeId = 1L, status = TrackingStatus.WATCHING, currentEpisode = 5),
        )
        val baseline = SyncBaseline(
            provider = Provider.ANILIST,
            animeId = 1L,
            remoteEntryId = "entry-100",
            fingerprint = TrackSnapshots.fingerprint(TrackSnapshots.normalize(Provider.ANILIST, baselineState)),
            syncedAt = 1_000L,
        )
        val localEntry = LibraryEntry(
            id = 10L,
            animeId = 1L,
            status = TrackingStatus.WATCHING,
            currentEpisode = 8,
            dirtyProviders = setOf(Provider.ANILIST),
        )
        val remoteTrack = sampleRemoteTrack(progress = 5, rating = null)

        val actions = planner.plan(
            SyncInput(
                provider = Provider.ANILIST,
                connectedProviders = setOf(Provider.ANILIST),
                local = listOf(LocalSyncState(anime, localEntry)),
                tombstones = emptyList(),
                remote = listOf(remoteTrack),
                baselines = listOf(baseline),
                policy = ConflictPolicy.ASK,
                providerPriority = listOf(Provider.ANILIST),
                now = 3_000L,
            ),
        )

        assertEquals(1, actions.size)
        assertTrue(actions.first() is SyncAction.PushLocal)
    }

    @Test
    fun `creates conflict when both local and remote changed under ASK policy`() {
        val anime = sampleAnime()
        val baselineState = TrackSnapshots.from(
            LibraryEntry(animeId = 1L, status = TrackingStatus.WATCHING, currentEpisode = 5),
        )
        val baseline = SyncBaseline(
            provider = Provider.ANILIST,
            animeId = 1L,
            remoteEntryId = "entry-100",
            fingerprint = TrackSnapshots.fingerprint(TrackSnapshots.normalize(Provider.ANILIST, baselineState)),
            syncedAt = 1_000L,
        )
        val localEntry = LibraryEntry(
            id = 10L,
            animeId = 1L,
            status = TrackingStatus.WATCHING,
            currentEpisode = 9,
            dirtyProviders = setOf(Provider.ANILIST),
        )
        val remoteTrack = sampleRemoteTrack(progress = 14, rating = 9.0)

        val actions = planner.plan(
            SyncInput(
                provider = Provider.ANILIST,
                connectedProviders = setOf(Provider.ANILIST),
                local = listOf(LocalSyncState(anime, localEntry)),
                tombstones = emptyList(),
                remote = listOf(remoteTrack),
                baselines = listOf(baseline),
                policy = ConflictPolicy.ASK,
                providerPriority = listOf(Provider.ANILIST),
                now = 3_000L,
            ),
        )

        assertEquals(1, actions.size)
        val conflict = actions.first() as SyncAction.Conflict
        assertEquals(SyncConflictReason.BOTH_CHANGED, conflict.reason)
        assertTrue("progress" in conflict.conflictingFields)
    }

    @Test
    fun `matches anime across providers by external id and normalized title`() {
        val local = sampleAnime(id = 42L, anilistId = 100, malId = 52991)
        val remoteByMal = RemoteTrack(
            provider = Provider.MYANIMELIST,
            remoteAnimeId = "52991",
            remoteEntryId = "52991",
            anime = Anime(malId = 52991, title = "Sousou no Frieren", sourceProvider = Provider.MYANIMELIST),
            status = TrackingStatus.WATCHING,
            progress = 10,
        )
        assertTrue(AnimeMatcher.matches(remoteByMal, local, Provider.MYANIMELIST))
    }
}
