package com.rustyneko.app.data.repository

import com.rustyneko.app.data.local.dao.JournalDao
import com.rustyneko.app.data.local.entity.AnimeJournalEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JournalRepository @Inject constructor(
    private val journalDao: JournalDao,
) {
    fun observeAll(): Flow<List<AnimeJournalEntity>> = journalDao.observeAll()

    fun observeForAnime(animeId: Long): Flow<List<AnimeJournalEntity>> = journalDao.observeForAnime(animeId)

    suspend fun getAll(): List<AnimeJournalEntity> = journalDao.getAll()

    suspend fun upsert(
        animeId: Long,
        id: Long = 0L,
        review: String,
        privateNotes: String,
        personalRating: Double?,
        favouriteCharacters: String,
        memorableMoments: String,
        favouriteEpisodes: String,
    ): Long {
        val now = System.currentTimeMillis()
        val existing = if (id > 0L) journalDao.getById(id) else null
        val entity = AnimeJournalEntity(
            id = existing?.id ?: 0L,
            animeId = animeId,
            review = review.trim(),
            privateNotes = privateNotes.trim(),
            personalRating = personalRating?.coerceIn(0.0, 10.0),
            favouriteCharacters = favouriteCharacters.trim(),
            memorableMoments = memorableMoments.trim(),
            favouriteEpisodes = favouriteEpisodes.trim(),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        return journalDao.upsert(entity)
    }

    suspend fun delete(id: Long) {
        journalDao.delete(id)
    }
}
