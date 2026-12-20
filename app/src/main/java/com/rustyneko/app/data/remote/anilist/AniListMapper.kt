package com.rustyneko.app.data.remote.anilist

import com.rustyneko.app.data.remote.arr
import com.rustyneko.app.data.remote.bool
import com.rustyneko.app.data.remote.double
import com.rustyneko.app.data.remote.int
import com.rustyneko.app.data.remote.long
import com.rustyneko.app.data.remote.obj
import com.rustyneko.app.data.remote.objOrNull
import com.rustyneko.app.data.remote.str
import com.rustyneko.app.data.remote.stringOrNull
import com.rustyneko.app.domain.artwork.ArtworkPolicy
import com.rustyneko.app.domain.model.AiringStatus
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeFormat
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.RemoteTrack
import com.rustyneko.app.domain.model.TrackingStatus
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.time.YearMonth

internal object AniListMapper {
    fun toAnime(json: JsonObject): Anime? {
        val id = json.int("id") ?: return null
        val titleObj = json.obj("title")
        val romaji = titleObj?.str("romaji")?.takeIf { it.isNotBlank() }
        val english = titleObj?.str("english")?.takeIf { it.isNotBlank() }
        val native = titleObj?.str("native")?.takeIf { it.isNotBlank() }
        val cover = json.obj("coverImage")
        val extraLarge = cover?.str("extraLarge")?.takeIf(ArtworkPolicy::isValidImageUrl)
        val large = cover?.str("large")?.takeIf(ArtworkPolicy::isValidImageUrl)
        val medium = cover?.str("medium")?.takeIf(ArtworkPolicy::isValidImageUrl)
        val banner = json.str("bannerImage")?.takeIf(ArtworkPolicy::isValidImageUrl)
        val status = when (json.str("status")) {
            "RELEASING" -> AiringStatus.AIRING
            "FINISHED" -> AiringStatus.FINISHED
            "NOT_YET_RELEASED" -> AiringStatus.NOT_YET_AIRED
            "CANCELLED" -> AiringStatus.CANCELLED
            "HIATUS" -> AiringStatus.HIATUS
            else -> AiringStatus.UNKNOWN
        }
        return Anime(
            anilistId = id,
            malId = json.int("idMal"),
            title = romaji ?: english ?: native ?: "Untitled",
            englishTitle = english,
            japaneseTitle = native,
            alternativeTitles = json.arr("synonyms")?.mapNotNull { it.stringOrNull() }?.filter { it.isNotBlank() } ?: emptyList(),
            synopsis = json.str("description")?.takeIf { it.isNotBlank() },
            genres = json.arr("genres")?.mapNotNull { it.stringOrNull() } ?: emptyList(),
            tags = json.arr("tags")?.mapNotNull { it.objOrNull()?.str("name") } ?: emptyList(),
            format = AnimeFormat.fromLabel(json.str("format")),
            releaseYear = json.int("seasonYear"),
            season = AnimeSeason.fromKey(json.str("season")),
            episodeCount = json.int("episodes"),
            airingStatus = status,
            studios = json.obj("studios")?.arr("nodes")?.mapNotNull { it.objOrNull()?.str("name") } ?: emptyList(),
            averageRating = (json.double("averageScore") ?: json.double("meanScore"))?.div(10.0),
            coverImage = extraLarge ?: large ?: medium,
            posterImage = large ?: medium ?: extraLarge,
            bannerImage = banner,
            sourceProvider = Provider.ANILIST,
            siteUrl = json.str("siteUrl"),
            updatedAt = (json.long("updatedAt") ?: 0L) * 1000L,
        )
    }

    fun parseDate(obj: JsonObject?): LocalDate? {
        val year = obj?.int("year") ?: return null
        val month = (obj.int("month") ?: 1).coerceIn(1, 12)
        val ym = YearMonth.of(year, month)
        return ym.atDay((obj.int("day") ?: 1).coerceIn(1, ym.lengthOfMonth()))
    }

    fun dateInput(date: LocalDate?): JsonObject = buildJsonObject {
        if (date == null) {
            put("year", JsonNull)
        } else {
            put("year", date.year)
            put("month", date.monthValue)
            put("day", date.dayOfMonth)
        }
    }

    fun statusToRemote(status: TrackingStatus): String = when (status) {
        TrackingStatus.WATCHING -> "CURRENT"
        TrackingStatus.COMPLETED -> "COMPLETED"
        TrackingStatus.PLANNING -> "PLANNING"
        TrackingStatus.ON_HOLD -> "PAUSED"
        TrackingStatus.DROPPED -> "DROPPED"
    }

    fun statusFromRemote(raw: String?): TrackingStatus = when (raw) {
        "CURRENT", "REPEATING" -> TrackingStatus.WATCHING
        "COMPLETED" -> TrackingStatus.COMPLETED
        "PLANNING" -> TrackingStatus.PLANNING
        "PAUSED" -> TrackingStatus.ON_HOLD
        "DROPPED" -> TrackingStatus.DROPPED
        else -> TrackingStatus.PLANNING
    }

    fun toRemoteTrack(json: JsonObject, favouriteIds: Set<Int>): RemoteTrack? {
        val mediaId = json.int("mediaId") ?: return null
        val anime = json.obj("media")?.let(::toAnime)
        return RemoteTrack(
            provider = Provider.ANILIST,
            remoteAnimeId = mediaId.toString(),
            remoteEntryId = json.int("id")?.toString(),
            anime = anime,
            status = statusFromRemote(json.str("status")),
            progress = (json.int("progress") ?: 0).coerceAtLeast(0),
            rating = json.double("score")?.takeIf { it > 0.0 },
            isFavourite = mediaId in favouriteIds,
            startDate = parseDate(json.obj("startedAt")),
            finishDate = parseDate(json.obj("completedAt")),
            notes = json.str("notes") ?: "",
            updatedAt = (json.long("updatedAt") ?: 0L) * 1000L,
        )
    }

    fun toRemoteTrackFromSaved(json: JsonObject, isFavourite: Boolean): RemoteTrack? {
        val mediaId = json.int("mediaId") ?: return null
        return RemoteTrack(
            provider = Provider.ANILIST,
            remoteAnimeId = mediaId.toString(),
            remoteEntryId = json.int("id")?.toString(),
            status = statusFromRemote(json.str("status")),
            progress = (json.int("progress") ?: 0).coerceAtLeast(0),
            rating = json.double("score")?.takeIf { it > 0.0 },
            isFavourite = isFavourite,
            startDate = parseDate(json.obj("startedAt")),
            finishDate = parseDate(json.obj("completedAt")),
            notes = json.str("notes") ?: "",
            updatedAt = (json.long("updatedAt") ?: 0L) * 1000L,
        )
    }

    fun isFavourite(json: JsonObject): Boolean = json.bool("isFavourite") == true
}