package com.rustyneko.app.domain.achievements

import com.rustyneko.app.data.local.entity.AchievementEntity
import com.rustyneko.app.data.local.entity.AnimeEntity
import com.rustyneko.app.data.local.entity.LibraryEntryEntity
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.TrackingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class AchievementEvaluatorTest {

    private val evaluator = AchievementEvaluator(
        libraryDao = FakeLibraryDao(),
        animeDao = FakeAnimeDao(),
        achievementDao = FakeAchievementDao(),
    )

    @Test
    fun `unlocks milestones when thresholds met and preserves existing unlock timestamps`() {
        val animeMap = (1L..12L).associateWith { id ->
            AnimeEntity(
                id = id,
                title = "Anime $id",
                genres = listOf("Genre$id"),
                episodeCount = if (id == 1L) 64 else 12,
                sourceProvider = Provider.ANILIST,
                updatedAt = 1000L,
            )
        }
        val entries = (1L..12L).map { id ->
            LibraryEntryEntity(
                id = id,
                animeId = id,
                status = TrackingStatus.COMPLETED,
                currentEpisode = if (id == 1L) 64 else 12,
                totalEpisodes = if (id == 1L) 64 else 12,
                finishDate = LocalDate.of(2026, 5, 1),
                updatedAt = 2000L,
            )
        }
        val existingMap = mapOf(
            "episodes_100" to AchievementEntity(
                id = "episodes_100",
                title = "Century Watcher",
                description = "",
                unlockedAt = 123456L,
                progress = 100,
                target = 100,
            ),
        )

        val result = evaluator.evaluate(
            entries = entries,
            animeMap = animeMap,
            existingMap = existingMap,
            nowEpochMs = 999999L,
            currentYear = 2026,
        ).associateBy { it.id }

        // Preserved original unlockedAt instead of overwriting with 999999L
        assertEquals(123456L, result.getValue("episodes_100").unlockedAt)
        // Newly unlocked milestones get nowEpochMs
        assertEquals(999999L, result.getValue("completed_10").unlockedAt)
        assertEquals(999999L, result.getValue("genres_10").unlockedAt)
        assertEquals(999999L, result.getValue("long_runner").unlockedAt)
        assertEquals(999999L, result.getValue("yearly_12").unlockedAt)
        // Still locked milestones remain null
        assertNull(result.getValue("episodes_500").unlockedAt)
        assertNotNull(result.getValue("episodes_500").progress)
        assertEquals(196, result.getValue("episodes_500").progress)
    }

    private class FakeLibraryDao : com.rustyneko.app.data.local.dao.LibraryDao {
        override fun observeAllWithAnime() = throw UnsupportedOperationException()
        override fun observeByAnimeId(animeId: Long) = throw UnsupportedOperationException()
        override suspend fun getByAnimeId(animeId: Long) = null
        override suspend fun getAll() = emptyList<LibraryEntryEntity>()
        override suspend fun getById(id: Long) = null
        override suspend fun upsert(entry: LibraryEntryEntity) = 0L
        override suspend fun deleteByAnimeId(animeId: Long) {}
        override suspend fun deleteById(id: Long) {}
    }

    private class FakeAnimeDao : com.rustyneko.app.data.local.dao.AnimeDao {
        override fun observeById(id: Long) = throw UnsupportedOperationException()
        override suspend fun getById(id: Long) = null
        override suspend fun getAll() = emptyList<AnimeEntity>()
        override suspend fun findByAniListId(anilistId: Int) = null
        override suspend fun findByMalId(malId: Int) = null
        override suspend fun findByKitsuId(kitsuId: String) = null
        override suspend fun findByImdbId(imdbId: String) = null
        override suspend fun updateImdbId(animeId: Long, imdbId: String) {}
        override suspend fun findByTitle(title: String) = emptyList<AnimeEntity>()
        override suspend fun upsert(entity: AnimeEntity) = 0L
    }

    private class FakeAchievementDao : com.rustyneko.app.data.local.dao.AchievementDao {
        override fun observeAll() = throw UnsupportedOperationException()
        override suspend fun getAll() = emptyList<AchievementEntity>()
        override suspend fun upsertAll(entries: List<AchievementEntity>) {}
    }
}
