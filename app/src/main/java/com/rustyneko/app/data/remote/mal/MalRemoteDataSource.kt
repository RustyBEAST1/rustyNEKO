package com.rustyneko.app.data.remote.mal

import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.ProviderException
import com.rustyneko.app.data.remote.arr
import com.rustyneko.app.data.remote.formBody
import com.rustyneko.app.data.remote.int
import com.rustyneko.app.data.remote.obj
import com.rustyneko.app.data.remote.objOrNull
import com.rustyneko.app.data.remote.str
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimePage
import com.rustyneko.app.domain.model.AnimeRelation
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.RemoteAccount
import com.rustyneko.app.domain.model.RemoteListUpdate
import com.rustyneko.app.domain.model.RemoteLibraryDataSource
import com.rustyneko.app.domain.model.RemoteTrack
import com.rustyneko.app.domain.repository.ProviderDataSource
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class MalRemoteDataSource @Inject constructor(
    private val client: MalClient,
) : ProviderDataSource, RemoteLibraryDataSource {

    override val provider: Provider = Provider.MYANIMELIST

    override suspend fun search(query: String, page: Int, perPage: Int): AnimePage {
        val offset = ((page - 1).coerceAtLeast(0)) * perPage
        val response = client.search(query, perPage, offset)
        return parsePage(response, page)
    }

    override suspend fun details(remoteId: String): Anime {
        val malId = remoteId.toIntOrNull()
            ?: throw ProviderException(AppError.Validation("remoteId", "Invalid MAL anime ID: $remoteId"))
        val json = client.details(malId)
        return MalMapper.toAnime(json)
            ?: throw ProviderException(AppError.NotFound(Provider.MYANIMELIST, "Anime $remoteId not found"))
    }

    override suspend fun relatedAnime(remoteId: String): List<AnimeRelation> {
        val malId = remoteId.toIntOrNull() ?: return emptyList()
        val json = client.details(malId)
        return MalMapper.toRelations(json)
    }

    override suspend fun trending(page: Int, perPage: Int): AnimePage {
        val offset = ((page - 1).coerceAtLeast(0)) * perPage
        val response = client.ranking("airing", perPage, offset)
        return parsePage(response, page)
    }

    override suspend fun popular(page: Int, perPage: Int): AnimePage {
        val offset = ((page - 1).coerceAtLeast(0)) * perPage
        val response = client.ranking("bypopularity", perPage, offset)
        return parsePage(response, page)
    }

    override suspend fun seasonal(year: Int, season: AnimeSeason, page: Int, perPage: Int): AnimePage {
        val offset = ((page - 1).coerceAtLeast(0)) * perPage
        val response = client.seasonal(year, MalMapper.seasonToRemote(season), perPage, offset)
        return parsePage(response, page)
    }

    override suspend fun genres(): List<String> = DEFAULT_GENRES

    override suspend fun tags(): List<String> = emptyList()

    override suspend fun fetchCurrentAccount(accessToken: String): RemoteAccount {
        val user = client.currentUser(accessToken)
        val id = user.int("id")?.toString()
            ?: throw ProviderException(AppError.Parse(Provider.MYANIMELIST, "Missing MAL user id"))
        val name = user.str("name") ?: "MAL User"
        val avatar = user.str("picture")
        return RemoteAccount(userId = id, username = name, avatarUrl = avatar)
    }

    override suspend fun fetchUserLibrary(accessToken: String, remoteUserId: String): List<RemoteTrack> {
        val results = mutableListOf<RemoteTrack>()
        var offset = 0
        val limit = 100
        while (true) {
            val page = client.userAnimeList(accessToken, offset = offset, limit = limit)
            val data = page.arr("data").orEmpty()
            data.mapNotNull { el -> el.objOrNull()?.let(MalMapper::toRemoteTrack) }
                .let(results::addAll)
            val next = page.obj("paging")?.str("next")
            if (next.isNullOrBlank() || data.isEmpty()) break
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
        val malId = remoteAnimeId.toIntOrNull()
            ?: throw ProviderException(AppError.Validation("remoteAnimeId", "Invalid MAL ID: $remoteAnimeId"))
        val fields = formBody(
            mapOf(
                "status" to MalMapper.statusToRemote(update.status),
                "num_watched_episodes" to update.progress.coerceAtLeast(0).toString(),
                "score" to (update.rating?.roundToInt()?.coerceIn(0, 10) ?: 0).toString(),
                "start_date" to MalMapper.formatDate(update.startDate),
                "finish_date" to MalMapper.formatDate(update.finishDate),
                "comments" to update.notes,
            ),
        )
        val statusResponse = client.updateListStatus(accessToken, malId, fields)
        val anime = details(remoteAnimeId)
        return RemoteTrack(
            provider = Provider.MYANIMELIST,
            remoteAnimeId = remoteAnimeId,
            remoteEntryId = remoteAnimeId,
            anime = anime,
            status = MalMapper.statusFromRemote(statusResponse.str("status")),
            progress = statusResponse.int("num_episodes_watched") ?: update.progress,
            rating = statusResponse.int("score")?.takeIf { it > 0 }?.toDouble(),
            isFavourite = false,
            startDate = update.startDate,
            finishDate = update.finishDate,
            notes = statusResponse.str("comments").orEmpty(),
            updatedAt = System.currentTimeMillis(),
        )
    }

    override suspend fun deleteEntry(accessToken: String, remoteAnimeId: String, remoteEntryId: String?) {
        val malId = remoteAnimeId.toIntOrNull()
            ?: throw ProviderException(AppError.Validation("remoteAnimeId", "Invalid MAL ID: $remoteAnimeId"))
        client.deleteListStatus(accessToken, malId)
    }

    private fun parsePage(response: kotlinx.serialization.json.JsonObject, page: Int): AnimePage {
        val items = response.arr("data").orEmpty()
            .mapNotNull { el -> el.objOrNull()?.obj("node")?.let(MalMapper::toAnime) }
        val hasNext = !response.obj("paging")?.str("next").isNullOrBlank()
        return AnimePage(items = items, page = page, hasNextPage = hasNext)
    }

    companion object {
        private val DEFAULT_GENRES = listOf(
            "Action", "Adventure", "Comedy", "Drama", "Fantasy",
            "Horror", "Mystery", "Romance", "Sci-Fi", "Slice of Life",
            "Sports", "Supernatural", "Suspense",
        )
    }
}
