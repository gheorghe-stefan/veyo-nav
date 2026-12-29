package com.veyo.nav.domain.model

/**
 * One segment of a voice instruction paired with its BCP-47 language tag (e.g. `"en"`, `"de-DE"`).
 */
data class SpeechSegment(
    val text: String,
    val localeTag: String,
)

/**
 * Splits English navigation guidance strings into alternating `[baseLocale, localLocale, ...]`
 * chunks so Android TTS pronounces local street, road, and city names with a native accent
 * (e.g. `"In 300 meters, turn right onto "` [en] + `"Bahnhofstrasse"` [de-DE]).
 *
 * Uses zero regex backtracking and returns a single base-locale segment whenever no local
 * noun is matched or the country uses the same language as the base instructions.
 */
object LocalizedSpeechSegmenter {

    private val COUNTRY_TO_TTS_LOCALE = mapOf(
        "DE" to "de-DE",
        "AT" to "de-DE",
        "CH" to "de-DE",
        "LI" to "de-DE",
        "FR" to "fr-FR",
        "LU" to "fr-FR",
        "MC" to "fr-FR",
        "IT" to "it-IT",
        "SM" to "it-IT",
        "VA" to "it-IT",
        "NL" to "nl-NL",
        "BE" to "nl-NL",
        "ES" to "es-ES",
        "PT" to "pt-PT",
        "PL" to "pl-PL",
        "CZ" to "cs-CZ",
        "SK" to "sk-SK",
        "HU" to "hu-HU",
        "RO" to "ro-RO",
        "HR" to "hr-HR",
        "SI" to "sl-SI",
        "DK" to "da-DK",
        "SE" to "sv-SE",
        "NO" to "nb-NO",
    )

    private val CLAUSE_BOUNDARIES = listOf(
        ", then ",
        ", just past ",
        ", just after ",
        ", just before ",
        ", at the ",
        ", at ",
    )

    fun localeTagForCountry(countryCode: String?): String? {
        val code = countryCode?.trim()?.uppercase()?.takeIf { it.length == 2 } ?: return null
        return COUNTRY_TO_TTS_LOCALE[code]
    }

    /**
     * Resolves the active ISO-2 country code at [alongTrackMeters] from route border crossings.
     */
    fun resolveCountryCodeAt(
        route: Route,
        alongTrackMeters: Double,
        fallbackCountryCode: String? = null,
    ): String? {
        val borders = route.dynamicCorridorItems
            .filter { it.type == CorridorItemType.BORDER }
            .sortedBy { it.routeDistanceMeters }
        val lastPassed = borders.lastOrNull { it.routeDistanceMeters <= alongTrackMeters }
        if (lastPassed?.toCountryCode != null) return lastPassed.toCountryCode
        val nextAhead = borders.firstOrNull { it.routeDistanceMeters > alongTrackMeters }
        if (nextAhead?.fromCountryCode != null) return nextAhead.fromCountryCode
        return fallbackCountryCode
    }

    fun segment(
        text: String,
        roadName: String? = null,
        localCountryCode: String? = null,
        baseLocaleTag: String = "en",
    ): List<SpeechSegment> {
        val clean = text.trim().replace(Regex("[.,;\\s]+$"), "").trim()
        if (clean.isEmpty() || clean.none { it.isLetterOrDigit() }) return emptyList()
        val localTag = localeTagForCountry(localCountryCode)
            ?: return listOf(SpeechSegment(clean, baseLocaleTag))
        val baseLang = baseLocaleTag.substringBefore('-').lowercase()
        val localLang = localTag.substringBefore('-').lowercase()
        if (baseLang == localLang) {
            return listOf(SpeechSegment(clean, baseLocaleTag))
        }

        // Build candidate local spans (non-overlapping, ordered by appearance)
        val spans = mutableListOf<IntRange>()

        // 1. Explicit road name if present in text
        roadName?.trim()?.takeIf { it.length >= 3 && !isHighwayRefOnly(it) }?.let { road ->
            val idx = clean.indexOf(road, ignoreCase = false)
            if (idx >= 0) {
                spans += idx until (idx + road.length)
            }
        }

        // 2. "toward <city/destination>" clause (e.g. "Take the ramp toward Zürich/St. Margrethen")
        findPrepositionSpan(clean, " toward ")?.let { addNonOverlapping(spans, it) }

        // 3. "onto <road>" clause if explicit roadName wasn't matched
        if (spans.isEmpty()) {
            findPrepositionSpan(clean, " onto ")?.let { addNonOverlapping(spans, it) }
        }

        if (spans.isEmpty()) {
            return listOf(SpeechSegment(clean, baseLocaleTag))
        }

        spans.sortBy { it.first }
        val result = mutableListOf<SpeechSegment>()
        var cursor = 0
        for (span in spans) {
            if (span.first > cursor) {
                val prefix = sanitizeChunk(clean.substring(cursor, span.first), preserveTrailingSpace = true)
                if (prefix.any { it.isLetterOrDigit() }) {
                    result += SpeechSegment(prefix, baseLocaleTag)
                }
            }
            val localChunk = sanitizeChunk(clean.substring(span.first, span.last + 1), preserveTrailingSpace = false)
            if (localChunk.any { it.isLetterOrDigit() }) {
                result += SpeechSegment(localChunk, localTag)
            }
            cursor = span.last + 1
        }
        if (cursor < clean.length) {
            val tail = sanitizeChunk(clean.substring(cursor), preserveTrailingSpace = false)
            if (tail.any { it.isLetterOrDigit() }) {
                result += SpeechSegment(tail, baseLocaleTag)
            }
        }
        return result.ifEmpty { listOf(SpeechSegment(clean, baseLocaleTag)) }
    }

    private fun sanitizeChunk(raw: String, preserveTrailingSpace: Boolean): String {
        val noTrailingPunct = raw.replace(Regex("[.,;]+$"), "")
        return if (preserveTrailingSpace) {
            noTrailingPunct
        } else {
            noTrailingPunct.trim()
        }
    }

    private fun findPrepositionSpan(text: String, prep: String): IntRange? {
        val prepIdx = text.indexOf(prep, ignoreCase = true)
        if (prepIdx < 0) return null
        val start = prepIdx + prep.length
        if (start >= text.length) return null
        var end = text.length
        for (boundary in CLAUSE_BOUNDARIES) {
            val bIdx = text.indexOf(boundary, startIndex = start, ignoreCase = true)
            if (bIdx in start until end) {
                end = bIdx
            }
        }
        // Trim trailing spaces/punctuation
        while (end > start && text[end - 1] in charArrayOf(' ', ',', '.')) {
            end--
        }
        if (end - start < 3) return null
        val candidate = text.substring(start, end)
        if (isHighwayRefOnly(candidate)) return null
        return start until end
    }

    private fun addNonOverlapping(spans: MutableList<IntRange>, candidate: IntRange) {
        if (spans.none { candidate.first <= it.last && candidate.last >= it.first }) {
            spans += candidate
        }
    }

    private fun isHighwayRefOnly(value: String): Boolean {
        val trimmed = value.trim()
        return trimmed.matches(Regex("^[A-Z]{1,3}\\s?\\d+[a-z]?(/\\s?[A-Z]{1,3}\\s?\\d+[a-z]?)*$"))
    }
}
