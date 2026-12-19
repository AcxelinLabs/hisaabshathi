package com.acxelinlabs.hisaabsaathi.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.scale
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import com.acxelinlabs.hisaabsaathi.core.PinDirectory
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import com.acxelinlabs.hisaabsaathi.core.Confirm
import com.acxelinlabs.hisaabsaathi.core.PlaceMatch
import com.acxelinlabs.hisaabsaathi.core.PlaceNames
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acxelinlabs.hisaabsaathi.R
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.core.Pin
import com.acxelinlabs.hisaabsaathi.core.Profile
import com.acxelinlabs.hisaabsaathi.core.SpokenDetails
import com.acxelinlabs.hisaabsaathi.core.Strings
import com.acxelinlabs.hisaabsaathi.data.Settings
import com.acxelinlabs.hisaabsaathi.models.Catalog
import com.acxelinlabs.hisaabsaathi.models.PackState
import kotlinx.coroutines.launch
import java.io.File

/**
 * Setup, as short as it can be: language → name → address (asked, never required) → Home.
 * The address is a short conversation: "Would you like to tell us your address?" → yes →
 * "From your phone's location?" → yes fills it in; no asks state, district, village or town,
 * and the PIN code only if they know it. Everything can be said, typed or skipped, or read
 * from an Aadhaar QR.
 * Everything else waits: age and photo are on the profile page; the speech packs download in
 * the background from the language screen on, the smart model on Wi-Fi; "Help improve" is asked
 * once on Home after a few days of use, never during setup.
 */
private enum class Step { LANGUAGE, NAME, FACE, PLACE }

/** The address questions, one at a time. */
private enum class Where { ASK, LOCATION, STATE, DISTRICT, VILLAGE, PIN }

/** Setup questions that are read aloud on arrival: (recording name, text). */
private fun prompt(step: Step, where: Where, s: Strings): Pair<String, String>? = when (step) {
    Step.NAME -> "q_name" to s.qNameSpoken
    Step.FACE -> "q_face" to s.faceAsk
    Step.PLACE -> when (where) {
        Where.ASK -> "q_address" to s.qAddressSpoken
        Where.LOCATION -> "q_location" to s.qLocationSpoken
        Where.STATE -> "q_state" to s.qState
        Where.DISTRICT -> "q_district" to s.qDistrict
        Where.VILLAGE -> "q_village" to s.qVillage
        Where.PIN -> "q_pin_known" to s.qPinIfKnown
    }
    else -> null
}

/** Shorter on-screen heading for each setup step (voice says [prompt] in full). */
private fun screenQuestion(step: Step, where: Where, s: Strings): String = when (step) {
    Step.NAME -> s.qName
    Step.FACE -> s.faceTitle
    Step.PLACE -> when (where) {
        Where.ASK -> s.qAddress
        Where.LOCATION -> s.qLocation
        Where.STATE -> s.qState
        Where.DISTRICT -> s.qDistrict
        Where.VILLAGE -> s.qVillage
        Where.PIN -> s.qPinShort
    }
    else -> s.chooseLanguage
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Onboarding(vm: AppViewModel, settings: Settings, s: Strings) {
    // Back at the step the worker was on when the app was last put away.
    val saved = settings.setupStep.split(':')
    var stepName by rememberSaveable { mutableStateOf(saved[0].takeIf { s0 -> Step.entries.any { it.name == s0 } } ?: Step.LANGUAGE.name) }
    val step = Step.valueOf(stepName)
    var whereName by rememberSaveable { mutableStateOf(saved.getOrNull(1)?.takeIf { w -> Where.entries.any { it.name == w } } ?: Where.ASK.name) }
    val where = Where.valueOf(whereName)
    LaunchedEffect(step, where) { vm.rememberSetupStep("${step.name}:${where.name}") }
    val comebacks by vm.comebacks.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    // After an address answer: where the conversation goes next (null: stay on this question).
    var after by remember { mutableStateOf<(() -> Unit)?>(null) }
    val then: () -> Unit = { after?.let { a -> after = null; a() } }
    var locating by remember { mutableStateOf(false) }
    var awaitingLocationPerm by remember { mutableStateOf(false) }
    var locateJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var gpsConfirmedReady by rememberSaveable { mutableStateOf(false) }
    var faceStarted by rememberSaveable { mutableStateOf(false) }
    /** True after the worker spoke their name and the app is asking "say yes to confirm or no to say it again slowly". */
    var confirmingName by rememberSaveable { mutableStateOf(false) }
    /** Non-null after the worker spoke state/district/village/PIN and the app is asking "say yes to confirm or no to say it again". */
    var confirmingPlace by remember { mutableStateOf<Pair<Where, () -> Unit>?>(null) }
    var chosen by remember { mutableStateOf<Lang?>(null) }
    var askedKey by remember { mutableStateOf("") }

    fun clearTransient() {
        locateJob?.cancel(); locateJob = null
        locating = false
        awaitingLocationPerm = false
        gpsConfirmedReady = false
        after = null
        confirmingName = false
        confirmingPlace = null
        faceStarted = false
        chosen = null
        askedKey = ""
        vm.stopFace()
        vm.stopSpeaking()
    }
    fun go(to: Step) { clearTransient(); stepName = to.name }
    fun goWhere(to: Where) { clearTransient(); whereName = to.name }
    fun back() {
        clearTransient()
        when {
            step == Step.PLACE && where == Where.VILLAGE && vm.draft.value.state.isEmpty() -> whereName = Where.STATE.name
            step == Step.PLACE && where == Where.PIN -> whereName = if (vm.draft.value.state.isEmpty()) Where.STATE.name else Where.DISTRICT.name
            step == Step.PLACE && where == Where.STATE -> whereName = Where.LOCATION.name
            step == Step.PLACE && where != Where.ASK -> whereName = Where.entries[where.ordinal - 1].name
            step == Step.PLACE && vm.faceAsked() -> stepName = Step.NAME.name
            step.ordinal > 0 -> stepName = Step.entries[step.ordinal - 1].name
        }
    }
    fun finish() { clearTransient(); vm.finishOnboarding() }
    // Village / town is no longer asked (kept off the profile): after the district comes the PIN, or the end.
    fun skipVillage() { if (Pin.validPostal(vm.draft.value.pin)) finish() else goWhere(Where.PIN) }
    val draft by vm.draft.collectAsStateWithLifecycle()
    BackHandler(enabled = step != Step.LANGUAGE) { back() }
    // Adding a person by mistake: back on the first screen returns to whoever was using the app.
    val addingFrom by vm.addingFromFlow.collectAsStateWithLifecycle()
    BackHandler(enabled = step == Step.LANGUAGE && addingFrom != null) { vm.cancelAddPerson() }

    var reading by remember { mutableStateOf(false) }
    var qrFailed by rememberSaveable { mutableStateOf(false) }

    // A new phone starts from its own language, if the app has it (the worker still chooses);
    // setup shown again after an update starts from the details already saved.
    // Answers given before the app was put away come back too.
    LaunchedEffect(Unit) { vm.suggestPhoneLanguage(); if (settings.onboarded || settings.setupStep.isNotEmpty()) vm.startDraft() }

    // Voice first: each question is asked aloud and the app then listens for the answer, with the
    // speech pack or, before it is in, the phone's own on-device recogniser. Typing is there too,
    // below. Only if nothing on the phone can listen yet is the question just read; it is asked
    // again, and listened for, once the pack is in.
    val context = LocalContext.current
    val packStates by vm.packStates.collectAsStateWithLifecycle()
    val phoneCantHear by vm.phoneCantHear.collectAsStateWithLifecycle()
    val sttReady = packStates[vm.sttPack().id] is PackState.Ready
    val canHear = remember(settings.lang, sttReady, phoneCantHear) { vm.canHearSetupAnswer() }
    LaunchedEffect(step, where) { if (step != Step.PLACE || where != Where.LOCATION) gpsConfirmedReady = false }
    fun locate() {
        vm.stopSpeaking()
        after = null
        gpsConfirmedReady = false
        locating = true
        locateJob?.cancel()
        locateJob = scope.launch {
            val found = vm.locatePlace()
            locating = false
            // Worker navigated away while waiting for GPS: drop the stale result quietly.
            if (stepName != Step.PLACE.name || whereName != Where.LOCATION.name) return@launch
            val d = vm.draft.value
            if (found != null && d.state.isNotEmpty()) {
                val spokenPlace = PlaceNames.joinPlace(s.lang, village = d.village, district = d.district, state = d.state)
                if (Pin.validPostal(d.pin) || d.district.isNotEmpty()) {
                    // 1-step GPS confirmation: state and district/postal code are filled — confirm once and finish!
                    gpsConfirmedReady = true
                    vm.askAndListen("", "${s.foundPlace(spokenPlace)}. ${s.sayYesNoPrompt}", { heard ->
                        when (Confirm.parse(heard)) {
                            true -> { gpsConfirmedReady = false; after = { finish() }; "" }
                            false -> { gpsConfirmedReady = false; after = { goWhere(Where.STATE) }; "" }
                            null -> null
                        }
                    }, then)
                } else {
                    vm.sayAndWait(s.foundPlace(spokenPlace))
                    if (stepName == Step.PLACE.name && whereName == Where.LOCATION.name) skipVillage()
                }
            } else {
                vm.sayAndWait(s.placeNotFoundAsk)
                if (stepName == Step.PLACE.name && whereName == Where.LOCATION.name) goWhere(Where.STATE)
            }
        }
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        awaitingLocationPerm = false
        if (grants.values.any { it }) locate() else goWhere(Where.STATE)
    }
    fun useLocation() {
        vm.stopSpeaking()
        if (com.acxelinlabs.hisaabsaathi.data.OneLocation.hasPermission(context)) locate()
        else {
            awaitingLocationPerm = true
            locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }
    /** After the name: the face question, once per person (never asked again once answered). */
    fun afterName() { if (vm.faceAsked()) go(Step.PLACE) else go(Step.FACE) }
    fun faceYes() { faceStarted = true }
    LaunchedEffect(step, where) {
        if (step != Step.NAME) confirmingName = false
        if (confirmingPlace?.first != where || step != Step.PLACE) confirmingPlace = null
    }
    // If the speech pack is still downloading when setup moves past Language without an offline
    // phone recogniser, tell the worker once to wait a moment; announce "Voice ready" when done.
    var toldVoiceWait by rememberSaveable { mutableStateOf(false) }
    var wasWaitingForStt by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(settings.lang) {
        toldVoiceWait = false
        wasWaitingForStt = false
    }
    LaunchedEffect(step, settings.lang, canHear, sttReady) {
        val sttState = packStates[vm.sttPack().id]
        if (step != Step.LANGUAGE && !canHear && sttState is PackState.Downloading) {
            wasWaitingForStt = true
            if (!toldVoiceWait) {
                toldVoiceWait = true
                vm.sayAndWait(s.voiceModuleWait)
            }
            // Wait for the download to finish; say how far it is every half minute. The question is asked once it is ready.
            while (true) {
                kotlinx.coroutines.delay(30_000)
                val st = packStates[vm.sttPack().id]
                if (st is PackState.Downloading) vm.sayAndWait(s.voiceModuleWaitAgain((st.fraction * 100).toInt())) else break
            }
        } else if (wasWaitingForStt && sttReady) {
            wasWaitingForStt = false
            vm.sayAndWait(s.voiceReady)
        }
    }

    /** After the village or town: the PIN, unless the location already gave it. */
    fun afterVillage() { if (Pin.validPostal(vm.draft.value.pin)) finish() else goWhere(Where.PIN) }
    fun afterState() { if (vm.draft.value.state.isEmpty()) skipVillage() else goWhere(Where.DISTRICT) }

    lateinit var confirmNameAnswer: (String) -> String?
    lateinit var confirmPlaceAnswer: (String) -> String?
    lateinit var answerFn: (Step, Where) -> (String) -> String?

    fun clearPlaceField(w: Where) {
        when (w) {
            Where.STATE -> vm.setDraftState("")
            Where.DISTRICT -> vm.editDraft { it.copy(district = "") }
            Where.VILLAGE -> vm.editDraft { it.copy(village = "") }
            Where.PIN -> vm.setDraftPin("")
            else -> Unit
        }
    }

    confirmPlaceAnswer = { text ->
        val pending = confirmingPlace
        when {
            pending == null -> answerFn(step, where)(text)
            Confirm.parse(text) == true -> { confirmingPlace = null; after = pending.second; "" }
            Confirm.parse(text) == false -> {
                confirmingPlace = null
                clearPlaceField(pending.first)
                after = { vm.listenForAnswer(answerFn(Step.PLACE, pending.first), then) }
                s.sayAgain
            }
            else -> answerFn(Step.PLACE, pending.first)(text)
        }
    }

    confirmNameAnswer = { text ->
        when (Confirm.parse(text)) {
            true -> { confirmingName = false; after = { afterName() }; "" }
            false -> {
                confirmingName = false
                vm.editDraft { it.copy(name = "") }
                after = { vm.listenForAnswer(answerFn(Step.NAME, where), then) }
                s.sayNameAgainSlowly
            }
            null -> {
                val retry = SpokenDetails.name(text).take(60)
                if (retry.isNotBlank()) {
                    vm.editDraft { it.copy(name = retry) }
                    confirmingName = true
                    after = { vm.listenForAnswer(confirmNameAnswer, then) }
                    s.confirmName(retry)
                } else null
            }
        }
    }

    /** What to do with a spoken answer: keep what was understood and say it back (null: not understood). */
    answerFn = { st, w ->
        when {
            // Speak name → fill box → ask "I heard X. Say yes to confirm or no to say it again slowly" → auto-advance on yes.
            st == Step.NAME -> { text ->
                val n = SpokenDetails.name(text).take(60)
                if (n.isBlank()) null else {
                    vm.editDraft { it.copy(name = n) }
                    confirmingName = true
                    after = { vm.listenForAnswer(confirmNameAnswer, then) }
                    s.confirmName(n)
                }
            }
            // "Shall I remember your face?" by voice: yes opens the camera (the button is there too), no goes on.
            st == Step.FACE -> { text ->
                when (Confirm.parse(text)) {
                    true -> { faceYes(); "" }
                    false -> { vm.faceConsent(false); after = { go(Step.PLACE) }; "" }
                    null -> null
                }
            }
            w == Where.ASK -> { text ->
                when (Confirm.parse(text)) {
                    true -> { after = { goWhere(Where.LOCATION) }; "" }
                    false -> { after = { finish() }; "" }
                    null -> null
                }
            }
            w == Where.LOCATION -> { text ->
                when (Confirm.parse(text)) {
                    true -> { after = { useLocation() }; "" }
                    false -> { after = { goWhere(Where.STATE) }; "" }
                    null -> null
                }
            }
            w == Where.STATE -> { text ->
                val stMatch = PlaceMatch.best(text, vm.pins.states) ?: SpokenDetails.place(text).takeIf { it.isNotBlank() }
                stMatch?.let { stVal ->
                    vm.setDraftState(stVal)
                    confirmingPlace = Where.STATE to { afterState() }
                    after = { vm.listenForAnswer(confirmPlaceAnswer, then) }
                    s.confirmPlace(PlaceNames.display(stVal, s.lang))
                }
            }
            w == Where.DISTRICT -> { text ->
                val dMatch = PlaceMatch.best(text, vm.pins.districts(vm.draft.value.state)) ?: SpokenDetails.place(text).takeIf { it.isNotBlank() }
                dMatch?.let { d ->
                    vm.editDraft { it.copy(district = d) }
                    confirmingPlace = Where.DISTRICT to { skipVillage() }
                    after = { vm.listenForAnswer(confirmPlaceAnswer, then) }
                    s.confirmPlace(PlaceNames.display(d.substringBefore('(').trim(), s.lang))
                }
            }
            w == Where.VILLAGE -> { text ->
                SpokenDetails.place(text).takeIf { it.isNotBlank() }?.let { v ->
                    vm.editDraft { it.copy(village = v) }
                    confirmingPlace = Where.VILLAGE to { afterVillage() }
                    after = { vm.listenForAnswer(confirmPlaceAnswer, then) }
                    s.confirmPlace(v)
                }
            }
            // Read back digit by digit: "7 5 1 0 0 2" (or international postal code) and confirm.
            else -> { text ->
                SpokenDetails.postal(text)?.let { pin ->
                    vm.setDraftPin(pin)
                    confirmingPlace = Where.PIN to { finish() }
                    after = { vm.listenForAnswer(confirmPlaceAnswer, then) }
                    s.confirmPlace(pin.toList().joinToString(" "))
                } ?: if (Confirm.parse(text) == false) { confirmingPlace = null; after = { finish() }; "" } else null
            }
        }
    }
    fun answer(st: Step, w: Where): (String) -> String? = answerFn(st, w)
    fun ask() {
        prompt(step, where, s)?.let { (key, text) ->
            after = null
            if (step == Step.NAME) confirmingName = false
            if (step == Step.PLACE) confirmingPlace = null
            vm.askAndListen(key, text, answer(step, where), then)
        }
    }
    var askedStepMic by rememberSaveable { mutableStateOf(false) }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) ask() }
    // Track the last (step, where, lang, comeback) asked with listening active, so an offline pack
    // finishing in the background never interrupts an in-progress confirmation or GPS lookup.
    // Asked again each time the app comes back to the front.
    LaunchedEffect(step, where, settings.lang, sttReady, comebacks) {
        val (key, text) = prompt(step, where, s) ?: return@LaunchedEffect
        if (locating || awaitingLocationPerm || gpsConfirmedReady || confirmingName || confirmingPlace != null || faceStarted) return@LaunchedEffect
        val hearNow = vm.canHearSetupAnswer()
        val sig = "$step:$where:${settings.lang}:$comebacks:$hearNow"
        if (sig == askedKey) return@LaunchedEffect
        askedKey = sig
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        when {
            !hearNow && packStates[vm.sttPack().id] is PackState.Downloading -> Unit // told to wait above; asked when ready
            !hearNow -> vm.speakPrompt(key, text)
            granted -> ask()
            !askedStepMic -> { askedStepMic = true; vm.speakPrompt(key, text); micPermission.launch(Manifest.permission.RECORD_AUDIO) }
            else -> vm.speakPrompt(key, text)
        }
    }

    // An Aadhaar QR fills in name, age and place at once: straight on to the last address
    // question, where the place it found is shown, to check it.
    val scan = rememberAadhaarScan(vm, s, onReading = { busy -> reading = busy; if (busy) { qrFailed = false } }) { ok ->
        if (ok) { whereName = (if (vm.draft.value.state.isEmpty()) Where.ASK else Where.PIN).name; go(Step.PLACE) } else { qrFailed = true }
    }
    if (scan.open) {
        BackHandler { scan.close() }
        QrScannerScreen(s, accept = { com.acxelinlabs.hisaabsaathi.core.AadhaarQr.read(it) != null }, onCode = scan.onCode, onPickPhoto = { scan.close(); scan.pickPhoto() }, onClose = scan.close)
        return
    }
    // A language was pressed or spoken: on to the name once the choice is saved, so the next
    // question is asked in the language just chosen (downloads start automatically via HisaabApp).
    var askedLangMic by rememberSaveable { mutableStateOf(false) }
    var listenAfterLangPerm by remember { mutableStateOf(false) }
    val langMicPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) return@rememberLauncherForActivityResult
        if (listenAfterLangPerm) {
            listenAfterLangPerm = false
            vm.listenForLanguage { chosen = it }
        } else {
            vm.playLanguageMenu(onSpokenLanguage = { chosen = it }, listenAfter = true)
        }
    }
    val onLangMic = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.listenForLanguage { chosen = it }
        else { listenAfterLangPerm = true; langMicPermission.launch(Manifest.permission.RECORD_AUDIO) }
    }
    // The language menu plays in its own coroutine while buttons and the mic stay immediately
    // responsive; once the spoken lines finish, the mic opens automatically if permitted.
    LaunchedEffect(step, comebacks) {
        if (step == Step.LANGUAGE) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            vm.playLanguageMenu(onSpokenLanguage = { chosen = it }, listenAfter = granted)
            if (!granted && !askedLangMic && vm.canHearLanguageChoice()) {
                askedLangMic = true
                langMicPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
    LaunchedEffect(chosen, settings.lang) {
        val l = chosen ?: return@LaunchedEffect
        if (settings.lang == l) { chosen = null; go(Step.NAME) }
    }

    val pal = Pal
    val dark = step == Step.LANGUAGE
    val onBg = if (dark) Color.White else pal.ink
    Column(Modifier.fillMaxSize().background(if (dark) pal.bar else pal.chalk).systemBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.appName, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, color = onBg, modifier = Modifier.weight(1f))
            // Where the worker is: four dots, the current one filled.
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Step.entries.forEach { st ->
                    Box(Modifier.size(if (st == step) 10.dp else 8.dp).background(
                        if (st.ordinal <= step.ordinal) (if (dark) pal.marigold else pal.ink) else onBg.copy(alpha = 0.25f), CircleShape,
                    ))
                }
            }
        }
        Spacer(Modifier.height(if (dark) 14.dp else 20.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (step) {
                Step.LANGUAGE -> {
                    // The question in every language, each in its own script: readable before any
                    // choice. Voice says natural phrases in each language while buttons and mic stay ready.
                    val speaking by vm.menuSpeaking.collectAsStateWithLifecycle()
                    val listening by vm.answering.collectAsStateWithLifecycle()
                    val shown = speaking ?: settings.lang
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.animation.Crossfade(targetState = shown to (speaking != null), label = "menu line", modifier = Modifier.weight(1f)) { (l, saying) ->
                            Text(if (saying) menuLine(l) else Strings(l).chooseLanguage, fontFamily = fontFor(l), fontSize = 24.sp,
                                fontWeight = FontWeight.Bold, lineHeight = 32.sp, color = Color.White, minLines = 2)
                        }
                        IconButton(onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            vm.playLanguageMenu(onSpokenLanguage = { chosen = it }, listenAfter = granted)
                        }, modifier = Modifier.size(56.dp)) {
                            Icon(painterResource(R.drawable.ic_speaker), s.hearAgain, tint = if (speaking != null) pal.marigold else Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                    // Pressing a number chooses that language and goes straight on.
                    LanguagePicker(vm, settings, onDark = true, numbered = true, lit = speaking) { l -> vm.stopSpeaking(); chosen = l }
                    // Mic right on Screen 1 so the worker can speak their language at any moment; pulses with voice level.
                    val level by vm.level.collectAsStateWithLifecycle()
                    val langHaptic = LocalHapticFeedback.current
                    Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        LiveMicButton(
                            size = 104.dp,
                            listening = listening,
                            thinking = false,
                            level = level,
                            contentDescription = s.speakNow,
                            onClick = { langHaptic.performHapticFeedback(HapticFeedbackType.LongPress); onLangMic() },
                        )
                        Text(
                            if (listening) "${s.listening}\n${s.tapToStop}" else s.sayLanguage,
                            fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
                            color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                Step.NAME -> {
                    Question(s.qName) { ask() }
                    MicAnswer(vm, s, canHear, if (confirmingName) confirmNameAnswer else answer(Step.NAME, where), then)
                    OutlinedTextField(
                        value = draft.name, onValueChange = { v -> vm.stopSpeaking(); confirmingName = false; vm.editDraft { it.copy(name = v.take(60)) } },
                        label = { Text(s.nameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp),
                    )
                    if (confirmingName && draft.name.isNotBlank()) {
                        YesNo(
                            s.yes, s.no,
                            onYes = { confirmingName = false; afterName() },
                            onNo = {
                                confirmingName = false
                                vm.editDraft { it.copy(name = "") }
                                vm.askAndListen("", s.sayNameAgainSlowly, answer(Step.NAME, where), then)
                            },
                        )
                    }
                }
                Step.FACE -> {
                    // The camera asks for its permission when yes is said or pressed.
                    val faceMode by vm.faceMode.collectAsStateWithLifecycle()
                    FaceConsent(vm, s, onDone = { go(Step.PLACE) }, startNow = faceStarted)
                    if (!faceStarted && faceMode == null) {
                        MicAnswer(vm, s, canHear, answer(Step.FACE, where), then, typeHint = false)
                    }
                }
                Step.PLACE -> {
                    // On screen, the question in a few words; the voice says it in full (with "please say yes or no").
                    Question(screenQuestion(step, where, s)) { ask() }
                    when (where) {
                        Where.ASK -> Text(s.addressWhy, fontSize = 17.sp, color = pal.inkSoft, lineHeight = 23.sp)
                        Where.PIN -> Text(s.pinNotNeeded, fontSize = 17.sp, color = pal.inkSoft, lineHeight = 23.sp)
                        else -> Unit
                    }
                    val activePlaceConfirm = confirmingPlace?.takeIf { it.first == where }
                    MicAnswer(vm, s, canHear, if (activePlaceConfirm != null) confirmPlaceAnswer else answer(step, where), then, typeHint = where !in setOf(Where.ASK, Where.LOCATION))
                    when (where) {
                        Where.ASK -> {
                            YesNo(s.yes, s.no, onYes = { goWhere(Where.LOCATION) }, onNo = { finish() })
                            // The address is the only place the Aadhaar scan is offered in setup: it fills in the place too.
                            // For those who carry it: one scan fills in the rest too. Quiet, never pushed.
                            TextButton(onClick = scan.takePhoto, enabled = !reading, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                                Icon(painterResource(R.drawable.ic_camera), null, tint = pal.ink, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(s.fillFromAadhaar, fontSize = 16.sp, lineHeight = 22.sp, color = pal.ink, modifier = Modifier.weight(1f, fill = false))
                            }
                            if (reading) CircularProgressIndicator(color = pal.leaf)
                            if (qrFailed) Text(s.aadhaarFailed, fontSize = 16.sp, color = pal.sindoor)
                        }
                        Where.LOCATION ->
                            when {
                                locating -> Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(color = pal.ink, strokeWidth = 3.dp, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(s.findingPlace, fontSize = 17.sp, color = pal.ink)
                                }
                                gpsConfirmedReady -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Check, null, tint = pal.leaf, modifier = Modifier.size(24.dp))
                                        val label = listOf(PlaceNames.joinPlace(s.lang, village = draft.village, district = draft.district, state = draft.state), draft.pin)
                                            .filter { it.isNotBlank() }.joinToString(" · ")
                                        Text(label, fontSize = 19.sp, color = pal.leaf, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
                                    }
                                    YesNo(s.yes, s.no, onYes = { gpsConfirmedReady = false; finish() }, onNo = { gpsConfirmedReady = false; goWhere(Where.STATE) })
                                }
                                else -> YesNo(s.yes, s.no, onYes = { useLocation() }, onNo = { goWhere(Where.STATE) })
                            }
                        Where.STATE -> PickList(s.stateLabel, draft.state, vm.pins.states, s, display = { PlaceNames.display(it, s.lang) }) { vm.stopSpeaking(); confirmingPlace = null; vm.setDraftState(it) }
                        Where.DISTRICT -> PickList(s.districtLabel, draft.district, vm.pins.districts(draft.state), s, display = { PlaceNames.display(it, s.lang) }) { d -> vm.stopSpeaking(); confirmingPlace = null; vm.editDraft { it.copy(district = d) } }
                        Where.VILLAGE -> OutlinedTextField(
                            value = draft.village, onValueChange = { v -> vm.stopSpeaking(); confirmingPlace = null; vm.editDraft { it.copy(village = v.take(60)) } },
                            label = { Text(s.villageLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(fontSize = 22.sp, color = pal.ink),
                        )
                        Where.PIN -> {
                            OutlinedTextField(
                                value = draft.pin, onValueChange = { vm.stopSpeaking(); confirmingPlace = null; vm.setDraftPin(it) },
                                label = { Text(s.pinLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                                textStyle = TextStyle(fontSize = 26.sp, color = pal.ink, letterSpacing = 2.sp),
                            )
                            if (draft.state.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Check, null, tint = pal.leaf, modifier = Modifier.size(24.dp))
                                Text(PlaceNames.joinPlace(s.lang, draft.village, draft.district, draft.state),
                                    fontSize = 18.sp, color = pal.leaf, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                    if (activePlaceConfirm != null) {
                        YesNo(
                            s.yes, s.no,
                            onYes = { confirmingPlace = null; activePlaceConfirm.second() },
                            onNo = {
                                confirmingPlace = null
                                clearPlaceField(activePlaceConfirm.first)
                                vm.askAndListen("", s.sayAgain, answer(Step.PLACE, activePlaceConfirm.first), then)
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        val onBack: (() -> Unit)? = if (step != Step.LANGUAGE && !reading) ({ back() }) else null
        when (step) {
            // Adding a person: a back arrow here too, to change one's mind and return to the person before.
            Step.LANGUAGE -> SetupButtons(
                s, if (addingFrom != null) ({ vm.cancelAddPerson() }) else null, null, s.next, onBackTint = Color.White,
            ) { vm.stopSpeaking(); vm.setLang(settings.lang); go(Step.NAME) }
            // Name is required: no "Skip for now" button.
            Step.NAME -> SetupButtons(s, onBack, null, s.next, draft.name.isNotBlank()) { confirmingName = false; afterName() }
            // Yes and No are the buttons here; nothing is chosen beforehand.
            Step.FACE -> SetupButtons(s, onBack, null, null)
            Step.PLACE -> when (where) {
                // Yes and No are the buttons on these two.
                Where.ASK, Where.LOCATION -> SetupButtons(s, onBack, null, null)
                Where.STATE -> SetupButtons(s, onBack, { afterState() }, s.next, draft.state.isNotEmpty()) { afterState() }
                Where.DISTRICT -> SetupButtons(s, onBack, { skipVillage() }, s.next, draft.district.isNotEmpty()) { skipVillage() }
                Where.VILLAGE -> SetupButtons(s, onBack, { afterVillage() }, s.next, draft.village.isNotBlank()) { afterVillage() }
                Where.PIN -> SetupButtons(s, onBack, { finish() }.takeUnless { Pin.validPostal(draft.pin) }, s.start, Pin.validPostal(draft.pin), skipLabel = s.dontKnow) { finish() }
            }
        }
    }
}

@Composable
private fun SetupButtons(
    s: Strings,
    onBack: (() -> Unit)?,
    onSkip: (() -> Unit)?,
    nextLabel: String?,
    nextEnabled: Boolean = true,
    onBackTint: Color = Color.Unspecified,
    skipLabel: String = s.skip,
    onNext: () -> Unit = {},
) {
    val p = Pal
    val backTint = if (onBackTint == Color.Unspecified) p.ink else onBackTint
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Keep optional Skip / "I don't know" on its own quiet row above Next so long Indic labels never squeeze Next.
        if (onSkip != null && nextLabel != null) {
            TextButton(
                onClick = onSkip,
                modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) { Text(skipLabel, fontSize = 16.sp, lineHeight = 22.sp, color = p.inkSoft, textAlign = TextAlign.Center) }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) OutlinedButton(
                shape = RoundedCornerShape(10.dp), onClick = onBack,
                modifier = Modifier.widthIn(min = 56.dp).fillMaxHeight().heightIn(min = 52.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, s.cancel, tint = backTint)
            }
            if (onSkip != null && nextLabel == null) {
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.weight(1f, fill = false).heightIn(min = 52.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) { Text(skipLabel, fontSize = 17.sp, lineHeight = 24.sp, color = p.inkSoft, textAlign = TextAlign.Center) }
            }
            if (nextLabel != null) {
                Button(
                    onClick = onNext, enabled = nextEnabled,
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp), shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.marigold, contentColor = p.onMarigold),
                ) {
                    // Forward always has an arrow: "आगे बढ़ें →". Explicit lineHeight keeps descenders (p, g, y) intact.
                    Text(nextLabel, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = p.onMarigold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = p.onMarigold, modifier = Modifier.size(22.dp))
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** What the spoken menu says for each language, as written: natural phrase in each language. */
private fun menuLine(l: Lang): String = when (l) {
    Lang.HI -> "हिंदी के लिए, हिंदी बोलिए"
    Lang.OR -> "ଓଡ଼ିଆ ପାଇଁ, ଓଡ଼ିଆ କୁହନ୍ତୁ"
    Lang.TE -> "తెలుగు కోసం, తెలుగు అని చెప్పండి"
    Lang.KN -> "ಕನ್ನಡಕ್ಕಾಗಿ, ಕನ್ನಡ ಎಂದು ಹೇಳಿ"
    Lang.TA -> "தமிழுக்கு, தமிழ் என்று சொல்லுங்கள்"
    Lang.EN -> "For English language, say English"
}

/** Two equal answers to a yes-or-no question, the yes in marigold. */
@Composable
private fun YesNo(yes: String, no: String, onYes: () -> Unit, onNo: () -> Unit) {
    val p = Pal
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onYes, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp), shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = p.marigold, contentColor = p.onMarigold),
        ) { Text(yes, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, color = p.onMarigold, textAlign = TextAlign.Center) }
        OutlinedButton(
            onClick = onNo, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp), shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(no, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, color = p.ink, textAlign = TextAlign.Center)
        }
    }
}

/** A setup question in large type, with a button to hear it again. */
@Composable
private fun Question(text: String, onHear: () -> Unit) {
    val p = Pal
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp, color = p.ink, modifier = Modifier.weight(1f))
        IconButton(onClick = onHear, modifier = Modifier.size(56.dp)) { Icon(painterResource(R.drawable.ic_speaker), text, tint = p.ink, modifier = Modifier.size(30.dp)) }
    }
}

@Composable
private fun PrivacyNote(s: Strings, onHear: () -> Unit) {
    val p = Pal
    // A plain line, not a warning box: it reassures, it does not alarm.
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Lock, null, tint = p.inkSoft, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(s.detailsPrivacy, fontSize = 15.sp, color = p.inkSoft, lineHeight = 21.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onHear) { Icon(painterResource(R.drawable.ic_speaker), s.hearAgain, tint = p.ink) }
    }
}


/**
 * The main way to answer a setup question: a big round mic, like the one on Home. It listens by
 * itself after the question; a tap listens again (or stops). It shows whenever something on the
 * phone can hear ([canHear]): the speech pack, or the phone's own on-device recogniser. Otherwise,
 * while the pack is still downloading, a quiet line says so; typing works meanwhile.
 */
@Composable
private fun MicAnswer(vm: AppViewModel, s: Strings, canHear: Boolean, onText: (String) -> String?, then: (() -> Unit)? = null, typeHint: Boolean = true) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listening by vm.answering.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val states by vm.packStates.collectAsStateWithLifecycle()
    val stt = states[vm.sttPack().id]
    val p = Pal
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.listenForAnswer(onText, then)
    }
    // Always show the big round mic on every setup screen, pulsing with voice level while listening.
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        LiveMicButton(
            size = 124.dp,
            listening = listening,
            thinking = false,
            level = level,
            contentDescription = s.speakNow,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (!canHear) {
                    vm.ensureSttNow()
                } else {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (granted) vm.listenForAnswer(onText, then) else permission.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
        )
        if (canHear) {
            Text(
                if (listening) "${s.listening}\n${s.tapToStop}" else s.speakNow,
                fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold,
                color = if (listening) p.sindoor else p.ink, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (typeHint) Text(s.orType, fontSize = 14.sp, color = p.inkSoft, modifier = Modifier.padding(top = 12.dp))
        } else if (stt is PackState.Downloading) {
            Column(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(s.gettingVoiceReady((stt.fraction * 100).toInt()), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                LinearProgressIndicator(
                    progress = { stt.fraction },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = p.leaf,
                )
            }
            if (typeHint) Text(s.orType, fontSize = 14.sp, color = p.inkSoft, modifier = Modifier.padding(top = 8.dp))
        } else {
            Text(s.speakNow, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = p.inkSoft, modifier = Modifier.padding(top = 8.dp))
            if (typeHint) Text(s.orType, fontSize = 14.sp, color = p.inkSoft, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/**
 * A clean dropdown: tap to open the list, type to narrow it, tap to choose. [first] (the few
 * districts a PIN may be in) come at the top, in bold, above a line.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickList(
    label: String,
    value: String,
    options: List<String>,
    s: Strings,
    first: List<String> = emptyList(),
    display: (String) -> String = { it },
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    fun close() { open = false; query = ""; focus.clearFocus() }
    val shownValue = if (value.isNotEmpty()) display(value) else ""
    val pal = Pal
    // When there are no preset options (e.g. districts/cities for a region outside India), render a clean freeform box.
    if (options.isEmpty()) {
        OutlinedTextField(
            value = value,
            onValueChange = { onPick(it.take(50)) },
            label = { Text(label) },
            singleLine = true,
            textStyle = TextStyle(fontSize = 18.sp, color = pal.ink),
            modifier = Modifier.fillMaxWidth(),
        )
        return
    }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it; if (!it) query = "" }) {
        OutlinedTextField(
            value = if (open) query else shownValue,
            onValueChange = { query = it.take(50); open = true },
            label = { Text(label) },
            placeholder = { if (shownValue.isNotEmpty()) Text(shownValue, color = pal.inkSoft) },
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            textStyle = TextStyle(fontSize = 18.sp, color = pal.ink),
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryEditable),
        )
        val typed = query.trim()
        fun matches(o: String) = typed.isEmpty() || o.contains(typed, ignoreCase = true) || display(o).contains(typed, ignoreCase = true)
        val top = first.filter(::matches)
        val rest = options.filter { it !in first && matches(it) }
        val exactMatch = typed.isNotEmpty() && (top + rest).any { it.equals(typed, ignoreCase = true) || display(it).equals(typed, ignoreCase = true) }
        ExposedDropdownMenu(expanded = open, onDismissRequest = { close() }) {
            @Composable
            fun item(o: String, bold: Boolean) = DropdownMenuItem(
                text = { Text(display(o), fontSize = 17.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal, color = pal.ink) },
                onClick = { onPick(o); close() },
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
            )
            top.forEach { item(it, bold = true) }
            if (top.isNotEmpty() && rest.isNotEmpty()) HorizontalDivider(color = pal.rule)
            rest.forEach { item(it, bold = false) }
            // Worldwide support: any typed state, region, country or city outside the preset list is always selectable.
            if (typed.isNotEmpty() && !exactMatch) {
                if (top.isNotEmpty() || rest.isNotEmpty()) HorizontalDivider(color = pal.rule)
                DropdownMenuItem(
                    text = { Text(typed, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = pal.leaf) },
                    onClick = { onPick(typed); close() },
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

/**
 * Where the worker works, with as little on screen as possible: the PIN box, and one line
 * saying what it found. State and district show only when the PIN does not settle them (not
 * found, several districts) or the worker taps Change or "No PIN?". Never blocks.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlaceFields(vm: AppViewModel, draft: Profile, s: Strings, spoken: Boolean = false) {
    val result = remember(draft.pin) { vm.pins.lookup(draft.pin) }
    val found = result as? PinDirectory.Result.Found
    var picking by rememberSaveable { mutableStateOf(false) }
    val pal = Pal
    OutlinedTextField(
        value = draft.pin, onValueChange = vm::setDraftPin,
        label = { Text(s.pinLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        textStyle = TextStyle(fontSize = 26.sp, color = pal.ink, letterSpacing = 2.sp),
        isError = draft.pin.isNotEmpty() && !Pin.validPostal(draft.pin) && draft.pin.length >= 6,
    )
    val settled = found != null && found.state == draft.state && draft.district in found.districts
    val worldSettled = !settled && draft.state.isNotEmpty() && draft.state !in vm.pins.states
    when {
        settled || worldSettled -> Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Check, null, tint = pal.leaf, modifier = Modifier.size(24.dp))
            Text(PlaceNames.joinPlace(s.lang, village = draft.village, district = draft.district, state = draft.state), fontSize = 18.sp, color = pal.leaf, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp).weight(1f))
            if (!picking) TextButton(onClick = { picking = true }, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                Text(s.change, fontSize = 16.sp, lineHeight = 22.sp, color = pal.ink)
            }
        }
        draft.pin.isEmpty() -> Unit
        found != null && draft.state.isNotEmpty() && found.state != draft.state -> Text(s.pinOtherState, fontSize = 16.sp, color = pal.noticeInk)
        found != null -> Text(s.pinManyDistricts, fontSize = 16.sp, color = pal.noticeInk)
        Pin.validPostal(draft.pin) && !Pin.valid(draft.pin) -> Unit
        result == PinDirectory.Result.Unknown -> Text(s.pinNotFound, fontSize = 16.sp, color = pal.noticeInk)
        draft.pin.length == 6 && draft.pin.all(Char::isDigit) -> Text(s.pinBadFormat, fontSize = 16.sp, color = pal.sindoor)
        else -> Unit
    }
    val needLists = picking || (!settled && !worldSettled && (Pin.validPostal(draft.pin) || draft.state.isNotEmpty()))
    if (needLists) {
        PickList(s.stateLabel, draft.state, vm.pins.states, s, display = { PlaceNames.display(it, s.lang) }) { vm.setDraftState(it) }
        if (draft.state.isNotEmpty()) {
            val likely = found?.takeIf { it.state == draft.state && it.districts.size > 1 }?.districts.orEmpty()
            PickList(s.districtLabel, draft.district, vm.pins.districts(draft.state), s, first = likely, display = { PlaceNames.display(it, s.lang) }) { d -> vm.editDraft { it.copy(district = d) } }
        }
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LocationButton(vm, s)
        if (!needLists && !settled) TextButton(onClick = { picking = true }, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
            Text(s.noPin, fontSize = 16.sp, lineHeight = 22.sp, color = pal.ink)
        }
    }
}

/**
 * "Use my location" (optional): asks for approximate location once, then fills in the nearest PIN,
 * state and district on the phone. The location is not kept and never changes the language.
 */
@Composable
private fun LocationButton(vm: AppViewModel, s: Strings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var finding by remember { mutableStateOf(false) }
    var outcome by rememberSaveable { mutableStateOf<Boolean?>(null) } // true: filled in; false: not found
    fun locate() {
        finding = true
        scope.launch { outcome = vm.locatePlace() != null; finding = false }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) locate() else outcome = false
    }
    val pal = Pal
    Column {
        TextButton(
            onClick = {
                if (com.acxelinlabs.hisaabsaathi.data.OneLocation.hasPermission(context)) locate()
                else {
                    vm.suppressRelockOnce()
                    permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
            },
            enabled = !finding, modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        ) {
            if (finding) CircularProgressIndicator(color = pal.ink, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            else Icon(Icons.Default.LocationOn, null, tint = pal.ink, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (finding) s.findingPlace else s.useLocation, fontSize = 16.sp, lineHeight = 22.sp, color = pal.ink, modifier = Modifier.weight(1f, fill = false))
        }
        when (outcome) {
            true -> Text(s.locationCheckPin, fontSize = 15.sp, color = pal.noticeInk)
            false -> Text(s.locationNotFound, fontSize = 15.sp, color = pal.noticeInk)
            null -> Unit
        }
    }
}

@Composable
internal fun DetailsForm(vm: AppViewModel, draft: Profile, s: Strings) {
    val pal = Pal
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = draft.name, onValueChange = { v -> vm.editDraft { it.copy(name = v.take(60)) } },
            label = { Text(s.nameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(fontSize = 18.sp, color = pal.ink),
        )
        // Age and village / town are not asked or shown any more: name and place (state, district, PIN) are enough.
        PlaceFields(vm, draft, s)
    }
}

/**
 * Aadhaar QR → details. [takePhoto] opens the app's own live QR scanner (camera view with four
 * corner brackets; read on the phone); the caller shows [QrScannerScreen] while [open] is true.
 * [pickPhoto] reads a saved image (e-Aadhaar). Nothing but name, age, state, district and PIN is kept.
 */
internal class AadhaarScan(
    val takePhoto: () -> Unit,
    val pickPhoto: () -> Unit,
    val open: Boolean,
    val close: () -> Unit,
    val onCode: (String) -> Unit,
)

@Composable
internal fun rememberAadhaarScan(vm: AppViewModel, s: Strings, onReading: (Boolean) -> Unit, onResult: (Boolean) -> Unit): AadhaarScan {
    var open by rememberSaveable { mutableStateOf(false) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            onReading(true)
            vm.readAadhaar(uri, null) { ok -> onReading(false); onResult(ok) }
        }
    }
    val startScanner = rememberWithCamera(s) { vm.stopSpeaking(); open = true }
    return AadhaarScan(
        takePhoto = { vm.stopSpeaking(); startScanner() },
        pickPhoto = { vm.stopSpeaking(); vm.suppressRelockOnce(); runCatching { gallery.launch("image/*") } },
        open = open,
        close = { open = false },
        onCode = { raw ->
            open = false
            onReading(true)
            vm.readAadhaarCode(raw) { ok -> onReading(false); onResult(ok) }
        },
    )
}

/** Settings → My details: change the details, or fill them from the Aadhaar QR. */
@Composable
fun DetailsEditScreen(vm: AppViewModel, s: Strings, onDone: () -> Unit) {
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.stopSpeaking() } }
    val draft by vm.draft.collectAsStateWithLifecycle()
    var reading by remember { mutableStateOf(false) }
    var qrFailed by remember { mutableStateOf(false) }
    val scan = rememberAadhaarScan(vm, s, onReading = { busy -> reading = busy; if (busy) { qrFailed = false } }) { ok -> qrFailed = !ok }
    if (scan.open) {
        BackHandler { scan.close() }
        QrScannerScreen(s, accept = { com.acxelinlabs.hisaabsaathi.core.AadhaarQr.read(it) != null }, onCode = scan.onCode, onPickPhoto = { scan.close(); scan.pickPhoto() }, onClose = scan.close)
        return
    }
    val pal = Pal
    Column(Modifier.fillMaxSize().background(pal.bar).systemBarsPadding().background(pal.chalk).imePadding()) {
        Row(Modifier.fillMaxWidth().background(pal.bar).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, s.cancel, tint = pal.onBar) }
            Text(s.myDetails, color = pal.onBar, fontSize = 20.sp, modifier = Modifier.weight(1f))
            SpeakerButton(s.listen, tint = pal.onBar) { vm.toggleSpeakPrompt("details_privacy", s.detailsPrivacy) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PrivacyNote(s, onHear = { vm.toggleSpeakPrompt("details_privacy", s.detailsPrivacy) })
            val photo by vm.draftPhoto.collectAsStateWithLifecycle()
            val takeSelfie = rememberSelfie(vm, s)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Avatar(photo, 96.dp)
                Spacer(Modifier.width(16.dp))
                OutlinedButton(
                    shape = RoundedCornerShape(10.dp), onClick = takeSelfie,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_camera), null, tint = pal.ink, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (photo == null) s.openCamera else s.takeAgain, fontSize = 16.sp, lineHeight = 22.sp, color = pal.ink, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
                }
            }
            OutlinedButton(
                shape = RoundedCornerShape(10.dp), onClick = scan.takePhoto, enabled = !reading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Icon(painterResource(R.drawable.ic_camera), null, tint = pal.ink, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(s.scanAadhaar, fontSize = 17.sp, lineHeight = 24.sp, color = pal.ink, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
            }
            OutlinedButton(
                onClick = scan.pickPhoto, enabled = !reading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(s.choosePhoto, fontSize = 16.sp, lineHeight = 24.sp, color = pal.ink, textAlign = TextAlign.Center)
            }
            if (reading) CircularProgressIndicator(color = pal.leaf)
            if (qrFailed) Text(s.aadhaarFailed, fontSize = 15.sp, color = pal.sindoor)
            DetailsForm(vm, draft, s)
        }
        Button(
            onClick = { vm.saveDraft(); onDone() },
            enabled = true,
            modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = pal.marigold, contentColor = pal.onMarigold),
        ) { Text(s.done, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = pal.onMarigold, textAlign = TextAlign.Center) }
    }
}

/** The camera, asking for the front lens (most phones honour it); the photo goes to [AppViewModel.selfieTaken]. */
private class TakeSelfie : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: android.content.Context, input: Uri): android.content.Intent =
        super.createIntent(context, input)
            .putExtra("android.intent.extras.CAMERA_FACING", 1)
            .putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
            .putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
}

@Composable
internal fun rememberSelfie(vm: AppViewModel, s: Strings): () -> Unit {
    val context = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(TakeSelfie()) { taken ->
        val path = pending
        pending = null
        if (path != null) { if (taken) vm.selfieTaken(path) else runCatching { File(path).delete() } }
    }
    return rememberWithCamera(s) {
        val file = File(File(context.cacheDir, "scans").apply { mkdirs() }, "selfie-${System.currentTimeMillis()}.jpg")
        pending = file.path
        vm.suppressRelockOnce()
        runCatching { camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", file)) }
    }
}

/** The worker's photo in a circle, or a plain person sign when there is none. */
@Composable
internal fun Avatar(jpeg: ByteArray?, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val image = remember(jpeg) {
        jpeg?.let { runCatching { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
    }
    val shape = androidx.compose.foundation.shape.CircleShape
    if (image != null) {
        androidx.compose.foundation.Image(
            bitmap = image, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = modifier.size(size).clip(shape),
        )
    } else {
        androidx.compose.foundation.layout.Box(modifier.size(size).clip(shape).background(Pal.inkWash), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Person, null, tint = Pal.inkSoft, modifier = Modifier.size(size * 0.6f))
        }
    }
}

/**
 * The worker's profile, from the photo button on the home screen: photo, name, age, state,
 * district and PIN, all kept only on this phone. Edit changes them (or the photo, or fills them
 * from the Aadhaar QR).
 */
@Composable
fun ProfileScreen(vm: AppViewModel, s: Strings, onBack: () -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    if (editing) {
        BackHandler { editing = false }
        DetailsEditScreen(vm, s, onDone = { editing = false })
        return
    }
    val p by vm.profile.collectAsStateWithLifecycle()
    val photo by vm.photo.collectAsStateWithLifecycle()
    val muted by vm.muted.collectAsStateWithLifecycle()
    val pal = Pal
    Column(Modifier.fillMaxSize().background(pal.bar).systemBarsPadding().background(pal.chalk)) {
        Row(Modifier.fillMaxWidth().background(pal.bar).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, s.done, tint = pal.onBar) }
            Text(s.profileTitle, color = pal.onBar, fontSize = 20.sp, modifier = Modifier.weight(1f))
            SpeakerButton(if (muted) s.unmuteSpeaker else s.muteSpeaker, tint = pal.onBar, muted = muted) {
                vm.toggleReadAloud(s.randomGuide("profile"))
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Avatar(photo, 150.dp)
            Text(if (p.name.isBlank()) s.notGiven else SpokenDetails.name(p.name), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = pal.ink, textAlign = TextAlign.Center)
            val profileRows = buildList {
                if (p.state.isNotBlank()) add(s.workState to PlaceNames.display(p.state, s.lang))
                if (p.district.isNotBlank()) add(s.districtLabel to PlaceNames.display(p.district, s.lang))
                if (p.pin.isNotBlank()) add(s.pinLabel to p.pin)
            }
            if (profileRows.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().background(pal.paper, RoundedCornerShape(12.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((label, value) in profileRows) ProfileLine(label, value)
                }
            }
            PrivacyNote(s, onHear = { vm.toggleSpeakPrompt("details_privacy", s.detailsPrivacy) })
            // The face kept for "who is it?": the worker can delete it at any time, or keep one later.
            androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.stopFace(); vm.stopSpeaking() } }
            FaceDuplicatePrompt(vm, s)
            val hasFace by vm.hasFace.collectAsStateWithLifecycle()
            val faceMode by vm.faceMode.collectAsStateWithLifecycle()
            val enrollStep by vm.faceEnrollProgress.collectAsStateWithLifecycle()
            val packStates by vm.packStates.collectAsStateWithLifecycle()
            val facePackState = packStates[vm.facePack.id]
            if (faceMode == AppViewModel.FaceMode.ENROLL) {
                FaceCamera(vm, Modifier.fillMaxWidth().aspectRatio(3f / 4f))
                if (facePackState is com.acxelinlabs.hisaabsaathi.models.PackState.Downloading) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { facePackState.fraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = pal.leaf,
                    )
                    Text("${s.faceGettingReady} ${(facePackState.fraction * 100).toInt()}%", fontSize = 15.sp, color = pal.inkSoft)
                } else {
                    Text(if (enrollStep > 0) s.faceEnrollStep(enrollStep, 3) else s.faceLook, fontSize = 17.sp, color = pal.inkSoft)
                }
                OutlinedButton(
                    onClick = { vm.stopFace() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(s.cancel, fontSize = 17.sp, lineHeight = 24.sp, color = pal.ink, textAlign = TextAlign.Center)
                }
            } else {
                val keepFace = rememberWithCamera(s, onDenied = { vm.readAloud(s.cameraNeeded) }) { vm.startFaceEnroll() }
                val autoFaceEnroll by vm.autoFaceEnroll.collectAsStateWithLifecycle()
                androidx.compose.runtime.LaunchedEffect(autoFaceEnroll) {
                    if (autoFaceEnroll) {
                        vm.consumeAutoFaceEnroll()
                        if (!hasFace) keepFace()
                    }
                }
                OutlinedButton(
                    onClick = { if (hasFace) vm.forgetFace() else keepFace() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(if (hasFace) s.forgetFace else s.rememberFace, fontSize = 17.sp, lineHeight = 24.sp, color = pal.ink, textAlign = TextAlign.Center)
                }
            }
            val people by vm.people.collectAsStateWithLifecycle()
            var confirmRemove by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { vm.stopSpeaking(); vm.whoIsIt.value = true }, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = pal.secondaryBtn, contentColor = Color.White),
                ) {
                    Text(s.switchPerson, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = Color.White, textAlign = TextAlign.Center)
                }
                Button(
                    onClick = { vm.stopSpeaking(); vm.startAddPerson() }, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = pal.primaryBtn, contentColor = Color.White),
                ) {
                    Text(s.addPerson, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = Color.White, textAlign = TextAlign.Center)
                }
            }
            if (people.persons.size > 1) {
                TextButton(onClick = { confirmRemove = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(s.removePerson, fontSize = 16.sp, lineHeight = 22.sp, color = pal.sindoor)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (confirmRemove) {
                val who = p.name.ifBlank { s.notGiven }
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirmRemove = false },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.removePerson, modifier = Modifier.weight(1f))
                            SpeakerButton(s.listen) { vm.toggleReadAloud(s.removePersonConfirm(who)) }
                        }
                    },
                    text = { Text(s.removePersonConfirm(who)) },
                    confirmButton = {
                        TextButton(onClick = { confirmRemove = false; vm.removeCurrentPerson(); onBack() }, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.delete, color = pal.sindoor) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmRemove = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(s.cancel) }
                    },
                )
            }
        }
        Button(
            onClick = { vm.startDraft(); editing = true },
            modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 56.dp), shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = pal.marigold, contentColor = pal.onMarigold),
        ) {
            Icon(Icons.Default.Edit, null, tint = pal.onMarigold)
            Spacer(Modifier.width(8.dp))
            Text(s.changeDetails, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = pal.onMarigold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
private fun ProfileLine(label: String, value: String) {
    val pal = Pal
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 16.sp, color = pal.inkSoft, modifier = Modifier.weight(1f))
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = pal.ink, textAlign = TextAlign.End, modifier = Modifier.weight(1.4f))
    }
}
