package com.veyo.nav.guidance

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.veyo.nav.domain.model.LocalizedSpeechSegmenter
import com.veyo.nav.domain.model.PcmAudioStitcher
import com.veyo.nav.domain.model.SpeechSegment
import com.veyo.nav.domain.model.TurnInstruction
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Crash-safe Android [TextToSpeech] voice guidance adapter with **Seamless PCM Stitching**:
 * - Maintains two pre-warmed TTS engines (`baseTts` for base instructions + `localTts` for the
 *   active country's street/city names) to avoid mid-sentence voice reloads.
 * - For multi-locale phrases (e.g. English + German street name), synthesizes chunks to temp WAVs
 *   in parallel on a background thread, trims trailing/leading dead air via [PcmAudioStitcher],
 *   cross-fades seamlessly (8 ms), and plays as a single continuous [AudioTrack] stream (~0 ms gap).
 * - Falls back automatically to standard `TextToSpeech.speak` if synthesis fails or times out.
 * - Chains overlapping instructions smoothly (capped at 2) instead of cutting off mid-sentence.
 */
class VoiceGuidanceSpeaker(context: Context) {

    private val appContext = context.applicationContext
    private val cacheDir = appContext.cacheDir
    private val isBaseReady = AtomicBoolean(false)
    private val isLocalReady = AtomicBoolean(false)
    private val activeStepKey = AtomicReference<String?>(null)
    private val estimatedSpeechEndMs = AtomicLong(0L)
    private val queuedUtterances = AtomicInteger(0)
    private val playbackGeneration = AtomicLong(0L)
    private val activeAudioTrack = AtomicReference<AudioTrack?>(null)

    private val localeCache = ConcurrentHashMap<String, Locale>()
    private val unavailableLocales = ConcurrentHashMap.newKeySet<String>()
    private val pendingSynthLatches = ConcurrentHashMap<String, CountDownLatch>()
    private val synthSuccess = ConcurrentHashMap<String, Boolean>()

    private var baseLocale: Locale = Locale.ENGLISH
    private var localEngineLocaleTag: String? = null
    private var baseTts: TextToSpeech? = null
    private var localTts: TextToSpeech? = null

    private val speechExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "veyo-tts-stitch").apply { isDaemon = true }
    }
    private val synthPool = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "veyo-tts-synth").apply { isDaemon = true }
    }

    init {
        runCatching {
            baseTts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = baseTts ?: return@TextToSpeech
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
                    engine.setOnUtteranceProgressListener(createProgressListener(isPrimary = true))
                    isBaseReady.set(true)
                }
            }
            localTts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    localTts?.setOnUtteranceProgressListener(createProgressListener(isPrimary = false))
                    isLocalReady.set(true)
                }
            }
        }
    }

    private fun createProgressListener(isPrimary: Boolean) = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) {
            if (utteranceId != null && pendingSynthLatches.containsKey(utteranceId)) {
                synthSuccess[utteranceId] = true
                pendingSynthLatches.remove(utteranceId)?.countDown()
                return
            }
            if (isPrimary && (utteranceId == null || !utteranceId.contains("-seg-") || utteranceId.endsWith("-last"))) {
                onUtteranceCompleted()
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            if (utteranceId != null && pendingSynthLatches.containsKey(utteranceId)) {
                synthSuccess[utteranceId] = false
                pendingSynthLatches.remove(utteranceId)?.countDown()
                return
            }
            if (isPrimary) {
                queuedUtterances.set(0)
                activeStepKey.set(null)
                estimatedSpeechEndMs.set(0L)
            }
        }
    }

    private fun onUtteranceCompleted() {
        val remaining = queuedUtterances.decrementAndGet().coerceAtLeast(0)
        queuedUtterances.set(remaining)
        if (remaining == 0) {
            activeStepKey.set(null)
            estimatedSpeechEndMs.set(0L)
        }
    }

    fun speak(instruction: TurnInstruction) {
        if (!isBaseReady.get()) return
        val baseEngine = baseTts ?: return
        val nowMs = System.currentTimeMillis()
        val speakingStep = activeStepKey.get()
        val newStep = extractStepKey(instruction.id)
        val isStillSpeaking = nowMs < estimatedSpeechEndMs.get() && queuedUtterances.get() > 0

        val shouldChain = isStillSpeaking && queuedUtterances.get() < MAX_CHAINED_UTTERANCES
        val textToSpeak = if (shouldChain && newStep != null && speakingStep != null && newStep != speakingStep) {
            "Then, ${instruction.text}"
        } else {
            instruction.text
        }

        val rawSegments = LocalizedSpeechSegmenter.segment(
            text = textToSpeak,
            roadName = instruction.roadName,
            localCountryCode = instruction.localCountryCode,
            baseLocaleTag = baseLocale.toLanguageTag(),
        )
        val segments = rawSegments.mapNotNull { seg ->
            val cleaned = cleanSpokenText(seg.text)
            if (cleaned.any { it.isLetterOrDigit() }) seg.copy(text = cleaned) else null
        }
        if (segments.isEmpty()) return

        val hasDistinctLocales = segments.size > 1 &&
            segments.any { !isSameLanguage(it.localeTag, baseLocale) } &&
            isLocalReady.get()

        val estDurationMs = estimateSpeechDurationMs(textToSpeak, if (hasDistinctLocales) 1 else segments.size)
        if (shouldChain) {
            estimatedSpeechEndMs.set(estimatedSpeechEndMs.get().coerceAtLeast(nowMs) + estDurationMs)
            queuedUtterances.incrementAndGet()
        } else {
            playbackGeneration.incrementAndGet()
            stopActiveAudioTrack()
            estimatedSpeechEndMs.set(nowMs + estDurationMs)
            queuedUtterances.set(1)
        }
        activeStepKey.set(newStep)
        val myGen = playbackGeneration.get()

        if (hasDistinctLocales) {
            // Synthesize multi-locale chunks in parallel, trim dead-air silence, and play seamlessly!
            speechExecutor.execute {
                if (playbackGeneration.get() != myGen) return@execute
                val stitchedPlayed = runCatching {
                    speakStitchedSeamless(instruction.id, segments, myGen)
                }.getOrDefault(false)
                if (!stitchedPlayed && playbackGeneration.get() == myGen) {
                    speakFallbackDirect(baseEngine, instruction.id, segments, shouldChain)
                }
            }
        } else {
            // Single-locale instruction: zero-overhead direct TTS
            speechExecutor.execute {
                if (playbackGeneration.get() != myGen) return@execute
                speakFallbackDirect(baseEngine, instruction.id, segments, shouldChain)
            }
        }
    }

    private fun speakStitchedSeamless(
        instructionId: String,
        segments: List<SpeechSegment>,
        generation: Long,
    ): Boolean {
        val baseEngine = baseTts ?: return false
        val localEngine = localTts ?: return false
        val tempFiles = ArrayList<File>(segments.size)
        try {
            val futures = segments.mapIndexed { idx, seg ->
                val isBase = isSameLanguage(seg.localeTag, baseLocale)
                val targetLocale = if (isBase) baseLocale else (resolveAvailableLocale(localEngine, seg.localeTag) ?: baseLocale)
                val useLocal = !isBase && targetLocale != baseLocale
                val file = File(cacheDir, "veyo_tts_${generation}_$idx.wav")
                tempFiles += file
                val uttId = "synth_${generation}_$idx"
                synthPool.submit<ByteArray?> {
                    val engine = if (useLocal) localEngine else baseEngine
                    val latch = CountDownLatch(1)
                    pendingSynthLatches[uttId] = latch
                    synthSuccess[uttId] = false
                    synchronized(engine) {
                        if (useLocal && localEngineLocaleTag != targetLocale.toLanguageTag()) {
                            engine.language = targetLocale
                            localEngineLocaleTag = targetLocale.toLanguageTag()
                        } else if (!useLocal) {
                            engine.language = baseLocale
                        }
                        val rc = engine.synthesizeToFile(seg.text, Bundle(), file, uttId)
                        if (rc != TextToSpeech.SUCCESS) {
                            pendingSynthLatches.remove(uttId)
                            return@submit null
                        }
                    }
                    val ok = latch.await(1_400L, TimeUnit.MILLISECONDS) && (synthSuccess.remove(uttId) == true)
                    pendingSynthLatches.remove(uttId)
                    if (ok && file.exists() && file.length() > 44L) file.readBytes() else null
                }
            }

            val wavBytes = futures.map { it.get(1_600L, TimeUnit.MILLISECONDS) ?: return false }
            if (playbackGeneration.get() != generation) return true

            val pcm = PcmAudioStitcher.stitchWavs(wavBytes, keepEdgeMs = 22, crossfadeMs = 8) ?: return false
            if (pcm.samples.isEmpty()) return false
            if (playbackGeneration.get() != generation) return true

            playPcmBlocking(pcm.sampleRateHz, pcm.samples, generation)
            onUtteranceCompleted()
            return true
        } finally {
            tempFiles.forEach { runCatching { it.delete() } }
        }
    }

    private fun playPcmBlocking(sampleRateHz: Int, samples: ShortArray, generation: Long) {
        val byteCount = samples.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(byteCount)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRateHz)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        activeAudioTrack.set(track)
        try {
            track.write(samples, 0, samples.size)
            if (playbackGeneration.get() != generation) return
            track.play()
            val durationMs = ((samples.size * 1_000L) / sampleRateHz) + 40L
            val deadline = System.currentTimeMillis() + durationMs
            while (System.currentTimeMillis() < deadline && playbackGeneration.get() == generation) {
                Thread.sleep(25L)
            }
        } finally {
            activeAudioTrack.compareAndSet(track, null)
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    private fun speakFallbackDirect(
        engine: TextToSpeech,
        instructionId: String,
        segments: List<SpeechSegment>,
        shouldChain: Boolean,
    ) {
        runCatching {
            synchronized(engine) {
                segments.forEachIndexed { index, seg ->
                    val targetLocale = resolveAvailableLocale(engine, seg.localeTag) ?: baseLocale
                    engine.language = targetLocale
                    val queueMode = if (index == 0 && !shouldChain) {
                        TextToSpeech.QUEUE_FLUSH
                    } else {
                        TextToSpeech.QUEUE_ADD
                    }
                    val suffix = if (index == segments.lastIndex) "-seg-$index-last" else "-seg-$index"
                    engine.speak(seg.text, queueMode, null, "$instructionId$suffix")
                }
            }
        }
    }

    private fun isSameLanguage(bcp47Tag: String, locale: Locale): Boolean =
        bcp47Tag.equals(locale.toLanguageTag(), ignoreCase = true) ||
            bcp47Tag.substringBefore('-').equals(locale.language, ignoreCase = true)

    private fun resolveAvailableLocale(engine: TextToSpeech, bcp47Tag: String): Locale? {
        if (isSameLanguage(bcp47Tag, baseLocale)) return baseLocale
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

    private fun stopActiveAudioTrack() {
        val track = activeAudioTrack.getAndSet(null) ?: return
        runCatching { track.stop() }
        runCatching { track.release() }
    }

    fun stop() {
        playbackGeneration.incrementAndGet()
        stopActiveAudioTrack()
        activeStepKey.set(null)
        estimatedSpeechEndMs.set(0L)
        queuedUtterances.set(0)
        runCatching { baseTts?.stop() }
        runCatching { localTts?.stop() }
    }

    fun shutdown() {
        isBaseReady.set(false)
        isLocalReady.set(false)
        stop()
        runCatching { baseTts?.shutdown() }
        runCatching { localTts?.shutdown() }
        baseTts = null
        localTts = null
        runCatching { speechExecutor.shutdownNow() }
        runCatching { synthPool.shutdownNow() }
    }

    internal companion object {
        private const val MAX_CHAINED_UTTERANCES = 2

        fun cleanSpokenText(raw: String): String = raw
            .replace(" / ", ", ")
            .replace("/", ", ")
            .replace(Regex("[.,;\\s]+$"), "")
            .trim()

        fun estimateSpeechDurationMs(text: String, segmentCount: Int): Long {
            val baseMs = (text.length * 64L).coerceAtLeast(1_000L)
            val switchPauseMs = (segmentCount - 1).coerceAtLeast(0) * 180L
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
