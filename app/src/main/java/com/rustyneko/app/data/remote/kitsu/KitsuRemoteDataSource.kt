package com.rustyneko.app.data.remote.kitsu

import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.ProviderException
import com.rustyneko.app.data.remote.arr
import com.rustyneko.app.data.remote.obj
import com.rustyneko.app.data.remote.objOrNull
import com.rustyneko.app.data.remote.str
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimePage
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.RemoteAccount
import com.rustyneko.app.domain.model.RemoteListUpdate
import com.rustyneko.app.domain.model.RemoteLibraryDataSource
import com.rustyneko.app.domain.model.RemoteTrack
import com.rustyneko.app.domain.repository.ProviderDataSource
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class KitsuRemoteDataSource @Inject constructor(
    private val client: KitsuClient,
) : ProviderDataSource, RemoteLibraryDataSource {

    override val provider: Provider = Provider.KITSU

    override suspend fun search(query: String, page: Int, perPage: Int): AnimePage {
        val offset = ((page - 1).coerceAtLeast(0)) * perPage
        val response = client.search(query, perPage, offset)
        return parseAnimePage(response, page)
    }

    override suspend fun details(remoteId: String): Anime {
        val response = client.details(remoteId)
        val data = response.obj("data")
            ?: throw ProviderException(AppError.NotFound(Provider.KITSU, "Anime $remoteId not found"))
        val included = KitsuMapper.indexIncluded(response)
        return KitsuMapper.toAnime(data, included)
            ?: throw ProviderException(AppError.Parse(Provider.KITSU, "Failed to parse Kitsu anime $remoteId"))
    }

    override suspend fun trending(page: Int, perPage: Int): AnimePage {
        val response = client.trending(perPage)
        val items = response.arr("data").orEmpty()
            .mapNotNull { it.objOrNull()?.let { obj -> KitsuMapper.toAnime(obj) } }
        return AnimePage(items = items, page = page, hasNextPage = false)
    }

    override suspend fun popular(page: Int, perPage: Int): AnimePage {
        val offset = ((page - 1).coerceAtLeast(0)) * perPage
        val response = client.popular(perPage, offset)
        return parseAnimePage(response, page)
    }

    override suspend fun seasonal(year: Int, season: AnimeSeason, page: Int, perPage: Int): AnimePage {
        val offset = ((page - 1).coerceAtLeast(0)) * perPage
        val response = client.seasonal(year, KitsuMapper.seasonToRemote(season), perPage, offset)
        return parseAnimePage(response, page)
    }

    override suspend fun genres(): List<String> {
        val response = client.categories()
        return response.arr("data").orEmpty()
            .mapNotNull { it.objOrNull()?.obj("attributes")?.str("title") }
    }

    override suspend fun tags(): List<String> = emptyList()

    override suspend fun fetchCurrentAccount(accessToken: String): RemoteAccount {
        val response = client.currentUser(accessToken)
        val user = response.arr("data")?.firstOrNull()?.objOrNull()
            ?: throw ProviderException(AppError.Unauthorized(Provider.KITSU))
        val id = user.str("id")
            ?: throw ProviderException(AppError.Parse(Provider.KITSU, "Missing Kitsu user id"))
        val attrs = user.obj("attributes")
        val name = attrs?.str("name") ?: attrs?.str("slug") ?: "Kitsu User"
        val avatar = attrs?.obj("avatar")?.str("medium") ?: attrs?.obj("avatar")?.str("original")
        return RemoteAccount(userId = id, username = name, avatarUrl = avatar)
    }

    override suspend fun fetchUserLibrary(accessToken: String, remoteUserId: String): List<RemoteTrack> {
        val results = mutableListOf<RemoteTrack>()
        var offset = 0
        val limit = 50
        while (true) {
            val response = client.userLibraryEntries(accessToken, remoteUserId, offset = offset, limit = limit)
            val included = KitsuMapper.indexIncluded(response)
            val data = response.arr("data").orEmpty()
            data.mapNotNull { el ->
                el.objOrNull()?.let { KitsuMapper.toRemoteTrack(it, included) }
            }.let(results::addAll)
            val hasNext = !response.obj("links")?.str("next").isNullOrBlank()
            if (!hasNext || data.isEmpty()) break
            offset += limit
        }
        return results
    }

    override suspend fun pushEntry(
        accessToken: String,
        remoteAnimeId: String,
        remoteEntryId: String?,
        update: RemoteListUpdate,
    ): RemoteTrack {
        val ratingTwenty = update.rating?.let { (it * 2.0).roundToInt().coerceIn(2, 20) }
        val response = if (!remoteEntryId.isNullOrBlank()) {
            val body = buildJsonObject {
                putJsonObject("data") {
                    put("id", remoteEntryId)
                    put("type", "libraryEntries")
                    putJsonObject("attributes") {
                        put("status", KitsuMapper.statusToRemote(update.status))
                        put("progress", update.progress.coerceAtLeast(0))
                        put("notes", update.notes)
                        put("ratingTwenty", ratingTwenty?.let { JsonPrimitive(it) } ?: JsonNull)
                    }
                }
            }
            client.updateLibraryEntry(accessToken, remoteEntryId, body)
        } else {
            val account = fetchCurrentAccount(accessToken)
            val body = buildJsonObject {
                putJsonObject("data") {
                    put("type", "libraryEntries")
                    putJsonObject("attributes") {
                        put("status", KitsuMapper.statusToRemote(update.status))
                        put("progress", update.progress.coerceAtLeast(0))
                        put("notes", update.notes)
                        put("ratingTwenty", ratingTwenty?.let { JsonPrimitive(it) } ?: JsonNull)
                    }
                    putJsonObject("relationships") {
                        putJsonObject("anime") {
                            putJsonObject("data") {
                                put("type", "anime")
                                put("id", remoteAnimeId)
                            }
                        }
                        putJsonObject("user") {
                            putJsonObject("data") {
                                put("type", "users")
                                put("id", account.userId)
                            }
                        }
                    }
                }
            }
            client.createLibraryEntry(accessToken, body)
        }

        val entryData = response.obj("data")
            ?: throw ProviderException(AppError.Parse(Provider.KITSU, "Empty library entry response"))
        val anime = details(remoteAnimeId)
        val newEntryId = entryData.str("id") ?: remoteEntryId
        return RemoteTrack(
            provider = Provider.KITSU,
            remoteAnimeId = remoteAnimeId,
            remoteEntryId = newEntryId,
            anime = anime,
            status = update.status,
            progress = update.progress,
            rating = update.rating,
            isFavourite = false,
            startDate = update.startDate,
            finishDate = update.finishDate,
            notes = update.notes,
            updatedAt = System.currentTimeMillis(),
        )
    }

    override suspend fun deleteEntry(accessToken: String, remoteAnimeId: String, remoteEntryId: String?) {
        val entryId = remoteEntryId ?: return
        client.deleteLibraryEntry(accessToken, entryId)
    }

    private fun parseAnimePage(response: JsonObject, page: Int): AnimePage {
        val included = KitsuMapper.indexIncluded(response)
        val items = response.arr("data").orEmpty()
            .mapNotNull { it.objOrNull()?.let { obj -> KitsuMapper.toAnime(obj, included) } }
        val hasNext = !response.obj("links")?.str("next").isNullOrBlank()
        return AnimePage(items = items, page = page, hasNextPage = hasNext)
    }
}
