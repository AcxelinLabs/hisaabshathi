package com.acxelinlabs.hisaabsaathi.ui

import kotlinx.coroutines.ensureActive
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.isActive
import com.acxelinlabs.hisaabsaathi.HisaabApp
import com.acxelinlabs.hisaabsaathi.core.Confirm
import com.acxelinlabs.hisaabsaathi.BuildConfig
import com.acxelinlabs.hisaabsaathi.core.Corrections
import com.acxelinlabs.hisaabsaathi.core.Improve
import com.acxelinlabs.hisaabsaathi.core.Sample
import com.acxelinlabs.hisaabsaathi.core.VoiceSamples
import com.acxelinlabs.hisaabsaathi.work.Sharing
import com.acxelinlabs.hisaabsaathi.core.DraftEntry
import com.acxelinlabs.hisaabsaathi.core.Entry
import com.acxelinlabs.hisaabsaathi.core.EntryType
import com.acxelinlabs.hisaabsaathi.core.ExpenseCategory
import com.acxelinlabs.hisaabsaathi.core.Money
import com.acxelinlabs.hisaabsaathi.core.HashChain
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.core.Ledger
import com.acxelinlabs.hisaabsaathi.core.Loans
import com.acxelinlabs.hisaabsaathi.core.WageDues
import com.acxelinlabs.hisaabsaathi.core.SaleDues
import com.acxelinlabs.hisaabsaathi.core.Amend
import com.acxelinlabs.hisaabsaathi.core.AmendRequest
import com.acxelinlabs.hisaabsaathi.core.PayState
import com.acxelinlabs.hisaabsaathi.core.FollowUp
import com.acxelinlabs.hisaabsaathi.core.Detail
import com.acxelinlabs.hisaabsaathi.core.FinanceKind
import com.acxelinlabs.hisaabsaathi.core.PhotoKind
import com.acxelinlabs.hisaabsaathi.core.Query
import com.acxelinlabs.hisaabsaathi.core.QueryPeriod
import com.acxelinlabs.hisaabsaathi.core.QueryTopic
import com.acxelinlabs.hisaabsaathi.core.ReceiptReader
import com.acxelinlabs.hisaabsaathi.core.Extraction
import com.acxelinlabs.hisaabsaathi.core.Understand
import com.acxelinlabs.hisaabsaathi.core.Understood
import com.acxelinlabs.hisaabsaathi.core.Assistant
import com.acxelinlabs.hisaabsaathi.core.Faces
import com.acxelinlabs.hisaabsaathi.core.Feature
import com.acxelinlabs.hisaabsaathi.core.Nav
import com.acxelinlabs.hisaabsaathi.core.Navigate
import com.acxelinlabs.hisaabsaathi.core.People
import com.acxelinlabs.hisaabsaathi.core.Person
import com.acxelinlabs.hisaabsaathi.core.Reply
import com.acxelinlabs.hisaabsaathi.core.Slm
import com.acxelinlabs.hisaabsaathi.core.Strings
import com.acxelinlabs.hisaabsaathi.core.NumberWords
import com.acxelinlabs.hisaabsaathi.core.Usage
import com.acxelinlabs.hisaabsaathi.core.Wages
import com.acxelinlabs.hisaabsaathi.data.Settings
import com.acxelinlabs.hisaabsaathi.models.Catalog
import com.acxelinlabs.hisaabsaathi.models.Pack
import com.acxelinlabs.hisaabsaathi.models.PackState
import com.acxelinlabs.hisaabsaathi.speech.Heard
import com.acxelinlabs.hisaabsaathi.work.Reminders
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface Capture {
    data object Idle : Capture
    data object Listening : Capture
    data object Thinking : Capture

    /** Waiting for the worker's yes or no. Nothing is saved before that. */
    data class Review(
        val transcript: String,
        val drafts: List<DraftEntry>,
        val lowConfidence: Boolean,
        val source: String,
        val attachment: String? = null,
        /** What the app first understood, before any fix by the worker (for the correction log). */
        val understood: List<DraftEntry> = drafts,
        /** Lines whose amount box holds something that is not an amount; saving waits until fixed. */
        val invalid: Set<Int> = emptySet(),
        /** What the worker said, kept until they say yes or no (only if they agreed to share). */
        val said: Said? = null,
    ) : Capture {
        /** Something worth saving, and no amount box left with a typing slip. */
        val canSave: Boolean get() = invalid.isEmpty() && drafts.any { it.amountPaise > 0 || it.hours != null || it.pieces != null }
    }

    /** A spoken answer or a problem, also shown as text on the home screen. */
    /** [asked] is what the worker said, shown above the answer so they can see what was understood. */
    data class Message(val text: String, val asked: String? = null) : Capture
}

/** One thing the worker said or typed, and how the app heard it; becomes a [com.acxelinlabs.hisaabsaathi.core.Sample]. */
class Said(val text: String, val source: String, val audio: FloatArray?, val engine: String, val atMs: Long = System.currentTimeMillis())

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as HisaabApp

    /** null until the saved settings have been read, so onboarding does not flash. */
    val settings: StateFlow<Settings?> = app.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    /** The lines of whoever is using the app now (each person on the phone has their own). */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val entries: StateFlow<List<Entry>> = app.person.flatMapLatest { app.ledgerOf(it).entries }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val packStates = app.packs.states
    val capture = MutableStateFlow<Capture>(Capture.Idle)
    val level = MutableStateFlow(0f)
    /** Exchanges waiting to be sent (only when the worker agreed to share). */
    val waitingCount: StateFlow<Int> = app.samples.count.stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    /** Signed newer APK release found on Wi-Fi, if any. */
    val availableUpdate: StateFlow<com.acxelinlabs.hisaabsaathi.core.AppRelease?> get() = app.appUpdateStore.available
    fun dismissUpdate() { stopSpeaking(); app.appUpdateStore.dismiss() }
    /** Set > 0 once when a WORK or PAYMENT earning is saved, then reset to 0 after Home plays confetti. */
    val celebrateEarning = MutableStateFlow(0)
    fun consumeEarningCelebration() { celebrateEarning.value = 0 }
    /** Whether this build can send at all (has an upload service). */
    val canSend: Boolean get() = app.canShare
    val wagePack get() = app.wagePack

    private val lang: Lang get() = settings.value?.lang ?: Lang.HI

    init { app.profile } // start reading the saved details now, so reports have them

    // ---- the app talks; when it goes to the background it keeps what is in progress

    /** Bumped each time the app comes back to the front: each screen says its guide again. */
    val comebacks = MutableStateFlow(0)
    /** The text on the Type screen, kept if the app goes to the background. */
    var typedText: String = ""

    /** Nothing is being said, played, heard or worked out. */
    fun isQuiet(): Boolean =
        !app.speaker.isSpeaking() && promptPlayer == null && !answering.value && !confirmListening.value &&
            askJob?.isActive != true && !isBusy &&
            capture.value != Capture.Listening && capture.value != Capture.Thinking

    /** True when the user tapped the speaker button to mute audio on the current screen (auto-resets on tab/screen switch). */
    val muted = MutableStateFlow(false)

    /** Unmutes audio whenever the user moves to a different tab or screen (unmuted by default). */
    fun unmuteForNewScreen() {
        if (muted.value) muted.value = false
    }

    /** True while TTS or an offline prompt audio clip is actively playing. */
    fun isSpeakingNow(): Boolean = app.speaker.isSpeaking() || promptPlayer != null

    /**
     * Speaker button toggle: if currently speaking, stops playback and shows the muted speaker icon;
     * if muted, unmutes and speaks [text]; if quiet and unmuted, speaks [text].
     */
    fun toggleReadAloud(text: String) {
        when {
            isSpeakingNow() -> { stopSpeaking(); muted.value = true }
            muted.value -> { muted.value = false; readAloud(text) }
            else -> readAloud(text)
        }
    }

    /** Setup prompt speaker toggle with the same mute/unmute icon behavior. */
    fun toggleSpeakPrompt(key: String, text: String) {
        when {
            isSpeakingNow() -> { stopSpeaking(); muted.value = true }
            muted.value -> { muted.value = false; speakPrompt(key, text) }
            else -> speakPrompt(key, text)
        }
    }

    /** Says what is on this screen and which button does what (skipped while muted on this screen). */
    fun speakGuide(text: String) {
        if (text.isBlank() || muted.value) return
        stopPrompt()
        app.speaker.speak(text, lang)
    }

    /** Immediately stops all speech playback and active mic recording (screen switch, dialog close, app pause). */
    fun pauseAudio() = stopSpeaking()

    /** Skips one background re-lock when returning from an in-app camera, file picker, or share sheet. */
    @Volatile private var suppressNextRelock = false
    @Volatile private var relockOnReturn = false

    fun suppressRelockOnce() { suppressNextRelock = true }

    /**
     * The app is going to the background (the worker left it, or the camera opened): stop speaking
     * and listening, and keep what is in progress (lines waiting for a yes, typed text, setup
     * answers) to show again. Nothing unconfirmed is written into the ledger.
     */
    fun wentAway() {
        stopSpeaking()
        stopFace()
        if (suppressNextRelock) {
            suppressNextRelock = false
        } else if (settings.value?.needsSetup == false && app.people.flow.value.persons.any { it.face }) {
            relockOnReturn = true
        }
        val review = capture.value as? Capture.Review
        val pending = review?.let { com.acxelinlabs.hisaabsaathi.core.PendingReview(it.transcript, it.drafts, it.source, it.attachment, it.lowConfidence).encode() }.orEmpty()
        val typed = typedText
        val setupDraft = draft.value.takeIf { settings.value?.needsSetup == true }
        app.scope.launch {
            runCatching {
                app.settings.setProgress(typed, pending)
                if (setupDraft != null) app.profile.save(setupDraft)
            }
        }
    }

    /** The app is in front again. Re-locks immediately when face lock is enabled and the user left the app. */
    fun cameBack() {
        comebacks.value++
        if (relockOnReturn) {
            relockOnReturn = false
            if (settings.value?.needsSetup == false && app.people.flow.value.persons.any { it.face }) {
                faceUnlockMessage.value = null
                candidate.value = null
                whoIsIt.value = true
            }
        }
        if (restored) app.scope.launch { runCatching { app.settings.setProgress("", "") } }
    }

    /** What was kept when the app was last put away has been read back (see init). */
    @Volatile private var restored = false

    fun rememberScreen(name: String) = app.scope.launch { runCatching { app.settings.setLastScreen(name) } }
    fun rememberSetupStep(step: String) = app.scope.launch { runCatching { app.settings.setSetupStep(step) } }

    init {
        // What was in progress when the app was last put away comes back: the lines waiting for
        // a yes (still unsaved), and what was being typed.
        viewModelScope.launch {
            val st = runCatching { app.settings.flow.first() }.getOrNull() ?: return@launch
            typedText = st.typedText
            com.acxelinlabs.hisaabsaathi.core.PendingReview.decode(st.pendingReview)?.let { p ->
                if (capture.value == Capture.Idle && p.drafts.isNotEmpty())
                    capture.value = Capture.Review(p.transcript, p.drafts, p.lowConfidence, p.source, p.attachment)
            }
            // Written off the main thread (DataStore writes from it can stall the app's tests).
            if (st.pendingReview.isNotEmpty() || st.typedText.isNotEmpty()) app.scope.launch { runCatching { app.settings.setProgress("", "") } }
            restored = true
        }
    }
    private val strings: Strings get() = Strings(lang)

    val slmPack: Pack get() = Catalog.slmHisaab
    fun importModel(uri: android.net.Uri) = app.packs.importFrom(app, Catalog.slmHisaab, uri)

    // ---- voice

    /**
     * The one piece of voice work running (listening, understanding, or the yes/no answer).
     * A second tap never starts a second recording on top of it.
     */
    private var busy: kotlinx.coroutines.Job? = null
    private val isBusy get() = busy?.isActive == true

    fun micTapped() {
        when (capture.value) {
            Capture.Listening -> { app.stt.stop(); app.systemStt.stop() }
            Capture.Thinking -> cancelThinking()
            is Capture.Message -> { dismiss(); listenForEntry() }
            else -> {
                askJob?.cancel(); askJob = null // a setup question still being said or about to be said must not start over the mic
                if (isBusy) {
                    busy?.cancel(); busy = null
                    app.stt.stop(); app.systemStt.stop()
                    answering.value = false; confirmListening.value = false; level.value = 0f
                }
                listenForEntry()
            }
        }
    }

    /** "Understanding…" can take a while with the language model: the worker may stop it. */
    fun cancelThinking() {
        busy?.cancel(); busy = null
        app.speaker.stop()
        capture.value = Capture.Idle
    }

    private fun listenForEntry() {
        busy = viewModelScope.launch(guard) {
            val text = listenOnce() ?: return@launch
            understand(text, "voice")
        }
    }

    /** The recording and engine of the last thing heard, for [Said]. */
    private var lastAudio: FloatArray? = null
    private var lastEngine = ""

    /** Technical note about the last problem, shown in Settings for testers. */
    val lastProblem = MutableStateFlow(lastExitProblem().ifEmpty { app.slm.problem })

    private fun note(what: String) {
        lastProblem.value = "${java.time.LocalTime.now().withNano(0)} $what"
        android.util.Log.w("HisaabSaathi", what)
    }

    /** An unexpected error while answering shows a message instead of closing the app. */
    private val guard = kotlinx.coroutines.CoroutineExceptionHandler { _, e ->
        note("error: ${e.javaClass.simpleName}: ${e.message}")
        capture.value = Capture.Message(strings.voiceFailed)
    }

    /**
     * Why the app last closed, if it crashed or was killed for memory (Android 11+). Read
     * once per crash so testers can report it without a computer.
     */
    private fun lastExitProblem(): String {
        if (android.os.Build.VERSION.SDK_INT < 30) return ""
        return runCatching {
            val am = app.getSystemService(android.app.ActivityManager::class.java)
            val exit = am.getHistoricalProcessExitReasons(app.packageName, 0, 5).firstOrNull() ?: return ""
            val prefs = app.getSharedPreferences("diagnostics", android.content.Context.MODE_PRIVATE)
            if (prefs.getLong("seen", 0) >= exit.timestamp) return prefs.getString("last", "").orEmpty()
            val why = when (exit.reason) {
                android.app.ApplicationExitInfo.REASON_CRASH -> "app crashed (Java)"
                android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "app crashed (native)"
                android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "closed by Android: low memory"
                android.app.ApplicationExitInfo.REASON_ANR -> "app froze (not responding)"
                android.app.ApplicationExitInfo.REASON_SIGNALED -> "app was killed"
                else -> return ""
            }
            // Name the native libraries in the crash report: shows which part failed.
            val libs = runCatching {
                exit.traceInputStream?.use { String(it.readBytes().take(400_000).toByteArray(), Charsets.ISO_8859_1) }
                    ?.let { Regex("lib[A-Za-z0-9_\\-]+\\.so").findAll(it).map { m -> m.value }.distinct().take(4).joinToString(", ") }
            }.getOrNull().orEmpty()
            val text = "${java.time.Instant.ofEpochMilli(exit.timestamp)} [${exit.processName}] $why. ${exit.description.orEmpty()} $libs".trim()
            prefs.edit().putLong("seen", exit.timestamp).putString("last", text).apply()
            text
        }.getOrDefault("")
    }

    /**
     * Before the mic opens: everything the app is saying or playing stops (voice, recorded guide, language menu) and nothing can
     * start until [closeMic], so the app is never heard answering itself. [closeMic] goes in a `finally`.
     */
    private fun openMic() {
        menuJob?.cancel(); menuJob = null; menuSpeaking.value = null
        app.speaker.micOpen = true
        stopPrompt(); app.speaker.stop()
    }

    private fun closeMic() { app.speaker.micOpen = false }

    /** Returns null (after showing a message that says what went wrong) when nothing usable was heard. */
    /** [onScreen]: listen without leaving the current screen (yes/no on the confirm screen). */
    private suspend fun listenOnce(onScreen: Boolean = false): String? {
        val l = lang
        val fake = app.testListener
        val usePack = fake != null || app.stt.available(l)
        if (!usePack && !app.systemStt.available()) { app.speaker.stop(); if (!onScreen) voicePackMessage(); return null }
        app.slm.unload() // keep peak memory low on 3 GB phones
        lastAudio = null; lastEngine = if (usePack) "pack" else "phone"
        openMic()
        if (onScreen) confirmListening.value = true else capture.value = Capture.Listening
        // "Speak now", then the mic (after the sound, so it is not recorded); "got it" when they stop.
        val heard = try {
            app.earcons.listening(); kotlinx.coroutines.delay(com.acxelinlabs.hisaabsaathi.speech.Earcons.START_MS)
            val recorded = { app.earcons.heard(); if (!onScreen) capture.value = Capture.Thinking }
            if (fake != null) fake().also { recorded() }
            else if (usePack) app.stt.listen(l, onLevel = { level.value = it }, onRecorded = recorded,
                endSilenceSeconds = if (onScreen) com.acxelinlabs.hisaabsaathi.speech.SHORT_END_SILENCE_SECONDS else com.acxelinlabs.hisaabsaathi.speech.END_SILENCE_SECONDS)
            else app.systemStt.listen(l, onLevel = { level.value = it }, onRecorded = recorded)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e // the worker moved on: nothing more is said for this listen
        } catch (e: Exception) {
            Heard.Failed(Heard.Kind.ENGINE, e.message ?: e.javaClass.simpleName)
        } finally {
            closeMic()
            level.value = 0f
            confirmListening.value = false
        }
        if (onScreen && heard !is Heard.Text) return null // the confirm screen stays; the buttons still work
        return when (heard) {
            is Heard.Text -> { lastAudio = heard.audio; heard.text }
            Heard.Silence -> { say(strings.heardNothing); null }
            is Heard.Failed -> {
                note("${if (usePack) "voice pack" else "phone recogniser"}: ${heard.detail}")
                when {
                    heard.kind == Heard.Kind.MIC -> say(strings.micFailed)
                    // The phone's own recogniser has no offline model for this language: the voice pack is the answer.
                    !usePack -> voicePackMessage()
                    else -> say(strings.voiceFailed)
                }
                null
            }
        }
    }

    /** Says whether the voice pack is downloading (with progress) or still needs downloading. */
    private fun voicePackMessage() {
        val pack = Catalog.stt(lang)
        val st = app.packs.states.value[pack.id]
        // Never leave the worker stuck at 0% waiting for unmetered Wi-Fi when they just tapped the mic.
        if (app.autoDownloadVoice && (st !is PackState.Downloading || (st.waiting && st.wifiOnly))) {
            app.packs.download(pack, wifiOnly = false)
        }
        when (val now = app.packs.states.value[pack.id]) {
            is PackState.Downloading -> say(strings.voicePackDownloading((now.fraction * 100).toInt()))
            else -> say(strings.noSpeechEngine)
        }
    }

    /** Called when the worker taps the setup mic while the speech pack is still downloading or not started. */
    fun ensureSttNow() {
        val pack = Catalog.stt(lang)
        val st = app.packs.states.value[pack.id]
        if (app.autoDownloadVoice && (st !is PackState.Downloading || (st.waiting && st.wifiOnly))) {
            app.packs.download(pack, wifiOnly = false)
        }
        val now = app.packs.states.value[pack.id]
        val msg = if (now is PackState.Downloading) strings.voicePackDownloading((now.fraction * 100).toInt()) else strings.noSpeechEngine
        stopPrompt(); app.speaker.speak(msg, lang)
    }

    fun submitText(text: String) {
        if (isBusy) return
        busy = viewModelScope.launch(guard) { understand(text, "typed") }
    }

    private suspend fun understand(text: String, source: String) {
        val said = Said(text, source, lastAudio.takeIf { source == "voice" }, if (source == "voice") lastEngine else "")
        lastAudio = null
        if (text.isBlank()) return say(strings.notUnderstood)
        capture.value = Capture.Thinking
        // Just after "add income": a number alone is money received.
        if (expectIncome) {
            expectIncome = false
            val n = NumberWords.numbersIn(text).singleOrNull()?.takeIf { it > 0 && com.acxelinlabs.hisaabsaathi.core.Text.tokens(text).size <= 3 }
            if (n != null) return review(Capture.Review(text, listOf(DraftEntry(EntryType.PAYMENT, Money.rupeesToPaise(n))), false, source, said = said))
        }
        val u = when (val r = Assistant.of(text)) {
            is Reply.Ledger -> r.understood
            is Reply.SetLanguage -> {
                replied(said, "SET_LANG ${r.lang.code}")
                setLang(r.lang)
                val targetStrings = Strings(r.lang)
                capture.value = Capture.Message(targetStrings.languageChanged, text)
                app.speaker.speak(targetStrings.languageChanged, r.lang)
                return
            }
            is Reply.SetName -> {
                replied(said, "SET_NAME")
                val cleaned = com.acxelinlabs.hisaabsaathi.core.SpokenDetails.name(r.name).ifBlank { r.name.trim() }
                updateNameByVoice(cleaned)
                return say(strings.nameChanged(cleaned), text)
            }
            is Reply.SetState -> {
                replied(said, "SET_STATE ${r.state}")
                setWorkState(r.state)
                val display = com.acxelinlabs.hisaabsaathi.core.PlaceNames.display(r.state, lang)
                return say(strings.stateChanged(display), text)
            }
            is Reply.FilterLedger -> {
                replied(said, "FILTER_LEDGER ${r.type?.name ?: "ALL"}")
                ledgerFilter.value = r.type
                markVoiceNav()
                navigation.value = Nav.LEDGER
                val label = r.type?.let { strings.typeName(it) } ?: strings.filterAll
                return say(strings.filterLedgerSpoken(label), text)
            }
            is Reply.EditLastEntry -> {
                replied(said, "EDIT_LAST")
                return editLastEntryByVoice(r.patchText, asked = text)
            }
            is Reply.Amend -> {
                replied(said, "AMEND")
                return amendByVoice(r.request)
            }
            is Reply.DeleteMatching -> {
                replied(said, "DELETE_MATCH")
                return deleteMatchingByVoice(r.queryText, voice = source == "voice", asked = text)
            }
            is Reply.Go -> { replied(said, "GO ${r.to.name}"); return go(r.to, voice = source == "voice", asked = text) }
            is Reply.Explain -> { replied(said, "HELP ${r.feature.name}"); return explain(r.feature, text, voice = source == "voice") }
            Reply.NotAvailable -> {
                replied(said, "NOT AVAILABLE", Improve.Outcome.NOT_UNDERSTOOD)
                return offerFour(strings.notAvailable, text, voice = source == "voice")
            }
            Reply.NotUnderstood -> Understood.Unknown(text)
        }
        when (u) {
            is Understood.Ask -> { answer(u.query, text); replied(said, Improve.understood(u)); count(Usage.Event.QUESTIONS) }
            is Understood.Talk -> { say(strings.chat(u.chat, todayText()), asked = text); replied(said, Improve.understood(u)) }
            is Understood.Entries -> {
                var result = u.extraction
                // The rules were unsure: let the language model have a look, if it is installed.
                if (result.lowConfidence && app.slm.available()) {
                    app.stt.unload()
                    result = Slm.choose(result, Slm.prompt(text)?.let { app.slm.generate(it) })
                }
                // Half-day shortcut ("today half day"): if no rupee amount was spoken, pre-fill
                // half of the worker's recent full-day wage so they just confirm on Review.
                val filledEntries = fillHalfDayWage(result.entries)
                review(Capture.Review(text, filledEntries, result.lowConfidence, source, said = said))
            }
            is Understood.Unknown -> {
                if (app.slm.available()) {
                    app.stt.unload()
                    val found = Slm.choose(Extraction(text), Slm.prompt(text)?.let { app.slm.generate(it) })
                    if (found.entries.isNotEmpty()) return review(Capture.Review(text, found.entries, true, source, said = said))
                    // A ledger question in words the rules do not know ("did I get all my wages this
                    // month?"). The totals are the app's. Only the model's period is trusted: in tests it
                    // named the period right 60 times in 64 but the topic often wrong, so the worker
                    // hears the whole summary for that period rather than one possibly wrong total.
                    Slm.parseQuestion(app.slm.generate(Slm.questionPrompt(text)))?.let {
                        answer(Query(it.period, QueryTopic.ALL, com.acxelinlabs.hisaabsaathi.core.Contractors.extract(text)), text)
                        count(Usage.Event.QUESTIONS)
                        return replied(said, "MODEL ASK ${it.period.name} ALL")
                    }
                }
                // Never stay silent: say sorry, and offer the four main things the app does.
                replied(said, Improve.understood(u), Improve.Outcome.NOT_UNDERSTOOD)
                count(Usage.Event.NOT_UNDERSTOOD)
                offerFour(strings.notUnderstoodSorry, text, voice = source == "voice")
            }
        }
    }

    // ---- going anywhere by voice, "how do I…", and the polite offer of the four main actions

    /** A screen the worker asked for by voice; the activity opens it and calls [navigated]. */
    val navigation = MutableStateFlow<Nav?>(null)
    fun navigated() { navigation.value = null }

    /** Optional Ledger filter applied via voice ("show my expenses" / "show my loans"). */
    val ledgerFilter = MutableStateFlow<EntryType?>(null)
    fun setLedgerFilter(type: EntryType?) { ledgerFilter.value = type }

    /** Set true when the worker asks by voice to enroll face lock; consumed by ProfileScreen. */
    val autoFaceEnroll = MutableStateFlow(false)
    fun consumeAutoFaceEnroll() { autoFaceEnroll.value = false }

    /** Timestamp of the most recent voice-initiated navigation so MainActivity doesn't cut off "Opening settings.". */
    @Volatile private var voiceNavAtMs: Long = 0L
    private fun markVoiceNav() { voiceNavAtMs = System.currentTimeMillis() }
    fun justNavigatedByVoice(): Boolean = System.currentTimeMillis() - voiceNavAtMs < 2_000L

    /** Set by "add income": the next number heard is money received. */
    @Volatile private var expectIncome = false

    private fun updateNameByVoice(newName: String) = viewModelScope.launch(guard) {
        val current = app.profile.flow.value
        app.profile.save(current.copy(name = newName))
        val id = app.person.value
        app.ensurePeople().takeIf { it.person(id) != null }?.let {
            app.people.save(it.update(id) { p -> p.copy(name = newName) })
        }
    }

    private fun entryShortSummary(e: Entry, s: Strings): String {
        val kind = if (e.type == EntryType.EXPENSE) "${s.typeName(e.type)}, ${s.categoryName(e.category ?: ExpenseCategory.OTHER)}" else s.typeName(e.type)
        val det = s.describe(e.detail)
        return listOf(kind, det, s.rupees(e.amountPaise)).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun editLastEntryByVoice(patchText: String, asked: String) {
        val s = strings
        val latest = entries.value.firstOrNull() ?: return say(s.noEntriesYet, asked)
        val today = LocalDate.now().toEpochDay()
        val currentDraft = DraftEntry(
            type = latest.type,
            amountPaise = latest.amountPaise,
            hours = latest.hours,
            pieces = latest.pieces,
            ratePaise = latest.ratePaise,
            category = latest.category,
            detail = latest.detail,
            dayOffset = (latest.epochDay - today).toInt(),
        )
        val patched = com.acxelinlabs.hisaabsaathi.core.RuleBasedExtractor.patchSingleDraft(currentDraft, patchText)
            ?: return say(s.cannotEditLast, asked)
        val nextEpoch = (today + patched.dayOffset.toLong()).coerceAtMost(today)
        val dec = com.acxelinlabs.hisaabsaathi.core.Detail.decode(patched.detail)
        val ok = editEntry(
            original = latest,
            type = patched.type,
            amountText = Money.format(patched.amountPaise),
            epochDay = nextEpoch,
            category = patched.category,
            contractor = dec.contractor,
            item = dec.item,
        )
        if (ok) {
            val summary = "${s.typeName(patched.type)} ${s.rupees(patched.amountPaise)}"
            say(s.editedLast(summary), asked)
        } else {
            say(s.cannotEditLast, asked)
        }
    }

    /**
     * Corrects a saved line (last 7 days) by voice, all spoken: finds it by the old amount, item, person or day said (asks "which one"
     * when two fit), asks what it should be when that was not said, reads "change A to B" back, and changes it only after yes.
     * When nothing fits it asks before adding a new entry. Works offline, like every other voice step.
     */
    private suspend fun amendByVoice(request: AmendRequest) {
        val s = strings
        val today = LocalDate.now().toEpochDay()
        val all = app.ledger.oldestFirst()
        suspend fun speak(t: String) = app.speaker.speakAndWait(t, lang)
        fun nothing() = say(s.amendNothing)
        val target: Entry = when (val m = Amend.find(all, request, today)) {
            is Amend.Match.Found -> m.entry
            is Amend.Match.Choose -> {
                speak(s.amendChoose(Amend.summary(m.entries[0], s), Amend.summary(m.entries[1], s)))
                val heard = listenOnce(onScreen = true) ?: return nothing()
                val words = com.acxelinlabs.hisaabsaathi.core.Text.tokens(heard)
                (Amend.find(m.entries, AmendRequest(null, null, words, null), today) as? Amend.Match.Found)?.entry ?: return nothing()
            }
            Amend.Match.None -> {
                // Nothing fits in the last 7 days: never add on its own, ask first.
                speak(s.amendNotFound)
                val heard = listenOnce(onScreen = true) ?: return nothing()
                if (com.acxelinlabs.hisaabsaathi.core.Confirm.parse(heard) != true) return nothing()
                speak(s.amendSayEntry)
                val text = listenOnce() ?: return nothing()
                return understand(text, "voice")
            }
        }
        var paise = request.newPaise
        var item: String? = null
        var who: String? = null
        if (paise == null) {
            speak(s.amendWhatShould)
            val heard = listenOnce(onScreen = true) ?: return nothing()
            val a = Amend.answer(heard) ?: return nothing()
            paise = a.paise; item = a.item; who = a.who
        }
        val changed = Amend.changes(all, target, paise, item, who)
        speak(s.amendConfirm(Amend.summary(target, s), Amend.summary(changed.first(), s)))
        val heard = listenOnce(onScreen = true) ?: return nothing()
        if (com.acxelinlabs.hisaabsaathi.core.Confirm.parse(heard) != true) return nothing()
        for (e in changed) app.ledger.replace(e)
        say(s.amendDone(Amend.summary(changed.first(), s)))
    }

    private fun findMatchingEntry(queryText: String, list: List<Entry>, s: Strings): Entry? {
        if (list.isEmpty()) return null
        val nums = NumberWords.numbersIn(queryText).map { Money.rupeesToPaise(it) }.filter { it > 0L }
        val askedCat = com.acxelinlabs.hisaabsaathi.core.RuleBasedExtractor.expenseCategoryIn(queryText)
        val stopWords = setOf(
            "delete", "remove", "erase", "my", "the", "a", "an", "entry", "record", "line", "of", "for", "on", "rupees", "rs", "inr",
            "हटा", "हटाओ", "हटाएं", "मिटा", "मिटाओ", "डिलीट", "मेरा", "मेरी", "की", "का", "के", "एंट्री", "रुपये", "रुपए",
        )
        val qTokens = com.acxelinlabs.hisaabsaathi.core.Text.tokens(queryText)
            .filter { it.length >= 2 && it !in stopWords && !it.all(Char::isDigit) }
        val qJoined = " " + com.acxelinlabs.hisaabsaathi.core.Text.tokens(queryText).joinToString(" ") + " "
        val wantedType: EntryType? = when {
            com.acxelinlabs.hisaabsaathi.core.Text.tokens(queryText).any { it in setOf("expense", "spent", "spending", "खर्च", "खर्चा", "ఖర్చు", "ಖರ್ಚು", "செலவு", "ଖର୍ଚ୍ଚ") } -> EntryType.EXPENSE
            com.acxelinlabs.hisaabsaathi.core.Text.tokens(queryText).any { it in setOf("advance", "एडवांस", "అడ్వాన్స్", "ಅಡ್ವಾನ್ಸ್", "அட்வான்ஸ்", "ଆଡଭାନ୍ସ") } -> EntryType.ADVANCE
            com.acxelinlabs.hisaabsaathi.core.Text.tokens(queryText).any { it in setOf("loan", "udhar", "उधार", "कर्ज", "అప్పు", "ಸಾಲ", "கடன்", "ଋଣ") } -> EntryType.LOAN_TAKEN
            com.acxelinlabs.hisaabsaathi.core.Text.tokens(queryText).any { it in setOf("work", "earned", "income", "wage", "wages", "कमाई", "मजदूरी", "పని", "కూలి", "ಕೆಲಸ", "வேலை", "କାମ") } -> EntryType.WORK
            else -> null
        }
        var best: Entry? = null
        var bestScore = 0
        for (e in list) {
            var score = 0
            if (nums.isNotEmpty() && e.amountPaise in nums) score += 10
            if (wantedType != null) {
                if (e.type == wantedType || (wantedType == EntryType.LOAN_TAKEN && e.type == EntryType.LOAN_GIVEN) || (wantedType == EntryType.WORK && e.type == EntryType.PAYMENT)) {
                    score += 4
                }
            }
            if (askedCat != null && e.type == EntryType.EXPENSE && e.category == askedCat) score += 5
            val hay = buildString {
                append(s.describe(e.detail)).append(' ')
                append(e.detail).append(' ')
                append(e.reason).append(' ')
                append(e.party).append(' ')
                append(e.note).append(' ')
                append(s.typeName(e.type)).append(' ')
                e.category?.let { append(s.categoryName(it)).append(' ') }
            }.lowercase()
            for (tok in qTokens) {
                if (tok.lowercase() in hay) score += 6
            }
            // If user explicitly mentioned an amount, don't match an unrelated entry with a different amount unless text strongly matched.
            if (nums.isNotEmpty() && e.amountPaise !in nums && score < 12) continue
            if (score > bestScore) {
                bestScore = score
                best = e
            }
        }
        return if (bestScore >= 5) best else null
    }

    private suspend fun deleteMatchingByVoice(queryText: String, voice: Boolean, asked: String) {
        val s = strings
        val match = findMatchingEntry(queryText, entries.value, s) ?: return say(s.noMatchingEntry, asked)
        val summary = entryShortSummary(match, s)
        val prompt = s.deleteMatchAsk(summary)
        if (!voice || !voiceAvailable()) {
            return say(prompt, asked)
        }
        capture.value = Capture.Message(prompt, asked)
        app.speaker.speakAndWait(prompt, lang)
        if (!kotlinx.coroutines.currentCoroutineContext().isActive || capture.value !is Capture.Message) return
        val heard = listenOnce() ?: return
        if (com.acxelinlabs.hisaabsaathi.core.Confirm.parse(heard) == true) {
            delete(match.id)
            say(s.undoneLast(s.typeName(match.type), s.rupees(match.amountPaise)), asked)
        } else {
            say(s.okay)
        }
    }

    /**
     * Goes where the worker asked, and says so. "Add hisaab" and "add income" listen straight
     * away; "today's summary" also says today's totals.
     */
    private suspend fun go(to: Nav, voice: Boolean, asked: String = "") {
        val s = strings
        when (to) {
            Nav.TODAY -> { markVoiceNav(); navigation.value = to; say(s.going(to) + " " + s.summary(QueryPeriod.DAY, totals(QueryPeriod.DAY))) }
            Nav.ADD_ENTRY, Nav.ADD_INCOME -> {
                markVoiceNav()
                navigation.value = Nav.HOME
                expectIncome = to == Nav.ADD_INCOME
                if (!voice || !voiceAvailable()) return say(s.going(to))
                capture.value = Capture.Message(s.going(to))
                app.speaker.speakAndWait(s.going(to), lang)
                if (!kotlinx.coroutines.currentCoroutineContext().isActive || capture.value !is Capture.Message) return
                val text = listenOnce() ?: return
                understand(text, "voice")
            }
            Nav.LEDGER -> { ledgerFilter.value = null; markVoiceNav(); navigation.value = to; say(s.going(to)) }
            Nav.SWITCH_PERSON -> { say(s.going(to)); whoIsIt.value = true }
            Nav.ADD_PERSON -> { say(s.going(to)); startAddPerson(silence = false) }
            Nav.UNDO -> {
                val prevDeleted = lastDeleted.value
                if (prevDeleted != null) {
                    undoDelete()
                    say(s.restoredLast(s.typeName(prevDeleted.type), s.rupees(prevDeleted.amountPaise)))
                } else {
                    val latest = entries.value.firstOrNull()
                    if (latest != null) {
                        delete(latest.id)
                        say(s.undoneLast(s.typeName(latest.type), s.rupees(latest.amountPaise)))
                    } else {
                        say(s.nothingToUndo)
                    }
                }
            }
            Nav.CHECK_UPDATE -> {
                capture.value = Capture.Thinking
                app.speaker.speak(s.going(Nav.CHECK_UPDATE), lang)
                val checked = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { app.appUpdater.run() }.getOrDefault(false)
                }
                val rel = app.appUpdateStore.available.value
                when {
                    rel != null -> {
                        val prompt = s.updateFoundAsk(rel.versionName)
                        if (!voice || !voiceAvailable()) {
                            say(prompt, asked.ifBlank { null })
                        } else {
                            capture.value = Capture.Message(prompt, asked.ifBlank { null })
                            app.speaker.speakAndWait(prompt, lang)
                            if (!kotlinx.coroutines.currentCoroutineContext().isActive || capture.value !is Capture.Message) return
                            val heard = listenOnce()
                            if (heard != null && com.acxelinlabs.hisaabsaathi.core.Confirm.parse(heard) == true) {
                                say(s.downloadingUpdate)
                                suppressRelockOnce()
                                runCatching {
                                    app.startActivity(
                                        android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(rel.url))
                                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            } else {
                                say(s.okay)
                            }
                        }
                    }
                    checked -> say(s.alreadyUpToDate, asked.ifBlank { null })
                    else -> say(s.downloadFailed, asked.ifBlank { null })
                }
            }
            Nav.UPDATE_APP -> {
                capture.value = Capture.Thinking
                app.speaker.speak(s.going(Nav.UPDATE_APP), lang)
                val checked = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { app.appUpdater.run() }.getOrDefault(false)
                }
                val rel = app.appUpdateStore.available.value
                when {
                    rel != null -> {
                        say(s.downloadingUpdate)
                        suppressRelockOnce()
                        runCatching {
                            app.startActivity(
                                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(rel.url))
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                    checked -> say(s.alreadyUpToDate)
                    else -> say(s.downloadFailed)
                }
            }
            Nav.DARK_MODE_ON -> { setDarkMode(true); say(s.going(to), asked.ifBlank { null }) }
            Nav.DARK_MODE_OFF -> { setDarkMode(false); say(s.going(to), asked.ifBlank { null }) }
            Nav.REMINDERS_ON -> { setReminders(true); say(s.going(to), asked.ifBlank { null }) }
            Nav.REMINDERS_OFF -> { setReminders(false); say(s.going(to), asked.ifBlank { null }) }
            Nav.MUTE -> {
                stopPrompt(); app.speaker.stop()
                muted.value = true
                capture.value = Capture.Message(s.going(to), asked.ifBlank { null })
            }
            Nav.UNMUTE -> {
                muted.value = false
                say(s.going(to), asked.ifBlank { null })
            }
            Nav.FACE_ENROLL -> {
                markVoiceNav()
                autoFaceEnroll.value = true
                navigation.value = Nav.PROFILE
                say(s.going(to), asked.ifBlank { null })
            }
            Nav.FACE_FORGET -> {
                forgetFace()
                capture.value = Capture.Message(s.faceForgotten, asked.ifBlank { null })
            }
            Nav.SHARE_ON -> { setShare(true, silence = false); say(s.going(to), asked.ifBlank { null }) }
            Nav.SHARE_OFF -> { setShare(false, silence = false); say(s.going(to), asked.ifBlank { null }) }
            Nav.READ_RECENT -> {
                val recent = entries.value.take(3)
                if (recent.isEmpty()) {
                    say(s.noEntriesYet, asked.ifBlank { null })
                } else {
                    val lines = recent.joinToString(". ") { entryShortSummary(it, s) }
                    say("${s.recentEntriesHeader} $lines.", asked.ifBlank { null })
                }
            }
            Nav.READ_PROFILE -> {
                val p = app.profile.flow.value
                val name = p.name.ifBlank { s.notGiven }
                val state = p.state.takeIf { it.isNotBlank() }?.let { com.acxelinlabs.hisaabsaathi.core.PlaceNames.display(it, lang) } ?: s.notGiven
                say(s.profileSummary(name, state, entries.value.size), asked.ifBlank { null })
            }
            Nav.APP_VERSION -> {
                say(s.appVersionSpoken(BuildConfig.VERSION_NAME), asked.ifBlank { null })
            }
            Nav.ERASE_ALL_ASK -> {
                val prompt = s.going(to)
                if (!voice || !voiceAvailable()) {
                    say(prompt, asked.ifBlank { null })
                } else {
                    capture.value = Capture.Message(prompt, asked.ifBlank { null })
                    app.speaker.speakAndWait(prompt, lang)
                    if (!kotlinx.coroutines.currentCoroutineContext().isActive || capture.value !is Capture.Message) return
                    val heard = listenOnce() ?: return
                    if (com.acxelinlabs.hisaabsaathi.core.Confirm.parse(heard) == true) {
                        eraseAll()
                        say(s.erasedAllDone, asked.ifBlank { null })
                    } else {
                        say(s.okay)
                    }
                }
            }
            Nav.SHARE_PDF -> {
                val period = com.acxelinlabs.hisaabsaathi.core.RuleBasedExtractor.periodIn(asked) ?: QueryPeriod.WEEK
                say(s.going(to), asked.ifBlank { null })
                exportPdf(period, silence = false)
            }
            Nav.SHARE_SLIP -> {
                val period = com.acxelinlabs.hisaabsaathi.core.RuleBasedExtractor.periodIn(asked) ?: QueryPeriod.WEEK
                markVoiceNav()
                navigation.value = Nav.SUMMARY
                say(s.going(to), asked.ifBlank { null })
                shareSlipImage(period)
            }
            Nav.BACKUP -> {
                say(s.going(to), asked.ifBlank { null })
                saveBackup(silence = false)
            }
            Nav.SEND_NOW -> {
                say(s.going(to), asked.ifBlank { null })
                sendNow(silence = false)
            }
            else -> { markVoiceNav(); navigation.value = to; say(s.going(to)) }
        }
    }

    /** "How do I…": how it is done, then "shall I open it?" (yes opens it). */
    private suspend fun explain(f: Feature, asked: String, voice: Boolean) {
        val s = strings
        val target = f.go
        if (target == null || !voice || !voiceAvailable()) return say(s.explain(f), asked)
        capture.value = Capture.Message(s.explain(f) + " " + s.shallIOpen, asked)
        app.speaker.speakAndWait(s.explain(f) + " " + s.shallIOpen, lang)
        if (!kotlinx.coroutines.currentCoroutineContext().isActive || capture.value !is Capture.Message) return
        val heard = listenOnce() ?: return
        when (com.acxelinlabs.hisaabsaathi.core.Confirm.parse(heard)) {
            true -> go(target, voice = true)
            false -> say(s.okay)
            null -> Navigate.choice(heard)?.let { go(it, voice = true) } ?: say(s.okay)
        }
    }

    /**
     * Something the app cannot do, or did not understand: said politely, then "would you like
     * to add hisaab, add income, see your ledger, or hear today's summary?" and one answer is heard.
     */
    private suspend fun offerFour(first: String, asked: String, voice: Boolean) {
        val s = strings
        val text = first + " " + s.offerFour
        if (!voice || !voiceAvailable()) return say(text, asked)
        capture.value = Capture.Message(text, asked)
        app.speaker.speakAndWait(text, lang)
        if (!kotlinx.coroutines.currentCoroutineContext().isActive || capture.value !is Capture.Message) return
        val heard = listenOnce() ?: return
        when {
            Navigate.choice(heard) != null -> go(Navigate.choice(heard)!!, voice = true, asked = heard)
            com.acxelinlabs.hisaabsaathi.core.Confirm.parse(heard) == false -> say(s.okay)
            else -> {
                val retry = Assistant.of(heard)
                if (retry !is Reply.NotUnderstood && retry !is Reply.NotAvailable) {
                    understand(heard, "voice")
                } else {
                    say(s.sayCommand)
                }
            }
        }
    }

    /** The small mic on the ledger, summary, settings and profile screens: "where to go". */
    fun commandMic() {
        if (capture.value == Capture.Listening) { app.stt.stop(); app.systemStt.stop(); return }
        if (capture.value is Capture.Message) dismiss()
        else if (isBusy) {
            busy?.cancel(); busy = null
            app.stt.stop(); app.systemStt.stop()
            answering.value = false; confirmListening.value = false; level.value = 0f
        }
        busy = viewModelScope.launch(guard) {
            val text = listenOnce() ?: return@launch
            understand(text, "voice")
        }
    }

    // ---- several people on one phone, and who is using it now

    /** Everyone using the app on this phone (person 0 is whoever set it up first). */
    val people: StateFlow<People> get() = app.people.flow

    /** The app asks "who is it?" (at open when more than one person uses it, or on "change person"). */
    val whoIsIt = MutableStateFlow(false)

    /** Heard by name or seen by face but not certain: "Is it you, Sita?" waits for yes or no. */
    val candidate = MutableStateFlow<Person?>(null)

    init {
        viewModelScope.launch(guard) {
            val p = app.ensurePeople()
            val st = settings.filterNotNull().first()
            if (!st.needsSetup) {
                // Lock on launch whenever ANY person enrolled their face (including single-user phones!),
                // or on a shared multi-person phone (unless opened from a reminder without face lock).
                if (p.persons.any { it.face } || (p.shared && !listenRequested.value)) {
                    whoIsIt.value = true
                }
            }
        }
    }

    /** Called when a user taps a person's card on WhoIsItScreen: face-locked accounts CANNOT be opened by tap. */
    fun selectPersonFromList(id: Int) {
        val person = app.people.flow.value.person(id) ?: return
        if (person.face) {
            stopSpeaking()
            candidate.value = null
            val hint = strings.faceLockedTapHint(person.name.ifBlank { strings.appName })
            faceUnlockMessage.value = hint
            startFaceLogin(speakPrompt = false)
            app.speaker.speak(hint, lang)
        } else {
            choosePerson(id)
        }
    }

    /** Called ONLY after Android's KeyguardManager confirms the phone's real PIN, pattern, or fingerprint. */
    fun unlockWithDeviceCredential(targetId: Int? = null) {
        val id = targetId ?: app.people.flow.value.current
        faceUnlockMessage.value = null
        choosePerson(id)
    }

    /** It is [id]: their ledger, details and language from now on. */
    fun choosePerson(id: Int) = viewModelScope.launch(guard) {
        stopSpeaking()
        stopFace()
        faceUnlockMessage.value = null
        capture.value = Capture.Idle
        lastDeleted.value = null
        typedText = ""
        app.usePerson(id)
        candidate.value = null; whoIsIt.value = false
        val person = app.people.flow.value.person(id)
        val name = person?.name.orEmpty()
        val targetLang = person?.lang?.let(Lang::fromCode) ?: lang
        app.speaker.speak(Strings(targetLang).welcomePerson(name), targetLang)
    }

    /** Removes the currently active person (when more than one exists) and switches to the remaining person. */
    fun removeCurrentPerson() = viewModelScope.launch(guard) {
        val id = app.person.value
        val before = app.ensurePeople()
        if (before.persons.size <= 1) return@launch
        stopSpeaking()
        stopFace()
        capture.value = Capture.Idle
        lastDeleted.value = null
        typedText = ""
        val after = app.removePerson(id)
        app.usePerson(after.current)
        candidate.value = null
        whoIsIt.value = false
        val next = app.people.flow.value.person(after.current)
        val targetLang = next?.lang?.let(Lang::fromCode) ?: lang
        app.speaker.speak(Strings(targetLang).welcomePerson(next?.name.orEmpty()), targetLang)
    }

    /** Total MB of optional Wi-Fi-only packs (reply voice + smart model) currently waiting for Wi-Fi while on mobile data. */
    fun waitingWifiPacksMb(): Long {
        if (!app.autoDownloadVoice) return 0L
        if (settings.value?.wifiPromptSeen == true) return 0L
        if (!app.packs.isOnline(unmeteredOnly = false) || app.packs.isOnline(unmeteredOnly = true)) return 0L
        val states = app.packs.states.value
        val waiting = buildList {
            Catalog.voice(lang)?.takeIf { Catalog.voiceDownloadsByItself(lang) }?.let(::add)
            if (Catalog.slmSupported && Catalog.canDownloadSlm) add(Catalog.slmHisaab)
        }.filter { p ->
            val st = states[p.id]
            st is PackState.Downloading && st.waiting && st.wifiOnly
        }
        return waiting.sumOf { it.bytes } / 1_000_000L
    }

    /** Starts all waiting Wi-Fi-only packs right now on mobile data and dismisses the one-time prompt. */
    fun downloadWifiPacksNow() = viewModelScope.launch(guard) {
        stopSpeaking()
        app.settings.setWifiPromptSeen()
        Catalog.voice(lang)?.takeIf { Catalog.voiceDownloadsByItself(lang) }?.let { app.packs.download(it, wifiOnly = false) }
        if (Catalog.slmSupported && Catalog.canDownloadSlm) app.packs.download(Catalog.slmHisaab, wifiOnly = false)
    }

    /** Keeps waiting for Wi-Fi for the extra voice and smart model and dismisses the one-time prompt. */
    fun keepWaitingForWifi() = viewModelScope.launch(guard) {
        stopSpeaking()
        app.settings.setWifiPromptSeen()
    }

    /** A person's picture, for "tap your picture". */
    fun photoOf(id: Int): StateFlow<ByteArray?> = app.profileOf(id).photo

    /** Whether the person using the app now kept their face. */
    val hasFace: StateFlow<Boolean> = app.people.flow.map { it.now?.face == true }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private fun canAutoListen(): Boolean =
        canHearSetupAnswer() && (
            app.testListener != null ||
                androidx.core.content.ContextCompat.checkSelfPermission(app, android.Manifest.permission.RECORD_AUDIO) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            )

    private fun askCandidateConfirm(p: Person) {
        val question = strings.isItYou(p.name)
        if (!canAutoListen()) { app.speaker.speak(question, lang); return }
        askAndListen("", question, { text ->
            val ans = Confirm.parse(text) ?: return@askAndListen null
            answerCandidate(ans)
            ""
        })
    }

    /** "Is it you, …?": yes switches to them, no asks for the name again (and listens if mic is ready). */
    fun answerCandidate(yes: Boolean) {
        val c = candidate.value ?: return
        val caller = busy
        stopSpeaking()
        if (yes) choosePerson(c.id)
        else {
            candidate.value = null
            if (canAutoListen()) {
                askJob = viewModelScope.launch(guard) {
                    caller?.takeIf { it != coroutineContext[kotlinx.coroutines.Job] }?.join()
                    app.speaker.speakAndWait(strings.whoSayName, lang)
                    sayWhoByName()
                }
            } else {
                app.speaker.speak(strings.whoSayName, lang)
            }
        }
    }

    /** The worker says their name at "who is it?" (heard on the phone only, never online). Face-locked accounts still require face verification. */
    fun sayWhoByName() {
        stopFace()
        candidate.value = null
        listenForAnswer(
            onText = { text ->
                val match = app.people.flow.value.byName(text)
                when {
                    match == null -> {
                        candidate.value = null
                        strings.nameNotFound
                    }
                    match.face -> {
                        candidate.value = null
                        val hint = strings.faceLockedTapHint(match.name.ifBlank { strings.appName })
                        faceUnlockMessage.value = hint
                        startFaceLogin(speakPrompt = false)
                        hint
                    }
                    else -> {
                        candidate.value = match
                        strings.isItYou(match.name)
                    }
                }
            },
            then = {
                if (candidate.value != null) {
                    listenForAnswer({ t -> Confirm.parse(t)?.let { answerCandidate(it); "" } })
                }
            },
        )
    }

    /**
     * Adds a person: an empty profile and ledger of their own, then setup (language, name, and
     * whether to remember their face). The first person's ledger is not touched.
     */
    fun startAddPerson(silence: Boolean = true) = viewModelScope.launch(guard) {
        if (silence) stopSpeaking()
        stopFace()
        addingFrom = app.person.value
        app.settings.setAddingFrom(addingFrom)
        val p = app.ensurePeople().add("", lang)
        app.people.save(p)
        app.person.value = p.current
        whoIsIt.value = false
        candidate.value = null
        draft.value = com.acxelinlabs.hisaabsaathi.core.Profile(); draftPhoto.value = null
        app.settings.setSetupStep("") // the new person's setup starts at the language
        app.settings.setSetupDone(0)
        // "Help improve" is one choice for the phone: the new person is told on their first Home, like the first was.
        app.settings.resetShareNotice()
    }

    /** Who was using the app before "add a person" (back on the first setup screen goes back to them). */
    val addingFromFlow = MutableStateFlow<Int?>(null)
    var addingFrom: Int?
        get() = addingFromFlow.value
        private set(v) { addingFromFlow.value = v }

    init {
        // Kept on the phone, so "back" still returns to the person before even if the app was closed while adding.
        viewModelScope.launch(guard) {
            val from = app.settings.addingFrom() ?: return@launch
            if (addingFrom == null && from != app.person.value && app.ensurePeople().person(from) != null) addingFrom = from
            else if (app.ensurePeople().person(from) == null) app.settings.setAddingFrom(null)
        }
    }

    /** Back out of adding a person: the new person and any partial data go, and the one before is back. */
    fun cancelAddPerson() = viewModelScope.launch(guard) {
        val back = addingFrom ?: return@launch
        addingFrom = null
        app.settings.setAddingFrom(null)
        stopSpeaking()
        stopFace()
        val added = app.person.value
        app.removePerson(added)
        app.usePerson(back)
        app.settings.setSetupDone(com.acxelinlabs.hisaabsaathi.data.Settings.SETUP_VERSION)
        app.settings.setShareNoticed() // the person before had already been told
    }

    // ---- remembering a face (asked once at setup, only with a clear yes; kept on the phone only)

    enum class FaceMode { ENROLL, LOGIN }

    /** The camera is looking for a face: to remember it, or to see who it is. */
    val faceMode = MutableStateFlow<FaceMode?>(null)
    /** Clear lock-screen status / mismatch message shown to the user. */
    val faceUnlockMessage = MutableStateFlow<String?>(null)
    /** Number of consistent face samples captured so far during enrollment (0..3). */
    val faceEnrollProgress = MutableStateFlow(0)
    /** 3, 2, 1, 0 before the picture is taken (null: not counting). */
    val faceCountdown = MutableStateFlow<Int?>(null)
    /** The picture just taken, shown for the worker to confirm (null: none). */
    val facePreview = MutableStateFlow<ByteArray?>(null)
    @Volatile private var faceCapturing = false
    private var faceJob: kotlinx.coroutines.Job? = null
    /** Set while a frame is being worked out (frames meanwhile are skipped). */
    private val faceBusy = java.util.concurrent.atomic.AtomicBoolean(false)
    private val faceLooks = mutableListOf<FloatArray>()
    @Volatile private var faceTries = 0
    @Volatile private var lastMatchedFaceId: Int? = null
    @Volatile private var consecutiveFaceMatches = 0
    @Volatile private var enrollingFromConsent = false

    /** The last good frame while a face is being remembered: becomes the profile picture if there is none. */
    private class FaceShot(val argb: IntArray, val w: Int, val h: Int, val points: FloatArray)
    @Volatile private var lastEnrollShot: FaceShot? = null

    /**
     * The face being remembered is already another person's on this phone. Two people with one
     * face made the face login open the wrong khata, so the app asks "are you X?" instead of saving.
     */
    val faceDuplicateOf = MutableStateFlow<com.acxelinlabs.hisaabsaathi.core.Person?>(null)

    val facePack: Pack get() = Catalog.faceModel
    private fun faceModelFile(): java.io.File? = Catalog.faceModel.takeIf { app.packs.isReady(it) }?.let { app.packs.file(it.files.single()) }

    /** Whether this person was already asked about their face (asked once, never again). */
    fun faceAsked(): Boolean = app.people.flow.value.now?.faceAsked == true

    /** True when the camera should spend CPU reading the next frame. */
    fun wantsFaceFrame(): Boolean = faceMode.value != null && faceModelFile() != null && !faceBusy.get()

    private fun markFaceAsked() {
        val id = app.person.value
        viewModelScope.launch(guard) {
            app.people.save(app.ensurePeople().update(id) { it.copy(faceAsked = true) })
        }
    }

    /**
     * The worker's answer to "shall I remember your face?". Nothing is preselected; no keeps
     * nothing. Yes downloads the face model (about 10 MB) if needed, then the camera looks.
     * On yes, [faceAsked] is saved once enrolment finishes, fails or is cancelled — so an app
     * killed partway through still lets the worker finish on relaunch.
     */
    fun faceConsent(yes: Boolean): kotlinx.coroutines.Job {
        val epoch = screenEpoch
        return viewModelScope.launch(guard) {
            if (!yes) {
                val id = app.person.value
                app.people.save(app.ensurePeople().update(id) { it.copy(faceAsked = true) })
                // "Okay" belongs to the face page: setup has usually moved on to the next question by now.
                if (epoch == screenEpoch) app.speaker.speak(strings.okay, lang)
                return@launch
            }
            enrollingFromConsent = true
            startFaceEnroll()
        }
    }

    /** Worker tapped Cancel during consent enrolment: remember they were asked and move on. */
    fun cancelFaceEnroll() {
        if (enrollingFromConsent) markFaceAsked()
        stopFace()
    }

    /** Profile → Remember my face (again): asks no question, the button is the yes. */
    fun startFaceEnroll() {
        faceLooks.clear(); faceTries = 0; faceEnrollProgress.value = 0
        // The camera opens now; frames are skipped until the face model is on the phone.
        faceMode.value = FaceMode.ENROLL
        if (faceModelFile() == null) {
            app.packs.download(Catalog.faceModel)
            app.speaker.speak(strings.faceGettingReady, lang)
            val epoch = screenEpoch
            viewModelScope.launch(guard) {
                packStates.first { it[Catalog.faceModel.id] is PackState.Ready || it[Catalog.faceModel.id] is PackState.Failed }
                if (faceMode.value != FaceMode.ENROLL) return@launch
                // The download can finish long after the worker left the page: then it says nothing.
                val sameScreen = epoch == screenEpoch
                if (faceModelFile() != null) { if (sameScreen) app.speaker.speak(strings.faceLook, lang) }
                else {
                    if (enrollingFromConsent) markFaceAsked()
                    stopFace()
                    if (sameScreen) app.speaker.speak(strings.faceFailed, lang)
                }
            }
            return
        }
        app.speaker.speak(strings.faceLook, lang)
    }

    /** At "who is it?" / Face Lock: the front camera looks for an enrolled face. */
    fun startFaceLogin(speakPrompt: Boolean = true) {
        if (app.people.flow.value.persons.none { it.face }) {
            if (speakPrompt) app.speaker.speak(strings.whoSayName, lang)
            return
        }
        faceLooks.clear(); faceTries = 0; lastMatchedFaceId = null; consecutiveFaceMatches = 0
        faceMode.value = FaceMode.LOGIN
        if (faceModelFile() == null) {
            app.packs.download(Catalog.faceModel)
            if (speakPrompt) app.speaker.speak(strings.faceGettingReady, lang)
            val epoch = screenEpoch
            viewModelScope.launch(guard) {
                packStates.first { it[Catalog.faceModel.id] is PackState.Ready || it[Catalog.faceModel.id] is PackState.Failed }
                if (faceMode.value != FaceMode.LOGIN) return@launch
                val sameScreen = epoch == screenEpoch
                if (faceModelFile() != null) {
                    if (speakPrompt && sameScreen) app.speaker.speak(strings.whoLook, lang)
                } else {
                    stopFace()
                    faceUnlockMessage.value = strings.faceNotMatched
                    if (sameScreen) app.speaker.speak(strings.faceNotMatched, lang)
                }
            }
            return
        }
        if (speakPrompt) {
            faceUnlockMessage.value = null
            app.speaker.speak(strings.whoLook, lang)
        }
    }

    /** Front camera missing, busy or failed to open: stop waiting and fall back cleanly. */
    fun faceCameraFailed() {
        val was = faceMode.value ?: return
        note("face camera unavailable")
        if (was == FaceMode.ENROLL && enrollingFromConsent) markFaceAsked()
        stopFace()
        if (was == FaceMode.LOGIN && app.people.flow.value.persons.any { it.face }) {
            faceUnlockMessage.value = strings.faceNotMatched
            app.speaker.speak(strings.faceNotMatched, lang)
        } else {
            app.speaker.speak(if (was == FaceMode.ENROLL) strings.faceFailed else strings.whoSayName, lang)
        }
    }

    fun stopFace() {
        faceJob?.cancel(); faceJob = null
        faceMode.value = null
        faceLooks.clear()
        faceTries = 0
        faceEnrollProgress.value = 0
        lastMatchedFaceId = null
        consecutiveFaceMatches = 0
        enrollingFromConsent = false
        lastEnrollShot = null
        app.speaker.releaseFace()
    }

    /**
     * One camera frame with one face whose eyes, nose and mouth were found ([points], see
     * [Faces.points]). The frame is used here and then dropped: no photo is ever kept or sent.
     */
    fun faceFrame(argb: IntArray, w: Int, h: Int, points: FloatArray) {
        val mode = faceMode.value ?: return
        // Counting down or confirming the picture: frames only keep the newest shot to take the picture from.
        if (faceCapturing) { if (mode == FaceMode.ENROLL) lastEnrollShot = FaceShot(argb, w, h, points); return }
        val model = faceModelFile() ?: return
        if (!faceBusy.compareAndSet(false, true)) return
        viewModelScope.launch(guard) {
            try {
                val v = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    val align = Faces.alignment(points)
                    Faces.cropBytes(Faces.crop(argb, w, h, align)) to Faces.cropBytes(Faces.crop(argb, w, h, align, mirror = true))
                }.let { (a, b) -> app.speaker.embedFace(model, a, b) } ?: run {
                    app.speaker.lastFaceError.takeIf { it.isNotBlank() }?.let { note("face: $it") }
                    return@launch faceFailedOnce()
                }
                if (faceMode.value != mode) return@launch
                if (mode == FaceMode.ENROLL) lastEnrollShot = FaceShot(argb, w, h, points)
                when (mode) {
                    FaceMode.ENROLL -> enrollWith(v)
                    FaceMode.LOGIN -> identifyWith(v)
                }
            } finally { faceBusy.set(false) }
        }
    }

    private fun faceFailedOnce() {
        if (++faceTries < 5) return
        val was = faceMode.value
        if (was == FaceMode.ENROLL && enrollingFromConsent) markFaceAsked()
        stopFace()
        app.speaker.speak(if (was == FaceMode.LOGIN) strings.whoSayName else strings.faceFailed, lang)
    }

    private suspend fun enrollWith(v: FloatArray) {
        if (faceCapturing) return // the picture is already being taken: a frame still in flight must not start a second one
        faceLooks += v
        faceEnrollProgress.value = faceLooks.size.coerceAtMost(3)
        if (faceLooks.size < 3) return
        // Three looks that agree (a blur or someone else stepping in is dropped, and the camera keeps looking).
        val good = Faces.consistent(faceLooks)
        if (good.size < 3) {
            faceLooks.clear(); faceLooks.addAll(good)
            faceEnrollProgress.value = good.size
            return faceFailedOnce()
        }
        val template = Faces.enroll(good) ?: return faceFailedOnce()
        val id = app.person.value
        // One face, one person: if this face is already someone else's here, ask instead of saving a second copy.
        val others = app.people.flow.value.persons.filter { it.face && it.id != id }
            .mapNotNull { p -> app.profileOf(p.id).face()?.let { p.id to it } }.toMap()
        val twin = when (val m = Faces.identify(template, others)) {
            is Faces.Match.Person -> m.id
            is Faces.Match.Unsure -> m.bestId
            else -> null
        }?.let { app.people.flow.value.person(it) }
        if (twin != null) {
            val fromConsent = enrollingFromConsent
            stopFace()
            if (fromConsent) enrollingFromConsent = false
            faceDuplicateOf.value = twin
            app.speaker.speak(strings.faceAlreadyKnown(twin.name.ifBlank { strings.notGiven }), lang)
            return
        }
        capturePicture(template, id)
    }

    /**
     * The face is recognised; now the picture: 3, 2, 1, 0 and a click, then the picture is shown and the app asks
     * "Is this picture okay?". Yes (or silence) keeps it as the person's profile picture; no takes it again (three tries).
     */
    private fun capturePicture(template: FloatArray, id: Int) {
        faceCapturing = true
        val epoch = screenEpoch
        faceJob = viewModelScope.launch(guard) {
            var jpeg: ByteArray? = null
            try {
                var tries = 0
                while (true) {
                    if (faceMode.value != FaceMode.ENROLL || epoch != screenEpoch) return@launch
                    app.speaker.speak(strings.faceLook, lang)
                    kotlinx.coroutines.delay(1_200)
                    for (n in 3 downTo 1) {
                        faceCountdown.value = n
                        app.speaker.speak(n.toString(), lang)
                        kotlinx.coroutines.delay(1_000)
                    }
                    faceCountdown.value = 0
                    runCatching { android.media.MediaActionSound().play(android.media.MediaActionSound.SHUTTER_CLICK) }
                    kotlinx.coroutines.delay(400)
                    val shot = lastEnrollShot
                    faceCountdown.value = null
                    val taken = shot?.let { faceSnapshot(it) }
                    if (taken == null) { if (++tries >= 3) break else continue }
                    facePreview.value = taken
                    app.speaker.speakAndWait(strings.facePictureOk, lang)
                    val answer = listenOnce(onScreen = true)?.let { Confirm.parse(it) }
                    if (answer == false) {
                        facePreview.value = null
                        if (++tries >= 3) { if (enrollingFromConsent) markFaceAsked(); if (epoch == screenEpoch) app.speaker.speakAndWait(strings.faceFailed, lang); faceJob = null; stopFace(); return@launch }
                        app.speaker.speakAndWait(strings.faceAgain, lang)
                        continue
                    }
                    jpeg = taken // yes, or no answer heard: kept
                    break
                }
                if (!app.profileOf(id).saveFace(template)) {
                    if (enrollingFromConsent) markFaceAsked()
                    if (epoch == screenEpoch) app.speaker.speakAndWait(strings.faceFailed, lang)
                    faceJob = null; stopFace()
                    return@launch
                }
                app.people.save(app.ensurePeople().update(id) { it.copy(face = true, faceAsked = true) })
                // The confirmed picture is this person's profile picture (it replaces an older one), also in the setup draft
                // so finishing setup does not save "no photo" over it.
                if (jpeg != null) {
                    app.profileOf(id).savePhoto(jpeg)
                    if (id == app.person.value) draftPhoto.value = jpeg
                }
                // "Done" is said first; only then setup moves on, so the next question is never spoken over it.
                if (epoch == screenEpoch) app.speaker.speakAndWait(strings.faceSaved, lang)
                faceJob = null; stopFace()
            } finally {
                faceCapturing = false
                faceCountdown.value = null
                facePreview.value = null
            }
        }
    }

    /** A square picture around the face, at most 480 px, for the profile page (kept encrypted on the phone, like a selfie). */
    private suspend fun faceSnapshot(shot: FaceShot): ByteArray? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        runCatching {
            val xs = shot.points.filterIndexed { i, _ -> i % 2 == 0 }
            val ys = shot.points.filterIndexed { i, _ -> i % 2 == 1 }
            val spread = maxOf(xs.max() - xs.min(), ys.max() - ys.min())
            val side = (spread * 2.8f).toInt().coerceIn(64, minOf(shot.w, shot.h))
            val left = (xs.average().toFloat() - side / 2f).toInt().coerceIn(0, shot.w - side)
            val top = (ys.average().toFloat() - side / 2f - spread * 0.2f).toInt().coerceIn(0, shot.h - side)
            val full = android.graphics.Bitmap.createBitmap(shot.argb, shot.w, shot.h, android.graphics.Bitmap.Config.ARGB_8888)
            val square = android.graphics.Bitmap.createBitmap(full, left, top, side, side)
            val out = if (side > 480) android.graphics.Bitmap.createScaledBitmap(square, 480, 480, true) else square
            java.io.ByteArrayOutputStream().use { bos ->
                out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, bos)
                bos.toByteArray()
            }
        }.getOrNull()
    }

    /**
     * The answer to "this face is already saved as X. Are you X?". Yes: it is X, so X's khata opens
     * (a person being added is dropped: they already exist). No: someone who looks very like X;
     * the face is not kept, so it can never open X's khata, and their name opens theirs.
     */
    fun answerFaceDuplicate(itIsThem: Boolean) = viewModelScope.launch(guard) {
        val twin = faceDuplicateOf.value ?: return@launch
        faceDuplicateOf.value = null
        val id = app.person.value
        if (itIsThem) {
            val from = addingFrom
            if (from != null) {
                addingFrom = null
                app.settings.setAddingFrom(null)
                app.removePerson(id)
                app.settings.setSetupDone(com.acxelinlabs.hisaabsaathi.data.Settings.SETUP_VERSION)
                app.settings.setShareNoticed()
            }
            choosePerson(twin.id)
        } else {
            app.people.save(app.ensurePeople().update(id) { it.copy(faceAsked = true) })
            app.speaker.speak(strings.faceDupNotSaved, lang)
        }
    }

    /**
     * Verifies a live face embedding against enrolled templates. Requires TWO consecutive frames
     * matching the exact same enrolled person (cosine >= Faces.SAME and margin >= Faces.MARGIN).
     * Never falls back to "Are you X? Yes/No" so a stranger cannot unlock a face-protected account.
     */
    internal suspend fun identifyWith(v: FloatArray, templatesOverride: Map<Int, FloatArray>? = null) {
        val templates = templatesOverride ?: app.people.flow.value.persons.filter { it.face }.mapNotNull { p -> app.profileOf(p.id).face()?.let { p.id to it } }.toMap()
        if (templates.isEmpty()) {
            stopFace()
            faceUnlockMessage.value = strings.faceNotMatched
            app.speaker.speak(strings.faceNotMatched, lang)
            return
        }
        when (val m = Faces.identify(v, templates)) {
            is Faces.Match.Person -> {
                if (lastMatchedFaceId == m.id) {
                    consecutiveFaceMatches++
                } else {
                    lastMatchedFaceId = m.id
                    consecutiveFaceMatches = 1
                }
                if (consecutiveFaceMatches >= 2) {
                    choosePerson(m.id)
                }
            }
            is Faces.Match.Unsure, Faces.Match.Nobody -> {
                lastMatchedFaceId = null
                consecutiveFaceMatches = 0
                if (++faceTries >= 8) {
                    stopFace()
                    faceUnlockMessage.value = strings.faceNotMatched
                    app.speaker.speak(strings.faceNotMatched, lang)
                }
            }
        }
    }

    /** Profile → Delete my face: the template goes; the app asks "who is it?" by name instead. */
    fun forgetFace() = viewModelScope.launch(guard) {
        val id = app.person.value
        app.profileOf(id).saveFace(null)
        app.people.save(app.ensurePeople().update(id) { it.copy(face = false) })
        app.speaker.speak(strings.faceForgotten, lang)
    }

    /** A question or small talk was answered: keep it with what the app said (if the worker agreed to share). */
    private fun replied(said: Said, understood: String, outcome: String = Improve.Outcome.ANSWERED) =
        keep(said, understood, (capture.value as? Capture.Message)?.text.orEmpty(), outcome)

    /**
     * Keeps one exchange to send later, only while the worker's "share" choice is on. Never
     * slows or breaks the app: the clip is written in the background and errors are only noted.
     */
    private fun keep(said: Said?, understood: String, reply: String, outcome: String, kept: String? = null) {
        val s = settings.value ?: return
        if (said == null || s.share != true || !Improve.counts(said.source)) return
        // A phone, Aadhaar or bank number, a UPI id or email, or the worker's or contractor's name:
        // never kept, voice included. (Setup answers never come here.)
        // Everyone's name on this phone, not only the current person's.
        val privateNames = (listOf(app.profile.flow.value.name, com.acxelinlabs.hisaabsaathi.core.Contractors.extract(said.text)) +
            people.value.persons.map { it.name }).filter { it.isNotBlank() }.distinct()
        if (Improve.sensitive(said.text, privateNames)) return
        val l = lang
        app.scope.launch {
            runCatching {
                // The clip without its silences: nothing before or after the words, and long pauses cut short.
                val pcm = said.audio?.takeIf { it.isNotEmpty() }?.let(VoiceSamples::pcm16)?.let(VoiceSamples::trimSilence)?.takeIf { it.isNotEmpty() }
                val sample = Sample(
                    id = Improve.newId(), createdAtMs = said.atMs, lang = l.code, source = said.source, heard = said.text,
                    understood = understood, reply = reply, outcome = outcome, kept = kept, region = s.region,
                    appVersion = BuildConfig.VERSION_NAME, engine = said.engine,
                    audioSeconds = (pcm?.size ?: 0) / VoiceSamples.SAMPLE_RATE.toDouble(),
                    quality = pcm?.let { VoiceSamples.quality(it).name.lowercase() }.orEmpty(), hasAudio = pcm != null,
                    consent = Improve.CONSENT_VERSION,
                )
                app.samples.add(sample, pcm?.let { VoiceSamples.wav(it) })
            }.onFailure { note("improve: ${it.javaClass.simpleName}: ${it.message}") }
        }
    }

    /** Weekly counts, only for workers whose yes covers them (the store checks). Never fails the app. */
    private fun count(vararg events: String) {
        app.scope.launch { runCatching { app.settings.countUsage(LocalDate.now(), *events) } }
    }

    /** How a confirmation card ended. */
    private fun reviewed(r: Capture.Review, outcome: String) {
        val saved = outcome == Improve.Outcome.SAVED || outcome == Improve.Outcome.CORRECTED
        if (saved) {
            val how = when {
                r.source.startsWith("photo") || r.source == "scan" -> Usage.Event.FROM_PHOTO
                r.source == "voice" -> Usage.Event.BY_VOICE
                else -> Usage.Event.TYPED
            }
            val lines = r.drafts.count { it.amountPaise > 0 || it.hours != null || it.pieces != null }.coerceAtLeast(1)
            count(*(List(lines) { Usage.Event.SAVED } + List(lines) { how } +
                listOfNotNull(Usage.Event.FIXED.takeIf { outcome == Improve.Outcome.CORRECTED })).toTypedArray())
        } else if (outcome == Improve.Outcome.REJECTED) count(Usage.Event.SAID_WRONG)
        recordReview(r, outcome)
    }

    private fun recordReview(r: Capture.Review, outcome: String) =
        keep(r.said, "ENTRY " + Corrections.describe(r.understood), strings.readback(r.understood), outcome,
            kept = if (outcome == Improve.Outcome.SAVED || outcome == Improve.Outcome.CORRECTED) Corrections.describe(r.drafts) else null)

    private fun todayText(): String =
        LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", com.acxelinlabs.hisaabsaathi.speech.locale(lang)))

    /**
     * Shows what was understood and reads it back. For a spoken entry or a photo, the app then
     * asks "right? say yes or no" and listens, so the worker never has to touch the screen;
     * a typed entry is only read back (the worker is typing, perhaps where they cannot talk).
     */
    private fun review(r: Capture.Review) {
        capture.value = r
        val listen = r.source != "typed" && voiceAvailable()
        if (!listen) { app.speaker.speak(strings.readback(r.drafts), lang); return }
        val caller = busy
        viewModelScope.launch(guard) {
            caller?.takeIf { it != coroutineContext[kotlinx.coroutines.Job] }?.join()
            // First what is missing (a rate, an amount): asked by voice, one line at a time.
            val filled = askForMissing(r) ?: return@launch
            if (!filled.canSave) { app.speaker.speak(strings.amountStillMissing, lang); return@launch }
            app.speaker.speakAndWait(strings.readback(filled.drafts) + " " + strings.sayYesNoPrompt, lang)
            if (capture.value === filled && !isBusy) confirmByVoice()
        }
    }

    /** What a line still needs before it can be saved, as a spoken question (null: nothing). */
    private fun missingQuestion(d: DraftEntry): String? = when {
        d.amountPaise > 0 -> null
        d.type == EntryType.WORK && d.pieces != null && d.ratePaise == null -> strings.askRate
        else -> strings.askAmount(strings.typeName(d.type))
    }

    /**
     * Asks for each missing rate or amount and listens for the number. Returns the review as it
     * now stands, or null if the worker pressed something meanwhile (their tap wins).
     */
    private suspend fun askForMissing(start: Capture.Review): Capture.Review? {
        var r = start
        // "Sold wheat for 5000" is a sale of produce, not a day's wage (a spoken earning that names its source stays earnings).
        if (r.source == "voice") {
            val sold = r.drafts.map { com.acxelinlabs.hisaabsaathi.core.FollowUp.reclassifySale(it, r.transcript) }
            if (sold != r.drafts) { r = r.copy(drafts = sold, understood = sold); capture.value = r }
        }
        for (i in r.drafts.indices) {
            val d = r.drafts[i]
            val question = missingQuestion(d) ?: continue
            app.speaker.speakAndWait(question, lang)
            if (capture.value !== r) return null
            val heard = listenOnce(onScreen = true)
            if (capture.value !== r) return null
            val n = heard?.let { NumberWords.numbersIn(it).firstOrNull() }?.takeIf { it > 0 } ?: break
            val pieces = d.pieces
            val fixed = if (d.type == EntryType.WORK && pieces != null && d.ratePaise == null)
                d.copy(ratePaise = Money.rupeesToPaise(n), amountPaise = Money.rupeesToPaise(n * pieces))
            else d.copy(amountPaise = Money.rupeesToPaise(n))
            if (fixed.amountPaise !in 1..Money.MAX_PAISE) break
            // What the worker told the app is part of what it understood (not a correction).
            val drafts = r.drafts.toMutableList().also { it[i] = fixed }
            r = r.copy(drafts = drafts, understood = drafts)
            capture.value = r
        }
        // For a single spoken entry where the destination ("where did you spend ₹30?") or earning
        // source ("where did you earn ₹600 from?") wasn't mentioned, ask once by voice without
        // ever blocking if the worker stays silent or taps a button.
        if (r.source == "voice" && r.drafts.size == 1) {
            val d = r.drafts.single()
            val dec = com.acxelinlabs.hisaabsaathi.core.Detail.decode(d.detail)
            val needsExpenseWhere = d.type == EntryType.EXPENSE && d.amountPaise > 0 &&
                (d.category == null || d.category == ExpenseCategory.OTHER) &&
                dec.item.isBlank() && dec.foods.isEmpty() && dec.meal == null && !dec.loan
            val needsEarnFrom = d.type == EntryType.WORK && d.amountPaise > 0 &&
                d.pieces == null && d.hours == null &&
                dec.item.isBlank() && dec.contractor.isBlank()
            if (needsExpenseWhere) {
                app.speaker.speakAndWait(strings.askSpendWhere(d.amountPaise), lang)
                if (capture.value !== r) return null
                val heard = listenOnce(onScreen = true)?.trim()
                if (capture.value !== r) return null
                if (!heard.isNullOrBlank() && Confirm.parse(heard) == null) {
                    val cat = com.acxelinlabs.hisaabsaathi.core.RuleBasedExtractor.expenseCategoryIn(heard)
                    val toks = com.acxelinlabs.hisaabsaathi.core.Text.tokens(heard)
                    val foods = buildList {
                        var ti = 0
                        while (ti < toks.size) {
                            val pair = if (ti + 1 < toks.size) com.acxelinlabs.hisaabsaathi.core.Items.foodPair(toks[ti], toks[ti + 1]) else null
                            if (pair != null) { add(pair); ti += 2; continue }
                            com.acxelinlabs.hisaabsaathi.core.Items.food(toks[ti])?.let { add(it) }
                            ti++
                        }
                    }.distinct()
                    val meal = toks.firstNotNullOfOrNull { com.acxelinlabs.hisaabsaathi.core.Items.meal(it) }
                    val cleanedItem = if (foods.isNotEmpty() || meal != null) "" else {
                        com.acxelinlabs.hisaabsaathi.core.Detail.sanitizeItem(heard)
                    }
                    val nextDetail = dec.copy(
                        foods = foods,
                        meal = meal,
                        item = cleanedItem,
                    ).encode()
                    val fixed = d.copy(
                        category = cat ?: if (foods.isNotEmpty() || meal != null) ExpenseCategory.FOOD else d.category,
                        detail = nextDetail,
                    )
                    r = r.copy(drafts = listOf(fixed), understood = listOf(fixed))
                    capture.value = r
                }
            } else if (needsEarnFrom) {
                app.speaker.speakAndWait(strings.askEarnFrom(d.amountPaise), lang)
                if (capture.value !== r) return null
                val heard = listenOnce(onScreen = true)?.trim()
                if (capture.value !== r) return null
                if (!heard.isNullOrBlank() && Confirm.parse(heard) == null) {
                    val who = com.acxelinlabs.hisaabsaathi.core.Contractors.extract(heard)
                    val nextDetail = if (who.isNotBlank()) dec.copy(contractor = who).encode()
                    else dec.copy(item = com.acxelinlabs.hisaabsaathi.core.Detail.sanitizeItem(heard)).encode()
                    val fixed = d.copy(detail = nextDetail)
                    r = r.copy(drafts = listOf(fixed), understood = listOf(fixed))
                    capture.value = r
                }
            }
        }
        // Finance follow-ups, each asked once and never blocking: part of the day and times for work, which work a wage was
        // for, what and when for a sale, who gave an advance or a loan, and when and how a loan is paid back.
        if (r.source == "voice" && r.drafts.size == 1) {
            val asked = mutableSetOf<com.acxelinlabs.hisaabsaathi.core.Ask>()
            while (asked.size < com.acxelinlabs.hisaabsaathi.core.FollowUp.MAX_QUESTIONS) {
                val d = r.drafts.single()
                // Recomputed after every answer: "part" brings "how much?", "later" brings "who?" and "when?", "all of it" drops them.
                val ask = com.acxelinlabs.hisaabsaathi.core.FollowUp.pending(d).firstOrNull { it !in asked } ?: break
                asked += ask
                app.speaker.speakAndWait(strings.askFor(ask, d), lang)
                if (capture.value !== r) return null
                val heard = listenOnce(onScreen = true)?.trim()
                if (capture.value !== r) return null
                if (heard.isNullOrBlank()) break // silence: stop asking, the worker can still fix it on the card
                val fixed = com.acxelinlabs.hisaabsaathi.core.FollowUp.apply(d, ask, heard)
                if (fixed != d) {
                    r = r.copy(drafts = listOf(fixed), understood = listOf(fixed))
                    capture.value = r
                }
            }
            // Wage received now (all or part) is saved as the work plus the wage received against it; unpaid wages stay owed with a date.
            val expanded = com.acxelinlabs.hisaabsaathi.core.FollowUp.expand(r.drafts.single())
            if (expanded != r.drafts) {
                r = r.copy(drafts = expanded, understood = expanded)
                capture.value = r
            }
        }
        return r
    }

    /** Opened from the reminder: start listening as soon as Home is on screen (never blocked by who-is-it). */
    val listenRequested = MutableStateFlow(false)
    fun requestListen() {
        whoIsIt.value = false
        stopFace()
        listenRequested.value = true
    }
    fun listenFromReminder() {
        if (!listenRequested.value) return
        listenRequested.value = false
        if (capture.value == Capture.Idle && !isBusy) listenForEntry()
    }

    /** Some way to hear the worker right now: the app's speech pack, or the phone's recogniser. */
    private fun voiceAvailable() = app.testListener != null || app.stt.available(lang) || app.systemStt.available()

    /** True while the confirm screen is listening for "yes" or "no". */
    val confirmListening = MutableStateFlow(false)

    /** The worker pressed something on the confirm screen: stop listening for yes or no. */
    private fun stopConfirmListening() {
        if (!confirmListening.value) return
        app.stt.stop(); app.systemStt.stop()
    }

    fun replay() {
        if (isSpeakingNow()) { stopSpeaking(); return }
        (capture.value as? Capture.Review)?.let { app.speaker.speak(strings.readback(it.drafts), lang) }
    }

    private fun answer(q: Query, asked: String? = null) {
        if (q.topic == QueryTopic.MIN_WAGE) {
            val rate = Wages.floor(Wages.forRegion(wagePack, settings.value?.region.orEmpty()))
            return say(rate?.let { strings.minWageSpoken(it) + " " + strings.wageDataNote } ?: strings.notUnderstood, asked)
        }
        val known = entries.value.mapNotNull { com.acxelinlabs.hisaabsaathi.core.Detail.decode(it.detail).contractor.takeIf(String::isNotEmpty) }
        val who = q.contractor.ifBlank { asked?.let { com.acxelinlabs.hisaabsaathi.core.Contractors.findKnown(it, known) }.orEmpty() }
        if (who.isNotEmpty()) {
            val matched = entries.value.filter { e ->
                val c = com.acxelinlabs.hisaabsaathi.core.Detail.decode(e.detail).contractor
                c.isNotEmpty() && com.acxelinlabs.hisaabsaathi.core.Contractors.matches(c, who)
            }
            if (matched.isEmpty()) return say(strings.noContractorEntries(who), asked)
            val explicitPeriod = asked?.let { com.acxelinlabs.hisaabsaathi.core.RuleBasedExtractor.periodIn(it) }
            val scoped = if (explicitPeriod != null) inPeriod(explicitPeriod, matched) else matched
            val display = strings.localizeName(
                matched.firstNotNullOfOrNull { com.acxelinlabs.hisaabsaathi.core.Detail.decode(it.detail).contractor.takeIf(String::isNotEmpty) } ?: who,
            )
            return say(strings.contractorAnswer(display, explicitPeriod, q.topic, Ledger.totals(scoped)), asked)
        }
        val askedCategory = q.category
        if (q.topic == QueryTopic.EXPENSE && askedCategory != null) {
            val catPaise = inPeriod(q.period)
                .filter { it.type == EntryType.EXPENSE && (it.category ?: ExpenseCategory.OTHER) == askedCategory }
                .sumOf { it.amountPaise }
            return say(strings.categoryExpenseAnswer(q.period, askedCategory, catPaise), asked)
        }
        say(strings.answer(q, totals(q.period)), asked)
    }

    /** Totals for a period, with the loan parts still to pay back by its end (so cash in hand is complete). */
    fun totals(period: QueryPeriod, list: List<Entry> = entries.value): com.acxelinlabs.hisaabsaathi.core.Totals {
        val range = Ledger.range(period, LocalDate.now())
        return Ledger.totals(list.filter { it.epochDay in range }, list, range)
    }

    fun totalsForDay(epochDay: Long, list: List<Entry> = entries.value): com.acxelinlabs.hisaabsaathi.core.Totals =
        Ledger.totals(list.filter { it.epochDay == epochDay }, list, epochDay..epochDay)

    /** Speaks the earned, received, advance, spent and balance totals for one selected calendar day. */
    fun speakDaySummary(epochDay: Long, list: List<Entry> = entries.value) {
        val today = LocalDate.now().toEpochDay()
        val dayLabel = when (epochDay) {
            today -> strings.today
            today - 1L -> strings.yesterday
            today - 2L -> strings.dayBefore
            else -> LocalDate.ofEpochDay(epochDay).format(
                java.time.format.DateTimeFormatter.ofPattern("d MMMM", com.acxelinlabs.hisaabsaathi.speech.locale(lang)),
            )
        }
        val spoken = strings.daySummarySpoken(dayLabel, totalsForDay(epochDay, list))
        stopSpeaking()
        app.speaker.speak(spoken, lang)
    }

    fun inPeriod(period: QueryPeriod, list: List<Entry> = entries.value): List<Entry> {
        val range = Ledger.range(period, LocalDate.now())
        return list.filter { it.epochDay in range }
    }

    // ---- "Check my day": every line from the top by voice, then the loan or udhar due today.

    /** Says each money line, asks yes/no, and ends with the loan parts due today. Silence stops it; a "no" opens the normal add flow. */
    fun startDailyCheck() {
        if (!voiceAvailable()) return
        stopSpeaking()
        askJob = viewModelScope.launch(guard) { dailyCheck() }
    }

    private suspend fun dailyCheck() {
        run {
            val today = LocalDate.now().toEpochDay()
            val t = totalsForDay(today)
            val lines = listOf(
                Triple(FinanceKind.INCOME, maxOf(t.earnedPaise, t.paidPaise), EntryType.PAYMENT),
                Triple(FinanceKind.LOAN_TAKEN, t.loanTakenPaise, EntryType.LOAN_TAKEN),
                Triple(FinanceKind.ADVANCE, t.advancePaise, EntryType.ADVANCE),
                Triple(FinanceKind.SALE, t.salePaise, EntryType.SALE),
                Triple(FinanceKind.EXPENSE, t.expensePaise, EntryType.EXPENSE),
            )
            for ((kind, paise, _) in lines) {
                app.speaker.speakAndWait(strings.checkLine(strings.kindLabel(kind), paise), lang)
                val heard = listenOnce(onScreen = true) ?: return
                when (Confirm.parse(heard)) {
                    true -> kotlinx.coroutines.delay(ITEM_PAUSE_MS) // a short pause, then the next item: never all at once
                    false -> { listenForEntry(); return } // the worker adds what is missing the usual way
                    null -> return
                }
            }
            checkLoanDue(today)
        }
    }

    /** The loan or udhar parts due today: paid (cash in hand goes down) or put off to a date. */
    fun startLoanCheck() {
        if (!voiceAvailable()) return
        stopSpeaking()
        askJob = viewModelScope.launch(guard) { checkLoanDue(LocalDate.now().toEpochDay()) }
    }

    /** The pause between two spoken items, so nothing comes all at once. */
    private val ITEM_PAUSE_MS = 1_500L

    /** Page state the bottom mic needs: the Ledger's selected date and the Hisaab tab's period. */
    val pageDay = MutableStateFlow<Long?>(null)
    val pagePeriod = MutableStateFlow(QueryPeriod.WEEK)
    private var autoCheckDay = -1L

    /**
     * The app starts the conversation itself on every main page, because workers cannot read or press buttons: Home walks
     * through the day's items one at a time (once a day), Ledger and Hisaab ask what the worker wants to know.
     * It waits for the page's own spoken guide to finish first, and any mic tap or page change cancels it.
     */
    fun autoOnPage(screen: String) {
        if (!voiceAvailable() || capture.value != Capture.Idle) return
        if (screen == "home" && (showShareNotice.value || waitingWifiPacksMb() > 0)) return
        askJob?.cancel()
        askJob = viewModelScope.launch(guard) {
            kotlinx.coroutines.delay(1_500)
            while (app.speaker.isSpeaking() || answering.value) kotlinx.coroutines.delay(300)
            if (capture.value != Capture.Idle || muted.value) return@launch
            when (screen) {
                "home" -> {
                    val d = LocalDate.now().toEpochDay()
                    if (autoCheckDay == d) return@launch
                    autoCheckDay = d
                    dailyCheck()
                }
                "ledger" -> {
                    // An empty Ledger has nothing to ask about: say what to do and record the entry (on Home).
                    if (entries.value.isEmpty()) { app.speaker.speakAndWait(strings.ledgerEmptySpoken, lang); askAndAnswer(null, QueryPeriod.DAY, prompt = false) }
                    else askAndAnswer(pageDay.value, QueryPeriod.DAY, prompt = true)
                }
                "summary" -> askAndAnswer(null, pagePeriod.value, prompt = true)
            }
        }
    }

    /** The mic under Ledger and Hisaab: stops the voice, opens the mic at once, answers what was asked. Tapped again it stops listening. */
    fun pageMicTapped(screen: String) {
        if (confirmListening.value) { app.stt.stop(); app.systemStt.stop(); return }
        if (!voiceAvailable()) return
        stopSpeaking()
        askJob = viewModelScope.launch(guard) {
            if (screen == "ledger") askAndAnswer(pageDay.value, QueryPeriod.DAY, prompt = false)
            else askAndAnswer(null, pagePeriod.value, prompt = false)
        }
    }

    /** Asked from a date or an "Ask" control: says what is wanted, listens, answers only that. */
    fun askWhatToKnow(epochDay: Long? = null, period: QueryPeriod = QueryPeriod.WEEK) {
        if (!voiceAvailable()) return
        stopSpeaking()
        askJob = viewModelScope.launch(guard) { askAndAnswer(epochDay, period, prompt = true) }
    }

    private suspend fun askAndAnswer(epochDay: Long?, period: QueryPeriod, prompt: Boolean) {
        val today = LocalDate.now().toEpochDay()
        val label = when (epochDay) {
            null -> strings.spokenPeriod(period)
            today -> strings.today
            today - 1L -> strings.yesterday
            else -> LocalDate.ofEpochDay(epochDay).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", com.acxelinlabs.hisaabsaathi.speech.locale(lang)))
        }
        if (prompt) app.speaker.speakAndWait(strings.askWhatToKnow(label), lang)
        val heard = listenOnce(onScreen = true)?.trim().orEmpty()
        if (heard.isEmpty()) return
        val reply = Assistant.of(heard)
        // A correction said on any page is done right there: found, read back, changed only after yes.
        if (reply is Reply.Amend) return amendByVoice(reply.request)
        val u = (reply as? Reply.Ledger)?.understood
        when {
            u is com.acxelinlabs.hisaabsaathi.core.Understood.Ask && u.query.topic != QueryTopic.MIN_WAGE -> {
                if (epochDay != null && com.acxelinlabs.hisaabsaathi.core.RuleBasedExtractor.periodIn(heard) == null && u.query.contractor.isBlank()) {
                    app.speaker.speakAndWait(strings.answer(Query(QueryPeriod.DAY, u.query.topic), totalsForDay(epochDay), label), lang)
                } else {
                    val p = com.acxelinlabs.hisaabsaathi.core.RuleBasedExtractor.periodIn(heard) ?: period
                    answer(u.query.copy(period = p), heard)
                }
            }
            u is com.acxelinlabs.hisaabsaathi.core.Understood.Entries -> {
                // Something to record: it is recorded on Home, against today's items.
                navigation.value = com.acxelinlabs.hisaabsaathi.core.Nav.HOME
                busy = viewModelScope.launch(guard) { understand(heard, "voice") }
            }
            else -> app.speaker.speakAndWait(strings.notUnderstood, lang)
        }
    }

    /** Sale money still to collect (today or overdue): got it (saved as a sale received today) or put off to a date. False when the worker went silent. */
    private suspend fun checkSaleDue(today: Long): Boolean {
        for (d in SaleDues.dues(app.ledger.oldestFirst(), today..today)) {
            app.speaker.speakAndWait(strings.saleDueSpoken(d.amountPaise, d.person) + " " + strings.checkDidYouGet, lang)
            val heard = listenOnce(onScreen = true) ?: return false
            val sale = app.ledger.oldestFirst().firstOrNull { it.id == d.saleId }
            when (Confirm.parse(heard)) {
                true -> if (sale != null) {
                    app.ledger.add(listOf(Ledger.fromDraft(SaleDues.collected(d, sale), LocalDate.ofEpochDay(today), System.currentTimeMillis(), "", "voice")))
                    val all = app.ledger.oldestFirst()
                    app.speaker.speakAndWait(strings.checkGot(Ledger.totals(all.filter { it.epochDay == today }, all, today..today).cashInHandPaise), lang)
                }
                false -> {
                    app.speaker.speakAndWait(strings.checkWhenGet, lang)
                    val said = listenOnce(onScreen = true) ?: return false
                    val newDay = FollowUp.dueDayIn(said, LocalDate.ofEpochDay(today))
                    if (newDay != null && newDay.toEpochDay() > today && sale != null) {
                        app.ledger.replace(sale.copy(detail = Detail.decode(sale.detail).copy(payDay = newDay.toEpochDay()).encode()))
                        app.speaker.speakAndWait(strings.checkWillGet(newDay), lang)
                    } else app.speaker.speakAndWait(strings.checkStaysToday, lang)
                }
                null -> return false
            }
            kotlinx.coroutines.delay(ITEM_PAUSE_MS)
        }
        return true
    }

    /**
     * The tappable reminder (bell): reads out, one after another with a pause, what the worker should collect today (wages and
     * sale money: from whom, how much, how long overdue) and what to pay back (loan or udhar parts). Nothing is saved.
     */
    fun speakReminders() {
        if (capture.value != Capture.Idle && capture.value !is Capture.Review) return
        stopSpeaking()
        askJob = viewModelScope.launch(guard) {
            val today = LocalDate.now().toEpochDay()
            val all = app.ledger.oldestFirst()
            val lines = WageDues.dues(all, today..today).map { strings.wageDueSpoken(it.amountPaise, it.person) } +
                SaleDues.dues(all, today..today).map { strings.saleDueSpoken(it.amountPaise, it.person) } +
                Loans.dues(all, today..today).map { strings.loanDueSpoken(it.amountPaise, it.person) }
            if (lines.isEmpty()) { app.speaker.speakAndWait(strings.reminderNone, lang); return@launch }
            for (l in lines) { app.speaker.speakAndWait(l, lang); kotlinx.coroutines.delay(ITEM_PAUSE_MS) }
        }
    }

    /** Wages still to collect (today or overdue): got it (saved as wages received) or put off to a date. False when the worker went silent. */
    private suspend fun checkWageDue(today: Long): Boolean {
        for (d in WageDues.dues(app.ledger.oldestFirst(), today..today)) {
            app.speaker.speakAndWait(strings.wageDueSpoken(d.amountPaise, d.person) + " " + strings.checkDidYouGet, lang)
            val heard = listenOnce(onScreen = true) ?: return false
            when (Confirm.parse(heard)) {
                true -> {
                    val draft = DraftEntry(EntryType.PAYMENT, d.amountPaise, detail = Detail(contractor = d.person).encode())
                    app.ledger.add(listOf(Ledger.fromDraft(draft, LocalDate.ofEpochDay(today), System.currentTimeMillis(), "", "voice")))
                    val all = app.ledger.oldestFirst()
                    app.speaker.speakAndWait(strings.checkGot(Ledger.totals(all.filter { it.epochDay == today }, all, today..today).cashInHandPaise), lang)
                }
                false -> {
                    app.speaker.speakAndWait(strings.checkWhenGet, lang)
                    val said = listenOnce(onScreen = true) ?: return false
                    val newDay = FollowUp.dueDayIn(said, LocalDate.ofEpochDay(today))
                    val work = app.ledger.oldestFirst().firstOrNull { it.id == d.workId }
                    if (newDay != null && newDay.toEpochDay() > today && work != null) {
                        app.ledger.replace(work.copy(detail = Detail.decode(work.detail).copy(payDay = newDay.toEpochDay()).encode()))
                        app.speaker.speakAndWait(strings.checkWillGet(newDay), lang)
                    } else app.speaker.speakAndWait(strings.checkStaysToday, lang)
                }
                null -> return false
            }
            kotlinx.coroutines.delay(ITEM_PAUSE_MS)
        }
        return true
    }

    private suspend fun checkLoanDue(today: Long) {
        val dues = Loans.dues(app.ledger.oldestFirst(), today..today)
        if (!checkWageDue(today) || !checkSaleDue(today)) return
        if (dues.isEmpty()) { app.speaker.speakAndWait(strings.checkDone, lang); return }
        for (d in dues) {
            app.speaker.speakAndWait(strings.loanDueSpoken(d.amountPaise, d.person) + " " + strings.checkDidYouPay, lang)
            val heard = listenOnce(onScreen = true) ?: return
            when (Confirm.parse(heard)) {
                true -> {
                    val now = System.currentTimeMillis()
                    val draft = DraftEntry(EntryType.EXPENSE, d.amountPaise, category = ExpenseCategory.LOAN, detail = Detail(contractor = d.person).encode())
                    app.ledger.add(listOf(Ledger.fromDraft(draft, LocalDate.ofEpochDay(today), now, "", "voice")))
                    val all = app.ledger.oldestFirst()
                    val cash = Ledger.totals(all.filter { it.epochDay == today }, all, today..today).cashInHandPaise
                    app.speaker.speakAndWait(strings.checkPaid(cash), lang)
                }
                false -> {
                    app.speaker.speakAndWait(strings.checkWhenPay, lang)
                    val said = listenOnce(onScreen = true) ?: return
                    val newDay = FollowUp.dueDayIn(said, LocalDate.ofEpochDay(today))?.toEpochDay()
                    val loan = app.ledger.oldestFirst().firstOrNull { it.id == d.loanId }
                    if (newDay != null && newDay > today && loan != null) {
                        app.ledger.replace(Loans.deferred(loan, d.origDay, newDay))
                        app.speaker.speakAndWait(strings.checkWillPay(LocalDate.ofEpochDay(newDay)), lang)
                    } else app.speaker.speakAndWait(strings.checkStaysToday, lang)
                }
                null -> return
            }
            kotlinx.coroutines.delay(ITEM_PAUSE_MS)
        }
        app.speaker.speakAndWait(strings.checkDone, lang)
    }

    private fun say(text: String, asked: String? = null) {
        capture.value = Capture.Message(text, asked)
        app.speaker.speak(text, lang)
    }

    fun speakSummary(period: QueryPeriod) {
        if (isSpeakingNow()) { stopSpeaking(); return }
        say(strings.summary(period, totals(period)))
    }

    // ---- review

    fun updateDraft(index: Int, draft: DraftEntry) {
        stopSpeaking()
        val r = capture.value as? Capture.Review ?: return
        if (index !in r.drafts.indices) return
        capture.value = r.copy(drafts = r.drafts.toMutableList().also { it[index] = draft })
    }

    /** The worker typed in an amount box: an empty box is 0, a slip ("abc", "1e9") blocks saving. */
    fun updateAmount(index: Int, typed: String) {
        stopSpeaking()
        val r = capture.value as? Capture.Review ?: return
        if (index !in r.drafts.indices) return
        val paise = com.acxelinlabs.hisaabsaathi.core.Money.parseTyped(typed)
        capture.value = if (paise == null) r.copy(invalid = r.invalid + index)
        else r.copy(drafts = r.drafts.toMutableList().also { it[index] = it[index].copy(amountPaise = paise) }, invalid = r.invalid - index)
    }

    /** Removes one wrongly heard line from what is about to be saved. */
    fun removeDraft(index: Int) {
        stopSpeaking()
        val r = capture.value as? Capture.Review ?: return
        if (r.drafts.size <= 1 || index !in r.drafts.indices) return
        capture.value = r.copy(
            drafts = r.drafts.filterIndexed { i, _ -> i != index },
            invalid = r.invalid.filter { it != index }.map { if (it > index) it - 1 else it }.toSet(),
        )
    }

    /**
     * Saves once. The screen leaves the review state before anything slow happens, so a
     * double tap cannot save the same lines twice.
     */
    fun confirmSave() {
        stopConfirmListening()
        val r = capture.value as? Capture.Review ?: return
        if (!r.canSave) return
        capture.value = Capture.Thinking
        viewModelScope.launch(guard) {
            val today = LocalDate.now()
            val now = System.currentTimeMillis()
            try {
                app.ledger.add(r.drafts.filter { it.amountPaise > 0 || it.hours != null || it.pieces != null }
                    .map { Ledger.fromDraft(it, today, now, r.transcript, r.source, r.attachment) })
            } catch (e: Exception) {
                note("save: ${e.javaClass.simpleName}: ${e.message}")
                capture.value = r // keep what the worker confirmed on screen; nothing is lost
                app.speaker.speak(strings.voiceFailed, lang)
                return@launch
            }
            reviewed(r, if (r.understood == r.drafts) Improve.Outcome.SAVED else Improve.Outcome.CORRECTED)
            forgetDeleted()
            if (r.drafts.any { (it.type == EntryType.WORK || it.type == EntryType.PAYMENT) && it.amountPaise > 0 }) {
                celebrateEarning.value++
            }
            // An unpaid sale is kept as money to collect, and the app says it will remind.
            say(if (r.drafts.any { it.type == EntryType.SALE && Detail.decode(it.detail).pay == PayState.LATER }) strings.saleToCollect else strings.saved)
        }
    }

    private fun rejected(r: Capture.Review) = reviewed(r, Improve.Outcome.REJECTED)

    /**
     * "Say yes or no": yes saves, no starts a new recording. If nothing usable is heard the
     * worker's lines come back on screen (the problem is still spoken), never lost.
     */
    fun confirmByVoice() {
        val r = capture.value as? Capture.Review ?: return
        if (confirmListening.value) { stopConfirmListening(); return } // a second tap stops listening
        if (isBusy) return
        busy = viewModelScope.launch(guard) {
            val heard = try { listenOnce(onScreen = true) } catch (e: Exception) { note("yes/no: ${e.javaClass.simpleName}"); null }
            // The worker pressed a button meanwhile: their tap wins.
            if (capture.value !== r) return@launch
            if (heard == null) return@launch
            val answer = Confirm.parse(heard)
            keep(Said(heard, "voice", lastAudio, lastEngine), "CONFIRM ${when (answer) { true -> "YES"; false -> "NO"; null -> "NONE" }}", "", Improve.Outcome.CONFIRM)
            lastAudio = null
            // Smart voice-patch on single-draft review: "no, 550" / "yesterday" / "make it advance"
            // updates just the wrong part instead of discarding the whole draft.
            if (answer != true && r.drafts.size == 1) {
                val patched = com.acxelinlabs.hisaabsaathi.core.RuleBasedExtractor.patchSingleDraft(r.drafts.single(), heard)
                if (patched != null) {
                    val updated = r.copy(drafts = listOf(patched), lowConfidence = false)
                    capture.value = updated
                    busy = null
                    app.speaker.speakAndWait(strings.readback(updated.drafts) + " " + strings.sayYesNoPrompt, lang)
                    if (capture.value === updated && !isBusy) confirmByVoice()
                    return@launch
                }
            }
            when (answer) {
                true -> { capture.value = r; confirmSave() }
                false -> { rejected(r); dropPhoto(r); capture.value = Capture.Idle; busy = null; listenForEntry() }
                // Not a clear yes or no: ask once more, then the buttons are there.
                null -> app.speaker.speak(strings.sayYesNoPrompt, lang)
            }
        }
    }

    fun retry() {
        stopConfirmListening()
        val r = capture.value as? Capture.Review
        r?.let(::rejected)
        val wasVoice = r?.source == "voice"
        r?.let { capture.value = it.copy(said = null) } // already kept as rejected
        dismiss()
        if (wasVoice && !isBusy) listenForEntry()
    }

    fun dismiss() {
        busy?.cancel(); busy = null
        askJob?.cancel(); askJob = null
        expectIncome = false
        stopConfirmListening()
        app.stt.stop(); app.systemStt.stop()
        answering.value = false
        confirmListening.value = false
        level.value = 0f
        stopPrompt(); app.speaker.stop()
        (capture.value as? Capture.Review)?.let { reviewed(it, Improve.Outcome.DISMISSED); dropPhoto(it) }
        capture.value = Capture.Idle
    }

    // ---- photos: bills, slips, salary slips (become lines), bank statements and other papers (kept)

    /** One photo the worker took: of a ledger line ([entry]), or a paper kept on its own. */
    data class Photo(val path: String, val kind: PhotoKind, val takenAtMs: Long, val entry: Entry? = null)

    fun attachmentsDir(): java.io.File = app.attachmentsDir()
    private val photoDir get() = app.attachmentsDir()
    private val papersChanged = MutableStateFlow(0)

    /** Every photo, newest first: those of saved lines and the papers of whoever is using the app. */
    val photos: StateFlow<List<Photo>> = kotlinx.coroutines.flow.combine(entries, papersChanged, app.person) { list, _, personId ->
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val ofLines = list.mapNotNull { e ->
                val p = e.attachment ?: return@mapNotNull null
                if (!java.io.File(p).exists()) return@mapNotNull null
                Photo(p, PhotoKind.fromSource(e.source) ?: PhotoKind.BILL, e.createdAtMs, e)
            }
            val papers = app.attachmentsDir(personId).listFiles().orEmpty().mapNotNull { f -> paperOf(f) }
            (ofLines + papers).sortedByDescending { it.takenAtMs }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun paperOf(f: java.io.File): Photo? {
        val m = Regex("""paper-([A-Z]+)-(\d+)\.jpg""").matchEntire(f.name) ?: return null
        val kind = PhotoKind.entries.firstOrNull { it.name == m.groupValues[1] } ?: PhotoKind.OTHER
        return Photo(f.path, kind, m.groupValues[2].toLong())
    }

    /**
     * A photo was taken of [kind]. A bank statement or other paper is kept as it is. A bill,
     * slip or salary slip becomes a line to confirm, with the amount read on the phone; if
     * it cannot be read, the worker types it. Nothing is saved before they confirm.
     */
    fun photoTaken(photo: Uri, path: String, kind: PhotoKind) = viewModelScope.launch(guard) {
        count(Usage.Event.PHOTOS)
        val type = kind.entryType
        if (type == null) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val f = java.io.File(path)
                f.renameTo(java.io.File(f.parentFile, "paper-${kind.name}-${System.currentTimeMillis()}.jpg"))
            }
            papersChanged.value++
            capture.value = Capture.Idle
            return@launch say(strings.photoKept)
        }
        capture.value = Capture.Thinking
        val text = app.readPhoto(photo)
        // Same limits as speech: a long run of digits on a bill must not become a ₹ crore line.
        val draft = ReceiptReader.read(text, kind)?.let { Extraction(text, listOf(it)).sane().entries.single() }
            ?.takeIf { it.amountPaise > 0 } ?: ReceiptReader.blank(type)
        val r = Capture.Review(text.lines().filter { it.isNotBlank() }.take(6).joinToString(" / "), listOf(draft), true, "photo:${kind.name}", path)
        if (draft.amountPaise > 0) review(r) else {
            capture.value = r
            app.speaker.speak(strings.photoNoAmount, lang)
        }
    }

    /**
     * Copies a bill, slip, UPI screenshot, or paper picked from the phone's gallery into
     * app-private storage and sends it through the same OCR & confirmation pipeline as camera photos.
     */
    fun photoPickedFromGallery(sourceUri: Uri, kind: PhotoKind) = viewModelScope.launch(guard) {
        stopSpeaking()
        capture.value = Capture.Thinking
        val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val dest = java.io.File(attachmentsDir(), "scan-${System.currentTimeMillis()}.jpg")
                app.contentResolver.openInputStream(sourceUri)?.use { input ->
                    dest.outputStream().use { out ->
                        val buf = ByteArray(32 * 1024)
                        var total = 0L
                        while (total <= MAX_BACKUP_BYTES) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            total += n
                        }
                    }
                } ?: return@runCatching null
                dest.takeIf { it.exists() && it.length() > 0L }
            }.getOrNull()
        }
        if (file == null) {
            capture.value = Capture.Idle
            return@launch say(strings.photoNoAmount)
        }
        val localUri = androidx.core.content.FileProvider.getUriForFile(app, "${app.packageName}.files", file)
        photoTaken(localUri, file.path, kind)
    }

    /**
     * A UPI payment screenshot (PhonePe, GPay, Paytm) or bill image was shared straight into
     * HisaabSaathi via Android's Share sheet. Copies the image into app-private storage, reads
     * amount and direction on-device, and opens Review for confirmation.
     */
    fun receiveSharedImage(sharedUri: Uri) = viewModelScope.launch(guard) {
        if (whoIsIt.value && app.ensurePeople().persons.any { it.face }) return@launch
        whoIsIt.value = false
        stopFace()
        stopSpeaking()
        count(Usage.Event.PHOTOS)
        capture.value = Capture.Thinking
        val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val dest = java.io.File(attachmentsDir(), "shared-${System.currentTimeMillis()}.jpg")
                app.contentResolver.openInputStream(sharedUri)?.use { input ->
                    dest.outputStream().use { out ->
                        val buf = ByteArray(32 * 1024)
                        var total = 0L
                        while (total <= MAX_BACKUP_BYTES) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            total += n
                        }
                    }
                } ?: return@runCatching null
                dest.takeIf { it.exists() && it.length() > 0L }
            }.getOrNull()
        }
        if (file == null) {
            return@launch say(strings.photoNoAmount)
        }
        val localUri = androidx.core.content.FileProvider.getUriForFile(app, "${app.packageName}.files", file)
        val text = app.readPhoto(localUri)
        val (rawDraft, kind) = ReceiptReader.readSharedUpi(text)
        val draft = Extraction(text, listOf(rawDraft)).sane().entries.single()
        val r = Capture.Review(
            text.lines().filter { it.isNotBlank() }.take(6).joinToString(" / "),
            listOf(draft),
            lowConfidence = true,
            source = "photo:${kind.name}",
            attachment = file.path,
        )
        if (draft.amountPaise > 0) review(r) else {
            capture.value = r
            app.speaker.speak(strings.photoNoAmount, lang)
        }
    }

    /** Estimates half of the worker's recent full-day wage when they say "half day" with no amount. */
    private fun fillHalfDayWage(drafts: List<DraftEntry>, today: Long = LocalDate.now().toEpochDay()): List<DraftEntry> {
        if (drafts.none { it.type == EntryType.WORK && it.amountPaise == 0L && it.hours == 4.0 }) return drafts
        val usualFullDay = entries.value
            .filter { it.type == EntryType.WORK && it.amountPaise > 0 && it.epochDay >= today - 14 && (it.hours?.let { h -> h >= 6.0 } != false) }
            .maxByOrNull { it.epochDay * 1_000_000_000L + it.createdAtMs }
            ?.amountPaise ?: return drafts
        val half = ((usualFullDay / 200L) * 100L).coerceAtLeast(100L) // rounded to whole rupees
        return drafts.map { d ->
            if (d.type == EntryType.WORK && d.amountPaise == 0L && d.hours == 4.0) d.copy(amountPaise = half) else d
        }
    }

    /** A photo whose line was not saved is not kept. */
    private fun dropPhoto(r: Capture.Review) {
        val p = r.attachment ?: return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { java.io.File(p).delete() }
    }

    fun deletePaper(path: String) = viewModelScope.launch(guard) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            // Only papers here: a line's photo goes when the line is deleted.
            java.io.File(path).takeIf { it.parentFile == photoDir && it.name.startsWith("paper-") }?.delete()
        }
        papersChanged.value++
    }

    // ---- ledger, settings, export

    /** The line deleted last, kept for a few seconds so the worker can undo a wrong tap or voice delete. */
    val lastDeleted = MutableStateFlow<Entry?>(null)
    private var forgetDeletedJob: kotlinx.coroutines.Job? = null

    fun delete(id: Long) = viewModelScope.launch(guard) {
        val e = entries.value.firstOrNull { it.id == id } ?: return@launch
        forgetDeleted()
        app.ledger.delete(id)
        count(Usage.Event.DELETED)
        lastDeleted.value = e
        forgetDeletedJob = viewModelScope.launch(guard) {
            kotlinx.coroutines.delay(15_000)
            if (lastDeleted.value?.id == e.id) forgetDeleted()
        }
    }

    fun undoDelete() = viewModelScope.launch(guard) {
        forgetDeletedJob?.cancel(); forgetDeletedJob = null
        val e = lastDeleted.value ?: return@launch
        lastDeleted.value = null
        app.ledger.restore(e)
    }

    /** The undo time is over: the line's photo goes too (unless another line uses it). */
    fun forgetDeleted() {
        forgetDeletedJob?.cancel(); forgetDeletedJob = null
        val d = lastDeleted.value ?: return
        lastDeleted.value = null
        val p = d.attachment ?: return
        if (entries.value.none { it.attachment == p && it.id != d.id }) viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { java.io.File(p).delete() }
    }

    /**
     * Changes a saved line. Returns false (nothing changed) if the amount is a typing slip.
     * The line keeps its place in the record, and its note says what it was before, so an
     * exported record shows the edit.
     */
    fun editEntry(
        original: Entry,
        type: EntryType,
        amountText: String,
        epochDay: Long,
        category: ExpenseCategory?,
        contractor: String = com.acxelinlabs.hisaabsaathi.core.Detail.decode(original.detail).contractor,
        item: String = com.acxelinlabs.hisaabsaathi.core.Detail.decode(original.detail).item,
    ): Boolean {
        val paise = Money.parseTyped(amountText) ?: return false
        val day = minOf(epochDay, LocalDate.now().toEpochDay())
        val nextDetail = com.acxelinlabs.hisaabsaathi.core.Detail.decode(original.detail).let { d ->
            when (type) {
                EntryType.EXPENSE -> d.copy(contractor = "", item = com.acxelinlabs.hisaabsaathi.core.Detail.sanitizeItem(item))
                EntryType.WORK -> d.copy(
                    contractor = com.acxelinlabs.hisaabsaathi.core.Contractors.sanitize(contractor),
                    item = com.acxelinlabs.hisaabsaathi.core.Detail.sanitizeItem(item),
                )
                else -> d.copy(contractor = com.acxelinlabs.hisaabsaathi.core.Contractors.sanitize(contractor), item = "")
            }
        }.encode()
        val decodedNext = com.acxelinlabs.hisaabsaathi.core.Detail.decode(nextDetail)
        val nextReason = listOfNotNull(
            decodedNext.item.takeIf { it.isNotBlank() },
            decodedNext.foods.takeIf { it.isNotEmpty() }?.joinToString(", ") { com.acxelinlabs.hisaabsaathi.core.Items.foodName(it, Lang.EN) },
            decodedNext.meal?.name?.lowercase()?.replaceFirstChar { it.uppercaseChar() },
            if (decodedNext.loan) decodedNext.loanKind?.name?.lowercase()?.replaceFirstChar { it.uppercaseChar() } ?: "Loan" else null,
        ).joinToString(" · ").ifBlank {
            if (type == EntryType.EXPENSE) (category ?: ExpenseCategory.OTHER).name.lowercase().replaceFirstChar { it.uppercaseChar() } else ""
        }
        val changed = original.copy(
            type = type, amountPaise = paise, epochDay = day,
            category = if (type == EntryType.EXPENSE) category ?: ExpenseCategory.OTHER else null,
            hours = original.hours.takeIf { type == EntryType.WORK },
            pieces = original.pieces.takeIf { type == EntryType.WORK },
            ratePaise = original.ratePaise.takeIf { type == EntryType.WORK },
            detail = nextDetail,
            party = decodedNext.contractor,
            reason = nextReason,
            recordedTime = decodedNext.shift.ifBlank { original.recordedTime },
        )
        if (changed == original) return true
        val was = "${original.type.name} ${Money.format(original.amountPaise)} ${LocalDate.ofEpochDay(original.epochDay)}"
        val note = "${original.note} · edited ${LocalDate.now()}, was $was".trim()
        viewModelScope.launch(guard) { app.ledger.replace(changed.copy(note = note)) }
        count(Usage.Event.EDITED)
        return true
    }
    fun eraseAll() = viewModelScope.launch(guard) {
        val id = app.person.value
        app.ledger.eraseAll(); app.corrections.clear(); app.samples.clear(); app.profile.clear()
        app.people.save(app.ensurePeople().update(id) { it.copy(name = "", face = false, faceAsked = false) })
        // Photos of bills, slips and papers of this person only (leave other people's subfolders).
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            app.attachmentsDir(id).listFiles().orEmpty().filter { it.isFile }.forEach { it.delete() }
        }
        papersChanged.value++
    }

    // ---- help improve the app (only what the worker agreed to)

    /**
     * The worker's choice. Yes: from now on each exchange is kept and sent, with the fixes the
     * old local log held. No: nothing is kept, and anything waiting is deleted.
     */
    /**
     * "Help improve" is on from the start. The first time Home opens, a card says so (and the
     * app reads it aloud): what is sent, what never is, and how to turn it off. Shown once.
     */
    val showShareNotice: StateFlow<Boolean> = settings.map { st -> st != null && st.onboarded && st.share == true && !st.shareNoticed }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** The worker heard the notice and left it on. */
    fun shareNoticeOk() {
        stopSpeaking()
        viewModelScope.launch(guard) { app.settings.setShareNoticed() }
    }

    fun setShare(on: Boolean, silence: Boolean = true) {
        if (silence) stopSpeaking()
        viewModelScope.launch(guard) {
            app.settings.setShare(on)
            val old = runCatching { app.corrections.all() }.getOrDefault(emptyList())
            if (on) {
                val region = settings.value?.region.orEmpty()
                old.forEach { app.samples.add(Improve.fromCorrection(it, region, BuildConfig.VERSION_NAME), null) }
                Sharing.schedule(app)
            } else {
                app.samples.clear()
                Sharing.cancel(app)
            }
            app.corrections.clear()
        }
    }

    /** True while a manual "Send now" upload is actively running in the foreground. */
    val sendingNow = MutableStateFlow(false)
    /** Short localized status shown under "Send now" (success or retry note). */
    val sendStatus = MutableStateFlow<String?>(null)
    val sendStatusIsError = MutableStateFlow(false)

    /**
     * Runs the upload immediately on the worker's tap so OEM WorkManager delays and server
     * cold starts never make the button look unresponsive. Falls back to WorkManager if offline.
     */
    fun sendNow(silence: Boolean = true) {
        if (sendingNow.value) return
        if (silence) stopSpeaking()
        viewModelScope.launch(guard) {
            sendingNow.value = true
            sendStatus.value = null
            sendStatusIsError.value = false
            try {
                val ok = app.uploader.run(onError = { err -> note("share: $err") })
                if (ok) {
                    sendStatusIsError.value = false
                    sendStatus.value = strings.sentNow
                } else {
                    sendStatusIsError.value = true
                    sendStatus.value = strings.sendFailed
                    Sharing.now(app)
                }
            } finally {
                sendingNow.value = false
            }
        }
    }

    /** Clears waiting audio samples stored locally on this phone without deleting already-uploaded cloud data. */
    fun deleteShared() = viewModelScope.launch(guard) {
        sendStatus.value = null
        app.samples.clear()
    }

    /** Reads a text aloud in the worker's language (the setup question). */
    fun readAloud(text: String) = app.speaker.speak(text, lang)

    /**
     * Reads a Home prompt card aloud (e.g. "Help improve" or "Waiting for Wi-Fi") and, on real
     * phones with mic permission ready, listens once for spoken yes/no without nagging on silence.
     */
    fun askHomeCardYesNo(spoken: String, onAnswer: (Boolean) -> Unit) {
        val canHearReal = app.testListener == null && canHearSetupAnswer() &&
            androidx.core.content.ContextCompat.checkSelfPermission(app, android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!canHearReal || isBusy) { readAloud(spoken); return }
        askJob?.cancel()
        askJob = viewModelScope.launch(guard) {
            stopPrompt(); app.speaker.speakAndWait(spoken, lang)
            listenForAnswer(
                onText = { text ->
                    val ans = Confirm.parse(text) ?: return@listenForAnswer null
                    onAnswer(ans)
                    ""
                },
                retryOnSilence = false,
            )
        }
    }

    /** Explicit mic button on a Home prompt card to answer yes/no by voice. */
    fun listenHomeCardYesNo(onAnswer: (Boolean) -> Unit) {
        listenForAnswer(
            onText = { text ->
                val ans = Confirm.parse(text) ?: return@listenForAnswer null
                onAnswer(ans)
                ""
            },
            retryOnSilence = false,
        )
    }

    /**
     * The worker's own choice of language. Nothing else (location, state) ever changes it.
     * Any name or village already entered in another script is transliterated into [l]'s script
     * so going back and switching languages preserves their details cleanly instead of deleting them
     * or leaving foreign script in the box.
     */
    fun setLang(l: Lang) = viewModelScope.launch(guard) {
        val prev = lang
        app.settings.setLang(l)
        if (prev != l) {
            if (capture.value is Capture.Message) capture.value = Capture.Idle
            sendStatus.value = null
        }
        if (draft.value.name.isNotBlank() || draft.value.village.isNotBlank()) {
            editDraft { d ->
                d.copy(
                    name = com.acxelinlabs.hisaabsaathi.core.ScriptTranslit.convert(d.name, l),
                    village = com.acxelinlabs.hisaabsaathi.core.ScriptTranslit.convert(d.village, l),
                )
            }
        }
        val saved = app.profile.flow.value
        val convertedSaved = if (prev != l && (saved.name.isNotBlank() || saved.village.isNotBlank())) {
            saved.copy(
                name = com.acxelinlabs.hisaabsaathi.core.ScriptTranslit.convert(saved.name, l),
                village = com.acxelinlabs.hisaabsaathi.core.ScriptTranslit.convert(saved.village, l),
            ).also { if (it != saved) app.profile.save(it) }
        } else saved
        // Each person keeps their own language: it comes back when they are chosen.
        val id = app.person.value
        app.ensurePeople().takeIf { it.person(id) != null }?.let {
            app.people.save(it.update(id) { p ->
                val newName = if (convertedSaved.name.isNotBlank()) convertedSaved.name
                else com.acxelinlabs.hisaabsaathi.core.ScriptTranslit.convert(p.name, l)
                p.copy(lang = l.code, name = newName)
            })
        }
    }

    /**
     * The state the worker works in (any state or union territory). The saved details keep it,
     * and the minimum-wage work state follows from it ("Other" where the app has no state rates).
     */
    fun setWorkState(state: String) = viewModelScope.launch(guard) {
        app.settings.setRegion(com.acxelinlabs.hisaabsaathi.core.StateInfo.regionFor(state))
        app.profile.flow.value.let { p -> if (p.state != state) app.profile.save(p.copy(state = state, district = "")) }
    }
    fun setGoal(paise: Long) = viewModelScope.launch(guard) { app.settings.setGoal(paise) }

    fun setReminders(on: Boolean) = viewModelScope.launch(guard) {
        app.settings.setReminders(on)
        if (on) Reminders.schedule(app) else Reminders.cancel(app)
    }
    fun setDarkMode(on: Boolean) = viewModelScope.launch(guard) { app.settings.setDarkMode(on) }

    /**
     * Setup is done. Sensible defaults instead of questions: reminders on, the smart model
     * downloads by itself on Wi-Fi. "Help improve" is not decided here: it is asked on Home
     * after a few days ([askShareNow]).
     */
    fun finishOnboarding() = viewModelScope.launch(guard) {
        val cleaned = cleanDraft()
        app.profile.save(cleaned)
        val id = app.person.value
        app.people.save(app.ensurePeople().update(id) { it.copy(name = cleaned.name, lang = lang.code) })
        app.profile.savePhoto(draftPhoto.value)
        draft.value.state.takeIf { it.isNotEmpty() }?.let { app.settings.setRegion(com.acxelinlabs.hisaabsaathi.core.StateInfo.regionFor(it)) }
        app.settings.setFirstUse(LocalDate.now())
        app.settings.setOnboarded()
        app.settings.setSetupDone(com.acxelinlabs.hisaabsaathi.data.Settings.SETUP_VERSION)
        addingFrom = null
        app.settings.setAddingFrom(null)
        Reminders.schedule(app)
    }

    /**
     * On a new phone, start from the phone's own language if it is one of the app's (the worker
     * still chooses). Someone who already chose keeps their choice.
     */
    fun suggestPhoneLanguage() = viewModelScope.launch(guard) {
        val s = app.settings.flow.first()
        if (s.onboarded || s.langPicked) return@launch
        val phone = java.util.Locale.getDefault().language
        Lang.entries.firstOrNull { it.code == phone }?.let { app.settings.setLang(it, picked = false) }
    }

    // ---- setup: details, downloads

    /** The worker's saved details (name, age, state, district, PIN), encrypted on the phone. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val profile: StateFlow<com.acxelinlabs.hisaabsaathi.core.Profile> = app.person.flatMapLatest { app.profileOf(it).flow }
        .stateIn(viewModelScope, SharingStarted.Eagerly, app.profile.flow.value)

    /** Details being filled in during setup (or in Settings → My details), saved when done. */
    val draft = MutableStateFlow(com.acxelinlabs.hisaabsaathi.core.Profile())

    fun editDraft(change: (com.acxelinlabs.hisaabsaathi.core.Profile) -> com.acxelinlabs.hisaabsaathi.core.Profile) { draft.value = change(draft.value) }

    /** Starts editing from what is saved (Settings → My details, or setup shown again). */
    fun startDraft() {
        val region = settings.value?.region.orEmpty().takeIf { it.isNotEmpty() && it != "Other" }.orEmpty()
        draft.value = app.profile.flow.value.let { if (it.state.isEmpty()) it.copy(state = region) else it }
        draftPhoto.value = app.profile.photo.value
    }

    /** All PIN codes, states and districts, from India Post's directory. */
    val pins: com.acxelinlabs.hisaabsaathi.core.PinDirectory get() = app.pins

    /**
     * The PIN or worldwide postal/ZIP code being typed. A known Indian 6-digit PIN auto-fills
     * state and district offline; any international postal/ZIP code (e.g. "94107", "SW1A 1AA")
     * is kept cleanly without blocking setup.
     */
    fun setDraftPin(typed: String) {
        val pin = typed.filter { it.isLetterOrDigit() || it == ' ' || it == '-' }.take(10).uppercase()
        val found = if (com.acxelinlabs.hisaabsaathi.core.Pin.valid(pin.trim())) {
            app.pins.lookup(pin.trim()) as? com.acxelinlabs.hisaabsaathi.core.PinDirectory.Result.Found
        } else null
        editDraft { d ->
            when {
                found == null -> d.copy(pin = pin)
                found.sure -> d.copy(pin = pin.trim(), state = found.state, district = found.districts.first())
                d.state == found.state && d.district in found.districts -> d.copy(pin = pin.trim())
                else -> d.copy(pin = pin.trim(), state = found.state, district = "")
            }
        }
    }

    /**
     * "Use my location": resolves the worker's place anywhere in the world.
     * Inside India it uses the fast offline India Post PIN directory first; anywhere outside
     * India (or when far from an Indian post office) it resolves city, region/country and postal
     * code via Android's built-in worldwide [Geocoder]. Never changes the app language.
     */
    suspend fun locatePlace(): com.acxelinlabs.hisaabsaathi.core.PinDirectory.Nearby? {
        val loc = runCatching { app.oneLocation() }.getOrNull() ?: return null
        val india = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            app.pins.nearest(loc.latitude, loc.longitude, maxKm = 50.0)
        }
        if (india != null) {
            setDraftPin(india.pin)
            return india
        }
        val world = com.acxelinlabs.hisaabsaathi.data.OneLocation.reverseGeocode(app, loc.latitude, loc.longitude)
            ?: return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                app.pins.nearest(loc.latitude, loc.longitude)
            }?.also { setDraftPin(it.pin) }
        val stateLabel = listOf(world.state, world.country)
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .joinToString(", ")
        val districtLabel = world.district.ifBlank { world.locality }
        editDraft { d ->
            d.copy(
                pin = world.postalCode.take(10),
                state = stateLabel,
                district = districtLabel,
                village = world.locality.takeIf { !it.equals(districtLabel, ignoreCase = true) }.orEmpty(),
            )
        }
        return com.acxelinlabs.hisaabsaathi.core.PinDirectory.Nearby(
            pin = world.postalCode,
            km = 0.0,
            place = com.acxelinlabs.hisaabsaathi.core.PinDirectory.Result.Found(
                state = stateLabel,
                districts = listOfNotNull(districtLabel.takeIf { it.isNotBlank() }),
                sure = true,
            ),
        )
    }

    /** The same from a known position (tests). */
    fun placeFrom(lat: Double, lon: Double): com.acxelinlabs.hisaabsaathi.core.PinDirectory.Nearby? =
        app.pins.nearest(lat, lon)?.also { setDraftPin(it.pin) }

    /** A state chosen by hand: the district is chosen again unless the state stayed the same. */
    fun setDraftState(state: String) = editDraft { it.copy(state = state, district = if (state == it.state) it.district else "") }

    /** The draft with only the name in the name field, however it was typed or said. */
    private fun cleanDraft() = draft.value.let { p ->
        p.copy(name = if (p.name.isBlank()) "" else com.acxelinlabs.hisaabsaathi.core.SpokenDetails.name(p.name))
    }

    fun saveDraft() = viewModelScope.launch(guard) {
        val cleaned = cleanDraft()
        app.profile.save(cleaned)
        val id = app.person.value
        app.people.save(app.ensurePeople().update(id) { it.copy(name = cleaned.name) })
        app.profile.savePhoto(draftPhoto.value)
        draft.value.state.takeIf { it.isNotEmpty() }?.let { app.settings.setRegion(com.acxelinlabs.hisaabsaathi.core.StateInfo.regionFor(it)) }
    }

    /** The worker's saved photo (small JPEG), shown on the profile page and the home screen. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val photo: StateFlow<ByteArray?> = app.person.flatMapLatest { app.profileOf(it).photo }
        .stateIn(viewModelScope, SharingStarted.Eagerly, app.profile.photo.value)

    /** The photo being taken during setup or on the profile page, saved with the details. */
    val draftPhoto = MutableStateFlow<ByteArray?>(null)

    /** A selfie was taken into [path]: make it small and square; the camera's file is deleted. */
    fun selfieTaken(path: String) = viewModelScope.launch(guard) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.acxelinlabs.hisaabsaathi.data.ProfileStore.selfie(path) }
            ?.let { draftPhoto.value = it }
    }

    /** True while the mic is listening for a setup answer. */
    val answering = MutableStateFlow(false)

    fun speechReady(): Boolean = app.stt.available(lang)

    /**
     * Listens for one answer (name, age, PIN) with the on-device speech pack only: setup
     * answers never go to the phone's online recogniser. [onText] takes what was heard and
     * returns what was understood (just the name, the age…), which is read back; null if nothing.
     * On silence, automatically retries once on real phones so a hesitant worker isn't stuck.
     */
    fun listenForAnswer(onText: (String) -> String?, then: (() -> Unit)? = null, retryOnSilence: Boolean = true) {
        if (answering.value) { app.stt.stop(); app.systemStt.stop(); return }
        if (!canHearSetupAnswer() || isBusy) return
        busy = viewModelScope.launch(guard) {
            openMic()
            val l = lang
            val fake = app.testListener
            val usePack = fake == null && app.stt.available(l)
            answering.value = true
            val heard = try {
                app.earcons.listening(); kotlinx.coroutines.delay(com.acxelinlabs.hisaabsaathi.speech.Earcons.START_MS)
                when {
                    fake != null -> fake().also { app.earcons.heard() }
                    usePack -> app.stt.listen(
                        l, maxSeconds = 10, onLevel = { level.value = it }, onRecorded = { app.earcons.heard() },
                        endSilenceSeconds = com.acxelinlabs.hisaabsaathi.speech.SHORT_END_SILENCE_SECONDS,
                        noSpeechSeconds = com.acxelinlabs.hisaabsaathi.speech.SETUP_NO_SPEECH_SECONDS,
                    )
                    // Before the speech pack is in: Android's own recogniser, on-device only.
                    else -> app.systemStt.listen(l, onLevel = { level.value = it }, onRecorded = { app.earcons.heard() }, noSpeechSeconds = com.acxelinlabs.hisaabsaathi.speech.SETUP_NO_SPEECH_SECONDS)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Heard.Failed(Heard.Kind.ENGINE, e.message ?: e.javaClass.simpleName)
            } finally {
                closeMic(); answering.value = false; level.value = 0f
            }
            if (!isActive) return@launch
            when (heard) {
                is Heard.Text -> {
                    val back = onText(heard.text)
                    if (then == null || back == null) {
                        if (back == null) app.speaker.speak(strings.notUnderstood, lang)
                        else if (back.isNotBlank()) app.speaker.speak(back, lang)
                    } else {
                        // A conversation (name confirm & address questions): read back what was
                        // understood, and only then go on to the next question.
                        if (back.isNotBlank()) app.speaker.speakAndWait(back, lang)
                        busy = null
                        then()
                    }
                }
                Heard.Silence -> {
                    if (retryOnSilence && fake == null) {
                        app.speaker.speakAndWait(strings.heardNothing, lang)
                        busy = null
                        listenForAnswer(onText, then, retryOnSilence = false)
                    } else {
                        app.speaker.speak(strings.heardNothing, lang)
                    }
                }
                is Heard.Failed -> {
                    note("setup answer (${if (usePack || fake != null) "pack" else "phone"}): ${heard.detail}")
                    when {
                        heard.kind == Heard.Kind.MIC -> app.speaker.speak(strings.micFailed, lang)
                        // The phone has no offline model for this language: stop offering it, and
                        // wait for the speech pack (the question is asked again once it is in).
                        !usePack && fake == null -> {
                            phoneCantHear.value = phoneCantHear.value + l
                            val st = app.packs.states.value[Catalog.stt(l).id]
                            app.speaker.speak(if (st is PackState.Downloading) strings.voicePackDownloading((st.fraction * 100).toInt()) else strings.voiceFailed, lang)
                        }
                        else -> app.speaker.speak(strings.voiceFailed, lang)
                    }
                }
            }
        }
    }

    /** Languages the phone's own recogniser turned out not to know offline (this run of the app). */
    val phoneCantHear = MutableStateFlow<Set<Lang>>(emptySet())

    /**
     * Something on the phone can hear a setup answer right now: the speech pack, or Android's own
     * on-device recogniser (Android 12+). Never an online recogniser.
     */
    fun canHearSetupAnswer(l: Lang = lang): Boolean =
        app.testListener != null || app.stt.available(l) || (l !in phoneCantHear.value && app.systemStt.available())

    /** Screen 1 only (saying "Hindi", "Tamil", "English"): works even before a speech pack downloads. */
    fun canHearLanguageChoice(): Boolean =
        app.testListener != null || Lang.entries.any { app.stt.available(it) } || app.systemStt.availableForLanguageChoice()

    private var promptPlayer: android.media.MediaPlayer? = null

    private fun stopPrompt() {
        promptPlayer?.let { runCatching { it.stop(); it.release() } }
        promptPlayer = null
    }

    /**
     * Reads a setup question aloud. A recording bundled with the app is used when there is one
     * (assets/onboarding_audio/<language code>/<key>.mp3, .ogg, .m4a or .wav), so questions are
     * spoken before any download; otherwise the app's own voice, or the phone's.
     */
    fun speakPrompt(key: String, text: String) {
        stopPrompt(); app.speaker.stop()
        if (playAsset("onboarding_audio/${lang.code}", key)) return
        app.speaker.speak(text, lang)
    }

    /**
     * The first setup screen: "Say Hindi, or press 1st Hindi button … Say English, or press 6th
     * English button", each line in its own language. Runs on a background coroutine so tapping
     * any language button or the mic interrupts immediately; once the lines finish, automatically
     * opens the mic when [listenAfter] is true.
     */
    fun playLanguageMenu(onSpokenLanguage: ((Lang) -> Unit)? = null, listenAfter: Boolean = false) {
        stopPrompt(); app.speaker.stop()
        menuJob?.cancel(); menuSpeaking.value = null
        val finishedNaturally = java.util.concurrent.atomic.AtomicBoolean(false)
        if (!playAsset("onboarding_audio", "pick_language", onNaturalComplete = { finishedNaturally.set(true) })) return
        val player = promptPlayer ?: return
        // Follow the recording: the screen shows the line being said and lights up its button.
        menuJob = viewModelScope.launch(guard) {
            try {
                while (promptPlayer === player) {
                    val at = runCatching { player.currentPosition.toLong() }.getOrNull() ?: break
                    menuSpeaking.value = menuSpans.firstOrNull { at in it.second }?.first
                    kotlinx.coroutines.delay(60)
                }
            } finally { menuSpeaking.value = null }
            if (finishedNaturally.get() && listenAfter && onSpokenLanguage != null && canHearLanguageChoice() && !answering.value && !isBusy) {
                listenForLanguage(onSpokenLanguage)
            }
        }
    }

    /**
     * Listens for a spoken language name or number (1..6) on Screen 1. Interrupts the language
     * prompt immediately, records in a background coroutine, and invokes [onChosen] on a match.
     */
    fun listenForLanguage(onChosen: (Lang) -> Unit) {
        if (answering.value) { app.stt.stop(); app.systemStt.stop(); return }
        if (isBusy) return
        if (!canHearLanguageChoice()) {
            stopPrompt(); app.speaker.speak(strings.sayLanguage, lang)
            return
        }
        busy = viewModelScope.launch(guard) {
            openMic()
            val fake = app.testListener
            val readyLang = if (fake == null) Lang.entries.firstOrNull { app.stt.available(it) } else null
            answering.value = true
            val heard = try {
                app.earcons.listening(); kotlinx.coroutines.delay(com.acxelinlabs.hisaabsaathi.speech.Earcons.START_MS)
                when {
                    fake != null -> fake().also { app.earcons.heard() }
                    readyLang != null -> app.stt.listen(readyLang, maxSeconds = 8, onLevel = { level.value = it }, onRecorded = { app.earcons.heard() }, endSilenceSeconds = com.acxelinlabs.hisaabsaathi.speech.SHORT_END_SILENCE_SECONDS)
                    else -> app.systemStt.listenLanguage(lang, onLevel = { level.value = it }, onRecorded = { app.earcons.heard() })
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Heard.Failed(Heard.Kind.ENGINE, e.message ?: e.javaClass.simpleName)
            } finally {
                closeMic(); answering.value = false; level.value = 0f
            }
            if (!isActive) return@launch
            when (heard) {
                is Heard.Text -> {
                    val picked = com.acxelinlabs.hisaabsaathi.core.LanguageChoice.parse(heard.text)
                    if (picked != null) {
                        setLang(picked)
                        busy = null
                        onChosen(picked)
                    } else {
                        app.speaker.speak(strings.notUnderstood, lang)
                    }
                }
                Heard.Silence -> app.speaker.speak(strings.heardNothing, lang)
                is Heard.Failed -> {
                    note("language listen: ${heard.detail}")
                    app.speaker.speak(if (heard.kind == Heard.Kind.MIC) strings.micFailed else strings.sayLanguage, lang)
                }
            }
        }
    }

    /** The language whose line of the spoken menu is being said now; null when quiet. */
    val menuSpeaking = MutableStateFlow<Lang?>(null)
    private var menuJob: kotlinx.coroutines.Job? = null

    /** When each language is said in the menu recording (made with it, pick_language.txt). */
    private val menuSpans: List<Pair<Lang, LongRange>> by lazy {
        runCatching {
            app.assets.open("onboarding_audio/pick_language.txt").bufferedReader().readLines()
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val (code, a, b) = line.trim().split(Regex("\\s+")).takeIf { it.size == 3 } ?: return@mapNotNull null
                    // Light up a little before the line starts and keep it lit through the pause after.
                    Lang.entries.firstOrNull { it.code == code }?.let { it to (a.toLong() - 150)..(b.toLong() + 400) }
                }
        }.getOrDefault(emptyList())
    }

    private val audioTypes = setOf("wav", "mp3", "m4a", "ogg")

    /** Plays the recording [key] (any audio extension) from the app's [dir]; false if there is none. */
    private fun playAsset(dir: String, key: String, onNaturalComplete: (() -> Unit)? = null): Boolean {
        if (app.speaker.micOpen) return true // mic open: stay silent (true = nothing left to say)
        val name = runCatching {
            app.assets.list(dir)?.firstOrNull { it.substringBeforeLast('.') == key && it.substringAfterLast('.').lowercase() in audioTypes }
        }.getOrNull() ?: return false
        fun play(source: android.media.MediaPlayer.() -> Unit): Boolean {
            val mp = android.media.MediaPlayer()
            return runCatching {
                mp.setAudioAttributes(
                    android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build(),
                )
                mp.source()
                mp.setOnCompletionListener {
                    it.release()
                    if (promptPlayer === it) promptPlayer = null
                    onNaturalComplete?.invoke()
                }
                mp.setOnErrorListener { player, _, _ ->
                    runCatching { player.release() }
                    if (promptPlayer === player) promptPlayer = null
                    true
                }
                mp.prepare(); mp.start()
                promptPlayer = mp
            }.onFailure { runCatching { mp.release() } }.isSuccess
        }
        // Played straight from the app package; if the build compressed the file, from a copy.
        return play { app.assets.openFd("$dir/$name").use { fd -> setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) } } ||
            play {
                val copy = java.io.File(app.cacheDir, "prompt-${dir.replace('/', '-')}-$name")
                if (!copy.exists()) app.assets.open("$dir/$name").use { input -> copy.outputStream().use { input.copyTo(it) } }
                setDataSource(copy.path)
            }
    }

    /**
     * Counts screen changes and stops: anything said later by work that began before one (a face being saved, a download that
     * finishes) must check it still belongs to the screen it started on, or it would talk over the next page.
     */
    @Volatile private var screenEpoch = 0

    fun stopSpeaking() {
        screenEpoch++
        askJob?.cancel(); askJob = null
        menuJob?.cancel(); menuJob = null; menuSpeaking.value = null
        stopPrompt(); app.speaker.stop()
        val wasListening = answering.value || confirmListening.value || capture.value == Capture.Listening
        if (confirmListening.value) stopConfirmListening()
        if (wasListening || (isBusy && capture.value !is Capture.Review)) {
            busy?.cancel(); busy = null
            answering.value = false
            confirmListening.value = false
            level.value = 0f
            app.stt.stop(); app.systemStt.stop()
            if (capture.value == Capture.Listening) capture.value = Capture.Idle
        }
    }

    private var askJob: kotlinx.coroutines.Job? = null

    /**
     * Voice first: reads a setup question aloud and, once it has been said, listens for the
     * answer: with the speech pack, or before it is in, Android's own on-device recogniser.
     * Setup answers never go to an online recogniser. If nothing on the phone can listen yet,
     * the question is only read; typing is always there too.
     */
    fun askAndListen(key: String, text: String, onText: (String) -> String?, then: (() -> Unit)? = null) {
        askJob?.cancel()
        if (answering.value) return // already listening for this answer
        if (!canHearSetupAnswer() || isBusy) { speakPrompt(key, text); return }
        askJob = viewModelScope.launch(guard) {
            playPromptAndWait(key, text)
            listenForAnswer(onText, then)
        }
    }

    /** Says [text] and returns once it has been said (setup, between two questions). */
    suspend fun sayAndWait(text: String) { stopPrompt(); app.speaker.speakAndWait(text, lang) }

    /** [speakPrompt], returning once the question has been said. */
    private suspend fun playPromptAndWait(key: String, text: String) {
        stopPrompt(); app.speaker.stop()
        if (app.speaker.micOpen) return
        kotlinx.coroutines.currentCoroutineContext().ensureActive() // a question for a page already left is never started
        val dir = "onboarding_audio/${lang.code}"
        val name = runCatching {
            app.assets.list(dir)?.firstOrNull { it.substringBeforeLast('.') == key && it.substringAfterLast('.').lowercase() in audioTypes }
        }.getOrNull()
        if (name != null) {
            val played = kotlinx.coroutines.withTimeoutOrNull(20_000) {
                kotlinx.coroutines.suspendCancellableCoroutine<Boolean> { cont ->
                    fun startWith(source: android.media.MediaPlayer.() -> Unit): Boolean {
                        val mp = android.media.MediaPlayer()
                        return runCatching {
                            mp.setAudioAttributes(
                                android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANT)
                                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build(),
                            )
                            mp.source()
                            mp.setOnCompletionListener {
                                it.release()
                                if (promptPlayer === it) promptPlayer = null
                                if (cont.isActive) cont.resumeWith(Result.success(true))
                            }
                            mp.setOnErrorListener { player, _, _ ->
                                runCatching { player.release() }
                                if (promptPlayer === player) promptPlayer = null
                                if (cont.isActive) cont.resumeWith(Result.success(false))
                                true
                            }
                            mp.prepare(); mp.start(); promptPlayer = mp
                        }.onFailure { runCatching { mp.release() } }.isSuccess
                    }
                    val ok = startWith {
                        app.assets.openFd("$dir/$name").use { fd -> setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
                    } || startWith {
                        val copy = java.io.File(app.cacheDir, "prompt-${dir.replace('/', '-')}-$name")
                        if (!copy.exists()) app.assets.open("$dir/$name").use { input -> copy.outputStream().use { input.copyTo(it) } }
                        setDataSource(copy.path)
                    }
                    if (!ok && cont.isActive) cont.resumeWith(Result.success(false))
                    cont.invokeOnCancellation { stopPrompt() }
                }
            }
            if (played == true) return
        }
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        app.speaker.speakAndWait(text, lang)
    }

    /**
     * Reads the Aadhaar QR in a photo, on the phone, and fills in the details. The photo file
     * (if it was taken for this) is deleted straight away; only name, age, state, district and
     * PIN are kept. [onDone] gets false if no Aadhaar QR could be read.
     */
    fun readAadhaar(photo: Uri, tempFile: String?, onDone: (Boolean) -> Unit) = viewModelScope.launch(guard) {
        val codes = try { app.qr.read(photo) } finally { tempFile?.let { runCatching { java.io.File(it).delete() } } }
        onDone(useAadhaar(codes))
    }

    /** What the live QR scanner read (the scanner shows nothing else and keeps nothing). */
    fun readAadhaarCode(raw: String, onDone: (Boolean) -> Unit) = viewModelScope.launch(guard) {
        onDone(kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { com.acxelinlabs.hisaabsaathi.core.AadhaarQr.read(raw) }
            ?.let { useAadhaar(listOf(raw)) } ?: false)
    }

    /** Fills name, age, state, district and PIN from the first Aadhaar QR among [codes]; nothing else is kept. */
    private suspend fun useAadhaar(codes: List<String>): Boolean {
        val d = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            codes.firstNotNullOfOrNull { com.acxelinlabs.hisaabsaathi.core.AadhaarQr.read(it) }
        } ?: return false
        // The card's state, if it is one we know; else the one its PIN belongs to.
        val byPin = app.pins.lookup(d.pin) as? com.acxelinlabs.hisaabsaathi.core.PinDirectory.Result.Found
        val state = d.state.takeIf { it in app.pins.states } ?: byPin?.state ?: draft.value.state
        val district = com.acxelinlabs.hisaabsaathi.core.Districts.match(d.district, app.pins.districts(state))
            ?: byPin?.takeIf { it.state == state && it.sure }?.districts?.first() ?: ""
        editDraft { it.copy(name = d.name, age = d.age ?: it.age, state = state, district = district, pin = d.pin.ifEmpty { it.pin }) }
        return true
    }

    /** Settings → Show setup again: starts cleanly from Screen 1 (Language); packs and ledger stay. */
    fun reopenSetup() = viewModelScope.launch(guard) {
        stopSpeaking()
        startDraft()
        app.settings.setSetupStep("")
        app.settings.setSetupDone(0)
    }

    fun download(pack: Pack) = app.packs.download(pack)
    fun deletePack(pack: Pack) = app.packs.delete(pack)
    fun sttPack(): Pack = Catalog.stt(lang)
    fun voicePack(): Pack? = Catalog.voice(lang)

    /** True while generating a PDF, slip image, or backup file so double-taps cannot stack work. */
    val exporting = MutableStateFlow(false)

    private fun shareSafely(files: List<java.io.File>, title: String, mime: String = "application/pdf", targetPackage: String? = null) {
        suppressRelockOnce()
        runCatching { app.exporter.share(files, title, mime = mime, targetPackage = targetPackage) }
            .onFailure { e ->
                note("share-intent: ${e.javaClass.simpleName}: ${e.message}")
                android.widget.Toast.makeText(app, strings.voiceFailed, android.widget.Toast.LENGTH_SHORT).show()
            }
    }

    fun exportPdf(period: QueryPeriod, silence: Boolean = true) {
        if (exporting.value) return
        viewModelScope.launch(guard) {
            if (silence) stopSpeaking()
            exporting.value = true
            try {
                count(Usage.Event.REPORTS)
                val s = strings
                val list = inPeriod(period)
                val owner = app.profile.flow.value.line(lang)
                val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    app.exporter.pdf(s.periodName(period), list, s, owner = owner)
                }
                shareSafely(listOf(file), s.share)
            } finally {
                exporting.value = false
            }
        }
    }

    /** Rendered parchi PNG awaiting confirmation in the preview modal before sharing. */
    val slipPreview = MutableStateFlow<java.io.File?>(null)
    fun dismissSlipPreview() { slipPreview.value = null }

    /** Most recently used distinct contractor/site names for one-tap chips when editing entries. */
    fun recentContractors(limit: Int = 3): List<String> =
        entries.value.mapNotNull { com.acxelinlabs.hisaabsaathi.core.Detail.decode(it.detail).contractor.takeIf(String::isNotBlank) }
            .distinctBy { it.lowercase() }
            .take(limit)

    /** Most recently used distinct expense item labels for one-tap chips when editing expenses. */
    fun recentExpenseItems(limit: Int = 3): List<String> =
        entries.value.filter { it.type == EntryType.EXPENSE }
            .mapNotNull { com.acxelinlabs.hisaabsaathi.core.Detail.decode(it.detail).item.takeIf(String::isNotBlank) }
            .distinctBy { it.lowercase() }
            .take(limit)

    /** Up to [limit] most frequent everyday expenses from the last 30 days for quick repeat on TypeScreen. */
    fun frequentExpenses(list: List<Entry> = entries.value, limit: Int = 3, today: Long = LocalDate.now().toEpochDay()): List<Entry> =
        list.filter { it.type == EntryType.EXPENSE && it.amountPaise > 0 && it.epochDay >= today - 30 }
            .groupBy { e -> "${e.category ?: ExpenseCategory.OTHER}|${e.detail.lowercase()}|${e.amountPaise}" }
            .values
            .sortedWith(compareByDescending<List<Entry>> { it.size }.thenByDescending { it.maxOf { e -> e.createdAtMs } })
            .map { it.first() }
            .take(limit)

    /** Opens the confirmation card pre-filled with a frequent expense for today. */
    fun startQuickExpense(from: Entry) {
        if (isBusy) return
        val draft = DraftEntry(
            type = EntryType.EXPENSE,
            amountPaise = from.amountPaise,
            category = from.category ?: ExpenseCategory.OTHER,
            detail = from.detail,
            dayOffset = 0,
        )
        review(Capture.Review("", listOf(draft), lowConfidence = false, source = "typed"))
    }

    /** Reads aloud the total spent in one expense category for [period]. */
    fun speakCategoryExpense(period: QueryPeriod, category: ExpenseCategory, paise: Long) =
        say(strings.categoryExpenseAnswer(period, category, paise))

    /**
     * One-tap "Same as yesterday" suggestion: returns the most recent work line from the last
     * 7 days when today does not already have a work entry.
     */
    fun repeatWorkSuggestion(list: List<Entry> = entries.value, today: Long = LocalDate.now().toEpochDay()): Entry? {
        if (list.any { it.epochDay == today && it.type == EntryType.WORK }) return null
        return list
            .filter { it.type == EntryType.WORK && it.amountPaise > 0 && it.epochDay in (today - 7) until today }
            .maxByOrNull { it.epochDay * 1_000_000_000L + it.createdAtMs }
    }

    /** Opens the confirmation card pre-filled with a previous work day for today. */
    fun startRepeatWork(from: Entry) {
        if (isBusy) return
        val draft = DraftEntry(
            type = EntryType.WORK,
            amountPaise = from.amountPaise,
            hours = from.hours,
            pieces = from.pieces,
            ratePaise = from.ratePaise,
            detail = from.detail,
            dayOffset = 0,
        )
        review(Capture.Review("", listOf(draft), lowConfidence = false, source = "typed"))
    }

    /** Opens the confirmation card pre-filled to record a contractor paying their owed balance. */
    fun startMarkPaid(contractor: String, duePaise: Long) {
        if (isBusy || duePaise <= 0L) return
        val draft = DraftEntry(
            type = EntryType.PAYMENT,
            amountPaise = duePaise,
            detail = com.acxelinlabs.hisaabsaathi.core.Detail.withContractor("", contractor),
            dayOffset = 0,
        )
        review(Capture.Review("", listOf(draft), lowConfidence = false, source = "typed"))
    }

    /** Returns installed WhatsApp package (`com.whatsapp` or `com.whatsapp.w4b`) if present. */
    fun installedWhatsAppPackage(): String? = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
        runCatching { app.packageManager.getPackageInfo(pkg, 0) }.isSuccess
    }

    /** Reads aloud the totals for one contractor/site within [period] (toggles off if already speaking). */
    fun speakContractorSummary(who: String, period: QueryPeriod) {
        if (isSpeakingNow()) { stopSpeaking(); return }
        val scoped = inPeriod(period).filter { e ->
            val c = com.acxelinlabs.hisaabsaathi.core.Detail.decode(e.detail).contractor
            c.isNotEmpty() && com.acxelinlabs.hisaabsaathi.core.Contractors.matches(c, who)
        }
        say(strings.contractorAnswer(strings.localizeName(who), period, QueryTopic.ALL, Ledger.totals(scoped)))
    }

    /** Generates a WhatsApp-ready parchi PNG for [period] (optionally filtered to one [contractor]) and shows a preview. */
    fun prepareSlipPreview(period: QueryPeriod, contractor: String? = null) {
        if (exporting.value) return
        viewModelScope.launch(guard) {
            exporting.value = true
            try {
                val s = strings
                val list = inPeriod(period).let { base ->
                    if (contractor.isNullOrBlank()) base
                    else base.filter { e ->
                        val c = com.acxelinlabs.hisaabsaathi.core.Detail.decode(e.detail).contractor
                        c.isNotEmpty() && com.acxelinlabs.hisaabsaathi.core.Contractors.matches(c, contractor)
                    }
                }
                val title = if (contractor.isNullOrBlank()) s.periodName(period) else "${s.localizeName(contractor)} · ${s.periodName(period)}"
                val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    app.exporter.slipPng(
                        title, list, s,
                        chainIntact = chainIntact(), owner = app.profile.flow.value.line(lang),
                    )
                }
                slipPreview.value = file
            } finally {
                exporting.value = false
            }
        }
    }

    /** Shares a previewed parchi PNG directly to WhatsApp when [targetPackage] is set, or via Android's share sheet. */
    fun shareSlipFile(file: java.io.File, targetPackage: String? = null) = viewModelScope.launch(guard) {
        count(Usage.Event.REPORTS)
        slipPreview.value = null
        shareSafely(listOf(file), strings.share, mime = "image/png", targetPackage = targetPackage)
    }

    /** Shares a WhatsApp-ready parchi PNG slip for [period] directly. */
    fun shareSlipImage(period: QueryPeriod) = prepareSlipPreview(period)

    fun chainIntact(): Boolean = HashChain.firstBroken(entries.value.sortedBy { it.id }) < 0

    // ---- backup

    /** A copy of every line (the evidence file, with its hashes) to keep somewhere safe. */
    fun saveBackup(silence: Boolean = true) {
        if (exporting.value) return
        viewModelScope.launch(guard) {
            if (silence) stopSpeaking()
            exporting.value = true
            try {
                val all = app.ledger.oldestFirst()
                val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    app.exporter.evidenceJson(all)
                }
                shareSafely(listOf(file), strings.share, mime = "application/json")
            } finally {
                exporting.value = false
            }
        }
    }

    /** Adds the lines from a saved copy; lines already on this phone are not added twice. */
    fun restoreBackup(uri: Uri) = viewModelScope.launch(guard) {
        val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                app.contentResolver.openInputStream(uri)?.use { input ->
                    // Read at most a little over the limit (works on every Android version).
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(64 * 1024)
                    while (out.size() <= MAX_BACKUP_BYTES) { val n = input.read(buf); if (n < 0) break; out.write(buf, 0, n) }
                    if (out.size() > MAX_BACKUP_BYTES) null else out.toByteArray().decodeToString()
                }
            }.getOrNull()
        }
        val lines = text?.let { com.acxelinlabs.hisaabsaathi.export.Exporter.readBackup(it) }
        val message = if (lines == null) strings.restoreFailed else strings.restored(app.ledger.merge(lines))
        android.widget.Toast.makeText(app, message, android.widget.Toast.LENGTH_LONG).show()
        app.speaker.speak(message, lang)
    }

    fun exportEvidence() = viewModelScope.launch(guard) {
        count(Usage.Event.EVIDENCE)
        val s = strings
        val all = app.ledger.oldestFirst()
        val note = if (HashChain.firstBroken(all) < 0) s.recordIntact else s.recordBroken
        val pdf = app.exporter.pdf(s.evidenceTitle, all.reversed(), s, chainNote = note, owner = app.profile.flow.value.line(lang))
        // With every photo: of the lines, and the papers (salary slips, bank statements, loans).
        val papers = photos.value.filter { it.entry == null }.map { java.io.File(it.path) to it.kind.name }
        val pictures = all.mapNotNull { e -> e.attachment?.let { java.io.File(it) }?.takeIf { it.exists() } } + papers.map { it.first }
        suppressRelockOnce()
        app.exporter.share(listOf(pdf, app.exporter.evidenceJson(all, papers)) + pictures.distinct(), s.share)
    }

    private companion object {
        const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
        const val SHARE_ASK_AFTER_DAYS = 3
        const val SHARE_ASK_AFTER_LINES = 3
    }

    override fun onCleared() {
        app.speaker.stop()
    }
}
