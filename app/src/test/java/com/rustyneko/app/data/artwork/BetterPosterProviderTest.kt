package com.rustyneko.app.data.artwork

import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.entity.AnimeEntity
import com.rustyneko.app.data.remote.NetworkJson
import com.rustyneko.app.domain.artwork.ArtworkResolver
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeFormat
import com.rustyneko.app.domain.model.Provider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class BetterPosterProviderTest {

    private lateinit var server: MockWebServer
    private lateinit var fakeDao: FakeAnimeDao
    private lateinit var cache: PosterCache
    private lateinit var repository: BetterPosterRepository

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient())
            .addConverterFactory(NetworkJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(BetterPosterApi::class.java)
        fakeDao = FakeAnimeDao()
        cache = PosterCache(fakeDao)
        val imdbIdResolver = ImdbIdResolver(api, cache)
        val provider = BetterPosterProvider(imdbIdResolver)
        val resolver = PosterResolver(cache, provider)
        repository = BetterPosterRepository(fakeDao, cache, resolver)
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun `resolves IMDb ID from TMDB meta links and produces exclusive poster-qa URL`() = runTest {
        server.enqueue(MockResponse().setBody("""{"metas":[]}"""))
        server.enqueue(MockResponse().setBody("""{"metas":[]}"""))
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "metas": [
                    {
                      "id": "tmdb:209867",
                      "type": "series",
                      "name": "Frieren: Beyond Journey's End",
                      "releaseInfo": "2023"
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "meta": {
                    "id": "tmdb:209867",
                    "type": "series",
                    "name": "Frieren: Beyond Journey's End",
                    "links": [
                      { "name": "8.9", "category": "imdb", "url": "https://imdb.com/title/tt22248376" }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )

        val anime = Anime(
            id = 101L,
            title = "Sousou no Frieren",
            englishTitle = "Frieren: Beyond Journey's End",
            releaseYear = 2023,
            format = AnimeFormat.TV,
            sourceProvider = Provider.ANILIST,
        )

        val res = repository.resolvePoster(anime)
        assertEquals("tt22248376", res.imdbId)
        assertEquals("https://btttr.cc/poster-qa/imdb/poster-default/tt22248376.jpg", res.posterUrl)
        assertEquals("tt22248376", fakeDao.persistedImdb[101L])

        // Second call uses in-memory cache without additional HTTP requests
        val cached = repository.resolvePoster(anime)
        assertEquals(res, cached)
        assertEquals(4, server.requestCount)
    }

    @Test
    fun `rejects wrong-year match and never falls back to AniList poster`() = runTest {
        server.enqueue(MockResponse().setBody("""{"metas":[]}"""))
        server.enqueue(MockResponse().setBody("""{"metas":[]}"""))
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "metas": [
                    {
                      "id": "tt0000001",
                      "type": "series",
                      "name": "Unrelated Show",
                      "releaseInfo": "1995"
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )

        val anime = Anime(
            id = 202L,
            title = "Solo Leveling",
            releaseYear = 2024,
            format = AnimeFormat.TV,
            posterImage = "https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx151807.jpg",
            sourceProvider = Provider.ANILIST,
        )

        val res = repository.resolvePoster(anime)
        assertNull(res.imdbId)
        assertNull(res.posterUrl)

        val resolved = ArtworkResolver().resolve(anime)
        assertNull(resolved.poster)
        assertTrue(resolved.usePosterFallback)
    }

    @Test
    fun `network failure returns null posterUrl gracefully without falling back to other providers`() = runTest {
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(503))

        val anime = Anime(
            id = 303L,
            title = "Cowboy Bebop",
            releaseYear = 1998,
            posterImage = "https://cdn.myanimelist.net/images/anime/4/19644l.jpg",
            sourceProvider = Provider.MYANIMELIST,
        )

        val res = repository.resolvePoster(anime)
        assertNull(res.posterUrl)
    }

    private class FakeAnimeDao : AnimeDao {
        val persistedImdb = mutableMapOf<Long, String>()

        override fun observeById(id: Long): Flow<AnimeEntity?> = flowOf(null)
        override suspend fun getById(id: Long): AnimeEntity? = null
        override suspend fun getAll(): List<AnimeEntity> = emptyList()
        override suspend fun findByAniListId(anilistId: Int): AnimeEntity? = null
        override suspend fun findByMalId(malId: Int): AnimeEntity? = null
        override suspend fun findByKitsuId(kitsuId: String): AnimeEntity? = null
        override suspend fun findByImdbId(imdbId: String): AnimeEntity? = null
        override suspend fun updateImdbId(animeId: Long, imdbId: String) {
            persistedImdb[animeId] = imdbId
        }
        override suspend fun findByTitle(title: String): List<AnimeEntity> = emptyList()
        override suspend fun upsert(entity: AnimeEntity): Long = entity.id
    }
}
