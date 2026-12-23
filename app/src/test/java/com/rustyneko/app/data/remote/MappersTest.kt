package com.rustyneko.app.data.remote

import com.rustyneko.app.data.remote.anilist.AniListMapper
import com.rustyneko.app.data.remote.kitsu.KitsuMapper
import com.rustyneko.app.data.remote.mal.MalMapper
import com.rustyneko.app.domain.model.AnimeFormat
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.TrackingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class MappersTest {

    @Test
    fun `AniListMapper parses anime media payload`() {
        val json = parseJsonObject(
            """
            {
              "id": 154587,
              "idMal": 52991,
              "title": {
                "romaji": "Sousou no Frieren",
                "english": "Frieren: Beyond Journey's End",
                "native": "葬送のフリーレン"
              },
              "format": "TV",
              "season": "FALL",
              "seasonYear": 2023,
              "episodes": 28,
              "status": "FINISHED",
              "averageScore": 91,
              "genres": ["Adventure", "Drama", "Fantasy"],
              "coverImage": {
                "extraLarge": "https://img.example.com/xl.jpg",
                "large": "https://img.example.com/l.jpg"
              },
              "bannerImage": "https://img.example.com/banner.jpg",
              "studios": { "nodes": [{ "name": "Madhouse" }] }
            }
            """.trimIndent(),
        )

        val anime = AniListMapper.toAnime(json)
        assertNotNull(anime)
        assertEquals(154587, anime?.anilistId)
        assertEquals(52991, anime?.malId)
        assertEquals("Sousou no Frieren", anime?.preferredTitle)
        assertEquals("Frieren: Beyond Journey's End", anime?.englishTitle)
        assertEquals(AnimeFormat.TV, anime?.format)
        assertEquals(AnimeSeason.FALL, anime?.season)
        assertEquals(2023, anime?.releaseYear)
        assertEquals(28, anime?.episodeCount)
        assertEquals(9.1, anime?.averageRating ?: 0.0, 0.01)
        assertEquals(listOf("Madhouse"), anime?.studios)
    }

    @Test
    fun `MalMapper parses anime node and list status`() {
        val json = parseJsonObject(
            """
            {
              "node": {
                "id": 1,
                "title": "Cowboy Bebop",
                "main_picture": {
                  "large": "https://cdn.myanimelist.net/images/anime/4/19644l.jpg",
                  "medium": "https://cdn.myanimelist.net/images/anime/4/19644.jpg"
                },
                "media_type": "tv",
                "num_episodes": 26,
                "mean": 8.75,
                "start_season": { "year": 1998, "season": "spring" }
              },
              "list_status": {
                "status": "completed",
                "num_episodes_watched": 26,
                "score": 9
              }
            }
            """.trimIndent(),
        )

        val track = MalMapper.toRemoteTrack(json)
        assertNotNull(track)
        assertEquals(Provider.MYANIMELIST, track?.provider)
        assertEquals(TrackingStatus.COMPLETED, track?.status)
        assertEquals(26, track?.progress)
        assertEquals(9.0, track?.rating ?: 0.0, 0.01)
        assertEquals(AnimeSeason.SPRING, track?.anime?.season)
    }

    @Test
    fun `KitsuMapper parses anime resource`() {
        val json = parseJsonObject(
            """
            {
              "id": "12",
              "type": "anime",
              "attributes": {
                "canonicalTitle": "Fullmetal Alchemist: Brotherhood",
                "titles": { "en": "Fullmetal Alchemist: Brotherhood", "ja_jp": "鋼の錬金術師" },
                "subtype": "TV",
                "episodeCount": 64,
                "averageRating": "91.4",
                "status": "finished",
                "startDate": "2009-04-05",
                "posterImage": { "large": "https://media.kitsu.app/poster.jpg" },
                "coverImage": { "large": "https://media.kitsu.app/cover.jpg" }
              }
            }
            """.trimIndent(),
        )

        val anime = KitsuMapper.toAnime(json)
        assertNotNull(anime)
        assertEquals("12", anime?.kitsuId)
        assertEquals(64, anime?.episodeCount)
        assertEquals(9.14, anime?.averageRating ?: 0.0, 0.01)
        assertEquals(2009, anime?.releaseYear)
        assertEquals(AnimeSeason.SPRING, anime?.season)
    }

    @Test
    fun `maps AniList anime relations and filters out non-anime entries`() {
        val json = parseJsonObject(
            """
            {
              "relations": {
                "edges": [
                  {
                    "relationType": "PREQUEL",
                    "node": {
                      "id": 100,
                      "idMal": 1000,
                      "type": "ANIME",
                      "title": { "romaji": "First Season", "english": "First Season" },
                      "format": "TV",
                      "seasonYear": 2020
                    }
                  },
                  {
                    "relationType": "ADAPTATION",
                    "node": {
                      "id": 200,
                      "type": "MANGA",
                      "title": { "romaji": "Original Manga" }
                    }
                  }
                ]
              }
            }
            """.trimIndent(),
        )

        val relations = AniListMapper.toRelations(json)
        assertEquals(1, relations.size)
        assertEquals("Prequel", relations.first().relationType)
        assertEquals(100, relations.first().anime.anilistId)
        assertEquals("First Season", relations.first().anime.preferredTitle)
    }

    @Test
    fun `maps MAL related_anime using relation_type_formatted`() {
        val json = parseJsonObject(
            """
            {
              "related_anime": [
                {
                  "relation_type_formatted": "Sequel",
                  "node": {
                    "id": 555,
                    "title": "Sequel Series",
                    "media_type": "tv",
                    "num_episodes": 12
                  }
                }
              ]
            }
            """.trimIndent(),
        )

        val relations = MalMapper.toRelations(json)
        assertEquals(1, relations.size)
        assertEquals("Sequel", relations.first().relationType)
        assertEquals(555, relations.first().anime.malId)
        assertEquals(12, relations.first().anime.episodeCount)
    }

    @Test
    fun `maps AniList extras including staff, characters, voice actors, and trailer`() {
        val json = parseJsonObject(
            """
            {
              "trailer": { "id": "dQw4w9WgXcQ", "site": "youtube", "thumbnail": "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg" },
              "staff": {
                "edges": [
                  {
                    "role": "Original Creator",
                    "node": { "id": 95001, "name": { "full": "Kanehito Yamada" } }
                  }
                ]
              },
              "characters": {
                "edges": [
                  {
                    "role": "MAIN",
                    "node": { "id": 176754, "name": { "full": "Frieren" } },
                    "voiceActors": [
                      { "id": 107264, "name": { "full": "Atsumi Tanezaki" } }
                    ]
                  }
                ]
              }
            }
            """.trimIndent(),
        )

        val extras = AniListMapper.toExtras(json)
        assertEquals("dQw4w9WgXcQ", extras.trailer?.id)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", extras.trailer?.watchUrl)
        assertEquals(1, extras.staff.size)
        assertEquals("Kanehito Yamada", extras.staff.first().name)
        assertEquals("Original Creator", extras.staff.first().role)
        assertEquals(1, extras.characters.size)
        assertEquals("Frieren", extras.characters.first().name)
        assertEquals("Atsumi Tanezaki", extras.characters.first().voiceActor?.name)
    }

    @Test
    fun `maps AniList StaffProfile with notable works`() {
        val json = parseJsonObject(
            """
            {
              "id": 107264,
              "name": { "full": "Atsumi Tanezaki", "native": "種﨑敦美" },
              "primaryOccupations": ["Voice Actor"],
              "staffMedia": {
                "edges": [
                  {
                    "staffRole": "Frieren",
                    "node": {
                      "id": 154587,
                      "type": "ANIME",
                      "title": { "romaji": "Sousou no Frieren" },
                      "averageScore": 91
                    }
                  }
                ]
              }
            }
            """.trimIndent(),
        )

        val profile = AniListMapper.toStaffProfile(json)
        assertNotNull(profile)
        assertEquals("Atsumi Tanezaki", profile?.name)
        assertEquals(1, profile?.notableWorks?.size)
        assertEquals(true, profile?.notableWorks?.first()?.isNotable)
    }

    @Test
    fun `maps AniList airingSchedules payload with episode and airingAt`() {
        val json = parseJsonObject(
            """
            {
              "airingSchedules": [
                {
                  "id": 9001,
                  "airingAt": 1766500000,
                  "episode": 7,
                  "media": {
                    "id": 154587,
                    "title": { "romaji": "Sousou no Frieren", "english": "Frieren" },
                    "format": "TV"
                  }
                }
              ]
            }
            """.trimIndent(),
        )

        val schedule = AniListMapper.toAiringSchedule(json)
        assertEquals(1, schedule.size)
        assertEquals(7, schedule.first().episode)
        assertEquals(1766500000L, schedule.first().airingAtEpochSec)
        assertEquals(154587, schedule.first().anime.anilistId)
    }
}
