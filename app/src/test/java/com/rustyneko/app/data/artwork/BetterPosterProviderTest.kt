package com.rustyneko.app.data.artwork

import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.entity.AnimeEntity
import com.rustyneko.app.data.remote.NetworkJson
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
        val retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient())
            .addConverterFactory(NetworkJson.asConverterFactory("application/json".toMediaType()))
            .build()
        val api = retrofit.create(BetterPosterApi::class.java)
        val cinemeta = retrofit.create(CinemetaApi::class.java)
        fakeDao = FakeAnimeDao()
        cache = PosterCache(fakeDao)
        val imdbIdResolver = ImdbIdResolver(api, cinemeta, cache)
        val provider = BetterPosterProvider(imdbIdResolver)
        val resolver = PosterResolver(cache, provider)
        repository = BetterPosterRepository(fakeDao, cache, resolver)
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun `resolves IMDb ID from TMDB meta links and produces BetterPoster primary plus provider fallback`() = runTest {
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
            posterImage = "https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx154587.jpg",
            sourceProvider = Provider.ANILIST,
        )

        val res = repository.resolvePoster(anime)
        assertEquals("tt22248376", res.imdbId)
        assertEquals("https://btttr.cc/poster-qa/imdb/poster-default/tt22248376.jpg", res.primaryUrl)
        assertEquals("https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx154587.jpg", res.fallbackUrl)
        assertEquals("tt22248376", fakeDao.persistedImdb[101L])

        // Marking BetterPoster URL failed seamlessly switches posterUrl to verified fallback
        repository.markBetterPosterFailed(res.primaryUrl)
        val afterError = repository.resolvePoster(anime)
        assertNull(afterError.primaryUrl)
        assertEquals("https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx154587.jpg", afterError.posterUrl)
    }

    @Test
    fun `falls back to Cinemeta IMDb lookup when BetterPosters search misses`() = runTest {
        server.enqueue(MockResponse().setBody("""{"metas":[]}""")) // topAnime
        server.enqueue(MockResponse().setBody("""{"metas":[]}""")) // comingAnime
        server.enqueue(MockResponse().setBody("""{"metas":[]}""")) // bp-search
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "metas": [
                    {
                      "id": "tt0213338",
                      "type": "series",
                      "name": "Cowboy Bebop",
                      "releaseInfo": "1998",
                      "genres": ["Animation", "Action"]
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )

        val anime = Anime(
            id = 404L,
            title = "Cowboy Bebop",
            releaseYear = 1998,
            format = AnimeFormat.TV,
            sourceProvider = Provider.ANILIST,
        )

        val res = repository.resolvePoster(anime)
        assertEquals("tt0213338", res.imdbId)
        assertEquals("https://btttr.cc/poster-qa/imdb/poster-default/tt0213338.jpg", res.primaryUrl)
    }

    @Test
    fun `rejects wrong-year match and uses verified AniList fallback instead of wrong poster`() = runTest {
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
        server.enqueue(MockResponse().setBody("""{"metas":[]}"""))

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
        assertNull(res.primaryUrl)
        assertEquals("https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx151807.jpg", res.posterUrl)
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
