package com.rustyneko.app.domain.artwork

import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.Provider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkResolverTest {

    private val resolver = ArtworkResolver()

    @Test
    fun `accepts only exclusive BetterPoster poster-qa URLs`() {
        assertFalse(ArtworkPolicy.isValidImageUrl(null))
        assertFalse(ArtworkPolicy.isValidImageUrl(""))
        assertFalse(ArtworkPolicy.isValidImageUrl("https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx1.jpg"))
        assertFalse(ArtworkPolicy.isValidImageUrl("https://cdn.myanimelist.net/images/anime/4/19644l.jpg"))
        assertFalse(ArtworkPolicy.isValidImageUrl("https://media.kitsu.app/poster.jpg"))
        assertFalse(ArtworkPolicy.isValidImageUrl("https://image.tmdb.org/t/p/w1280/bg.jpg"))
        assertTrue(ArtworkPolicy.isValidImageUrl("https://btttr.cc/poster-qa/imdb/poster-default/tt26743760.jpg"))
    }

    @Test
    fun `resolves BetterPoster URL from anime imdbId and ignores non-BetterPoster URLs`() {
        val anime = Anime(
            id = 7L,
            imdbId = "tt0213338",
            title = "Cowboy Bebop",
            posterImage = "https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx1.jpg",
            coverImage = "https://cdn.myanimelist.net/images/anime/4/19644l.jpg",
            bannerImage = "https://image.tmdb.org/t/p/w1280/bg.jpg",
            sourceProvider = Provider.ANILIST,
        )

        val resolved = resolver.resolve(anime, highQualityOnly = true)
        assertEquals(7L, resolved.animeId)
        assertNotNull(resolved.poster)
        assertEquals("https://btttr.cc/poster-qa/imdb/poster-default/tt0213338.jpg", resolved.poster?.url)
        assertNull(resolved.banner)
        assertFalse(resolved.usePosterFallback)
    }

    @Test
    fun `uses placeholder fallback when no IMDb ID or BetterPoster URL exists`() {
        val anime = Anime(
            id = 9L,
            title = "No Art",
            posterImage = "https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx99.jpg",
            sourceProvider = Provider.KITSU,
        )
        val resolved = resolver.resolve(anime)
        assertNull(resolved.poster)
        assertNull(resolved.banner)
        assertTrue(resolved.usePosterFallback)
    }
}
