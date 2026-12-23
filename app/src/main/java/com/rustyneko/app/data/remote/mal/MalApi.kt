package com.rustyneko.app.data.remote.mal

import android.util.Log
import com.rustyneko.app.core.ApiConfig
import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.ProviderException
import com.rustyneko.app.data.remote.apiCall
import com.rustyneko.app.domain.model.Provider
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.DELETE
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

internal interface MalApi {
    @GET("v2/anime")
    suspend fun searchAnime(
        @Header("X-MAL-CLIENT-ID") clientId: String,
        @Query("q") query: String,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
        @Query("fields") fields: String = DEFAULT_FIELDS,
    ): Response<JsonObject>

    @GET("v2/anime/{anime_id}")
    suspend fun animeDetails(
        @Header("X-MAL-CLIENT-ID") clientId: String,
        @Path("anime_id") animeId: Int,
        @Query("fields") fields: String = DETAIL_FIELDS,
    ): Response<JsonObject>

    @GET("v2/anime/ranking")
    suspend fun ranking(
        @Header("X-MAL-CLIENT-ID") clientId: String,
        @Query("ranking_type") rankingType: String,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
        @Query("fields") fields: String = DEFAULT_FIELDS,
    ): Response<JsonObject>

    @GET("v2/anime/season/{year}/{season}")
    suspend fun seasonal(
        @Header("X-MAL-CLIENT-ID") clientId: String,
        @Path("year") year: Int,
        @Path("season") season: String,
        @Query("sort") sort: String = "anime_num_list_users",
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
        @Query("fields") fields: String = DEFAULT_FIELDS,
    ): Response<JsonObject>

    @GET("v2/users/@me")
    suspend fun currentUser(
        @Header("Authorization") authorization: String,
    ): Response<JsonObject>

    @GET("v2/users/@me/animelist")
    suspend fun userAnimeList(
        @Header("Authorization") authorization: String,
        @Query("fields") fields: String = "list_status,num_episodes,main_picture,alternative_titles,mean,media_type,status,start_season,genres,studios,synopsis",
        @Query("limit") limit: Int = 100,
        @Query("offset") offset: Int = 0,
        @Query("nsfw") nsfw: Boolean = true,
    ): Response<JsonObject>

    @FormUrlEncoded
    @PATCH("v2/anime/{anime_id}/my_list_status")
    suspend fun updateListStatus(
        @Header("Authorization") authorization: String,
        @Path("anime_id") animeId: Int,
        @FieldMap fields: Map<String, String>,
    ): Response<JsonObject>

    @DELETE("v2/anime/{anime_id}/my_list_status")
    suspend fun deleteListStatus(
        @Header("Authorization") authorization: String,
        @Path("anime_id") animeId: Int,
    ): Response<Unit>

    companion object {
        const val DEFAULT_FIELDS =
            "id,title,main_picture,alternative_titles,start_date,synopsis,mean,media_type,status,genres,num_episodes,start_season,studios"
        const val DETAIL_FIELDS =
            "$DEFAULT_FIELDS,pictures,related_anime{node{id,title,alternative_titles,media_type,num_episodes,start_season,mean},relation_type_formatted}"
    }
}

@Singleton
class MalClient @Inject internal constructor(
    private val api: MalApi,
) {
    private fun requireClientId(): String {
        val id = ApiConfig.malClientId
        if (id.isEmpty()) {
            Log.w(TAG, "MAL Client ID missing: set MAL_CLIENT_ID or RUSTYNEKO_MAL_CLIENT_ID in secrets.properties / local.properties / env.")
            throw ProviderException(
                AppError.Configuration(
                    provider = Provider.MYANIMELIST,
                    detail = "MyAnimeList requires a Client ID in local configuration. Try AniList or Kitsu in the meantime.",
                ),
            )
        }
        return id
    }

    companion object {
        private const val TAG = "MalClient"
    }

    suspend fun search(query: String, limit: Int, offset: Int): JsonObject =
        apiCall(Provider.MYANIMELIST) {
            api.searchAnime(requireClientId(), query, limit, offset)
        }

    suspend fun details(animeId: Int): JsonObject =
        apiCall(Provider.MYANIMELIST) {
            api.animeDetails(requireClientId(), animeId)
        }

    suspend fun ranking(rankingType: String, limit: Int, offset: Int): JsonObject =
        apiCall(Provider.MYANIMELIST) {
            api.ranking(requireClientId(), rankingType, limit, offset)
        }

    suspend fun seasonal(year: Int, season: String, limit: Int, offset: Int): JsonObject =
        apiCall(Provider.MYANIMELIST) {
            api.seasonal(requireClientId(), year, season, limit = limit, offset = offset)
        }

    suspend fun currentUser(accessToken: String): JsonObject =
        apiCall(Provider.MYANIMELIST) {
            api.currentUser("Bearer $accessToken")
        }

    suspend fun userAnimeList(accessToken: String, offset: Int, limit: Int = 100): JsonObject =
        apiCall(Provider.MYANIMELIST) {
            api.userAnimeList("Bearer $accessToken", limit = limit, offset = offset)
        }

    suspend fun updateListStatus(
        accessToken: String,
        animeId: Int,
        fields: Map<String, String>,
    ): JsonObject = apiCall(Provider.MYANIMELIST) {
        api.updateListStatus("Bearer $accessToken", animeId, fields)
    }

    suspend fun deleteListStatus(accessToken: String, animeId: Int) {
        apiCall(Provider.MYANIMELIST) {
            api.deleteListStatus("Bearer $accessToken", animeId)
        }
    }
}
