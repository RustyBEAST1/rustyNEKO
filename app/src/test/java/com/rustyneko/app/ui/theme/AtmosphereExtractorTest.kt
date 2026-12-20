package com.rustyneko.app.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test

class AtmosphereExtractorTest {

    @Test
    fun `extracts crimson atmosphere from red artwork`() {
        val redArgb = (0xFF shl 24) or (210 shl 16) or (35 shl 8) or 65
        val pixels = IntArray(32 * 32) { redArgb }

        val atmosphere = AtmosphereExtractor.extractFromArgbPixels(pixels)
        assertTrue(atmosphere.accent.red > atmosphere.accent.blue)
        assertTrue(atmosphere.accent.red > atmosphere.accent.green)
    }

    @Test
    fun `extracts azure atmosphere from blue artwork`() {
        val blueArgb = (0xFF shl 24) or (25 shl 16) or (115 shl 8) or 220
        val pixels = IntArray(32 * 32) { blueArgb }

        val atmosphere = AtmosphereExtractor.extractFromArgbPixels(pixels)
        assertTrue(atmosphere.accent.blue > atmosphere.accent.red)
    }
}
