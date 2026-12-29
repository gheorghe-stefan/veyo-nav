package com.veyo.nav.guidance

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.veyo.nav.domain.model.LocalizedSpeechSegmenter
import com.veyo.nav.domain.model.TurnInstruction
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Crash-safe Android [TextToSpeech] voice guidance adapter.
 * - Always flushes stale queued utterances so prompts never lag behind the car.
 * - Tracks the active maneuver step key and cuts off speech immediately once that turn passes.
 * - Speaks local road/city names using the route country's TTS locale when installed (Option A),
 *   falling back silently to the base instruction language when unavailable.
 */
class VoiceGuidanceSpeaker(context: Context) {

    private val isReady = AtomicBoolean(false)
    private val activeStepKey = AtomicReference<String?>(null)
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
                            if (extractStepKey(utteranceId) == activeStepKey.get()) {
                                // Only clear after the last segment of a multi-part utterance finishes
                                if (utteranceId == null || !utteranceId.contains("-seg-") || utteranceId.endsWith("-last")) {
                                    activeStepKey.set(null)
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (extractStepKey(utteranceId) == activeStepKey.get()) {
                                activeStepKey.set(null)
                            }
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
        val segments = LocalizedSpeechSegmenter.segment(
            text = instruction.text,
            roadName = instruction.roadName,
            localCountryCode = instruction.localCountryCode,
            baseLocaleTag = baseLocale.toLanguageTag(),
        )
        if (segments.isEmpty()) return

        activeStepKey.set(extractStepKey(instruction.id))
        runCatching {
            segments.forEachIndexed { index, seg ->
                val targetLocale = resolveAvailableLocale(engine, seg.localeTag) ?: baseLocale
                engine.language = targetLocale
                val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                val suffix = if (index == segments.lastIndex) "-seg-$index-last" else "-seg-$index"
                engine.speak(seg.text, queueMode, null, "${instruction.id}$suffix")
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

    /**
     * Immediately cuts off an in-progress utterance if navigation has moved past that step.
     */
    fun stopIfStepChanged(currentInstructionId: String?) {
        val speakingStep = activeStepKey.get() ?: return
        val currentStep = extractStepKey(currentInstructionId)
        if (currentStep == null || currentStep != speakingStep) {
            stop()
        }
    }

    fun stop() {
        activeStepKey.set(null)
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        isReady.set(false)
        activeStepKey.set(null)
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }

    internal companion object {
        fun extractStepKey(instructionId: String?): String? {
            if (instructionId.isNullOrBlank()) return null
            val stepMarker = instructionId.indexOf("-step-")
            if (stepMarker < 0) return null
            val stageDash = instructionId.indexOf('-', startIndex = stepMarker + 6)
            return if (stageDash > stepMarker) instructionId.substring(0, stageDash) else instructionId
        }
    }
}
