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
    fun `rejects invalid or blank image urls`() {
        assertFalse(ArtworkPolicy.isValidImageUrl(null))
        assertFalse(ArtworkPolicy.isValidImageUrl(""))
        assertFalse(ArtworkPolicy.isValidImageUrl("ftp://example.com/img.jpg"))
        assertTrue(ArtworkPolicy.isValidImageUrl("https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx1.jpg"))
    }

    @Test
    fun `resolves poster and banner from anime candidates`() {
        val anime = Anime(
            id = 7L,
            title = "Cowboy Bebop",
            posterImage = "https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/poster.jpg",
            coverImage = "https://s4.anilist.co/file/anilistcdn/media/anime/cover/medium/cover.jpg",
            bannerImage = "https://s4.anilist.co/file/anilistcdn/media/anime/banner/1-banner.jpg",
            sourceProvider = Provider.ANILIST,
        )

        val resolved = resolver.resolve(anime, highQualityOnly = true)
        assertEquals(7L, resolved.animeId)
        assertNotNull(resolved.poster)
        assertEquals("https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/poster.jpg", resolved.poster?.url)
        assertNotNull(resolved.banner)
        assertEquals("https://s4.anilist.co/file/anilistcdn/media/anime/banner/1-banner.jpg", resolved.banner?.url)
        assertFalse(resolved.usePosterFallback)
        assertFalse(resolved.useBannerFallback)
    }

    @Test
    fun `uses fallback flags when no valid urls exist`() {
        val anime = Anime(id = 9L, title = "No Art", sourceProvider = Provider.KITSU)
        val resolved = resolver.resolve(anime)
        assertNull(resolved.poster)
        assertNull(resolved.banner)
        assertTrue(resolved.usePosterFallback)
        assertTrue(resolved.useBannerFallback)
    }
}
