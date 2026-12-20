package com.rustyneko.app.data.remote.kitsu

import com.rustyneko.app.data.remote.apiCall
import com.rustyneko.app.domain.model.Provider
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

internal interface KitsuApi {
    @GET("api/edge/anime")
    @Headers("Accept: application/vnd.api+json")
    suspend fun animeList(
        @Query("filter[text]") text: String? = null,
        @Query("filter[seasonYear]") year: Int? = null,
        @Query("filter[season]") season: String? = null,
        @Query("sort") sort: String? = null,
        @Query("page[limit]") limit: Int = 20,
        @Query("page[offset]") offset: Int = 0,
        @Query("include") include: String = "categories",
    ): Response<JsonObject>

    @GET("api/edge/trending/anime")
    @Headers("Accept: application/vnd.api+json")
    suspend fun trendingAnime(
        @Query("limit") limit: Int = 20,
    ): Response<JsonObject>

    @GET("api/edge/anime/{id}")
    @Headers("Accept: application/vnd.api+json")
    suspend fun animeDetails(
        @Path("id") id: String,
        @Query("include") include: String = "categories",
    ): Response<JsonObject>

    @GET("api/edge/categories")
    @Headers("Accept: application/vnd.api+json")
    suspend fun categories(
        @Query("page[limit]") limit: Int = 40,
        @Query("sort") sort: String = "-totalMediaCount",
    ): Response<JsonObject>

    @GET("api/edge/users")
    @Headers("Accept: application/vnd.api+json")
    suspend fun currentUser(
        @Header("Authorization") authorization: String,
        @Query("filter[self]") self: Boolean = true,
    ): Response<JsonObject>

    @GET("api/edge/library-entries")
    @Headers("Accept: application/vnd.api+json")
    suspend fun userLibraryEntries(
        @Header("Authorization") authorization: String,
        @Query("filter[userId]") userId: String,
        @Query("filter[kind]") kind: String = "anime",
        @Query("include") include: String = "anime",
        @Query("page[limit]") limit: Int = 50,
        @Query("page[offset]") offset: Int = 0,
    ): Response<JsonObject>

    @POST("api/edge/library-entries")
    @Headers(
        "Accept: application/vnd.api+json",
        "Content-Type: application/vnd.api+json",
    )
    suspend fun createLibraryEntry(
        @Header("Authorization") authorization: String,
        @Body body: JsonObject,
    ): Response<JsonObject>

    @PATCH("api/edge/library-entries/{id}")
    @Headers(
        "Accept: application/vnd.api+json",
        "Content-Type: application/vnd.api+json",
    )
    suspend fun updateLibraryEntry(
        @Header("Authorization") authorization: String,
        @Path("id") entryId: String,
        @Body body: JsonObject,
    ): Response<JsonObject>

    @DELETE("api/edge/library-entries/{id}")
    @Headers("Accept: application/vnd.api+json")
    suspend fun deleteLibraryEntry(
        @Header("Authorization") authorization: String,
        @Path("id") entryId: String,
    ): Response<Unit>
}

@Singleton
class KitsuClient @Inject internal constructor(
    private val api: KitsuApi,
) {
    suspend fun search(query: String, limit: Int, offset: Int): JsonObject =
        apiCall(Provider.KITSU) {
            api.animeList(text = query, limit = limit, offset = offset)
        }

    suspend fun trending(limit: Int): JsonObject =
        apiCall(Provider.KITSU) {
            api.trendingAnime(limit = limit)
        }

    suspend fun popular(limit: Int, offset: Int): JsonObject =
        apiCall(Provider.KITSU) {
            api.animeList(sort = "-userCount", limit = limit, offset = offset)
        }

    suspend fun seasonal(year: Int, season: String, limit: Int, offset: Int): JsonObject =
        apiCall(Provider.KITSU) {
            api.animeList(
                year = year,
                season = season,
                sort = "-userCount",
                limit = limit,
                offset = offset,
            )
        }

    suspend fun details(id: String): JsonObject =
        apiCall(Provider.KITSU) {
            api.animeDetails(id)
        }

    suspend fun categories(): JsonObject =
        apiCall(Provider.KITSU) {
            api.categories()
        }

    suspend fun currentUser(accessToken: String): JsonObject =
        apiCall(Provider.KITSU) {
            api.currentUser("Bearer $accessToken")
        }

    suspend fun userLibraryEntries(accessToken: String, userId: String, offset: Int, limit: Int = 50): JsonObject =
        apiCall(Provider.KITSU) {
            api.userLibraryEntries("Bearer $accessToken", userId = userId, limit = limit, offset = offset)
        }

    suspend fun createLibraryEntry(accessToken: String, body: JsonObject): JsonObject =
        apiCall(Provider.KITSU) {
            api.createLibraryEntry("Bearer $accessToken", body)
        }

    suspend fun updateLibraryEntry(accessToken: String, entryId: String, body: JsonObject): JsonObject =
        apiCall(Provider.KITSU) {
            api.updateLibraryEntry("Bearer $accessToken", entryId, body)
        }

    suspend fun deleteLibraryEntry(accessToken: String, entryId: String) {
        apiCall(Provider.KITSU) {
            api.deleteLibraryEntry("Bearer $accessToken", entryId)
        }
    }
}
