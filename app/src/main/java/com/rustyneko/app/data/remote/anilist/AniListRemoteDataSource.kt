package com.rustyneko.app.data.remote.anilist

import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.ProviderException
import com.rustyneko.app.data.remote.EmptyJsonObject
import com.rustyneko.app.data.remote.arr
import com.rustyneko.app.data.remote.bool
import com.rustyneko.app.data.remote.int
import com.rustyneko.app.data.remote.obj
import com.rustyneko.app.data.remote.objOrNull
import com.rustyneko.app.data.remote.str
import com.rustyneko.app.data.remote.stringOrNull
import com.rustyneko.app.domain.model.AiringScheduleItem
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeExtras
import com.rustyneko.app.domain.model.AnimePage
import com.rustyneko.app.domain.model.AnimeRelation
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.RemoteAccount
import com.rustyneko.app.domain.model.RemoteLibraryDataSource
import com.rustyneko.app.domain.model.RemoteListUpdate
import com.rustyneko.app.domain.model.RemoteTrack
import com.rustyneko.app.domain.model.StaffProfile
import com.rustyneko.app.domain.repository.ProviderDataSource
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Live AniList catalog and library client. Public catalog queries need no credentials; library
 * operations require an OAuth access token that is only held in memory for the duration of a call.
 */
@Singleton
class AniListRemoteDataSource @Inject constructor(
    private val client: AniListClient,
) : ProviderDataSource, RemoteLibraryDataSource {
    override val provider: Provider = Provider.ANILIST

    override suspend fun search(query: String, page: Int, perPage: Int): AnimePage {
        val data = client.query(
            SEARCH_DOCUMENT,
            buildJsonObject {
                put("page", page.coerceAtLeast(1))
                put("perPage", perPage.coerceIn(1, 50))
                put("search", query)
            },
        )
        return toPage(data, page)
    }

    override suspend fun details(remoteId: String): Anime {
        val id = remoteId.toIntOrNull() ?: throw ProviderException(AppError.Validation("id", "AniList IDs are numeric."))
        val data = client.query(DETAILS_DOCUMENT, buildJsonObject { put("id", id) })
        val media = data.obj("Media") ?: throw ProviderException(AppError.NotFound(provider))
        return AniListMapper.toAnime(media) ?: throw ProviderException(AppError.Parse(provider, "AniList returned an anime without an ID."))
    }

    override suspend fun relatedAnime(remoteId: String): List<AnimeRelation> {
        val id = remoteId.toIntOrNull() ?: return emptyList()
        val data = client.query(RELATIONS_DOCUMENT, buildJsonObject { put("id", id) })
        val media = data.obj("Media") ?: return emptyList()
        return AniListMapper.toRelations(media)
    }

    override suspend fun animeExtras(anilistId: Int?, malId: Int?): AnimeExtras {
        val data = when {
            anilistId != null -> client.query(EXTRAS_DOCUMENT, buildJsonObject { put("id", anilistId) })
            malId != null -> client.query(EXTRAS_BY_MAL_DOCUMENT, buildJsonObject { put("idMal", malId) })
            else -> return AnimeExtras()
        }
        val media = data.obj("Media") ?: return AnimeExtras()
        return AniListMapper.toExtras(media)
    }

    override suspend fun staffProfile(staffId: Int): StaffProfile? {
        val data = client.query(STAFF_PROFILE_DOCUMENT, buildJsonObject { put("id", staffId) })
        val staff = data.obj("Staff") ?: return null
        return AniListMapper.toStaffProfile(staff)
    }

    override suspend fun airingSchedule(startEpochSec: Long, endEpochSec: Long): List<AiringScheduleItem> {
        val items = mutableListOf<AiringScheduleItem>()
        var page = 1
        while (page <= 3) {
            val data = client.query(
                AIRING_SCHEDULE_DOCUMENT,
                buildJsonObject {
                    put("start", startEpochSec.toInt())
                    put("end", endEpochSec.toInt())
                    put("page", page)
                },
            )
            val pageObj = data.obj("Page") ?: break
            items += AniListMapper.toAiringSchedule(pageObj)
            if (pageObj.obj("pageInfo")?.bool("hasNextPage") != true) break
            page++
        }
        return items
    }

    override suspend fun trending(page: Int, perPage: Int): AnimePage =
        toPage(client.query(TRENDING_DOCUMENT, pageVariables(page, perPage)), page)

    override suspend fun popular(page: Int, perPage: Int): AnimePage =
        toPage(client.query(POPULAR_DOCUMENT, pageVariables(page, perPage)), page)

    override suspend fun seasonal(year: Int, season: AnimeSeason, page: Int, perPage: Int): AnimePage {
        if (season == AnimeSeason.UNKNOWN) return popular(page, perPage)
        val data = client.query(
            SEASONAL_DOCUMENT,
            buildJsonObject {
                put("page", page.coerceAtLeast(1))
                put("perPage", perPage.coerceIn(1, 50))
                put("season", season.name)
                put("year", year)
            },
        )
        return toPage(data, page)
    }

    override suspend fun genres(): List<String> =
        client.query(GENRES_QUERY).arr("GenreCollection")?.mapNotNull { it.stringOrNull() } ?: emptyList()

    override suspend fun tags(): List<String> =
        client.query(TAGS_QUERY).arr("MediaTagCollection")?.mapNotNull { it.objOrNull()?.str("name") } ?: emptyList()

    override suspend fun fetchCurrentAccount(accessToken: String): RemoteAccount {
        val viewer = client.query(VIEWER_QUERY, accessToken = accessToken).obj("Viewer")
            ?: throw ProviderException(AppError.Unauthorized(provider))
        return RemoteAccount(
            userId = viewer.int("id")?.toString() ?: throw ProviderException(AppError.Parse(provider, "AniList viewer is missing an ID.")),
            username = viewer.str("name")?.takeIf { it.isNotBlank() } ?: "AniList user",
            avatarUrl = viewer.obj("avatar")?.str("large"),
        )
    }

    override suspend fun fetchUserLibrary(accessToken: String, remoteUserId: String): List<RemoteTrack> {
        val userId = remoteUserId.toIntOrNull() ?: throw ProviderException(AppError.Validation("userId", "AniList user IDs are numeric."))
        val favouriteIds = fetchFavouriteIds(accessToken)
        val tracks = mutableListOf<RemoteTrack>()
        var page = 1
        while (page <= MAX_PAGES) {
            val data = client.query(
                LIBRARY_DOCUMENT,
                buildJsonObject {
                    put("userId", userId)
                    put("page", page)
                    put("perPage", LIBRARY_PAGE_SIZE)
                },
                accessToken = accessToken,
            )
            val pageObj = data.obj("Page") ?: break
            pageObj.arr("mediaList")?.forEach { entry ->
                entry.objOrNull()?.let { AniListMapper.toRemoteTrack(it, favouriteIds) }?.let(tracks::add)
            }
            if (pageObj.obj("pageInfo")?.bool("hasNextPage") != true) break
            page++
        }
        return tracks.distinctBy { it.remoteAnimeId }
    }

    private suspend fun fetchFavouriteIds(accessToken: String): Set<Int> {
        val ids = mutableSetOf<Int>()
        var page = 1
        while (page <= MAX_PAGES) {
            val data = client.query(FAVOURITES_DOCUMENT, buildJsonObject { put("page", page) }, accessToken = accessToken)
            val anime = data.obj("Viewer")?.obj("favourites")?.obj("anime") ?: break
            anime.arr("nodes")?.forEach { node -> node.objOrNull()?.int("id")?.let(ids::add) }
            if (anime.obj("pageInfo")?.bool("hasNextPage") != true) break
            page++
        }
        return ids
    }

    override suspend fun pushEntry(
        accessToken: String,
        remoteAnimeId: String,
        remoteEntryId: String?,
        update: RemoteListUpdate,
    ): RemoteTrack {
        val mediaId = remoteAnimeId.toIntOrNull()
            ?: throw ProviderException(AppError.Validation("remoteAnimeId", "AniList IDs are numeric."))
        val variables = buildJsonObject {
            put("mediaId", mediaId)
            put("status", AniListMapper.statusToRemote(update.status))
            // scoreRaw is on AniList's native 0..100 scale; 0 clears the score.
            put("scoreRaw", update.rating?.let { (it.coerceIn(0.0, 10.0) * 10.0).roundToInt() } ?: 0)
            put("progress", update.progress.coerceAtLeast(0))
            put("notes", update.notes)
            put("startedAt", AniListMapper.dateInput(update.startDate))
            put("completedAt", AniListMapper.dateInput(update.finishDate))
        }
        val saved = client.query(SAVE_DOCUMENT, variables, accessToken = accessToken).obj("SaveMediaListEntry")
            ?: throw ProviderException(AppError.Parse(provider, "AniList did not return the saved list entry."))

        var favourite = false
        if (update.isFavourite != null) {
            val current = client.query(
                FAVOURITE_STATE_DOCUMENT,
                buildJsonObject { put("id", mediaId) },
                accessToken = accessToken,
            ).obj("Media")?.let(AniListMapper::isFavourite) ?: false
            if (current != update.isFavourite) {
                client.query(TOGGLE_FAVOURITE_DOCUMENT, buildJsonObject { put("animeId", mediaId) }, accessToken = accessToken)
            }
            favourite = update.isFavourite
        }
        return AniListMapper.toRemoteTrackFromSaved(saved, favourite)
            ?: throw ProviderException(AppError.Parse(provider, "AniList returned an incomplete list entry."))
    }

    override suspend fun deleteEntry(accessToken: String, remoteAnimeId: String, remoteEntryId: String?) {
        val entryId = remoteEntryId?.toIntOrNull()
            ?: throw ProviderException(AppError.Validation("remoteEntryId", "AniList deletion needs the list entry ID from a previous sync."))
        val result = client.query(DELETE_DOCUMENT, buildJsonObject { put("id", entryId) }, accessToken = accessToken)
        val deleted = result.obj("DeleteMediaListEntry")?.bool("deleted")
        if (deleted == false) throw ProviderException(AppError.Server(provider, detail = "AniList did not delete the list entry."))
    }

    private fun pageVariables(page: Int, perPage: Int): JsonObject = buildJsonObject {
        put("page", page.coerceAtLeast(1))
        put("perPage", perPage.coerceIn(1, 50))
    }

    private fun toPage(data: JsonObject, fallbackPage: Int): AnimePage {
        val pageObj = data.obj("Page") ?: return AnimePage(emptyList(), fallbackPage, false)
        val info = pageObj.obj("pageInfo")
        val items = pageObj.arr("media")?.mapNotNull { it.objOrNull()?.let(AniListMapper::toAnime) } ?: emptyList()
        return AnimePage(
            items = items,
            page = info?.int("currentPage") ?: fallbackPage,
            hasNextPage = info?.bool("hasNextPage") == true,
            total = info?.int("total"),
        )
    }

    private companion object {
        fun gql(raw: String): String = raw.replace("@", "$")
        const val LIBRARY_PAGE_SIZE = 50
        const val MAX_PAGES = 40

        val MEDIA_FIELDS = """
            fragment MediaFields on Media {
              id
              idMal
              title { romaji english native }
              synonyms
              description(asHtml: false)
              genres
              tags { name rank }
              format
              season
              seasonYear
              episodes
              status
              studios(isMain: true) { nodes { name } }
              averageScore
              meanScore
              coverImage { extraLarge large medium }
              bannerImage
              siteUrl
              updatedAt
            }
        """.trimIndent()

        val PAGE_FIELDS = """
            fragment PageFields on Page {
              pageInfo { currentPage hasNextPage total }
              media { ...MediaFields }
            }
        """.trimIndent()

        val SEARCH_QUERY = """
            query (@page: Int, @perPage: Int, @search: String) {
              Page(page: @page, perPage: @perPage) {
                pageInfo { currentPage hasNextPage total }
                media(search: @search, type: ANIME, sort: [SEARCH_MATCH, POPULARITY_DESC], isAdult: false) { ...MediaFields }
              }
            }
        """.trimIndent()

        val TRENDING_QUERY = """
            query (@page: Int, @perPage: Int) {
              Page(page: @page, perPage: @perPage) {
                pageInfo { currentPage hasNextPage total }
                media(type: ANIME, sort: TRENDING_DESC, isAdult: false) { ...MediaFields }
              }
            }
        """.trimIndent()

        val POPULAR_QUERY = """
            query (@page: Int, @perPage: Int) {
              Page(page: @page, perPage: @perPage) {
                pageInfo { currentPage hasNextPage total }
                media(type: ANIME, sort: POPULARITY_DESC, isAdult: false) { ...MediaFields }
              }
            }
        """.trimIndent()

        val SEASONAL_QUERY = """
            query (@page: Int, @perPage: Int, @season: MediaSeason, @year: Int) {
              Page(page: @page, perPage: @perPage) {
                pageInfo { currentPage hasNextPage total }
                media(type: ANIME, season: @season, seasonYear: @year, sort: POPULARITY_DESC, isAdult: false) { ...MediaFields }
              }
            }
        """.trimIndent()
        // SEARCH_QUERY relies on the fragment spread below being appended by the client document.

        val DETAILS_QUERY = """
            query (@id: Int) {
              Media(id: @id, type: ANIME) { ...MediaFields }
            }
        """.trimIndent()

        val RELATIONS_QUERY = """
            query (@id: Int) {
              Media(id: @id, type: ANIME) {
                relations {
                  edges {
                    relationType(version: 2)
                    node {
                      id
                      idMal
                      type
                      title { romaji english native }
                      format
                      season
                      seasonYear
                      episodes
                      status
                      averageScore
                      meanScore
                      siteUrl
                    }
                  }
                }
              }
            }
        """.trimIndent()

        private const val EXTRAS_FIELDS = """
            trailer { id site thumbnail }
            staff(sort: [RELEVANCE, ID], perPage: 12) {
              edges {
                role
                node {
                  id
                  name { full }
                  image { medium }
                }
              }
            }
            characters(sort: [ROLE, RELEVANCE, ID], perPage: 16) {
              edges {
                role
                node {
                  id
                  name { full }
                  image { medium }
                }
                voiceActors(language: JAPANESE, sort: [RELEVANCE, ID]) {
                  id
                  name { full }
                  image { medium }
                }
              }
            }
        """

        val EXTRAS_QUERY = """
            query (@id: Int) {
              Media(id: @id, type: ANIME) {
                $EXTRAS_FIELDS
              }
            }
        """.trimIndent()

        val EXTRAS_BY_MAL_QUERY = """
            query (@idMal: Int) {
              Media(idMal: @idMal, type: ANIME) {
                $EXTRAS_FIELDS
              }
            }
        """.trimIndent()

        val STAFF_PROFILE_QUERY = """
            query (@id: Int) {
              Staff(id: @id) {
                id
                name { full native }
                description(asHtml: false)
                image { large medium }
                primaryOccupations
                staffMedia(sort: [SCORE_DESC, POPULARITY_DESC], perPage: 12) {
                  edges {
                    staffRole
                    node {
                      id
                      idMal
                      type
                      title { romaji english native }
                      format
                      season
                      seasonYear
                      episodes
                      status
                      averageScore
                      meanScore
                      siteUrl
                    }
                  }
                }
              }
            }
        """.trimIndent()

        const val GENRES_QUERY = "query { GenreCollection }"
        const val TAGS_QUERY = "query { MediaTagCollection { name } }"
        const val VIEWER_QUERY = "query { Viewer { id name avatar { large } } }"
        const val FAVOURITE_STATE_QUERY = "query (@id: Int) { Media(id: @id, type: ANIME) { id isFavourite } }"

        val SAVE_MUTATION = """
            mutation (@mediaId: Int, @status: MediaListStatus, @scoreRaw: Int, @progress: Int, @notes: String, @startedAt: FuzzyDateInput, @completedAt: FuzzyDateInput) {
              SaveMediaListEntry(mediaId: @mediaId, status: @status, scoreRaw: @scoreRaw, progress: @progress, notes: @notes, startedAt: @startedAt, completedAt: @completedAt) {
                id
                mediaId
                status
                progress
                score(format: POINT_10_DECIMAL)
                notes
                updatedAt
                startedAt { year month day }
                completedAt { year month day }
              }
            }
        """.trimIndent()

        const val DELETE_MUTATION = "mutation (@id: Int) { DeleteMediaListEntry(id: @id) { deleted } }"
        const val TOGGLE_FAVOURITE_MUTATION = "mutation (@animeId: Int) { ToggleFavourite(animeId: @animeId) { anime { pageInfo { total } } } }"

        val FAVOURITES_QUERY = """
            query (@page: Int) {
              Viewer {
                favourites {
                  anime(page: @page, perPage: 50) {
                    pageInfo { hasNextPage }
                    nodes { id }
                  }
                }
              }
            }
        """.trimIndent()

        val AIRING_SCHEDULE_QUERY = """
            query (@start: Int, @end: Int, @page: Int) {
              Page(page: @page, perPage: 50) {
                pageInfo { hasNextPage }
                airingSchedules(airingAt_greater: @start, airingAt_lesser: @end, sort: TIME) {
                  id
                  airingAt
                  episode
                  media { ...MediaFields }
                }
              }
            }
        """.trimIndent()

        val LIBRARY_QUERY = """
            query (@userId: Int, @page: Int, @perPage: Int) {
              Page(page: @page, perPage: @perPage) {
                pageInfo { currentPage hasNextPage }
                mediaList(userId: @userId, type: ANIME, sort: UPDATED_TIME_DESC) {
                  id
                  mediaId
                  status
                  progress
                  score(format: POINT_10_DECIMAL)
                  notes
                  updatedAt
                  startedAt { year month day }
                  completedAt { year month day }
                  media { ...MediaFields }
                }
              }
            }
        """.trimIndent()

        val SEARCH_DOCUMENT = gql(SEARCH_QUERY) + "\n" + MEDIA_FIELDS
        val TRENDING_DOCUMENT = gql(TRENDING_QUERY) + "\n" + MEDIA_FIELDS
        val POPULAR_DOCUMENT = gql(POPULAR_QUERY) + "\n" + MEDIA_FIELDS
        val SEASONAL_DOCUMENT = gql(SEASONAL_QUERY) + "\n" + MEDIA_FIELDS
        val DETAILS_DOCUMENT = gql(DETAILS_QUERY) + "\n" + MEDIA_FIELDS
        val RELATIONS_DOCUMENT = gql(RELATIONS_QUERY)
        val EXTRAS_DOCUMENT = gql(EXTRAS_QUERY)
        val EXTRAS_BY_MAL_DOCUMENT = gql(EXTRAS_BY_MAL_QUERY)
        val STAFF_PROFILE_DOCUMENT = gql(STAFF_PROFILE_QUERY)
        val AIRING_SCHEDULE_DOCUMENT = gql(AIRING_SCHEDULE_QUERY) + "\n" + MEDIA_FIELDS
        val SAVE_DOCUMENT = gql(SAVE_MUTATION)
        val DELETE_DOCUMENT = gql(DELETE_MUTATION)
        val TOGGLE_FAVOURITE_DOCUMENT = gql(TOGGLE_FAVOURITE_MUTATION)
        val FAVOURITES_DOCUMENT = gql(FAVOURITES_QUERY)
        val LIBRARY_DOCUMENT = gql(LIBRARY_QUERY) + "\n" + MEDIA_FIELDS
        val FAVOURITE_STATE_DOCUMENT = gql(FAVOURITE_STATE_QUERY)
        val GENRES_DOCUMENT = GENRES_QUERY
        val TAGS_DOCUMENT = TAGS_QUERY
        val VIEWER_DOCUMENT = VIEWER_QUERY
    }
}