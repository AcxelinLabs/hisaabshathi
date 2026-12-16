package com.acxelinlabs.hisaabsaathi

import android.app.Application
import com.acxelinlabs.hisaabsaathi.ai.Scanner
import com.acxelinlabs.hisaabsaathi.ai.SlmEngine
import com.acxelinlabs.hisaabsaathi.core.WagePack
import com.acxelinlabs.hisaabsaathi.core.Wages
import com.acxelinlabs.hisaabsaathi.data.CorrectionLog
import com.acxelinlabs.hisaabsaathi.data.LedgerDb
import com.acxelinlabs.hisaabsaathi.data.LedgerRepository
import com.acxelinlabs.hisaabsaathi.data.SampleQueue
import com.acxelinlabs.hisaabsaathi.core.HfDirectShareClient
import com.acxelinlabs.hisaabsaathi.core.Seal
import com.acxelinlabs.hisaabsaathi.core.ShareClient
import com.acxelinlabs.hisaabsaathi.core.ShareServer
import com.acxelinlabs.hisaabsaathi.work.Sharing
import com.acxelinlabs.hisaabsaathi.work.Uploader
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.acxelinlabs.hisaabsaathi.data.SettingsStore
import com.acxelinlabs.hisaabsaathi.export.Exporter
import com.acxelinlabs.hisaabsaathi.models.PackManager
import com.acxelinlabs.hisaabsaathi.speech.OnDeviceStt
import com.acxelinlabs.hisaabsaathi.speech.Speaker
import com.acxelinlabs.hisaabsaathi.speech.SystemOnDeviceStt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

open class HisaabApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings by lazy { SettingsStore(this) }
    private val db by lazy { openDb() }

    /**
     * Who is using the app now. Each person on the phone has their own ledger and details; the
     * first person's are the ones the app always had (ledger.db, profile.enc), so nothing moves.
     */
    val person = kotlinx.coroutines.flow.MutableStateFlow(0)
    val people by lazy { com.acxelinlabs.hisaabsaathi.data.PeopleStore(this) }
    private val personDbs = HashMap<Int, LedgerDb>()
    private val ledgers = HashMap<Int, LedgerRepository>()
    private val profiles = HashMap<Int, com.acxelinlabs.hisaabsaathi.data.ProfileStore>()

    /** The ledger of person [id]. Person 0 shares the database with the correction log and samples. */
    fun ledgerOf(id: Int): LedgerRepository = synchronized(ledgers) {
        ledgers.getOrPut(id) { LedgerRepository(if (id == 0) db.entries() else personDbs.getOrPut(id) { openPersonDb(id) }.entries()) }
    }

    /** The ledger of whoever is using the app now. */
    val ledger: LedgerRepository get() = ledgerOf(person.value)

    /** A person's own encrypted ledger (tests give an in-memory one). */
    protected open fun openPersonDb(id: Int): LedgerDb = LedgerDb.open(this, "ledger-p$id.db")

    /** The details, photo and face template of person [id], encrypted on the phone. */
    fun profileOf(id: Int): com.acxelinlabs.hisaabsaathi.data.ProfileStore = synchronized(profiles) {
        profiles.getOrPut(id) { com.acxelinlabs.hisaabsaathi.data.ProfileStore(this, id).also { p -> scope.launch { p.load() } } }
    }

    /** The list of persons, with person 0 in it (made from the saved details the first time it is needed). */
    suspend fun ensurePeople(): com.acxelinlabs.hisaabsaathi.core.People {
        val p = people.load()
        if (p.persons.isNotEmpty()) return p
        val me = profileOf(0).also { it.load() }.flow.value.name
        val first = com.acxelinlabs.hisaabsaathi.core.People(listOf(com.acxelinlabs.hisaabsaathi.core.Person(0, me, settings.flow.first().lang.code)), 0)
        people.save(first)
        return first
    }

    /** Per-person attachments folder (person 0 keeps "attachments/" so existing photos stay put). */
    fun attachmentsDir(id: Int = person.value): java.io.File =
        java.io.File(filesDir, if (id == 0) "attachments" else "attachments/p$id").apply { mkdirs() }

    /** Switches to person [id]: their ledger, their details, their language and state. */
    suspend fun usePerson(id: Int) {
        val p = ensurePeople().use(id)
        people.save(p)
        person.value = p.current
        p.now?.let { settings.setLang(com.acxelinlabs.hisaabsaathi.core.Lang.fromCode(it.lang)) }
        val prof = profileOf(p.current).also { it.load() }.flow.value
        if (prof.state.isNotEmpty()) settings.setRegion(com.acxelinlabs.hisaabsaathi.core.StateInfo.regionFor(prof.state))
    }

    /**
     * Removes person [id] (never the last remaining person) and wipes their encrypted profile,
     * photo, face template, ledger and attachments so nothing is left behind or reused if the
     * same id is assigned later.
     */
    suspend fun removePerson(id: Int): com.acxelinlabs.hisaabsaathi.core.People {
        val before = ensurePeople()
        if (before.persons.size <= 1 || before.person(id) == null) return before
        val after = before.remove(id)
        people.save(after)
        val prof = synchronized(profiles) { if (id == 0) profiles[0] else profiles.remove(id) } ?: com.acxelinlabs.hisaabsaathi.data.ProfileStore(this, id)
        prof.clear()
        // Clips and fixes waiting to be sent carry no person, so a removed person's may be among
        // them: drop the whole queue rather than send any of theirs after they were removed.
        runCatching { samples.clear(); corrections.clear() }
        if (id == 0) {
            ledgerOf(0).eraseAll()
            kotlinx.coroutines.withContext(Dispatchers.IO) {
                attachmentsDir(0).listFiles().orEmpty().filter { it.isFile }.forEach { it.delete() }
            }
        } else {
            val dbToClose = synchronized(ledgers) { ledgers.remove(id); personDbs.remove(id) }
            kotlinx.coroutines.withContext(Dispatchers.IO) {
                runCatching { dbToClose?.close() }
                for (suffix in listOf("", "-wal", "-shm", "-journal")) {
                    getDatabasePath("ledger-p$id.db$suffix").delete()
                }
                java.io.File(filesDir, "attachments/p$id").deleteRecursively()
            }
        }
        return after
    }

    /**
     * Queues [lang]'s speech pack, read-aloud voice (where auto-downloaded) and smart model on
     * Wi-Fi, in that order. Skips packs already ready or downloading; respects [autoDownloadVoice].
     */
    fun ensureLanguagePacks(lang: com.acxelinlabs.hisaabsaathi.core.Lang) {
        if (!autoDownloadVoice) return
        packs.ensureLanguagePacks(lang)
    }
    val corrections by lazy { CorrectionLog(db.corrections()) }
    val samples by lazy { SampleQueue(db.samples()) }

    /**
     * The team's upload service; none in builds made without one (samples then wait on the phone).
     * TEST-ONLY pilot builds (HF_TEST_REPO/HF_TEST_TOKEN set) send straight to Hugging Face
     * instead - see HfDirectShareClient and docs/testing/hf-direct-pipeline.md. Every normal and
     * release build leaves those two blank and goes through SHARE_URL (Azure) as before.
     */
    protected open fun shareServer(): ShareServer? =
        if (BuildConfig.HF_TEST_REPO.isNotBlank() && BuildConfig.HF_TEST_TOKEN.isNotBlank()) {
            runCatching { HfDirectShareClient(BuildConfig.HF_TEST_REPO, BuildConfig.HF_TEST_TOKEN) }.getOrNull()
        } else {
            BuildConfig.SHARE_URL.takeIf { it.isNotBlank() }?.let { runCatching { ShareClient(it) }.getOrNull() }
        }

    /** The team's public key: every batch is sealed to it. Without one, nothing is sent. */
    protected open fun shareSeal(): Seal? = Seal.fromBase64(BuildConfig.SHARE_KEY)

    val uploader by lazy { Uploader(settings, samples, shareServer(), shareSeal(), BuildConfig.VERSION_NAME) }

    /** This build can send: it has both the service's address and the team's key. */
    val canShare: Boolean get() = shareServer() != null && shareSeal() != null

    override fun onCreate() {
        super.onCreate()
        // VoiceService (":voice") and LlmService (":llm") run in their own processes, which also
        // create this class. Startup work (downloads, schedules, settings) belongs to the app's
        // own process only: a second copy would cancel or race its downloads and settings.
        if (android.app.Application.getProcessName()?.contains(':') == true) return
        // Sending is background work; pick it up again after an update or a restart.
        scope.launch { pins } // read the PIN directory early, off the main thread
        // Whoever used the app last; with more than one person, the app asks who it is when it opens.
        scope.launch { runCatching { person.value = people.load().current } }
        scope.launch {
            runCatching {
                // The day the app was first used (installs from before this was kept: today).
                // Written here, off the main thread: a settings change started from a screen
                // runs on the main thread and can be left half-done when the screen goes.
                settings.setFirstUse(java.time.LocalDate.now(), onlyIfUnset = true)
                val st = settings.flow.first()
                if (st.share == true) Sharing.schedule(this@HisaabApp)
                if (st.reminders && st.onboarded) com.acxelinlabs.hisaabsaathi.work.Reminders.schedule(this@HisaabApp)
                if (settings.pendingDeletes().isNotEmpty()) Sharing.now(this@HisaabApp)
            }
        }
        // Download the chosen language's speech pack right away (any internet) plus voice and
        // smart model on Wi-Fi whenever the language is chosen/changed or at app start. On first
        // launch before a language is picked, pre-download the suggested language's speech pack
        // when on unmetered Wi-Fi so voice is ready even sooner (cancelled if they pick another).
        if (autoDownloadVoice) {
            scope.launch {
                runCatching {
                    var activeLang: com.acxelinlabs.hisaabsaathi.core.Lang? = null
                    settings.flow
                        .map { it.lang to it.langPicked }
                        .distinctUntilChanged()
                        .collect { (lang, picked) ->
                            // If the worker switched to a different language, cancel any unfinished
                            // downloads of the previous language so full bandwidth goes to the new one
                            // (already-completed packs stay on disk untouched).
                            activeLang?.takeIf { it != lang }?.let { prev ->
                                packs.cancelIfNotReady(com.acxelinlabs.hisaabsaathi.models.Catalog.stt(prev))
                                com.acxelinlabs.hisaabsaathi.models.Catalog.voice(prev)?.let { packs.cancelIfNotReady(it) }
                            }
                            if (picked) {
                                activeLang = lang
                                ensureLanguagePacks(lang)
                            } else if (activeLang == null && packs.isOnline(unmeteredOnly = true)) {
                                activeLang = lang
                                packs.download(com.acxelinlabs.hisaabsaathi.models.Catalog.stt(lang), wifiOnly = false)
                            }
                        }
                }
            }
        }
        // Newer smart models (weekly on Wi-Fi) and signed APK updates (every 12 h + on launch).
        if (BuildConfig.MODEL_KEY.isNotBlank()) {
            if (com.acxelinlabs.hisaabsaathi.models.Catalog.slmSupported)
                com.acxelinlabs.hisaabsaathi.work.ModelUpdateSchedule.schedule(this)
            com.acxelinlabs.hisaabsaathi.work.AppUpdateSchedule.schedule(this)
            if (autoDownloadVoice) {
                scope.launch { runCatching { appUpdater.run() } }
            }
        }
        // Always re-arm 3 PM / 9 PM local reminders and 3-hour background sample uploads on app launch.
        scope.launch {
            runCatching {
                val cur = settings.flow.first()
                if (cur.reminders && cur.onboarded) com.acxelinlabs.hisaabsaathi.work.Reminders.schedule(this@HisaabApp)
                if (cur.share == true) com.acxelinlabs.hisaabsaathi.work.Sharing.schedule(this@HisaabApp)
            }
        }
    }

    /** Remembers any signed newer APK version found in the background. */
    val appUpdateStore by lazy { com.acxelinlabs.hisaabsaathi.work.AppUpdateStore(this) }

    /** Checks the signed release.json manifest every 12 h and on launch, notifying once per newer release. */
    val appUpdater by lazy {
        com.acxelinlabs.hisaabsaathi.work.AppUpdater(
            publicKey = BuildConfig.MODEL_KEY,
            releaseUrl = BuildConfig.APP_RELEASE_URL,
            currentVersionCode = BuildConfig.VERSION_CODE,
            store = appUpdateStore,
            fetch = com.acxelinlabs.hisaabsaathi.work.ModelUpdater::fetchSmall,
            note = { msg -> android.util.Log.i("HisaabUpdate", msg) },
            onAvailable = { rel ->
                com.acxelinlabs.hisaabsaathi.work.AppUpdateNotifier.notifyIfNew(this, rel, appUpdateStore, settings)
            },
        )
    }

    /** Checks the team's signed list of models and switches to a newer one (work/ModelUpdates.kt). */
    val modelUpdater by lazy {
        com.acxelinlabs.hisaabsaathi.work.ModelUpdater(
            dir = packs.slmDir,
            publicKey = BuildConfig.MODEL_KEY,
            manifestUrl = BuildConfig.MODEL_MANIFEST_URL,
            appVersion = BuildConfig.VERSION_CODE,
            prefs = getSharedPreferences("model_updates", MODE_PRIVATE),
            installed = { packs.isReady(com.acxelinlabs.hisaabsaathi.models.Catalog.slmHisaab) },
            fetch = com.acxelinlabs.hisaabsaathi.work.ModelUpdater::fetchSmall,
            download = com.acxelinlabs.hisaabsaathi.work.ModelUpdater::downloadResuming,
            tryModel = { f -> slm.tryModel(f.path) },
            switched = {
                slm.unload()
                slm.newModel()
                packs.refresh(com.acxelinlabs.hisaabsaathi.models.Catalog.slmHisaab)
            },
            note = { problem -> android.util.Log.i("HisaabModels", problem) },
        )
    }

    /** One approximate location fix (only for "Use my location"); tests give a fixed position. */
    open suspend fun oneLocation(): android.location.Location? = com.acxelinlabs.hisaabsaathi.data.OneLocation.get(this)

    /** Encrypted on a phone; tests replace it with an in-memory database. */
    protected open fun openDb(): LedgerDb = LedgerDb.open(this)

    val packs by lazy { PackManager(this, scope) }
    val stt by lazy { OnDeviceStt(packs) }
    val systemStt by lazy { SystemOnDeviceStt(this) }
    val speaker by lazy { Speaker(this, packs) }
    val slm by lazy { SlmEngine(this, packs) }
    val scanner by lazy { Scanner(this) }

    /** Tests give what the worker "said"; on a phone this is null and the speech engines listen. */
    open val testListener: (suspend () -> com.acxelinlabs.hisaabsaathi.speech.Heard)? = null

    /** The "listening" and "got it" sounds. */
    val earcons by lazy { com.acxelinlabs.hisaabsaathi.speech.Earcons(this) }

    /** The text on a photo, read on the phone (tests give their own). */
    open suspend fun readPhoto(photo: android.net.Uri): String = scanner.text(photo)
    val qr by lazy { com.acxelinlabs.hisaabsaathi.ai.QrReader(this) }
    /** The details and photo of whoever is using the app now, encrypted on the phone. */
    val profile: com.acxelinlabs.hisaabsaathi.data.ProfileStore get() = profileOf(person.value)

    /** Start the voice downloads as soon as a language is chosen in setup (tests turn this off: no network). */
    open val autoDownloadVoice: Boolean = true

    /** The welcome screen and its ting when the app opens (tests turn it off). */
    open val showWelcome: Boolean = true

    /** Every PIN code with its state and district (India Post's directory), for filling in details on the phone. */
    val pins: com.acxelinlabs.hisaabsaathi.core.PinDirectory by lazy {
        runCatching { com.acxelinlabs.hisaabsaathi.core.PinDirectory.parse(assets.open("pin_in.txt").bufferedReader().use { it.readText() }) }
            .getOrDefault(com.acxelinlabs.hisaabsaathi.core.PinDirectory.EMPTY)
    }
    val exporter by lazy { Exporter(this) }
    /** Android is short of memory: drop the speech model (it reloads on the next listen). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        if (level >= TRIM_MEMORY_RUNNING_LOW) scope.launch { runCatching { stt.release() } }
    }

    override fun onTerminate() {
        scope.cancel()
        super.onTerminate()
    }

    val wagePack: WagePack by lazy {
        runCatching { Wages.parse(assets.open("wage_pack_in.json").bufferedReader().use { it.readText() }) }
            .getOrDefault(WagePack(0, ""))
    }
}
