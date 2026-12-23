package com.rustyneko.app.data.remote.mal

import com.rustyneko.app.data.remote.arr
import com.rustyneko.app.data.remote.bool
import com.rustyneko.app.data.remote.double
import com.rustyneko.app.data.remote.int
import com.rustyneko.app.data.remote.obj
import com.rustyneko.app.data.remote.objOrNull
import com.rustyneko.app.data.remote.str
import com.rustyneko.app.data.remote.stringOrNull
import com.rustyneko.app.domain.model.AiringStatus
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeFormat
import com.rustyneko.app.domain.model.AnimeRelation
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.RemoteTrack
import com.rustyneko.app.domain.model.TrackingStatus
import kotlinx.serialization.json.JsonObject
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal object MalMapper {
    fun toAnime(node: JsonObject): Anime? {
        val id = node.int("id") ?: return null
        val title = node.str("title") ?: return null
        val alt = node.obj("alternative_titles")
        val en = alt?.str("en")?.takeIf { it.isNotBlank() }
        val ja = alt?.str("ja")?.takeIf { it.isNotBlank() }
        val synonyms = alt?.arr("synonyms")
            ?.mapNotNull { it.stringOrNull()?.takeIf(String::isNotBlank) }
            .orEmpty()

        val mainPic = node.obj("main_picture")
        val large = mainPic?.str("large")
        val medium = mainPic?.str("medium")

        val pictures = node.arr("pictures").orEmpty().mapNotNull { el ->
            val obj = el.objOrNull()
            obj?.str("large") ?: obj?.str("medium")
        }

        val startSeason = node.obj("start_season")
        val season = AnimeSeason.fromKey(startSeason?.str("season"))
        val year = startSeason?.int("year") ?: node.str("start_date")?.take(4)?.toIntOrNull()

        val genres = node.arr("genres").orEmpty()
            .mapNotNull { it.objOrNull()?.str("name") }
        val studios = node.arr("studios").orEmpty()
            .mapNotNull { it.objOrNull()?.str("name") }

        return Anime(
            malId = id,
            title = title,
            englishTitle = en,
            japaneseTitle = ja,
            alternativeTitles = (listOfNotNull(en, ja) + synonyms).distinct(),
            synopsis = node.str("synopsis"),
            genres = genres,
            format = mapFormat(node.str("media_type")),
            releaseYear = year,
            season = season,
            episodeCount = node.int("num_episodes")?.takeIf { it > 0 },
            airingStatus = mapAiringStatus(node.str("status")),
            studios = studios,
            averageRating = node.double("mean"),
            coverImage = medium ?: large,
            posterImage = large ?: medium,
            bannerImage = pictures.firstOrNull() ?: large,
            sourceProvider = Provider.MYANIMELIST,
            siteUrl = "https://myanimelist.net/anime/$id",
        )
    }

    fun toRelations(json: JsonObject): List<AnimeRelation> {
        val related = json.arr("related_anime") ?: return emptyList()
        return related.mapNotNull { el ->
            val item = el.objOrNull() ?: return@mapNotNull null
            val node = item.obj("node") ?: return@mapNotNull null
            val anime = toAnime(node) ?: return@mapNotNull null
            val label = item.str("relation_type_formatted")?.takeIf { it.isNotBlank() } ?: "Related"
            AnimeRelation(relationType = label, anime = anime)
        }
    }

    fun toRemoteTrack(item: JsonObject): RemoteTrack? {
        val node = item.obj("node") ?: return null
        val anime = toAnime(node) ?: return null
        val statusObj = item.obj("list_status") ?: return null
        val status = statusFromRemote(statusObj.str("status"))
        val progress = statusObj.int("num_episodes_watched") ?: 0
        val score = statusObj.int("score")?.takeIf { it > 0 }?.toDouble()
        val startDate = parseDate(statusObj.str("start_date"))
        val finishDate = parseDate(statusObj.str("finish_date"))
        val notes = statusObj.str("comments").orEmpty()
        val updatedAt = statusObj.str("updated_at")?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        }

        return RemoteTrack(
            provider = Provider.MYANIMELIST,
            remoteAnimeId = anime.malId.toString(),
            remoteEntryId = anime.malId.toString(),
            anime = anime,
            status = status,
            progress = progress,
            rating = score,
            isFavourite = false,
            startDate = startDate,
            finishDate = finishDate,
            notes = notes,
            updatedAt = updatedAt,
        )
    }

    fun statusToRemote(status: TrackingStatus): String = when (status) {
        TrackingStatus.WATCHING -> "watching"
        TrackingStatus.COMPLETED -> "completed"
        TrackingStatus.PLANNING -> "plan_to_watch"
        TrackingStatus.ON_HOLD -> "on_hold"
        TrackingStatus.DROPPED -> "dropped"
    }

    fun statusFromRemote(raw: String?): TrackingStatus = when (raw?.lowercase()) {
        "watching" -> TrackingStatus.WATCHING
        "completed" -> TrackingStatus.COMPLETED
        "plan_to_watch" -> TrackingStatus.PLANNING
        "on_hold" -> TrackingStatus.ON_HOLD
        "dropped" -> TrackingStatus.DROPPED
        else -> TrackingStatus.PLANNING
    }

    fun seasonToRemote(season: AnimeSeason): String = when (season) {
        AnimeSeason.WINTER -> "winter"
        AnimeSeason.SPRING -> "spring"
        AnimeSeason.SUMMER -> "summer"
        AnimeSeason.FALL -> "fall"
        AnimeSeason.UNKNOWN -> "spring"
    }

    fun formatDate(date: LocalDate?): String? =
        date?.format(DateTimeFormatter.ISO_LOCAL_DATE)

    private fun parseDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(raw) }.getOrNull()
    }

    private fun mapFormat(raw: String?): AnimeFormat = when (raw?.lowercase()) {
        "tv" -> AnimeFormat.TV
        "movie" -> AnimeFormat.MOVIE
        "ova" -> AnimeFormat.OVA
        "ona" -> AnimeFormat.ONA
        "special" -> AnimeFormat.SPECIAL
        "music" -> AnimeFormat.MUSIC
        else -> AnimeFormat.fromLabel(raw)
    }

    private fun mapAiringStatus(raw: String?): AiringStatus = when (raw?.lowercase()) {
        "currently_airing" -> AiringStatus.AIRING
        "finished_airing" -> AiringStatus.FINISHED
        "not_yet_aired" -> AiringStatus.NOT_YET_AIRED
        else -> AiringStatus.UNKNOWN
    }
}
