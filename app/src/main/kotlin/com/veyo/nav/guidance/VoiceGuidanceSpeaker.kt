package com.veyo.nav.guidance

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.veyo.nav.domain.model.LocalizedSpeechSegmenter
import com.veyo.nav.domain.model.TurnInstruction
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Crash-safe Android [TextToSpeech] voice guidance adapter.
 * - Estimates whether an in-progress instruction will finish before the next one arrives;
 *   if it is still speaking, chains the new instruction smoothly (`QUEUE_ADD`, bounded to
 *   avoid long demo-mode backlogs) instead of cutting it off mid-sentence.
 * - Speaks local road/city names using the route country's TTS locale when installed (Option A),
 *   falling back silently to the base instruction language when unavailable.
 */
class VoiceGuidanceSpeaker(context: Context) {

    private val isReady = AtomicBoolean(false)
    private val activeStepKey = AtomicReference<String?>(null)
    private val estimatedSpeechEndMs = AtomicLong(0L)
    private val queuedUtterances = AtomicInteger(0)
    private val localeCache = ConcurrentHashMap<String, Locale>()
    private val unavailableLocales = ConcurrentHashMap.newKeySet<String>()
    private var baseLocale: Locale = Locale.ENGLISH
    private var tts: TextToSpeech? = null

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val preferred = Locale.getDefault()
                    val langResult = engine.setLanguage(preferred)
                    baseLocale = if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                        langResult == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        engine.setLanguage(Locale.ENGLISH)
                        Locale.ENGLISH
                    } else {
                        preferred
                    }
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = Unit
                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == null || !utteranceId.contains("-seg-") || utteranceId.endsWith("-last")) {
                                val remaining = queuedUtterances.decrementAndGet().coerceAtLeast(0)
                                queuedUtterances.set(remaining)
                                if (remaining == 0) {
                                    activeStepKey.set(null)
                                    estimatedSpeechEndMs.set(0L)
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            queuedUtterances.set(0)
                            activeStepKey.set(null)
                            estimatedSpeechEndMs.set(0L)
                        }
                    })
                    isReady.set(true)
                }
            }
        }
    }

    fun speak(instruction: TurnInstruction) {
        if (!isReady.get()) return
        val engine = tts ?: return
        val nowMs = System.currentTimeMillis()
        val speakingStep = activeStepKey.get()
        val newStep = extractStepKey(instruction.id)
        val isStillSpeaking = nowMs < estimatedSpeechEndMs.get() && queuedUtterances.get() > 0

        // Chain instruction B after A if A is still speaking and backlog is small (<= 1 queued behind A).
        val shouldChain = isStillSpeaking && queuedUtterances.get() < MAX_CHAINED_UTTERANCES
        val textToSpeak = if (shouldChain && newStep != null && speakingStep != null && newStep != speakingStep) {
            "Then, ${instruction.text}"
        } else {
            instruction.text
        }

        val segments = LocalizedSpeechSegmenter.segment(
            text = textToSpeak,
            roadName = instruction.roadName,
            localCountryCode = instruction.localCountryCode,
            baseLocaleTag = baseLocale.toLanguageTag(),
        )
        if (segments.isEmpty()) return

        val estDurationMs = estimateSpeechDurationMs(textToSpeak, segments.size)
        if (shouldChain) {
            estimatedSpeechEndMs.set(estimatedSpeechEndMs.get().coerceAtLeast(nowMs) + estDurationMs)
            queuedUtterances.incrementAndGet()
        } else {
            estimatedSpeechEndMs.set(nowMs + estDurationMs)
            queuedUtterances.set(1)
        }
        activeStepKey.set(newStep)

        runCatching {
            segments.forEachIndexed { index, seg ->
                val spokenText = seg.text
                    .replace(" / ", ", ")
                    .replace("/", ", ")
                    .replace(Regex("[.,;\\s]+$"), "")
                    .trim()
                if (spokenText.none { it.isLetterOrDigit() }) return@forEachIndexed
                val targetLocale = resolveAvailableLocale(engine, seg.localeTag) ?: baseLocale
                engine.language = targetLocale
                val queueMode = if (index == 0 && !shouldChain) {
                    TextToSpeech.QUEUE_FLUSH
                } else {
                    TextToSpeech.QUEUE_ADD
                }
                val suffix = if (index == segments.lastIndex) "-seg-$index-last" else "-seg-$index"
                engine.speak(spokenText, queueMode, null, "${instruction.id}$suffix")
            }
        }
    }

    private fun resolveAvailableLocale(engine: TextToSpeech, bcp47Tag: String): Locale? {
        if (bcp47Tag.equals(baseLocale.toLanguageTag(), ignoreCase = true) ||
            bcp47Tag.substringBefore('-').equals(baseLocale.language, ignoreCase = true)
        ) {
            return baseLocale
        }
        if (bcp47Tag in unavailableLocales) return null
        localeCache[bcp47Tag]?.let { return it }

        val candidate = Locale.forLanguageTag(bcp47Tag)
        val avail = runCatching { engine.isLanguageAvailable(candidate) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        return if (avail >= TextToSpeech.LANG_AVAILABLE) {
            localeCache[bcp47Tag] = candidate
            candidate
        } else {
            unavailableLocales.add(bcp47Tag)
            null
        }
    }

    fun stop() {
        activeStepKey.set(null)
        estimatedSpeechEndMs.set(0L)
        queuedUtterances.set(0)
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        isReady.set(false)
        activeStepKey.set(null)
        estimatedSpeechEndMs.set(0L)
        queuedUtterances.set(0)
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }

    internal companion object {
        private const val MAX_CHAINED_UTTERANCES = 2

        fun estimateSpeechDurationMs(text: String, segmentCount: Int): Long {
            val baseMs = (text.length * 68L).coerceAtLeast(1_200L)
            val switchPauseMs = (segmentCount - 1).coerceAtLeast(0) * 250L
            return baseMs + switchPauseMs
        }

        fun extractStepKey(instructionId: String?): String? {
            if (instructionId.isNullOrBlank()) return null
            val stepMarker = instructionId.indexOf("-step-")
            if (stepMarker < 0) return null
            val stageDash = instructionId.indexOf('-', startIndex = stepMarker + 6)
            return if (stageDash > stepMarker) instructionId.substring(0, stageDash) else instructionId
        }
    }
}
