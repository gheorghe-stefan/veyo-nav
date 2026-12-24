package com.veyo.nav.guidance

import android.content.Context
import android.speech.tts.TextToSpeech
import com.veyo.nav.domain.model.GuidancePriority
import com.veyo.nav.domain.model.TurnInstruction
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Crash-safe Android [TextToSpeech] voice guidance adapter.
 * Follows device system locale with automatic fallback to English.
 */
class VoiceGuidanceSpeaker(context: Context) {

    private val isReady = AtomicBoolean(false)
    private var tts: TextToSpeech? = null

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val preferred = Locale.getDefault()
                    val langResult = engine.setLanguage(preferred)
                    if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                        langResult == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        engine.setLanguage(Locale.ENGLISH)
                    }
                    isReady.set(true)
                }
            }
        }
    }

    fun speak(instruction: TurnInstruction) {
        if (!isReady.get()) return
        val queueMode = when (instruction.priority) {
            GuidancePriority.HIGH, GuidancePriority.CRITICAL -> TextToSpeech.QUEUE_FLUSH
            GuidancePriority.LOW, GuidancePriority.NORMAL -> TextToSpeech.QUEUE_ADD
        }
        runCatching {
            tts?.speak(instruction.text, queueMode, null, instruction.id)
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        isReady.set(false)
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
