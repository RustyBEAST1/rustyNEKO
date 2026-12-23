package com.rustyneko.app.data.backup

import android.content.Context
import android.content.ContextWrapper
import com.rustyneko.app.data.local.dao.AchievementDao
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.CollectionDao
import com.rustyneko.app.data.local.dao.JournalDao
import com.rustyneko.app.data.local.dao.LibraryDao
import com.rustyneko.app.data.local.dao.UserPreferencesDao
import com.rustyneko.app.data.local.datastore.KeyValueStore
import com.rustyneko.app.data.local.entity.AchievementEntity
import com.rustyneko.app.data.local.entity.AnimeCollectionEntity
import com.rustyneko.app.data.local.entity.AnimeEntity
import com.rustyneko.app.data.local.entity.AnimeJournalEntity
import com.rustyneko.app.data.local.entity.CollectionEntryEntity
import com.rustyneko.app.data.local.entity.LibraryEntryEntity
import com.rustyneko.app.data.local.entity.LibraryEntryWithAnime
import com.rustyneko.app.data.local.entity.UserPreferencesEntity
import com.rustyneko.app.data.repository.PreferencesRepositoryImpl
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.TrackingStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BackupManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun testContext(): Context = object : ContextWrapper(null) {
        override fun getFilesDir(): File = tempFolder.root
    }

    @Test
    fun `export and restore round trip preserves data and prevents duplicates`() = runBlocking {
        val context = testContext()
        val animeDao = FakeAnimeDao(
            mutableListOf(
                AnimeEntity(
                    id = 1L,
                    anilistId = 1001,
                    title = "Frieren",
                    sourceProvider = Provider.ANILIST,
                    updatedAt = 100L,
                ),
            ),
        )
        val libraryDao = FakeLibraryDao(
            mutableListOf(
                LibraryEntryEntity(
                    id = 1L,
                    animeId = 1L,
                    status = TrackingStatus.COMPLETED,
                    currentEpisode = 28,
                    totalEpisodes = 28,
                    isFavourite = true,
                ),
            ),
        )
        val collectionDao = FakeCollectionDao(
            collections = mutableListOf(AnimeCollectionEntity(id = 1L, name = "Top 10", createdAt = 1L, updatedAt = 1L)),
            entries = mutableListOf(CollectionEntryEntity(collectionId = 1L, animeId = 1L, position = 0, addedAt = 1L)),
        )
        val journalDao = FakeJournalDao(
            mutableListOf(
                AnimeJournalEntity(
                    id = 1L,
                    animeId = 1L,
                    review = "Masterpiece",
                    privateNotes = "Rewatch soon",
                    personalRating = 10.0,
                    createdAt = 50L,
                    updatedAt = 50L,
                ),
            ),
        )
        val achievementDao = FakeAchievementDao(
            mutableListOf(
                AchievementEntity(
                    id = "episodes_100",
                    title = "Century Watcher",
                    description = "Watch 100 eps",
                    unlockedAt = 500L,
                    progress = 100,
                    target = 100,
                ),
            ),
        )
        val prefsRepo = PreferencesRepositoryImpl(FakePrefsDao(), FakeKeyValueStore())
        val manager = BackupManager(
            context = context,
            animeDao = animeDao,
            libraryDao = libraryDao,
            collectionDao = collectionDao,
            journalDao = journalDao,
            achievementDao = achievementDao,
            preferencesRepository = prefsRepo,
        )

        val exported = manager.exportToJson()
        val parsed = manager.parseAndValidate(exported)
        assertTrue(parsed.isSuccess)

        // Restore with overwriteExisting = false should not duplicate existing entries
        val noDupSummary = manager.restoreFromJson(exported, overwriteExisting = false).getOrThrow()
        assertEquals(0, noDupSummary.libraryCount)
        assertEquals(1, noDupSummary.collectionCount)
        assertEquals(0, noDupSummary.journalCount)
        assertEquals(1, libraryDao.getAll().size)
        assertEquals(1, collectionDao.getAllCollections().size)
        assertEquals(1, journalDao.getAll().size)
    }

    @Test
    fun `tampered backup fails checksum verification`() = runBlocking {
        val context = testContext()
        val manager = BackupManager(
            context = context,
            animeDao = FakeAnimeDao(mutableListOf()),
            libraryDao = FakeLibraryDao(mutableListOf()),
            collectionDao = FakeCollectionDao(mutableListOf(), mutableListOf()),
            journalDao = FakeJournalDao(mutableListOf()),
            achievementDao = FakeAchievementDao(mutableListOf()),
            preferencesRepository = PreferencesRepositoryImpl(FakePrefsDao(), FakeKeyValueStore()),
        )
        val exported = manager.exportToJson()
        val tampered = exported.replace("\"schemaVersion\": 2", "\"schemaVersion\": 2").replace(
            "\"showTrailers\": true",
            "\"showTrailers\": false",
        )
        val result = manager.parseAndValidate(tampered)
        assertTrue(result.isFailure)
    }

    private class FakeAnimeDao(val items: MutableList<AnimeEntity>) : AnimeDao {
        override fun observeById(id: Long) = flowOf(items.firstOrNull { it.id == id })
        override suspend fun getById(id: Long) = items.firstOrNull { it.id == id }
        override suspend fun getAll() = items.toList()
        override suspend fun findByAniListId(anilistId: Int) = items.firstOrNull { it.anilistId == anilistId }
        override suspend fun findByMalId(malId: Int) = items.firstOrNull { it.malId == malId }
        override suspend fun findByKitsuId(kitsuId: String) = items.firstOrNull { it.kitsuId == kitsuId }
        override suspend fun findByImdbId(imdbId: String) = items.firstOrNull { it.imdbId == imdbId }
        override suspend fun updateImdbId(animeId: Long, imdbId: String) {}
        override suspend fun findByTitle(title: String) = items.filter { it.title.equals(title, true) }
        override suspend fun upsert(entity: AnimeEntity): Long {
            val id = if (entity.id > 0L) entity.id else (items.maxOfOrNull { it.id } ?: 0L) + 1L
            items.removeAll { it.id == id }
            items.add(entity.copy(id = id))
            return id
        }
    }

    private class FakeLibraryDao(val items: MutableList<LibraryEntryEntity>) : LibraryDao {
        override fun observeAllWithAnime(): Flow<List<LibraryEntryWithAnime>> = flowOf(emptyList())
        override fun observeByAnimeId(animeId: Long): Flow<LibraryEntryWithAnime?> = flowOf(null)
        override suspend fun getByAnimeId(animeId: Long) = items.firstOrNull { it.animeId == animeId }
        override suspend fun getAll() = items.toList()
        override suspend fun getById(id: Long) = items.firstOrNull { it.id == id }
        override suspend fun upsert(entry: LibraryEntryEntity): Long {
            val id = if (entry.id > 0L) entry.id else (items.maxOfOrNull { it.id } ?: 0L) + 1L
            items.removeAll { it.id == id }
            items.add(entry.copy(id = id))
            return id
        }
        override suspend fun deleteByAnimeId(animeId: Long) { items.removeAll { it.animeId == animeId } }
        override suspend fun deleteById(id: Long) { items.removeAll { it.id == id } }
    }

    private class FakeCollectionDao(
        val collections: MutableList<AnimeCollectionEntity>,
        val entries: MutableList<CollectionEntryEntity>,
    ) : CollectionDao {
        override fun observeAllCollections() = flowOf(collections.toList())
        override suspend fun getAllCollections() = collections.toList()
        override suspend fun getCollection(id: Long) = collections.firstOrNull { it.id == id }
        override suspend fun upsertCollection(entity: AnimeCollectionEntity): Long {
            val id = if (entity.id > 0L) entity.id else (collections.maxOfOrNull { it.id } ?: 0L) + 1L
            collections.removeAll { it.id == id }
            collections.add(entity.copy(id = id))
            return id
        }
        override suspend fun deleteCollection(id: Long) { collections.removeAll { it.id == id } }
        override fun observeEntries(collectionId: Long) = flowOf(entries.filter { it.collectionId == collectionId })
        override fun observeAllEntries() = flowOf(entries.toList())
        override suspend fun getEntries(collectionId: Long) = entries.filter { it.collectionId == collectionId }
        override suspend fun getAllEntries() = entries.toList()
        override suspend fun upsertEntry(entry: CollectionEntryEntity) {
            entries.removeAll { it.collectionId == entry.collectionId && it.animeId == entry.animeId }
            entries.add(entry)
        }
        override suspend fun deleteEntry(collectionId: Long, animeId: Long) {}
        override suspend fun deleteEntriesForCollection(collectionId: Long) {}
    }

    private class FakeJournalDao(val items: MutableList<AnimeJournalEntity>) : JournalDao {
        override fun observeAll() = flowOf(items.toList())
        override fun observeForAnime(animeId: Long) = flowOf(items.filter { it.animeId == animeId })
        override suspend fun getAll() = items.toList()
        override suspend fun getById(id: Long) = items.firstOrNull { it.id == id }
        override suspend fun upsert(entity: AnimeJournalEntity): Long {
            val id = if (entity.id > 0L) entity.id else (items.maxOfOrNull { it.id } ?: 0L) + 1L
            items.removeAll { it.id == id }
            items.add(entity.copy(id = id))
            return id
        }
        override suspend fun delete(id: Long) { items.removeAll { it.id == id } }
    }

    private class FakeAchievementDao(val items: MutableList<AchievementEntity>) : AchievementDao {
        override fun observeAll() = flowOf(items.toList())
        override suspend fun getAll() = items.toList()
        override suspend fun upsertAll(entries: List<AchievementEntity>) {
            items.clear()
            items.addAll(entries)
        }
    }

    private class FakePrefsDao : UserPreferencesDao {
        private var entity: UserPreferencesEntity? = UserPreferencesEntity()
        override fun observe() = flowOf(entity)
        override suspend fun get() = entity
        override suspend fun upsert(entity: UserPreferencesEntity) { this.entity = entity }
    }

    private class FakeKeyValueStore : KeyValueStore {
        private val map = mutableMapOf<String, String>()
        override suspend fun get(key: String) = map[key]
        override suspend fun put(key: String, value: String) { map[key] = value }
        override suspend fun remove(key: String) { map.remove(key) }
        override suspend fun removeAll(keys: Collection<String>) { keys.forEach { map.remove(it) } }
    }
}
