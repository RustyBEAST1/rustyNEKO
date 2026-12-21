package com.rustyneko.app.data.remote

import com.rustyneko.app.core.ProviderException
import com.rustyneko.app.data.remote.anilist.AniListApi
import com.rustyneko.app.data.remote.anilist.AniListClient
import com.rustyneko.app.data.remote.anilist.AniListRemoteDataSource
import com.rustyneko.app.data.remote.kitsu.KitsuApi
import com.rustyneko.app.data.remote.kitsu.KitsuClient
import com.rustyneko.app.data.remote.kitsu.KitsuRemoteDataSource
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class RemoteDataSourcesTest {

    private lateinit var server: MockWebServer
    private lateinit var okHttp: OkHttpClient

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        okHttp = OkHttpClient()
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun `AniListRemoteDataSource parses search response`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "data": {
                    "Page": {
                      "pageInfo": { "currentPage": 1, "hasNextPage": true },
                      "media": [
                        {
                          "id": 1,
                          "idMal": 1,
                          "title": { "romaji": "Cowboy Bebop", "english": "Cowboy Bebop" },
                          "format": "TV",
                          "episodes": 26,
                          "averageScore": 87,
                          "genres": ["Action", "Sci-Fi"],
                          "coverImage": { "large": "https://img.example.com/bebop.jpg" }
                        }
                      ]
                    }
                  }
                }
                """.trimIndent(),
            ),
        )

        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(okHttp)
            .addConverterFactory(NetworkJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AniListApi::class.java)

        val ds = AniListRemoteDataSource(AniListClient(api))
        val page = ds.search("Bebop", page = 1, perPage = 10)
        assertEquals(1, page.items.size)
        assertTrue(page.hasNextPage)
        assertEquals("Cowboy Bebop", page.items.first().preferredTitle)

        val recorded = server.takeRequest()
        val bodyText = recorded.body.readUtf8()
        assertTrue(bodyText.contains("search: \$search"))
        assertTrue(bodyText.contains("\"search\":\"Bebop\""))
    }

    @Test
    fun `KitsuRemoteDataSource handles rate limit error`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(429)
                .setHeader("Retry-After", "30")
                .setBody("""{"errors":[{"title":"Rate limit exceeded"}]}"""),
        )

        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(okHttp)
            .addConverterFactory(NetworkJson.asConverterFactory("application/vnd.api+json".toMediaType()))
            .build()
            .create(KitsuApi::class.java)

        val ds = KitsuRemoteDataSource(KitsuClient(api))
        val result = runCatching { ds.search("Naruto", page = 1, perPage = 10) }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ProviderException)
    }
}
