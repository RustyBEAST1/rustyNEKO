package com.rustyneko.app.domain.recommendation

import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeFormat
import com.rustyneko.app.domain.model.LibraryEntry
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.TrackingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {

    private val engine = RecommendationEngine()

    @Test
    fun `recommends genre and studio matches while excluding completed, dropped, and dismissed anime`() {
        val completedFav = LibraryItem(
            entry = LibraryEntry(animeId = 1L, status = TrackingStatus.COMPLETED, personalRating = 9.5, isFavourite = true),
            anime = Anime(
                id = 1L,
                title = "Frieren",
                genres = listOf("Adventure", "Drama", "Fantasy"),
                studios = listOf("Madhouse"),
                format = AnimeFormat.TV,
            ),
        )
        val dropped = LibraryItem(
            entry = LibraryEntry(animeId = 2L, status = TrackingStatus.DROPPED),
            anime = Anime(id = 2L, title = "Dropped Show", genres = listOf("Adventure")),
        )

        val candidates = listOf(
            completedFav.anime,
            dropped.anime,
            Anime(
                id = 3L,
                title = "Dismissed Show",
                genres = listOf("Fantasy", "Adventure"),
                averageRating = 8.9,
            ),
            Anime(
                id = 4L,
                title = "Matching Fantasy",
                genres = listOf("Adventure", "Fantasy"),
                studios = listOf("Madhouse"),
                averageRating = 8.7,
            ),
            Anime(
                id = 5L,
                title = "Unrelated Sports",
                genres = listOf("Sports"),
                averageRating = 7.1,
            ),
        )

        val recs = engine.recommend(
            library = listOf(completedFav, dropped),
            candidates = candidates,
            dismissedIds = setOf(3L),
        )

        assertEquals(1, recs.size)
        assertEquals(4L, recs.first().anime.id)
        assertFalse(recs.any { it.anime.id in setOf(1L, 2L, 3L) })
        assertTrue(recs.first().reason.isNotBlank())
    }
}
