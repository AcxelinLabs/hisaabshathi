package com.acxelinlabs.hisaabsaathi.speech

import kotlinx.coroutines.ensureActive
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.models.Catalog
import com.acxelinlabs.hisaabsaathi.models.PackManager
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineNemoEncDecCtcModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.sqrt

private const val SAMPLE_RATE = 16_000

/** How one attempt to listen ended. Each case gets its own message, so a failure is never reported as "not understood". */
sealed interface Heard {
    /** [audio]: what was recorded (16 kHz, -1..1), when the app's own engine heard it. */
    class Text(val text: String, val audio: FloatArray? = null) : Heard
    /** The microphone worked but nobody spoke (or nothing recognisable was said). */
    data object Silence : Heard
    /** Something went wrong; [detail] is technical and shown only in Settings. */
    data class Failed(val kind: Kind, val detail: String) : Heard
    enum class Kind { MIC, ENGINE, NO_LANGUAGE }
}
private const val WINDOW = 512 // Silero VAD v5 requires exactly 512 samples at 16 kHz.

/** An entry or question ends after 3 s of silence: time to think of the next number. */
const val END_SILENCE_SECONDS = 3f

/** A yes or no, or a setup answer, ends sooner: it is one or two words. */
const val SHORT_END_SILENCE_SECONDS = 1.3f

/** Nobody has said anything for this long: stop listening (the mic is not left open). */
const val NO_SPEECH_SECONDS = 5

/** Setup questions give a hesitant worker a bit longer to start speaking. */
const val SETUP_NO_SPEECH_SECONDS = 8

/**
 * Speech-to-text that runs entirely on the phone with the downloaded IndicConformer model.
 * Audio is held in memory only for the length of one utterance and is never written to disk.
 */
class OnDeviceStt(private val packs: PackManager) {
    private val lock = Mutex()
    private var recognizer: OfflineRecognizer? = null
    private var loadedFor: Lang? = null

    @Volatile private var stopRequested = false

    fun available(lang: Lang): Boolean = packs.isReady(Catalog.stt(lang))

    /** Ends the current recording early (the worker tapped the mic again). */
    fun stop() { stopRequested = true }

    /** Frees the speech model (~200 MB); it reloads on the next listen. Called when memory runs low. */
    suspend fun release() = lock.withLock {
        recognizer?.release(); recognizer = null; loadedFor = null
    }

    /**
     * Records until the speaker pauses (or [maxSeconds]), then transcribes.
     * [onLevel] receives 0..1 loudness for the mic animation; [onRecorded] fires when
     * recording ends and recognition begins.
     */
    @SuppressLint("MissingPermission")
    suspend fun listen(
        lang: Lang,
        maxSeconds: Int = 20,
        onLevel: (Float) -> Unit = {},
        onRecorded: () -> Unit = {},
        /** Silence after speech that ends the recording: 3 s for an entry or question, shorter for a yes or no. */
        endSilenceSeconds: Float = END_SILENCE_SECONDS,
        /** Seconds to wait for the worker to start speaking before stopping on silence. */
        noSpeechSeconds: Int = NO_SPEECH_SECONDS,
    ): Heard = withContext(Dispatchers.Default) {
        lock.withLock {
            stopRequested = false
            val pack = Catalog.stt(lang)
            val vadFile = packs.file(pack.files.first { it.path.endsWith("silero_vad_v5.onnx") })
            val vad = try { Vad(
                null,
                VadModelConfig().apply {
                    sileroVadModelConfig = SileroVadModelConfig().apply {
                        model = vadFile.path
                        threshold = 0.5f
                        minSilenceDuration = 0.5f
                        minSpeechDuration = 0.25f
                        windowSize = WINDOW
                        maxSpeechDuration = maxSeconds.toFloat()
                    }
                    sampleRate = SAMPLE_RATE
                    numThreads = 1
                },
            ) } catch (e: Throwable) {
                return@withLock Heard.Failed(Heard.Kind.ENGINE, "VAD: ${e.message ?: e.javaClass.simpleName}")
            }
            val samples = try {
                record(vad, maxSeconds, onLevel, endSilenceSeconds, noSpeechSeconds)
            } catch (e: Exception) {
                return@withLock Heard.Failed(Heard.Kind.MIC, e.message ?: e.javaClass.simpleName)
            } finally {
                vad.release()
            }
            onRecorded()
            if (samples.size < SAMPLE_RATE / 4) return@withLock Heard.Silence
            try {
                val rec = recognizerFor(lang)
                val stream = rec.createStream()
                try {
                    stream.acceptWaveform(samples, SAMPLE_RATE)
                    rec.decode(stream)
                    rec.getResult(stream).text.trim().let { if (it.isEmpty()) Heard.Silence else Heard.Text(it, samples) }
                } finally {
                    stream.release()
                }
            } catch (e: Throwable) {
                Heard.Failed(Heard.Kind.ENGINE, "STT: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun record(vad: Vad, maxSeconds: Int, onLevel: (Float) -> Unit, endSilenceSeconds: Float, noSpeechSeconds: Int): FloatArray {
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        // Some phones refuse the speech-tuned source; fall back to the plain microphone.
        val recorder = listOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC).firstNotNullOfOrNull { source ->
            runCatching {
                AudioRecord(source, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, WINDOW * 8))
            }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED || run { it.release(); false } }
        } ?: error("microphone could not start (minBuffer=$minBuf)")
        val all = FloatArray(maxSeconds * SAMPLE_RATE)
        var count = 0
        val pcm = ShortArray(WINDOW)
        val chunk = FloatArray(WINDOW)
        var heardSpeech = false
        var quietWindows = 0
        // Stop after [endSilenceSeconds] of silence once speech was heard, or [noSpeechSeconds] if nobody spoke.
        val endSilence = (endSilenceSeconds * SAMPLE_RATE / WINDOW).toInt()
        val noSpeechLimit = noSpeechSeconds * SAMPLE_RATE
        try {
            // Inside the try: if starting fails the microphone is still released for next time.
            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) error("microphone is busy (another app may be using it)")
            var emptyReads = 0
            while (!stopRequested && count + WINDOW <= all.size) {
                var got = 0
                while (got < WINDOW) {
                    val n = recorder.read(pcm, got, WINDOW - got)
                    if (n < 0) error("microphone read failed ($n)")
                    if (n == 0) {
                        // A microphone that delivers nothing must not hang the app.
                        if (++emptyReads > 400) error("microphone gave no sound")
                        Thread.sleep(5)
                        continue
                    }
                    got += n
                }
                var energy = 0.0
                for (i in 0 until WINDOW) {
                    val v = pcm[i] / 32768f
                    chunk[i] = v
                    energy += v * v
                }
                System.arraycopy(chunk, 0, all, count, WINDOW)
                count += WINDOW
                onLevel((sqrt(energy / WINDOW) * 6).toFloat().coerceIn(0f, 1f))

                vad.acceptWaveform(chunk)
                if (vad.isSpeechDetected()) {
                    heardSpeech = true
                    quietWindows = 0
                } else if (heardSpeech) {
                    if (++quietWindows >= endSilence) break
                } else if (count > noSpeechLimit) {
                    return FloatArray(0)
                }
            }
        } finally {
            recorder.stop()
            recorder.release()
            onLevel(0f)
        }
        return if (heardSpeech) all.copyOf(count) else FloatArray(0)
    }

    private fun recognizerFor(lang: Lang): OfflineRecognizer {
        recognizer?.let {
            if (loadedFor == lang) return it
            // Forget the old model before loading the next: if loading fails, nothing may use the freed one.
            recognizer = null; loadedFor = null
            it.release()
        }
        val pack = Catalog.stt(lang)
        val model = packs.file(pack.files.first { it.path.endsWith("model.int8.onnx") })
        val tokens = packs.file(pack.files.first { it.path.endsWith("tokens.txt") })
        val config = OfflineRecognizerConfig().apply {
            modelConfig = OfflineModelConfig().apply {
                nemo = OfflineNemoEncDecCtcModelConfig(model.path)
                this.tokens = tokens.path
                numThreads = 2
            }
            decodingMethod = "greedy_search"
        }
        return OfflineRecognizer(null, config).also { recognizer = it; loadedFor = lang }
    }

    /** Frees ~300 MB when the app goes to the background or before the language model loads. */
    suspend fun unload() = lock.withLock {
        recognizer?.release()
        recognizer = null
        loadedFor = null
    }
}

/**
 * Fallback for before the voice pack is downloaded: Android's own recogniser, used ONLY in
 * its on-device mode (Android 12+), so audio still never leaves the phone.
 */
class SystemOnDeviceStt(private val context: Context) {
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private var noSpeech: Runnable = Runnable {}
    private var current: SpeechRecognizer? = null

    fun available(): Boolean = runCatching {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    }.getOrDefault(false)

    /** Screen 1 only (saying "Hindi", "Tamil", "English" — no personal data): also works on Android 10/11 phones. */
    fun availableForLanguageChoice(): Boolean =
        available() || runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    /** The worker tapped the mic again: finish now with what was heard so far. */
    fun stop() { main.post { runCatching { current?.stopListening() } } }

    suspend fun listen(lang: Lang, onLevel: (Float) -> Unit = {}, onRecorded: () -> Unit = {}, noSpeechSeconds: Int = NO_SPEECH_SECONDS): Heard = withContext(Dispatchers.Main) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@withContext Heard.Failed(Heard.Kind.NO_LANGUAGE, "Android < 12")
        // Some phones' recognisers never answer; do not leave the worker on "Listening" for ever.
        kotlinx.coroutines.withTimeoutOrNull(30_000) { recognise(lang, onLevel, onRecorded, onDeviceOnly = true, noSpeechSeconds = noSpeechSeconds) }
            ?: Heard.Failed(Heard.Kind.NO_LANGUAGE, "system recogniser did not answer")
    }

    /**
     * Listens on Screen 1 for a spoken language name or number (1..6). Uses on-device recognition
     * when available, falling back to the phone's speech recogniser on Android 10/11 so Screen 1
     * still works by voice before any pack is downloaded. Never used for name, PIN or ledger data.
     */
    suspend fun listenLanguage(lang: Lang, onLevel: (Float) -> Unit = {}, onRecorded: () -> Unit = {}): Heard = withContext(Dispatchers.Main) {
        val onDevice = available()
        if (!onDevice && !runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
            return@withContext Heard.Failed(Heard.Kind.NO_LANGUAGE, "no speech recogniser")
        }
        kotlinx.coroutines.withTimeoutOrNull(15_000) { recognise(lang, onLevel, onRecorded, onDeviceOnly = onDevice, noSpeechSeconds = SETUP_NO_SPEECH_SECONDS) }
            ?: Heard.Silence
    }

    private suspend fun recognise(lang: Lang, onLevel: (Float) -> Unit, onRecorded: () -> Unit, onDeviceOnly: Boolean, noSpeechSeconds: Int = NO_SPEECH_SECONDS): Heard =
        suspendCancellableCoroutine<Heard> { cont ->
            val sr = if (onDeviceOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
            current = sr
            var destroyed = false
            fun destroy() { if (!destroyed) { destroyed = true; if (current === sr) current = null; runCatching { sr.destroy() } } }
            fun finish(result: Heard) {
                main.removeCallbacks(noSpeech)
                destroy()
                if (cont.isActive) cont.resume(result)
            }
            noSpeech = Runnable { if (cont.isActive) { runCatching { sr.cancel() }; finish(Heard.Silence) } }
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    finish(if (text.isBlank()) Heard.Silence else Heard.Text(text))
                }
                override fun onError(error: Int) = finish(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> Heard.Silence
                        SpeechRecognizer.ERROR_AUDIO -> Heard.Failed(Heard.Kind.MIC, "system recogniser error $error")
                        // 12 language not supported, 13 language unavailable, others: no usable offline model
                        else -> Heard.Failed(Heard.Kind.NO_LANGUAGE, "system recogniser error $error")
                    },
                )
                override fun onEndOfSpeech() = onRecorded()
                // Nobody speaks for [noSpeechSeconds]: stop listening, as with the app's own recogniser.
                override fun onReadyForSpeech(params: Bundle?) { main.postDelayed(noSpeech, noSpeechSeconds * 1000L) }
                override fun onBeginningOfSpeech() { main.removeCallbacks(noSpeech) }
                override fun onRmsChanged(rmsdB: Float) {
                    // Android SpeechRecognizer reports roughly -2..10 dB; normalize to 0..1 for the mic pulse ring.
                    onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
                }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            runCatching {
                sr.startListening(
                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale(lang).toLanguageTag()),
                )
            }.onFailure { finish(Heard.Failed(Heard.Kind.NO_LANGUAGE, "system recogniser: ${it.javaClass.simpleName}")) }
            // The recogniser must be destroyed on the main thread, whichever thread cancels.
            cont.invokeOnCancellation { main.post { destroy() } }
        }
}

fun locale(lang: Lang): Locale = Locale(lang.code, "IN")

/**
 * Reads text aloud. Uses the app's own Indian-language voice when its pack is installed
 * (clearer, works with no internet, and covers Odia, which many phones lack), otherwise the
 * phone's text-to-speech engine. If neither can speak the language, [speak] returns false and
 * the app shows the text instead.
 */
class Speaker(context: Context, private val packs: com.acxelinlabs.hisaabsaathi.models.PackManager) {
    private val app = context.applicationContext
    private var ready = false
    private val tts: TextToSpeech = TextToSpeech(app) { status ->
        ready = status == TextToSpeech.SUCCESS
        if (ready) tts.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id != null && id == finalUtteranceId) {
                    phoneSpeaking = false
                    spoken?.complete(Unit)
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (isCurrentUtterance(id)) {
                    phoneSpeaking = false
                    spoken?.complete(Unit)
                }
            }
            override fun onError(id: String?, errorCode: Int) {
                if (isCurrentUtterance(id)) {
                    phoneSpeaking = false
                    spoken?.complete(Unit)
                }
            }
            override fun onStop(id: String?, interrupted: Boolean) {
                if (isCurrentUtterance(id)) {
                    phoneSpeaking = false
                    spoken?.complete(Unit)
                }
            }
        })
    }

    /** Completes when the phone's voice has finished the current text (for [speakAndWait]). */
    @Volatile private var spoken: kotlinx.coroutines.CompletableDeferred<Unit>? = null
    private val utteranceSeq = java.util.concurrent.atomic.AtomicLong(0L)
    @Volatile private var activeUtterancePrefix: String? = null
    @Volatile private var finalUtteranceId: String? = null

    private fun isCurrentUtterance(id: String?): Boolean =
        id != null && (id == finalUtteranceId || activeUtterancePrefix?.let { id.startsWith(it) } == true)
    private val voice = VoiceEngine(app)
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main)
    private var job: kotlinx.coroutines.Job? = null
    private var player: android.media.MediaPlayer? = null

    /** "female" or "male", for the app's own voices. */
    var voiceName: String = "female"

    private fun systemCanSpeak(lang: Lang) = ready && tts.isLanguageAvailable(locale(lang)) >= TextToSpeech.LANG_AVAILABLE

    private fun voiceDir(lang: Lang): java.io.File? {
        val pack = com.acxelinlabs.hisaabsaathi.models.Catalog.voice(lang) ?: return null
        return if (packs.isReady(pack) && voice.usable) packs.file(pack.files.first()).parentFile else null
    }

    /** Serialises native MediaPlayer & TextToSpeech Binder calls off the Main thread so taps never lag. */
    private val audioExec = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "HisaabAudio").apply { isDaemon = true }
    }
    private val speechGen = java.util.concurrent.atomic.AtomicLong(0)
    @Volatile private var phoneSpeaking = false

    /**
     * True while the microphone is open. The app never speaks or plays a recording then, whoever asks (a guide, a question, a reply
     * that arrives late): its own voice would be recorded as the worker's answer. Set by the listener, cleared when it closes.
     */
    @Volatile var micOpen = false

    fun canSpeak(lang: Lang): Boolean = voiceDir(lang) != null || systemCanSpeak(lang)

    /** Something is being said right now (the app's voice or the phone's). Never blocks the Main thread. */
    fun isSpeaking(): Boolean =
        job?.isActive == true || spoken?.isCompleted == false || phoneSpeaking ||
            runCatching { player?.isPlaying == true }.getOrDefault(false)

    /**
     * Speaks [text] with the app's own voice when it is installed, else the phone's. Long text is
     * spoken sentence by sentence: the first sentence starts within a second or two and the
     * next is prepared while one plays, instead of waiting (and timing out) for the whole text.
     */
    fun speak(text: String, lang: Lang): Boolean {
        stop()
        if (micOpen) return true // the mic is open: stay silent (reported as spoken so no text fallback pops up)
        val gen = speechGen.get()
        val dir = voiceDir(lang)
        if (dir != null) {
            job = scope.launch { speakOwn(dir, text, lang) }
            return true
        }
        if (!ready) return false
        phoneSpeaking = true
        audioExec.execute {
            if (speechGen.get() != gen) return@execute
            if (!speakWithPhone(text, lang)) phoneSpeaking = false
        }
        return true
    }

    /**
     * Speaks [text] and returns once it has been said (or could not be), so the app can listen
     * for the answer straight after a question. Never waits more than [maxMs].
     */
    suspend fun speakAndWait(text: String, lang: Lang, maxMs: Long = 30_000) {
        stop()
        // A caller that was cancelled (the page was left) must not start speaking; and if it is cancelled while the phone's voice
        // is talking, that voice is stopped with it instead of finishing the sentence over the next page.
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        if (micOpen) return
        kotlinx.coroutines.withTimeoutOrNull(maxMs) {
            val dir = voiceDir(lang)
            if (dir != null) {
                // Run in [job] like [speak], so [stop] cancels it (a tap on the mic must silence the voice at once).
                val own = scope.launch {
                    try { speakOwn(dir, text, lang, waitForPhone = true) }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { /* a failed voice must not close the app: the worker just hears nothing */ }
                }
                job = own
                own.join()
                return@withTimeoutOrNull
            }
            val done = kotlinx.coroutines.CompletableDeferred<Unit>()
            spoken = done
            if (speakWithPhone(text, lang)) {
                try { done.await() } catch (e: kotlinx.coroutines.CancellationException) { stop(); throw e }
            } else if (spoken === done) spoken = null
        }
    }

    private suspend fun speakOwn(dir: java.io.File, text: String, lang: Lang, waitForPhone: Boolean = false) {
        val parts = sentences(text)
        var next: kotlinx.coroutines.Deferred<java.io.File?>? = null
        kotlinx.coroutines.coroutineScope {
            for ((i, part) in parts.withIndex()) {
                val wav = next?.await() ?: voice.synthesize(dir, part, lang, voiceName)
                if (wav == null) {
                    // Fall back to phone TTS for THIS and all remaining sentences (not only i == 0),
                    // so multi-part prompts like "Loan taken, 50 rupees. From Ramesh. Is this right?"
                    // never cut off mid-sentence if offline TTS fails on one fragment.
                    val remaining = parts.drop(i).joinToString(" ")
                    val done = kotlinx.coroutines.CompletableDeferred<Unit>()
                    if (waitForPhone) spoken = done
                    if (speakWithPhone(remaining, lang) && waitForPhone) done.await()
                    else if (spoken === done) spoken = null
                    break
                }
                next = parts.getOrNull(i + 1)?.let { p -> async { voice.synthesize(dir, p, lang, voiceName) } }
                if (i > 0) kotlinx.coroutines.delay(380)
                playAndWait(wav)
            }
        }
    }

    /**
     * Sentences (split at . ? ! । |), long ones also at commas, so each is quick to make.
     * Short fragments (e.g. "From Ramesh.") are merged into their neighbour when combined length
     * stays under 140 chars so offline TTS never stumbles on 1-2 word fragments.
     */
    private fun sentences(text: String): List<String> {
        val raw = text.split(Regex("(?<=[.?!।|])\\s+")).flatMap { s ->
            if (s.length <= 140) listOf(s) else s.split(Regex("(?<=,)\\s+")).fold(mutableListOf<String>()) { acc, c ->
                if (acc.isNotEmpty() && acc.last().length + c.length < 140) acc[acc.size - 1] = acc.last() + " " + c else acc += c
                acc
            }
        }.map { it.trim() }.filter { it.any(Char::isLetterOrDigit) }
        if (raw.size <= 1) return raw.ifEmpty { listOf(text) }
        val merged = mutableListOf<String>()
        for (part in raw) {
            if (merged.isNotEmpty() && part.length < 28 && merged.last().length + part.length + 1 <= 140) {
                merged[merged.size - 1] = merged.last() + " " + part
            } else {
                merged += part
            }
        }
        return merged
    }

    /** Plays one file and returns when it has finished (or right away if it cannot be played). */
    private suspend fun playAndWait(file: java.io.File) = kotlinx.coroutines.suspendCancellableCoroutine<Unit> { cont ->
        // The block still runs when the coroutine was cancelled just before (a tap on the mic): do not start the sound then.
        if (!cont.isActive || micOpen) { if (cont.isActive) cont.resumeWith(Result.success(Unit)); return@suspendCancellableCoroutine }
        val ok = runCatching {
            player = android.media.MediaPlayer().apply {
                setAudioAttributes(
                    android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build(),
                )
                setDataSource(file.path)
                setOnCompletionListener { mp ->
                    mp.release(); if (player === mp) player = null
                    if (cont.isActive) cont.resumeWith(Result.success(Unit))
                }
                setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }; if (player === mp) player = null
                    if (cont.isActive) cont.resumeWith(Result.success(Unit))
                    true
                }
                prepare(); start()
            }
        }.isSuccess
        if (!ok && cont.isActive) cont.resumeWith(Result.success(Unit))
    }

    private fun speakWithPhone(text: String, lang: Lang): Boolean {
        if (micOpen) return false
        if (!systemCanSpeak(lang)) return false
        tts.language = locale(lang)
        womansVoice(lang)?.let { v -> runCatching { tts.voice = v } }
        tts.setSpeechRate(0.84f)
        val seq = utteranceSeq.incrementAndGet()
        val prefix = "hisaab_${seq}_"
        val lastId = "hisaab_$seq"
        activeUtterancePrefix = prefix
        finalUtteranceId = lastId
        val parts = sentences(text)
        if (parts.size <= 1) {
            return tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, lastId) == TextToSpeech.SUCCESS
        }
        var ok = true
        parts.forEachIndexed { idx, part ->
            val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val id = if (idx == parts.lastIndex) lastId else "$prefix$idx"
            if (idx > 0) tts.playSilentUtterance(360L, TextToSpeech.QUEUE_ADD, "${prefix}pause_$idx")
            if (tts.speak(part, mode, null, id) != TextToSpeech.SUCCESS) ok = false
        }
        return ok
    }

    private val chosenVoice = HashMap<Lang, android.speech.tts.Voice?>()

    /**
     * The app speaks as a woman. Its own voices are the female speakers; the phone's voice is used
     * only before they are downloaded (or if they fail), and Android does not say a voice's gender:
     * an installed, offline voice of the language whose name or features say "female" is chosen.
     * Null: keep the phone's default (switching to an unlabelled voice could just as well give a man's).
     */
    private fun womansVoice(lang: Lang): android.speech.tts.Voice? = chosenVoice.getOrPut(lang) {
        val loc = locale(lang)
        val voices = runCatching { tts.voices }.getOrNull().orEmpty().filter { v ->
            v.locale.language == loc.language && !v.isNetworkConnectionRequired &&
                android.speech.tts.TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features
        }
        fun says(v: android.speech.tts.Voice, word: String) =
            (listOf(v.name) + v.features).any { Regex("(^|[^a-z])$word([^a-z]|$)").containsMatchIn(it.lowercase()) }
        voices.filter { says(it, "female") }.sortedByDescending { it.locale.country == "IN" }.firstOrNull()
    }

    private fun play(file: java.io.File) {
        if (micOpen) return
        runCatching {
            player = android.media.MediaPlayer().apply {
                setAudioAttributes(
                    android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build(),
                )
                setDataSource(file.path); setOnCompletionListener { it.release(); if (player === it) player = null }
                prepare(); start()
            }
        }
    }

    fun stop() {
        speechGen.incrementAndGet()
        phoneSpeaking = false
        finalUtteranceId = null
        activeUtterancePrefix = null
        spoken?.complete(Unit); spoken = null
        job?.cancel(); job = null
        val oldPlayer = player
        player = null
        val shouldStopTts = ready
        if (oldPlayer != null || shouldStopTts) {
            audioExec.execute {
                oldPlayer?.let { runCatching { it.stop(); it.release() } }
                if (shouldStopTts) runCatching { tts.stop() }
            }
        }
    }

    fun shutdown() {
        stop()
        audioExec.execute { runCatching { tts.shutdown() } }
        voice.close()
    }

    /** A face's 128 numbers, worked out in the voice process (see [VoiceEngine.embedFace]). */
    suspend fun embedFace(model: java.io.File, crop: ByteArray, mirrored: ByteArray): FloatArray? = voice.embedFace(model, crop, mirrored)
    val lastFaceError: String get() = voice.lastFaceError
    /** Frees the face model session inside the voice process once the camera closes. */
    fun releaseFace() = voice.releaseFace()
}

/** Talks to [VoiceService] in its own process. Gives up (returns null) on any failure or delay. */
class VoiceEngine(private val context: Context) {
    private val prefs = context.getSharedPreferences("voice", Context.MODE_PRIVATE)
    private val connectLock = kotlinx.coroutines.sync.Mutex()
    private val pending = java.util.Collections.synchronizedSet(mutableSetOf<kotlinx.coroutines.CompletableDeferred<Bundle>>())
    @Volatile private var service: android.os.Messenger? = null
    private var connection: android.content.ServiceConnection? = null
    private var count = 0
    @Volatile var lastFaceError: String = ""
        private set

    init { resetAfterUpdate(prefs) }

    /** False after the voice failed twice on this phone (until the next app update); the phone's own voice is used meanwhile. */
    val usable: Boolean get() = prefs.getInt("failures", 0) < 2
    val problem: String get() = prefs.getString("problem", "").orEmpty()

    private fun fail(why: String) {
        prefs.edit().putInt("failures", prefs.getInt("failures", 0) + 1).putString("problem", why).apply()
        close()
    }

    private fun failPending(why: String) {
        val err = Bundle().apply { putString(VoiceService.KEY_ERROR, why) }
        val snap = synchronized(pending) { pending.toList().also { pending.clear() } }
        snap.forEach { it.complete(err) }
    }

    private suspend fun connect(): android.os.Messenger? = connectLock.withLock {
        service?.let { return it }
        val ready = kotlinx.coroutines.CompletableDeferred<android.os.Messenger?>()
        val conn = object : android.content.ServiceConnection {
            override fun onServiceConnected(name: android.content.ComponentName?, binder: android.os.IBinder?) {
                val m = binder?.let { android.os.Messenger(it) }; service = m; ready.complete(m)
            }
            override fun onServiceDisconnected(name: android.content.ComponentName?) {
                service = null
                failPending("voice process crashed")
            }
            override fun onBindingDied(name: android.content.ComponentName?) {
                service = null
                failPending("voice process stopped")
            }
        }
        if (!context.bindService(Intent(context, VoiceService::class.java), conn, Context.BIND_AUTO_CREATE)) return null
        connection = conn
        val bound = kotlinx.coroutines.withTimeoutOrNull(8_000) { ready.await() }
        if (bound == null) close()
        bound
    }

    suspend fun synthesize(dir: java.io.File, text: String, lang: Lang, voice: String): java.io.File? {
        val remote = connect() ?: return null.also { fail("voice service did not start") }
        val out = java.io.File(context.cacheDir, "voice/say_${count++ % 2}.wav")
        val done = kotlinx.coroutines.CompletableDeferred<Bundle>()
        pending.add(done)
        val reply = android.os.Messenger(android.os.Handler(android.os.Looper.getMainLooper()) { m -> done.complete(m.data); true })
        val msg = android.os.Message.obtain(null, VoiceService.MSG_SPEAK).apply {
            data = Bundle().apply {
                putString(VoiceService.KEY_DIR, dir.path); putString(VoiceService.KEY_TEXT, text)
                putString(VoiceService.KEY_LANG, lang.code); putString(VoiceService.KEY_VOICE, voice)
                putString(VoiceService.KEY_OUT, out.path)
            }
            replyTo = reply
        }
        try {
            remote.send(msg)
        } catch (e: Exception) {
            pending.remove(done)
            return null.also { fail("voice process stopped") }
        }
        val data = try { kotlinx.coroutines.withTimeoutOrNull(30_000) { done.await() } } finally { pending.remove(done) }
            ?: return null.also { fail(if (service == null) "voice process crashed" else "voice took too long") }
        data.getString(VoiceService.KEY_ERROR)?.let { return null.also { _ -> fail("voice error: $it") } }
        return out.takeIf { it.exists() && it.length() > 44 }
    }

    /**
     * A face's 128 numbers from its crop and mirror image (Faces.cropBytes), worked out in the
     * voice process; null on any failure (the worker then says their name or taps their picture).
     * Face failures never switch the app's voice off.
     */
    suspend fun embedFace(model: java.io.File, crop: ByteArray, mirrored: ByteArray): FloatArray? {
        val remote = connect() ?: run { lastFaceError = "voice service did not start"; return null }
        val done = kotlinx.coroutines.CompletableDeferred<Bundle>()
        pending.add(done)
        val reply = android.os.Messenger(android.os.Handler(android.os.Looper.getMainLooper()) { m -> done.complete(m.data); true })
        val msg = android.os.Message.obtain(null, VoiceService.MSG_FACE).apply {
            data = Bundle().apply {
                putString(VoiceService.KEY_MODEL, model.path)
                putByteArray(VoiceService.KEY_CROP, crop); putByteArray(VoiceService.KEY_MIRROR, mirrored)
            }
            replyTo = reply
        }
        try {
            remote.send(msg)
        } catch (e: Exception) {
            pending.remove(done)
            lastFaceError = "voice process stopped: ${e.javaClass.simpleName}"
            close() // reconnect cleanly on the next frame without touching TTS failures
            return null
        }
        val data = try { kotlinx.coroutines.withTimeoutOrNull(15_000) { done.await() } } finally { pending.remove(done) }
            ?: run {
                lastFaceError = if (service == null) "voice process crashed" else "face took too long"
                close()
                return null
            }
        data.getString(VoiceService.KEY_ERROR)?.let { lastFaceError = it; return null }
        lastFaceError = ""
        return data.getFloatArray(VoiceService.KEY_FACE)
    }

    fun releaseFace() {
        val remote = service ?: return
        runCatching { remote.send(android.os.Message.obtain(null, VoiceService.MSG_RELEASE_FACE)) }
    }

    fun close() {
        connection?.let { runCatching { context.unbindService(it) } }
        connection = null; service = null
        failPending("voice connection closed")
    }
}

/**
 * The app's own voice and the language model switch themselves off after two failures on a
 * phone. A new app version gets a fresh start, so one slow first load is not "off for ever".
 */
internal fun resetAfterUpdate(prefs: android.content.SharedPreferences) {
    val version = com.acxelinlabs.hisaabsaathi.BuildConfig.VERSION_CODE
    if (prefs.getInt("version", -1) != version) prefs.edit().putInt("version", version).putInt("failures", 0).apply()
}
