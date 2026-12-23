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
import com.rustyneko.app.domain.model.AiringScheduleItem
import com.rustyneko.app.domain.model.AiringStatus
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeCharacterEntry
import com.rustyneko.app.domain.model.AnimeExtras
import com.rustyneko.app.domain.model.AnimeFormat
import com.rustyneko.app.domain.model.AnimeRelation
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.AnimeStaffMember
import com.rustyneko.app.domain.model.AnimeTrailer
import com.rustyneko.app.domain.model.StaffProfile
import com.rustyneko.app.domain.model.StaffWork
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

    fun toRelations(mediaJson: JsonObject): List<AnimeRelation> {
        val edges = mediaJson.obj("relations")?.arr("edges") ?: return emptyList()
        return edges.mapNotNull { el ->
            val edge = el.objOrNull() ?: return@mapNotNull null
            val node = edge.obj("node") ?: return@mapNotNull null
            if (!node.str("type").equals("ANIME", ignoreCase = true)) return@mapNotNull null
            val anime = toAnime(node) ?: return@mapNotNull null
            val rawRel = edge.str("relationType")?.trim().orEmpty()
            val label = when (rawRel.uppercase()) {
                "PREQUEL" -> "Prequel"
                "SEQUEL" -> "Sequel"
                "PARENT" -> "Parent Story"
                "SIDE_STORY" -> "Side Story"
                "SPIN_OFF" -> "Spin-off"
                "ALTERNATIVE" -> "Alternative"
                "SUMMARY" -> "Summary"
                "COMPILATION" -> "Compilation"
                "CONTAINS" -> "Contains"
                "CHARACTER" -> "Character"
                "ADAPTATION" -> "Adaptation"
                "OTHER" -> "Other"
                "" -> "Related"
                else -> rawRel.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
            }
            AnimeRelation(relationType = label, anime = anime)
        }
    }

    fun toExtras(mediaJson: JsonObject): AnimeExtras {
        val staff = mediaJson.obj("staff")?.arr("edges").orEmpty().mapNotNull { el ->
            val edge = el.objOrNull() ?: return@mapNotNull null
            val node = edge.obj("node") ?: return@mapNotNull null
            val name = node.obj("name")?.str("full")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val role = edge.str("role")?.takeIf { it.isNotBlank() } ?: "Staff"
            val img = node.obj("image")?.str("medium")?.takeIf { it.startsWith("https://") }
            AnimeStaffMember(
                id = node.int("id"),
                name = name,
                role = role,
                imageUrl = img,
            )
        }.distinctBy { "${it.id}:${it.role}" }

        val characters = mediaJson.obj("characters")?.arr("edges").orEmpty().mapNotNull { el ->
            val edge = el.objOrNull() ?: return@mapNotNull null
            val node = edge.obj("node") ?: return@mapNotNull null
            val name = node.obj("name")?.str("full")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val role = edge.str("role")?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Character"
            val img = node.obj("image")?.str("medium")?.takeIf { it.startsWith("https://") }
            val vaNode = edge.arr("voiceActors")?.firstOrNull()?.objOrNull()
            val va = vaNode?.obj("name")?.str("full")?.takeIf { it.isNotBlank() }?.let { vaName ->
                AnimeStaffMember(
                    id = vaNode.int("id"),
                    name = vaName,
                    role = "Voice Actor (JP)",
                    imageUrl = vaNode.obj("image")?.str("medium")?.takeIf { it.startsWith("https://") },
                )
            }
            AnimeCharacterEntry(
                id = node.int("id"),
                name = name,
                role = role,
                imageUrl = img,
                voiceActor = va,
            )
        }.distinctBy { "${it.id}:${it.name}" }

        val trailerObj = mediaJson.obj("trailer")
        val trailerId = trailerObj?.str("id")?.takeIf { it.isNotBlank() }
        val trailerSite = trailerObj?.str("site")?.lowercase()
        val trailer = if (trailerId != null && (trailerSite == "youtube" || trailerSite == "dailymotion")) {
            val watchUrl = if (trailerSite == "youtube") {
                "https://www.youtube.com/watch?v=$trailerId"
            } else {
                "https://www.dailymotion.com/video/$trailerId"
            }
            val thumb = trailerObj.str("thumbnail")?.takeIf { it.startsWith("https://") }
                ?: if (trailerSite == "youtube") "https://i.ytimg.com/vi/$trailerId/hqdefault.jpg" else null
            AnimeTrailer(
                id = trailerId,
                site = trailerSite.replaceFirstChar { it.uppercase() },
                thumbnailUrl = thumb,
                watchUrl = watchUrl,
            )
        } else {
            null
        }

        return AnimeExtras(staff = staff, characters = characters, trailer = trailer)
    }

    fun toStaffProfile(staffJson: JsonObject): StaffProfile? {
        val id = staffJson.int("id") ?: return null
        val nameObj = staffJson.obj("name")
        val full = nameObj?.str("full")?.takeIf { it.isNotBlank() } ?: return null
        val native = nameObj.str("native")?.takeIf { it.isNotBlank() }
        val desc = staffJson.str("description")?.takeIf { it.isNotBlank() }
        val img = staffJson.obj("image")?.let { it.str("large") ?: it.str("medium") }
            ?.takeIf { it.startsWith("https://") }
        val occupations = staffJson.arr("primaryOccupations").orEmpty()
            .mapNotNull { it.stringOrNull()?.takeIf(String::isNotBlank) }
        val works = staffJson.obj("staffMedia")?.arr("edges").orEmpty().mapNotNull { el ->
            val edge = el.objOrNull() ?: return@mapNotNull null
            val node = edge.obj("node") ?: return@mapNotNull null
            if (!node.str("type").equals("ANIME", ignoreCase = true)) return@mapNotNull null
            val anime = toAnime(node) ?: return@mapNotNull null
            val role = edge.str("staffRole")?.takeIf { it.isNotBlank() } ?: "Staff"
            StaffWork(
                role = role,
                anime = anime,
                isNotable = (anime.averageRating ?: 0.0) >= 7.8,
            )
        }.distinctBy { it.anime.anilistId ?: it.anime.title.lowercase() }

        return StaffProfile(
            id = id,
            name = full,
            nativeName = native,
            description = desc,
            imageUrl = img,
            primaryOccupations = occupations,
            notableWorks = works,
        )
    }

    fun toAiringSchedule(pageObj: JsonObject): List<AiringScheduleItem> {
        val schedules = pageObj.arr("airingSchedules") ?: return emptyList()
        return schedules.mapNotNull { el ->
            val obj = el.objOrNull() ?: return@mapNotNull null
            val airingAt = obj.long("airingAt") ?: return@mapNotNull null
            val episode = obj.int("episode") ?: return@mapNotNull null
            val media = obj.obj("media") ?: return@mapNotNull null
            val anime = toAnime(media) ?: return@mapNotNull null
            AiringScheduleItem(
                anime = anime,
                episode = episode,
                airingAtEpochSec = airingAt,
            )
        }
    }
}