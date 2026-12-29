package com.veyo.nav.domain

import com.veyo.nav.domain.model.LocalizedSpeechSegmenter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LocalizedSpeechSegmenterTest {

    @Test
    fun `splits German street name inside English turn instruction`() {
        val segments = LocalizedSpeechSegmenter.segment(
            text = "In 300 meters, turn right onto Bahnhofstrasse",
            roadName = "Bahnhofstrasse",
            localCountryCode = "CH",
            baseLocaleTag = "en",
        )
        assertEquals(2, segments.size)
        assertEquals("en", segments[0].localeTag)
        assertEquals("In 300 meters, turn right onto ", segments[0].text)
        assertEquals("de-DE", segments[1].localeTag)
        assertEquals("Bahnhofstrasse", segments[1].text)
    }

    @Test
    fun `splits toward destination clause while keeping trailing landmark in English`() {
        val segments = LocalizedSpeechSegmenter.segment(
            text = "Take the ramp toward Zürich/St. Margrethen, just after the tunnel",
            roadName = null,
            localCountryCode = "CH",
            baseLocaleTag = "en",
        )
        assertEquals(3, segments.size)
        assertEquals("en", segments[0].localeTag)
        assertEquals("Take the ramp toward ", segments[0].text)
        assertEquals("de-DE", segments[1].localeTag)
        assertEquals("Zürich/St. Margrethen", segments[1].text)
        assertEquals("en", segments[2].localeTag)
        assertEquals(", just after the tunnel", segments[2].text)
    }

    @Test
    fun `keeps pure highway references in base English locale`() {
        val segments = LocalizedSpeechSegmenter.segment(
            text = "Keep right onto A13/E 43",
            roadName = "A13/E 43",
            localCountryCode = "CH",
            baseLocaleTag = "en",
        )
        assertEquals(1, segments.size)
        assertEquals("en", segments[0].localeTag)
    }

    @Test
    fun `does not split when country uses same base language`() {
        val segments = LocalizedSpeechSegmenter.segment(
            text = "In 200 meters, turn left onto Bahnhofstrasse",
            roadName = "Bahnhofstrasse",
            localCountryCode = "DE",
            baseLocaleTag = "de",
        )
        assertEquals(1, segments.size)
        assertEquals("de", segments[0].localeTag)
    }

    @Test
    fun `drops trailing punctuation-only tail so TTS never says dot`() {
        val segments = LocalizedSpeechSegmenter.segment(
            text = "Stay on Trogenerstrasse.",
            roadName = "Trogenerstrasse",
            localCountryCode = "CH",
            baseLocaleTag = "en",
        )
        assertEquals(2, segments.size)
        assertEquals("Stay on ", segments[0].text)
        assertEquals("en", segments[0].localeTag)
        assertEquals("Trogenerstrasse", segments[1].text)
        assertEquals("de-DE", segments[1].localeTag)
    }
}
