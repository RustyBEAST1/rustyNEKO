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
    fun `accepts BetterPoster and verified provider CDN URLs while rejecting untrusted hosts`() {
        assertFalse(ArtworkPolicy.isValidImageUrl(null))
        assertFalse(ArtworkPolicy.isValidImageUrl(""))
        assertFalse(ArtworkPolicy.isValidImageUrl("http://insecure.anilist.co/poster.jpg"))
        assertFalse(ArtworkPolicy.isValidImageUrl("https://evil.example.com/poster.jpg"))
        assertTrue(ArtworkPolicy.isValidImageUrl("https://btttr.cc/poster-qa/imdb/poster-default/tt26743760.jpg"))
        assertTrue(ArtworkPolicy.isValidImageUrl("https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx1.jpg"))
        assertTrue(ArtworkPolicy.isValidImageUrl("https://cdn.myanimelist.net/images/anime/4/19644l.jpg"))
        assertTrue(ArtworkPolicy.isValidImageUrl("https://media.kitsu.app/poster.jpg"))
    }

    @Test
    fun `prioritizes BetterPoster over AniList fallback when IMDb ID is resolved`() {
        val anime = Anime(
            id = 7L,
            imdbId = "tt0213338",
            title = "Cowboy Bebop",
            posterImage = "https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx1.jpg",
            coverImage = "https://cdn.myanimelist.net/images/anime/4/19644l.jpg",
            sourceProvider = Provider.ANILIST,
        )

        val resolved = resolver.resolve(anime, highQualityOnly = true)
        assertEquals(7L, resolved.animeId)
        assertNotNull(resolved.poster)
        assertEquals("https://btttr.cc/poster-qa/imdb/poster-default/tt0213338.jpg", resolved.poster?.url)
        assertFalse(resolved.usePosterFallback)
    }

    @Test
    fun `falls back to verified provider artwork when no IMDb ID exists`() {
        val anime = Anime(
            id = 8L,
            title = "Frieren",
            posterImage = "https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx154587.jpg",
            sourceProvider = Provider.ANILIST,
        )

        val resolved = resolver.resolve(anime, highQualityOnly = true)
        assertEquals("https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx154587.jpg", resolved.poster?.url)
        assertFalse(resolved.usePosterFallback)
    }

    @Test
    fun `uses placeholder fallback when no valid URLs exist`() {
        val anime = Anime(id = 9L, title = "No Art", sourceProvider = Provider.KITSU)
        val resolved = resolver.resolve(anime)
        assertNull(resolved.poster)
        assertNull(resolved.banner)
        assertTrue(resolved.usePosterFallback)
    }
}
