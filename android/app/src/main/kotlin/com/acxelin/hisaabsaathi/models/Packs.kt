package com.acxelin.hisaabsaathi.models

import com.acxelin.hisaabsaathi.BuildConfig
import android.content.Context
import com.acxelin.hisaabsaathi.core.Lang
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL

data class PackFile(val url: String, val path: String, val bytes: Long)

data class Pack(val id: String, val title: String, val licence: String, val files: List<PackFile>) {
    val bytes: Long get() = files.sumOf { it.bytes }
}

sealed interface PackState {
    data object Missing : PackState
    /** [waiting]: paused until the network (or Wi-Fi) is ready; it carries on by itself. */
    data class Downloading(val fraction: Float, val waiting: Boolean = false, val wifiOnly: Boolean = false) : PackState
    data object Ready : PackState
    data class Failed(val message: String) : PackState
}

/**
 * Offline model packs. They are fetched once from Hugging Face, kept in app-private
 * storage, and everything afterwards runs with no network.
 */
object Catalog {
    private const val HF = "https://huggingface.co"
    private const val STT = "$HF/parismitaglobalsolutions/indicconformer-sherpa-onnx/resolve/main"
    private const val OWN = "$HF/AcxelinLabs/hisaabsaathi-model/resolve/main"

    // Shared by every speech pack; listed in each so any one pack is complete on its own.
    private val vad = PackFile("$HF/csukuangfj/vad/resolve/main/silero_vad_v5.onnx", "speech/silero_vad_v5.onnx", 2_313_101)
    private val indicTokens = PackFile("$STT/tokens.txt", "speech/tokens.txt", 67_605)

    private fun indic(code: String, name: String, bytes: Long) = Pack(
        id = "stt-$code",
        title = "$name speech (AI4Bharat IndicConformer)",
        licence = "MIT (AI4Bharat); ONNX export Apache-2.0",
        files = listOf(vad, indicTokens, PackFile("$STT/$code/model.int8.onnx", "speech/$code/model.int8.onnx", bytes)),
    )

    val sttHindi = indic("hi", "Hindi", 197_595_593)
    val sttOdia = indic("or", "Odia", 197_584_928)
    val sttTelugu = indic("te", "Telugu", 197_595_693)
    val sttKannada = indic("kn", "Kannada", 197_595_728)
    val sttTamil = indic("ta", "Tamil", 197_595_513)
    /**
     * NVIDIA Parakeet TDT-CTC 110M (CTC branch), ONNX export by k2-fsa, 8-bit weights by
     * Acxelin Labs. In the app's engine it beat the previous English model on Indian-accented
     * English: Svarah 13.6% vs 16.1% word errors, Karya conversation 53% vs 68%, FLEURS
     * 10.7% vs 11.3%, and runs faster.
     */
    val sttEnglish = Pack(
        id = "stt-en",
        title = "English speech (NVIDIA Parakeet 110M)",
        licence = "CC-BY-4.0 (NVIDIA)",
        files = listOf(
            vad,
            PackFile("$OWN/speech/en-parakeet/tokens.txt", "speech/en-parakeet/tokens.txt", 9_953),
            PackFile("$OWN/speech/en-parakeet/model.int8.onnx", "speech/en-parakeet/model.int8.onnx", 173_887_662),
        ),
    )

    /**
     * Qwen3-0.6B fine-tuned for the app's two model jobs (tools/finetune_compare.py): say what
     * each number in a worker's sentence is, and say whether a sentence the rules did not
     * understand is a ledger question and for which period. Chosen over Gemma 3 1B and
     * Qwen2.5-0.5B trained on the same data (README, "Choosing the language model").
     * Converted to 8-bit LiteRT-LM with litert-torch; in the LiteRT-LM runtime 138/140 held-out
     * corpus prompts right, about 1.1 s an answer on a PC (tools/litertlm_answers.py).
     */
    val slmHisaab: Pack get() = SlmModel.current.let { r ->
        Pack(
            id = SlmModel.ID,
            title = "HisaabSaathi Qwen3-0.6B, fine-tuned (8-bit), v${r.version}",
            licence = "Apache-2.0 (Qwen3); fine-tune by Acxelin Labs",
            files = listOf(PackFile(r.url, "slm/${r.file}", r.bytes)),
        )
    }

    /**
     * Indic Tiny TTS voices (female and male) by Sulabh Katiyar, CC-BY-4.0, trained on
     * AI4Bharat Rasa (CC-BY-4.0); vocoder Vocos (MIT). Pinned to the tested revision.
     * English uses the phone's own voice.
     */
    private fun voicePack(code: String, name: String, rev: String, config: Long, encoder: Long) = Pack(
        id = "voice-$code",
        title = "${name} voice (Indic Tiny TTS)",
        licence = "CC-BY-4.0 (Sulabh Katiyar; AI4Bharat Rasa); vocoder MIT",
        files = listOf(
            PackFile("$HF/sulabhkatiyar/indic-tiny-tts-${name.lowercase()}/resolve/$rev/config.json", "voice/$code/config.json", config),
            PackFile("$HF/sulabhkatiyar/indic-tiny-tts-${name.lowercase()}/resolve/$rev/onnx/text_encoder.onnx", "voice/$code/onnx/text_encoder.onnx", encoder),
            PackFile("$HF/sulabhkatiyar/indic-tiny-tts-${name.lowercase()}/resolve/$rev/onnx/flow_decoder.onnx", "voice/$code/onnx/flow_decoder.onnx", 19_169_253),
            PackFile("$HF/sulabhkatiyar/indic-tiny-tts-${name.lowercase()}/resolve/$rev/onnx/vocoder.onnx", "voice/$code/onnx/vocoder.onnx", 54_150_036),
        ),
    )
    val voiceHindi = voicePack("hi", "Hindi", "1fb1b108ee6ffb73ee74bd68b283ec13eb39e957", 3443, 17_695_838)
    val voiceOdia = voicePack("or", "Odia", "cc5e90366f144ddbf50a3ea99dd832f6ac839b19", 3269, 17_693_790)
    val voiceTelugu = voicePack("te", "Telugu", "fb552545f06d76d7b5d6365827b69c0bda465767", 3216, 17_692_254)
    val voiceKannada = voicePack("kn", "Kannada", "73714eb01cdebc79367f7d1ddf2f4c73adff2be6", 3358, 17_696_862)
    val voiceTamil = voicePack("ta", "Tamil", "c3a32ece466031c8a18e72047ab37f5c143cd2b0", 3087, 17_687_134)
    /** Indian English (trained on IISc's LIMMITS/SYSPIN voices): optional, the worker downloads it if they want it. */
    val voiceEnglish = voicePack("en", "English", "eea5d4a578c0f18173825a037487cf9c47ed4247", 3039, 17_692_766)

    /**
     * SFace (OpenCV Zoo, Apache-2.0), 8-bit: turns a face into 128 numbers to recognise who is
     * using the phone. Downloaded only when a worker says yes to "remember my face"; pinned to a
     * commit, so the file never changes under the app.
     */
    val faceModel = Pack(
        id = "face-sface",
        title = "Face recognition (OpenCV Zoo SFace, 8-bit)",
        licence = "Apache-2.0 (OpenCV Zoo, SFace by Yaoyao Zhong)",
        files = listOf(
            PackFile(
                "$HF/opencv/face_recognition_sface/resolve/3d7082438a6e4551e840c9b2bb60b71e8da4b524/face_recognition_sface_2021dec_int8.onnx",
                "face/face_recognition_sface_2021dec_int8.onnx", 9_896_933,
            ),
        ),
    )

    fun voice(lang: Lang): Pack? = when (lang) {
        Lang.HI -> voiceHindi
        Lang.OR -> voiceOdia
        Lang.TE -> voiceTelugu
        Lang.KN -> voiceKannada
        Lang.TA -> voiceTamil
        Lang.EN -> voiceEnglish
    }

    /** Voices that download by themselves with the speech pack; the others only when the worker asks. */
    fun voiceDownloadsByItself(lang: Lang) = lang != Lang.EN

    val canDownloadSlm: Boolean get() = BuildConfig.HISAAB_MODEL_URL.isNotBlank()

    /** Test hook: Robolectric's Process.is64Bit() defaults to false even on 64-bit hosts. */
    internal var slmSupportedOverride: Boolean? = null

    /** LiteRT-LM ships 64-bit libraries only; 32-bit phones use the rules alone. */
    val slmSupported: Boolean get() = slmSupportedOverride ?: android.os.Process.is64Bit()

    fun stt(lang: Lang): Pack = when (lang) {
        Lang.HI -> sttHindi
        Lang.OR -> sttOdia
        Lang.TE -> sttTelugu
        Lang.KN -> sttKannada
        Lang.TA -> sttTamil
        Lang.EN -> sttEnglish
    }

    val all get() = listOf(sttHindi, sttOdia, sttTelugu, sttKannada, sttTamil, sttEnglish, slmHisaab, voiceHindi, voiceOdia, voiceTelugu, voiceKannada, voiceTamil, voiceEnglish, faceModel)

    fun byId(id: String): Pack? = all.firstOrNull { it.id == id }

    /**
     * The packs for [lang] that download automatically on Wi-Fi, in order: speech first (so the
     * mic gets good soonest), then the read-aloud voice (where auto-downloaded), then the smart model.
     */
    fun languagePacks(lang: Lang): List<Pack> = buildList {
        add(stt(lang))
        voice(lang)?.takeIf { voiceDownloadsByItself(lang) }?.let(::add)
        if (slmSupported && canDownloadSlm) add(slmHisaab)
    }
}

class PackManager(context: Context, private val scope: CoroutineScope) {
    private val appContext = context.applicationContext
    private val root = File(context.filesDir, "models")
    private val jobs = HashMap<String, Job>()
    private val watchdogs = HashMap<String, Job>()
    private val fileLocks = java.util.concurrent.ConcurrentHashMap<String, Mutex>()
    /** Wait before bypassing a throttled WorkManager job on OEMs (e.g. Vivo/MIUI) while online. */
    internal var directFallbackDelayMs: Long = 3_000L

    init {
        // Which smart model is current (a newer one may have been fetched since the app was built),
        // and nothing else stays in its folder: older models (0.5.x .task, Qwen2.5, a replaced
        // version) and half-done downloads of versions no longer wanted.
        SlmModel.load(File(root, "slm"))
        SlmModel.cleanUp(File(root, "slm"))

        // Load per-language fine-tuned ASR models (one per language), if any
        val asrDir = File(root, "asr")
        SlmModel.asrHindi?.load(asrDir)
        SlmModel.asrOdia?.load(asrDir)
        SlmModel.asrTelugu?.load(asrDir)
        SlmModel.asrKannada?.load(asrDir)
        SlmModel.asrTamil?.load(asrDir)
        SlmModel.asrEnglish?.load(asrDir)

        // English moved to Parakeet in 0.6.1; free the old model's 175 MB.
        File(root, "speech/en/model.int8.onnx").delete()
        File(root, "speech/en/tokens.txt").delete()
    }

    private val _states = MutableStateFlow(Catalog.all.associate { it.id to initial(it) })
    val states: StateFlow<Map<String, PackState>> = _states

    init { watchQueuedDownloads() }

    fun file(f: PackFile): File = File(root, f.path)

    fun isReady(pack: Pack): Boolean = pack.files.all { file(it).let { f -> f.exists() && f.length() == it.bytes } }

    private fun initial(pack: Pack): PackState = if (isReady(pack)) PackState.Ready else PackState.Missing

    /** A pack's files changed under it (a new smart model was switched in): show its state afresh. */
    fun refresh(pack: Pack) { _states.value = _states.value + (pack.id to initial(pack)) }

    /** The folder the smart model lives in. */
    val slmDir: File get() = File(root, "slm")

    private fun set(pack: Pack, state: PackState) = _states.update { it + (pack.id to state) }

    /** Bytes on disk so far (finished files and partial downloads). */
    private fun have(f: PackFile): Long = file(f).takeIf { it.exists() }?.length()?.takeIf { it == f.bytes }
        ?: File(file(f).path + ".part").takeIf { it.exists() }?.length()?.coerceAtMost(f.bytes) ?: 0L

    internal fun fraction(pack: Pack): Float = pack.files.sumOf { have(it) }.toFloat() / pack.bytes

    /** True when the phone has internet now (and unmetered Wi-Fi when [unmeteredOnly] is true). */
    fun isOnline(unmeteredOnly: Boolean = false): Boolean = runCatching {
        val cm = appContext.getSystemService(android.net.ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        if (!caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        !unmeteredOnly || caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }.getOrDefault(false)

    /**
     * Queues [lang]'s speech pack immediately on any internet (so voice works right away, even
     * on mobile data or a hotspot), then the read-aloud voice (where auto-downloaded) and smart
     * model on Wi-Fi. Packs already ready or downloading are skipped; other languages' packs stay.
     */
    fun ensureLanguagePacks(lang: Lang) {
        val stt = Catalog.stt(lang)
        download(stt, wifiOnly = false)
        Catalog.voice(lang)?.takeIf { Catalog.voiceDownloadsByItself(lang) }?.let { download(it, wifiOnly = true) }
        if (Catalog.slmSupported && Catalog.canDownloadSlm) download(Catalog.slmHisaab, wifiOnly = true)
    }

    /** Cancels an unfinished pre-download (e.g. when the worker picks a different language on screen 1). */
    fun cancelIfNotReady(pack: Pack) {
        if (isReady(pack)) return
        watchdogs.remove(pack.id)?.cancel()
        jobs.remove(pack.id)?.cancel()
        runCatching { androidx.work.WorkManager.getInstance(appContext).cancelUniqueWork(PackDownloadWorker.name(pack.id)) }
        pack.files.forEach { File(file(it).path + ".part").delete() }
        if (_states.value[pack.id] is PackState.Downloading) set(pack, PackState.Missing)
    }

    /**
     * Starts (or continues) a download as a background job: it keeps going when the app is
     * closed, shows its progress in the notification bar, waits for the internet and resumes
     * where it stopped. It does not start without room for it on the phone.
     */
    fun download(pack: Pack, wifiOnly: Boolean = false) {
        if (isReady(pack)) return
        val current = _states.value[pack.id] as? PackState.Downloading
        if (current != null) {
            if (wifiOnly) return
            // An explicit or immediate download replaces a job waiting for Wi-Fi or constrained to Wi-Fi;
            // only skip if it is already actively downloading on any network.
            if (!current.waiting && !current.wifiOnly) return
            if (jobs[pack.id]?.isActive == true) return
        }
        val need = pack.files.sumOf { it.bytes - have(it) } + SPACE_MARGIN
        val free = root.apply { mkdirs() }.usableSpace
        if (free in 1 until need) return set(pack, PackState.Failed("space:${(need - free) / 1_000_000 + 1}"))
        set(pack, PackState.Downloading(fraction(pack), waiting = wifiOnly, wifiOnly = wifiOnly))
        if (runCatching { PackDownloadWorker.enqueue(appContext, pack.id, wifiOnly) }.isSuccess) {
            // Some OEMs (Vivo Funtouch OS, MIUI, ColorOS) delay even expedited WorkManager jobs
            // while the app is open. If an immediate download is still waiting after a few seconds
            // while online, pull it directly in-process so it never sits at 0%.
            if (!wifiOnly && directFallbackDelayMs < Long.MAX_VALUE) {
                watchdogs.remove(pack.id)?.cancel()
                watchdogs[pack.id] = scope.launch(Dispatchers.IO) {
                    kotlinx.coroutines.delay(directFallbackDelayMs)
                    val st = _states.value[pack.id] as? PackState.Downloading ?: return@launch
                    if (isReady(pack) || jobs[pack.id]?.isActive == true) return@launch
                    if (st.waiting && !st.wifiOnly && isOnline(unmeteredOnly = false)) {
                        // Start the direct coroutine BEFORE cancelling WorkManager so watchQueuedDownloads
                        // sees jobs[pack.id]?.isActive == true and never flickers state back to Missing.
                        startDirect(pack)
                        runCatching { androidx.work.WorkManager.getInstance(appContext).cancelUniqueWork(PackDownloadWorker.name(pack.id)) }
                    }
                }
            }
            return
        }
        if (wifiOnly) return // never on mobile data without the worker asking
        startDirect(pack)
    }

    private fun startDirect(pack: Pack) {
        if (jobs[pack.id]?.isActive == true || isReady(pack)) return
        jobs[pack.id] = scope.launch(Dispatchers.IO) {
            try {
                downloadNow(pack)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: java.io.IOException) {
                // Network dropped mid-download: hand back to WorkManager so it resumes automatically.
                waiting(pack)
                runCatching { PackDownloadWorker.enqueue(appContext, pack.id, wifiOnly = false) }
            } catch (e: Exception) {
                set(pack, PackState.Failed(e.message ?: e.javaClass.simpleName))
            }
        }
    }

    /** Downloads every file of [pack] now, reporting progress; used by the background job and direct fallback. */
    suspend fun downloadNow(pack: Pack, onProgress: (Float) -> Unit = {}) {
        fileLocks.getOrPut(pack.id) { Mutex() }.withLock {
            if (isReady(pack)) { set(pack, PackState.Ready); return }
            val wifi = (_states.value[pack.id] as? PackState.Downloading)?.wifiOnly ?: false
            set(pack, PackState.Downloading(fraction(pack), waiting = false, wifiOnly = wifi))
            var doneBefore = 0L
            for (f in pack.files) {
                fetch(f) { got ->
                    val p = (doneBefore + got).toFloat() / pack.bytes
                    set(pack, PackState.Downloading(p, waiting = false, wifiOnly = wifi)); onProgress(p)
                }
                doneBefore += f.bytes
            }
            if (!isReady(pack)) error("size mismatch")
            set(pack, PackState.Ready)
        }
    }

    /** Priority for automatic downloads: speech first (0), then voice (1), then smart model (2). */
    internal fun wifiPriority(packId: String): Int = when {
        packId.startsWith("stt-") -> 0
        packId.startsWith("voice-") -> 1
        packId == SlmModel.ID -> 2
        else -> -1
    }

    /**
     * Waits until no higher-priority automatic download is in flight, so the speech pack finishes
     * first (getting full bandwidth), then the voice, then the smart model. Explicit downloads and
     * the face model never wait here.
     */
    internal suspend fun awaitWifiTurn(packId: String) {
        val myRank = wifiPriority(packId)
        if (myRank <= 0) return
        states.first { map ->
            map.none { (id, st) ->
                id != packId && st is PackState.Downloading && (st.wifiOnly || wifiPriority(id) == 0) && wifiPriority(id) in 0 until myRank
            }
        }
    }

    /** Called by the background job when it stops for good, or pauses for the internet. */
    internal fun failed(pack: Pack, why: String) = set(pack, PackState.Failed(why))
    internal fun waiting(pack: Pack) {
        val wifi = (_states.value[pack.id] as? PackState.Downloading)?.wifiOnly ?: false
        set(pack, PackState.Downloading(fraction(pack), waiting = true, wifiOnly = wifi))
    }

    /** After a restart, show downloads that are still queued as in progress. */
    private fun watchQueuedDownloads() {
        val wm = runCatching { androidx.work.WorkManager.getInstance(appContext) }.getOrNull() ?: return
        for (packId in Catalog.all.map { it.id }) scope.launch {
            runCatching {
                wm.getWorkInfosForUniqueWorkFlow(PackDownloadWorker.name(packId)).collect { infos ->
                    val pack = Catalog.byId(packId) ?: return@collect
                    val info = infos.firstOrNull() ?: return@collect
                    if (isReady(pack)) return@collect set(pack, PackState.Ready)
                    val wifi = info.constraints.requiredNetworkType == androidx.work.NetworkType.UNMETERED
                    when (info.state) {
                        androidx.work.WorkInfo.State.ENQUEUED, androidx.work.WorkInfo.State.BLOCKED ->
                            if (jobs[pack.id]?.isActive != true) set(pack, PackState.Downloading(fraction(pack), waiting = true, wifiOnly = wifi))
                        androidx.work.WorkInfo.State.RUNNING -> {
                            val cur = _states.value[pack.id] as? PackState.Downloading
                            if (cur == null || cur.waiting || cur.wifiOnly != wifi)
                                set(pack, PackState.Downloading(fraction(pack), waiting = false, wifiOnly = wifi))
                        }
                        androidx.work.WorkInfo.State.FAILED ->
                            set(pack, PackState.Failed(info.outputData.getString(PackDownloadWorker.KEY_WHY) ?: "failed"))
                        androidx.work.WorkInfo.State.CANCELLED, androidx.work.WorkInfo.State.SUCCEEDED ->
                            if (_states.value[pack.id] is PackState.Downloading && jobs[pack.id]?.isActive != true) set(pack, PackState.Missing)
                    }
                }
            }
        }
    }

    /**
     * Copies a single-file pack the worker or field team picked on the phone (for example
     * a model shared over Bluetooth or a USB cable) into app storage. Rejects a file whose
     * size does not match, so a wrong or half-copied file is never loaded.
     */
    fun importFrom(context: Context, pack: Pack, uri: android.net.Uri) {
        val f = pack.files.single()
        if (jobs[pack.id]?.isActive == true) return
        runCatching { androidx.work.WorkManager.getInstance(appContext).cancelUniqueWork(PackDownloadWorker.name(pack.id)) }
        set(pack, PackState.Downloading(0f))
        jobs[pack.id] = scope.launch(Dispatchers.IO) {
            val target = file(f)
            val part = File(target.path + ".part")
            try {
                target.parentFile?.mkdirs()
                var copied = 0L
                context.contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "cannot open file" }
                    part.outputStream().use { out ->
                        val buf = ByteArray(1 shl 16)
                        while (scope.isActive) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n); copied += n
                            if (copied % (8L shl 20) < n) set(pack, PackState.Downloading(copied.toFloat() / f.bytes))
                        }
                    }
                }
                if (copied != f.bytes) error("wrong file")
                if (!part.renameTo(target)) error("could not save file")
                set(pack, PackState.Ready)
            } catch (e: Exception) {
                part.delete()
                set(pack, PackState.Failed(e.message ?: e.javaClass.simpleName))
            }
        }
    }

    fun delete(pack: Pack) {
        watchdogs.remove(pack.id)?.cancel()
        jobs.remove(pack.id)?.cancel()
        runCatching { androidx.work.WorkManager.getInstance(appContext).cancelUniqueWork(PackDownloadWorker.name(pack.id)) }
        // Shared files (VAD, tokens) stay if another installed pack still needs them.
        val shared = Catalog.all.filter { it.id != pack.id && isReady(it) }.flatMap { it.files }.map { it.path }.toSet()
        pack.files.filter { it.path !in shared }.forEach {
            file(it).delete()
            File(file(it).path + ".part").delete()
        }
        set(pack, PackState.Missing)
    }

    /** Downloads one file, resuming a partial download if there is one. */
    private suspend fun fetch(f: PackFile, progress: (Long) -> Unit) = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val target = file(f)
        if (target.exists() && target.length() == f.bytes) return@withContext
        target.parentFile?.mkdirs()
        val part = File(target.path + ".part")
        var have = if (part.exists()) part.length() else 0L
        if (have > f.bytes) { part.delete(); have = 0 }
        if (have < f.bytes) {
            var retries = 0
            while (have < f.bytes) {
                val startHave = have
                val conn = URL(f.url).openConnection() as HttpURLConnection
                conn.connectTimeout = 20_000
                conn.readTimeout = 30_000
                conn.instanceFollowRedirects = true
                if (have > 0) conn.setRequestProperty("Range", "bytes=$have-")
                try {
                    val code = conn.responseCode
                    // 408 (timeout) and 429 (rate limit) are temporary: retry like a network drop.
                    // 416 (bad range): drop the partial file and start again on the next try.
                    if (code == 416) { part.delete(); throw java.io.IOException("HTTP 416") }
                    if (code == 408 || code == 429) throw java.io.IOException("HTTP $code")
                    if (code in 400..499) error("HTTP $code") // wrong address: retrying will not help
                    if (code != 200 && code != 206) throw java.io.IOException("HTTP $code")
                    if (code == 200) have = 0 // server ignored the range: start again
                    RandomAccessFile(part, "rw").use { out ->
                        out.setLength(have)
                        out.seek(have)
                        conn.inputStream.use { input ->
                            val buf = ByteArray(64 * 1024)
                            var lastReport = have
                            while (true) {
                                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                have += n
                                if (have - lastReport >= 128 * 1024) { progress(have); lastReport = have }
                            }
                        }
                    }
                    break
                } catch (e: java.io.IOException) {
                    // Brief Wi-Fi drop after making real progress: resume once or twice straight away
                    // instead of burning WorkManager backoff on a 617 MB model.
                    if (have - startHave >= 512 * 1024 && retries < 2) {
                        retries++
                        kotlinx.coroutines.delay(3_000)
                        continue
                    }
                    throw e
                } finally {
                    conn.disconnect()
                }
            }
        }
        if (part.length() != f.bytes) throw java.io.IOException("incomplete download") // resumes on the next try
        if (!part.renameTo(target)) error("could not save file")
        progress(f.bytes)
    }
}

private const val SPACE_MARGIN = 50_000_000L

/**
 * Downloads one pack in the background (WorkManager). Network errors are retried with
 * back-off, so a download that stops on a weak connection carries on when it returns.
 */
class PackDownloadWorker(context: Context, params: androidx.work.WorkerParameters) : androidx.work.CoroutineWorker(context, params) {
    override suspend fun getForegroundInfo(): androidx.work.ForegroundInfo {
        val packs = (applicationContext as com.acxelin.hisaabsaathi.HisaabApp).packs
        val pack = inputData.getString(KEY_PACK)?.let(Catalog::byId) ?: Catalog.sttHindi
        return info(pack, packs.fraction(pack))
    }

    override suspend fun doWork(): Result {
        val packs = (applicationContext as com.acxelin.hisaabsaathi.HisaabApp).packs
        val pack = inputData.getString(KEY_PACK)?.let(Catalog::byId) ?: return Result.failure()
        val wifiOnly = inputData.getBoolean(KEY_WIFI_ONLY, false)
        if (packs.isReady(pack)) return Result.success()
        // Automatic Wi-Fi packs run in order (speech → voice → smart model) before promoting to
        // a foreground service, so waiting jobs never burn Android 15's dataSync time cap.
        if (wifiOnly) packs.awaitWifiTurn(pack.id)
        if (packs.isReady(pack)) return Result.success()
        // In the foreground with a notification, Android does not stop a long download; if the
        // phone refuses that (app in the background, or Android 15's 6-hour dataSync cap), it
        // still runs and resumes from the .part file on the next try if stopped.
        try {
            setForeground(info(pack, packs.fraction(pack)))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Keep downloading without foreground promotion; progress resumes via .part.
        }
        var lastShown = -1
        return try {
            packs.downloadNow(pack) { p ->
                val pct = (p * 100).toInt()
                if (pct != lastShown) { lastShown = pct; runCatching { notify(pack, p) } }
            }
            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: java.io.IOException) {
            if (runAttemptCount < 50) { packs.waiting(pack); Result.retry() }
            else fail(packs, pack, e.message ?: "network")
        } catch (e: Exception) {
            fail(packs, pack, e.message ?: e.javaClass.simpleName)
        } finally {
            runCatching { androidx.core.app.NotificationManagerCompat.from(applicationContext).cancel(notificationId(pack.id)) }
        }
    }

    private fun fail(packs: PackManager, pack: Pack, why: String): Result {
        packs.failed(pack, why)
        return Result.failure(androidx.work.workDataOf(KEY_WHY to why))
    }

    private fun notification(pack: Pack, fraction: Float): android.app.Notification {
        val nm = applicationContext.getSystemService(android.app.NotificationManager::class.java)
        nm.createNotificationChannel(android.app.NotificationChannel(CHANNEL, "Downloads", android.app.NotificationManager.IMPORTANCE_LOW))
        return androidx.core.app.NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(pack.title)
            .setProgress(100, (fraction * 100).toInt(), false)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .build()
    }

    private fun info(pack: Pack, fraction: Float) =
        androidx.work.ForegroundInfo(notificationId(pack.id), notification(pack, fraction), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

    private fun notify(pack: Pack, fraction: Float) {
        if (androidx.core.content.ContextCompat.checkSelfPermission(applicationContext, android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED && android.os.Build.VERSION.SDK_INT >= 33
        ) return
        androidx.core.app.NotificationManagerCompat.from(applicationContext).notify(notificationId(pack.id), notification(pack, fraction))
    }

    companion object {
        const val KEY_PACK = "pack"
        const val KEY_WHY = "why"
        const val KEY_WIFI_ONLY = "wifi_only"
        private const val CHANNEL = "downloads"
        private const val NOTIFICATION_ID = 7

        fun name(packId: String) = "pack-$packId"
        private fun notificationId(packId: String) = NOTIFICATION_ID + (packId.hashCode() and 0x7FFF)

        /** [wifiOnly]: a download the app starts by itself waits for Wi-Fi; speech and explicit taps use any network immediately. */
        fun enqueue(context: Context, packId: String, wifiOnly: Boolean = false) {
            val network = if (wifiOnly) androidx.work.NetworkType.UNMETERED else androidx.work.NetworkType.CONNECTED
            val builder = androidx.work.OneTimeWorkRequestBuilder<PackDownloadWorker>()
                .setInputData(androidx.work.workDataOf(KEY_PACK to packId, KEY_WIFI_ONLY to wifiOnly))
                .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(network).build())
                // Linear 30 s backoff: exponential quickly stalls a 617 MB download for hours on patchy Wi-Fi.
                .setBackoffCriteria(androidx.work.BackoffPolicy.LINEAR, 30, java.util.concurrent.TimeUnit.SECONDS)
            if (!wifiOnly) builder.setExpedited(androidx.work.OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            val request = builder.build()
            // An immediate download replaces a job still waiting for Wi-Fi.
            val policy = if (wifiOnly) androidx.work.ExistingWorkPolicy.KEEP else androidx.work.ExistingWorkPolicy.REPLACE
            androidx.work.WorkManager.getInstance(context).enqueueUniqueWork(name(packId), policy, request)
        }
    }
}

/**
 * Which version of the smart model the phone uses. Built into the app is v1 (the model the app
 * was tested with); a newer one, named by the team's signed manifest, replaces it on the phone
 * (work/ModelUpdates.kt). The choice is kept in slm/current.json next to the model.
 */
/** Tracks a per-language fine-tuned ASR model (asr-<lang>). Falls back to the pre-trained model shipped in the app. */
class AsrModel(val lang: String, val langName: String) {
    val id = "asr-$lang"

    @Volatile var current: com.acxelin.hisaabsaathi.core.ModelRelease? = null
        private set

    @Volatile var pending: String? = null

    private val recordName = "current-$lang.json"

    fun load(dir: File) {
        val saved = runCatching { File(dir, recordName).readText() }.getOrNull()?.let(com.acxelin.hisaabsaathi.core.ModelUpdates::decodeRelease)
        current = saved?.takeIf { it.id == id && com.acxelin.hisaabsaathi.core.ModelUpdates.acceptable(it) }
    }

    /** From now on the phone uses [r] (already downloaded and checked). */
    fun switchTo(dir: File, r: com.acxelin.hisaabsaathi.core.ModelRelease) {
        dir.mkdirs()
        val tmp = File(dir, "$recordName.tmp")
        tmp.writeText(com.acxelin.hisaabsaathi.core.ModelUpdates.encode(r))
        if (!tmp.renameTo(File(dir, recordName))) { File(dir, recordName).delete(); tmp.renameTo(File(dir, recordName)) }
        current = r
    }

    /** Deletes the record when rolling back to built-in. */
    fun clearCurrent(dir: File) {
        current = null
        runCatching { File(dir, recordName).delete() }
    }

    fun cleanUp(dir: File) {
        if (current == null) clearCurrent(dir)
    }
}

object SlmModel {
    const val ID = "slm-hisaab"

    /** The model this build was tested with, pinned to its Hugging Face commit. */
    val builtIn = com.acxelin.hisaabsaathi.core.ModelRelease(
        id = ID, version = 1, file = "hisaabsaathi-qwen3-ft-q8.litertlm", url = BuildConfig.HISAAB_MODEL_URL,
        bytes = 616_873_984, sha256 = "917030d2567e5ddee1ba53c20d95a575f9ca825aebf2a87e71363f099e2290b2",
    )

    @Volatile var current: com.acxelin.hisaabsaathi.core.ModelRelease = builtIn
        private set

    /** The version being downloaded, if any (its file is kept through clean-ups). */
    @Volatile var pending: String? = null

    const val RECORD = "current.json"

    fun load(dir: File) {
        val saved = runCatching { File(dir, RECORD).readText() }.getOrNull()?.let(com.acxelin.hisaabsaathi.core.ModelUpdates::decodeRelease)
        current = saved?.takeIf { it.id == ID && it.version > builtIn.version && com.acxelin.hisaabsaathi.core.ModelUpdates.acceptable(it) } ?: builtIn
    }

    /** From now on the phone uses [r] (already downloaded and checked). */
    fun switchTo(dir: File, r: com.acxelin.hisaabsaathi.core.ModelRelease) {
        dir.mkdirs()
        val tmp = File(dir, "$RECORD.tmp")
        tmp.writeText(com.acxelin.hisaabsaathi.core.ModelUpdates.encode(r))
        if (!tmp.renameTo(File(dir, RECORD))) { File(dir, RECORD).delete(); tmp.renameTo(File(dir, RECORD)) }
        current = r
    }

    /** Deletes every file in [dir] that is not the current model, the one downloading, or the record. */
    fun cleanUp(dir: File) {
        val names = dir.list()?.toList() ?: return
        for (n in com.acxelin.hisaabsaathi.core.ModelUpdates.leftovers(names, current.file, pending, setOf(RECORD)))
            runCatching { File(dir, n).let { if (it.isDirectory) it.deleteRecursively() else it.delete() } }
    }

    /** Per-language fine-tuned ASR models, one for each language in the app. */
    val asrHindi = AsrModel("hi", "Hindi")
    val asrOdia = AsrModel("or", "Odia")
    val asrTelugu = AsrModel("te", "Telugu")
    val asrKannada = AsrModel("kn", "Kannada")
    val asrTamil = AsrModel("ta", "Tamil")
    val asrEnglish = AsrModel("en", "English")

    fun asr(lang: Lang): AsrModel? = when (lang) {
        Lang.HI -> asrHindi
        Lang.OR -> asrOdia
        Lang.TE -> asrTelugu
        Lang.KN -> asrKannada
        Lang.TA -> asrTamil
        Lang.EN -> asrEnglish
    }
}
