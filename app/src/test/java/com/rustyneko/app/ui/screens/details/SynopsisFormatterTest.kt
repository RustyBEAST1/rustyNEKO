package com.rustyneko.app.ui.screens.details

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SynopsisFormatterTest {

    @Test
    fun `converts br and p tags to clean line breaks and strips raw tags`() {
        val raw = "<p>First <b>heroic</b> paragraph.</p><p>Second line<br>after break &amp; <i>italicized</i> text.</p>"
        val formatted = SynopsisFormatter.format(raw)

        assertEquals(
            "First heroic paragraph.\n\nSecond line\nafter break & italicized text.",
            formatted.text,
        )
        assertFalse(formatted.text.contains("<"))
        assertFalse(formatted.text.contains(">"))
        assertTrue(formatted.spanStyles.any { it.item.fontWeight == FontWeight.SemiBold })
        assertTrue(formatted.spanStyles.any { it.item.fontStyle == FontStyle.Italic })
    }

    @Test
    fun `decodes named and unicode numeric html entities`() {
        val raw = "A &ldquo;journey&rdquo; &#x2014; Frieren&#039;s tale &hellip; &#9733;"
        val formatted = SynopsisFormatter.format(raw)

        assertEquals("A \u201Cjourney\u201D \u2014 Frieren's tale \u2026 \u2605", formatted.text)
    }

    @Test
    fun `collapses excessive blank lines`() {
        val raw = "Line 1<br><br><br><br>Line 2"
        val formatted = SynopsisFormatter.format(raw)

        assertEquals("Line 1\n\nLine 2", formatted.text)
    }
}
