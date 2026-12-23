package com.rustyneko.app.data.repository

import androidx.compose.runtime.Immutable
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.CollectionDao
import com.rustyneko.app.data.local.entity.AnimeCollectionEntity
import com.rustyneko.app.data.local.entity.CollectionEntryEntity
import com.rustyneko.app.data.local.mapper.toDomain
import com.rustyneko.app.domain.model.Anime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Immutable
data class AnimeCollectionSummary(
    val id: Long,
    val name: String,
    val description: String,
    val itemCount: Int,
    val updatedAt: Long,
)

@Immutable
data class CollectionEntryUi(
    val anime: Anime,
    val position: Int,
    val addedAt: Long,
)

@Singleton
class CollectionRepository @Inject constructor(
    private val collectionDao: CollectionDao,
    private val animeDao: AnimeDao,
) {
    private val mutex = Mutex()

    fun observeCollections(): Flow<List<AnimeCollectionSummary>> =
        combine(
            collectionDao.observeAllCollections(),
            collectionDao.observeAllEntries(),
        ) { collections, entries ->
            val counts = entries.groupingBy { it.collectionId }.eachCount()
            collections.map { col ->
                AnimeCollectionSummary(
                    id = col.id,
                    name = col.name,
                    description = col.description,
                    itemCount = counts[col.id] ?: 0,
                    updatedAt = col.updatedAt,
                )
            }
        }.flowOn(Dispatchers.Default)

    fun observeCollectionItems(collectionId: Long): Flow<List<CollectionEntryUi>> =
        collectionDao.observeEntries(collectionId)
            .map { entries ->
                entries.mapNotNull { entry ->
                    val anime = animeDao.getById(entry.animeId)?.toDomain() ?: return@mapNotNull null
                    CollectionEntryUi(anime = anime, position = entry.position, addedAt = entry.addedAt)
                }
            }
            .flowOn(Dispatchers.Default)

    fun observeAnimeCollectionIds(animeId: Long): Flow<Set<Long>> =
        collectionDao.observeAllEntries()
            .map { entries -> entries.filter { it.animeId == animeId }.map { it.collectionId }.toSet() }
            .flowOn(Dispatchers.Default)

    suspend fun createCollection(name: String, description: String = ""): Long = mutex.withLock {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return 0L
        val now = System.currentTimeMillis()
        collectionDao.upsertCollection(
            AnimeCollectionEntity(
                name = cleanName,
                description = description.trim(),
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun renameCollection(id: Long, name: String, description: String) = mutex.withLock {
        val existing = collectionDao.getCollection(id) ?: return@withLock
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return@withLock
        collectionDao.upsertCollection(
            existing.copy(
                name = cleanName,
                description = description.trim(),
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteCollection(id: Long) = mutex.withLock {
        collectionDao.deleteEntriesForCollection(id)
        collectionDao.deleteCollection(id)
    }

    suspend fun addAnime(collectionId: Long, animeId: Long) = mutex.withLock {
        if (collectionId <= 0L || animeId <= 0L) return@withLock
        val existing = collectionDao.getEntries(collectionId)
        if (existing.any { it.animeId == animeId }) return@withLock
        val nextPos = (existing.maxOfOrNull { it.position } ?: -1) + 1
        val now = System.currentTimeMillis()
        collectionDao.upsertEntry(
            CollectionEntryEntity(
                collectionId = collectionId,
                animeId = animeId,
                position = nextPos,
                addedAt = now,
            ),
        )
        collectionDao.getCollection(collectionId)?.let { col ->
            collectionDao.upsertCollection(col.copy(updatedAt = now))
        }
    }

    suspend fun removeAnime(collectionId: Long, animeId: Long) = mutex.withLock {
        collectionDao.deleteEntry(collectionId, animeId)
        collectionDao.getCollection(collectionId)?.let { col ->
            collectionDao.upsertCollection(col.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun moveEntry(collectionId: Long, animeId: Long, delta: Int) = mutex.withLock {
        val entries = collectionDao.getEntries(collectionId).toMutableList()
        val idx = entries.indexOfFirst { it.animeId == animeId }
        if (idx == -1) return@withLock
        val targetIdx = (idx + delta).coerceIn(0, entries.lastIndex)
        if (idx == targetIdx) return@withLock
        val moved = entries.removeAt(idx)
        entries.add(targetIdx, moved)
        entries.forEachIndexed { index, entry ->
            if (entry.position != index) {
                collectionDao.upsertEntry(entry.copy(position = index))
            }
        }
        collectionDao.getCollection(collectionId)?.let { col ->
            collectionDao.upsertCollection(col.copy(updatedAt = System.currentTimeMillis()))
        }
    }
}
