package com.rustyneko.app.domain.achievements

import com.rustyneko.app.data.local.dao.AchievementDao
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.LibraryDao
import com.rustyneko.app.data.local.entity.AchievementEntity
import com.rustyneko.app.data.local.entity.AnimeEntity
import com.rustyneko.app.data.local.entity.LibraryEntryEntity
import com.rustyneko.app.domain.model.TrackingStatus
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AchievementEvaluator @Inject constructor(
    private val libraryDao: LibraryDao,
    private val animeDao: AnimeDao,
    private val achievementDao: AchievementDao,
) {
    fun observeAchievements(): Flow<List<AchievementEntity>> = achievementDao.observeAll()

    suspend fun refreshAchievements(): List<AchievementEntity> {
        val entries = libraryDao.getAll()
        val animeMap = animeDao.getAll().associateBy { it.id }
        val existingMap = achievementDao.getAll().associateBy { it.id }
        val evaluated = evaluate(
            entries = entries,
            animeMap = animeMap,
            existingMap = existingMap,
            nowEpochMs = System.currentTimeMillis(),
            currentYear = LocalDate.now().year,
        )
        achievementDao.upsertAll(evaluated)
        return evaluated
    }

    fun evaluate(
        entries: List<LibraryEntryEntity>,
        animeMap: Map<Long, AnimeEntity>,
        existingMap: Map<String, AchievementEntity>,
        nowEpochMs: Long = System.currentTimeMillis(),
        currentYear: Int = LocalDate.now().year,
    ): List<AchievementEntity> {
        val totalEpisodes = entries.sumOf { it.currentEpisode.coerceAtLeast(0) }
        val completedEntries = entries.filter { it.status == TrackingStatus.COMPLETED }
        val completedCount = completedEntries.size

        val distinctGenres = entries
            .flatMap { animeMap[it.animeId]?.genres.orEmpty() }
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
            .size

        val hasLongRunner = completedEntries.any { entry ->
            val total = entry.totalEpisodes ?: animeMap[entry.animeId]?.episodeCount ?: 0
            total >= 50
        }

        val completedThisYear = completedEntries.count { entry ->
            val finishYear = entry.finishDate?.year ?: if (entry.updatedAt > 0L) {
                Instant.ofEpochMilli(entry.updatedAt).atZone(ZoneId.systemDefault()).year
            } else {
                null
            }
            finishYear == currentYear
        }

        val specs = listOf(
            AchievementSpec(
                id = "episodes_100",
                title = "Century Watcher",
                description = "Watch 100 episodes across your anime library.",
                progress = totalEpisodes,
                target = 100,
            ),
            AchievementSpec(
                id = "episodes_500",
                title = "Marathon Veteran",
                description = "Watch 500 episodes across your anime library.",
                progress = totalEpisodes,
                target = 500,
            ),
            AchievementSpec(
                id = "completed_10",
                title = "Dedicated Fan",
                description = "Complete 10 anime series or films.",
                progress = completedCount,
                target = 10,
            ),
            AchievementSpec(
                id = "completed_50",
                title = "Seasoned Otaku",
                description = "Complete 50 anime series or films.",
                progress = completedCount,
                target = 50,
            ),
            AchievementSpec(
                id = "genres_10",
                title = "Genre Explorer",
                description = "Track anime spanning 10 distinct genres.",
                progress = distinctGenres,
                target = 10,
            ),
            AchievementSpec(
                id = "long_runner",
                title = "Long-Runner Conqueror",
                description = "Complete a series with 50 or more episodes.",
                progress = if (hasLongRunner) 1 else 0,
                target = 1,
            ),
            AchievementSpec(
                id = "yearly_12",
                title = "Year in Anime",
                description = "Complete 12 anime during $currentYear.",
                progress = completedThisYear,
                target = 12,
            ),
        )

        return specs.map { spec ->
            val clampedProgress = spec.progress.coerceIn(0, spec.target)
            val existing = existingMap[spec.id]
            val unlockedAt = when {
                existing?.unlockedAt != null -> existing.unlockedAt
                clampedProgress >= spec.target -> nowEpochMs
                else -> null
            }
            AchievementEntity(
                id = spec.id,
                title = spec.title,
                description = spec.description,
                unlockedAt = unlockedAt,
                progress = clampedProgress,
                target = spec.target,
            )
        }
    }

    private data class AchievementSpec(
        val id: String,
        val title: String,
        val description: String,
        val progress: Int,
        val target: Int,
    )
}
