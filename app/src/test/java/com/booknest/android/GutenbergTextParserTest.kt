package com.booknest.android

import com.booknest.android.data.remote.GutenbergTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class GutenbergTextParserTest {

    @Test
    fun stripsGutenbergHeaderAndFooterAndSplitsChapters() {
        val raw = """
            The Project Gutenberg eBook of Sample Classic

            *** START OF THE PROJECT GUTENBERG EBOOK SAMPLE CLASSIC ***

            CHAPTER I
            A Quiet Morning

            It is a truth universally acknowledged that a reader opening a free book in the morning seeks a calm page and clear typography without clutter or distraction.

            * * *

            Another paragraph follows the scene break with _italic emphasis_ and -- em-dashes.

            CHAPTER II. The Journey Continues

            The road wound through the hills while the lanterns burned warm against the twilight.

            *** END OF THE PROJECT GUTENBERG EBOOK SAMPLE CLASSIC ***
            License boilerplate that must not appear in chapters.
        """.trimIndent()

        val parsed = GutenbergTextParser.parse("sample123gut", raw)

        assertEquals("sample123gut", parsed.gutenbergId)
        assertEquals(2, parsed.chapters.size)

        val ch1 = parsed.chapters[0]
        assertEquals("CHAPTER I", ch1.label)
        assertEquals("A Quiet Morning", ch1.subtitle)
        assertTrue(ch1.paragraphs.any { it.isOpeningDropCap })
        assertTrue(ch1.paragraphs.any { it.isSceneBreak })
        assertTrue(ch1.paragraphs.any { it.text.contains("—") })

        val ch2 = parsed.chapters[1]
        assertEquals("CHAPTER II", ch2.label)
        assertEquals("The Journey Continues", ch2.subtitle)
        assertFalse(ch2.paragraphs.any { it.text.contains("License boilerplate") })

        // Progress shares sum to 1.0
        val totalShare = parsed.chapters.sumOf { it.shareFraction.toDouble() }
        assertEquals(1.0, totalShare, 0.001)
        assertEquals(0f, ch1.startFraction, 0.001f)
        assertTrue(ch2.startFraction > 0f && ch2.startFraction < 1f)
    }

    @Test
    fun decodesWindows1252WhenUtf8IsInvalid() {
        val text = "Caf\u00E9 \u2014 Bront\u00EB"
        val win1252Bytes = text.toByteArray(Charset.forName("windows-1252"))
        val decoded = GutenbergTextParser.decodeBytes(win1252Bytes)
        assertTrue(decoded.contains("Café"))
        assertTrue(decoded.contains("Brontë"))
    }
}
