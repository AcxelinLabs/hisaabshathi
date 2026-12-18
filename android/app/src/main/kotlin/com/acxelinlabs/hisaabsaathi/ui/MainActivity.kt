package com.acxelinlabs.hisaabsaathi.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acxelinlabs.hisaabsaathi.R
import com.acxelinlabs.hisaabsaathi.core.Strings
import java.io.File

class MainActivity : ComponentActivity() {
    // Bind directly to this activity's Application (avoid AndroidViewModelFactory's static singleton in tests).
    private val vm: AppViewModel by viewModels {
        androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind the system bars; each screen pads for them and for the keyboard itself.
        enableEdgeToEdge(statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        if (intent?.getBooleanExtra(EXTRA_LISTEN, false) == true) vm.requestListen()
        sharedImageUri(intent)?.let { vm.receiveSharedImage(it) }
        setContent { Root(vm) }
    }

    /** Back in front: each screen says its guide again. */
    override fun onStart() { super.onStart(); vm.cameBack() }

    /** Leaving focus immediately (app switch swipe, notification shade, another app): stop all speech and mic recording right away. */
    override fun onPause() { super.onPause(); if (!isChangingConfigurations) vm.pauseAudio() }

    /** Leaving the front (the worker left, or the camera opened): stop talking and listening, keep progress. */
    override fun onStop() { super.onStop(); if (!isChangingConfigurations) vm.wentAway() }

    /** Tapped the reminder or shared a UPI screenshot while the app was open. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_LISTEN, false)) vm.requestListen()
        sharedImageUri(intent)?.let { vm.receiveSharedImage(it) }
    }

    private fun sharedImageUri(intent: android.content.Intent?): Uri? {
        if (intent?.action != android.content.Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("image/") != true) return null
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM)
        }
    }

    companion object {
        /** Set by the reminder: open the app listening for today's work. */
        const val EXTRA_LISTEN = "listen"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Root(vm: AppViewModel) {
    val settings = vm.settings.collectAsStateWithLifecycle().value ?: return
    // The welcome, each time the app opens (not again when the phone is turned).
    val app = LocalContext.current.applicationContext as com.acxelinlabs.hisaabsaathi.HisaabApp
    var welcomed by rememberSaveable { mutableStateOf(!app.showWelcome) }
    HisaabTheme(settings.lang, darkTheme = settings.darkMode) {
        if (!welcomed) WelcomeScreen(remember(settings.lang) { Strings(settings.lang) }, quick = !settings.needsSetup) { welcomed = true }
        else Screens(vm, settings)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Screens(vm: AppViewModel, settings: com.acxelinlabs.hisaabsaathi.data.Settings) {
    val s = remember(settings.lang) { Strings(settings.lang) }
    val capture by vm.capture.collectAsStateWithLifecycle()
    val context = LocalContext.current

    if (settings.needsSetup) {
        Onboarding(vm, settings, s)
        return
    }
    // Face lock or multi-person "who is it?": Back can NEVER bypass an active lock screen.
    val whoIsIt by vm.whoIsIt.collectAsStateWithLifecycle()
    if (whoIsIt) {
        BackHandler(enabled = true) { /* locked: must verify face or device lock */ }
        WhoIsItScreen(vm, s)
        return
    }

    // Back where the worker was when the app was last put away.
    // (Never Settings or the profile: the app comes back on Home, the ledger or the summary.)
    val last = settings.lastScreen
    var tab by rememberSaveable { mutableIntStateOf(when (last) { "ledger" -> 1; "summary" -> 2; else -> 0 }) }
    var homeVisit by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showProfile by rememberSaveable { mutableStateOf(false) }
    var typing by rememberSaveable { mutableStateOf(last == "type") }

    // Microphone permission, asked the first time the mic is tapped.
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.micTapped()
    }
    val onMic = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.micTapped() else { vm.suppressRelockOnce(); micPermission.launch(Manifest.permission.RECORD_AUDIO) }
    }
    // Opened from the reminder: Home, and listening straight away.
    val listenAsked by vm.listenRequested.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(listenAsked) {
        if (!listenAsked) return@LaunchedEffect
        tab = 0
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.listenFromReminder() else { vm.listenRequested.value = false; vm.suppressRelockOnce(); micPermission.launch(Manifest.permission.RECORD_AUDIO) }
    }
    // The spoken yes/no on the confirm screen needs the microphone too (the entry may have been typed).
    val answerPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.confirmByVoice()
    }
    val onAnswer = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.confirmByVoice() else { vm.suppressRelockOnce(); answerPermission.launch(Manifest.permission.RECORD_AUDIO) }
    }

    // Camera: the worker first says what the photo is of; the photo goes straight into
    // app-private storage. Kept across the camera app, even if Android closes this one meanwhile.
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingKind by rememberSaveable { mutableStateOf(com.acxelinlabs.hisaabsaathi.core.PhotoKind.BILL.name) }
    var choosingPhoto by rememberSaveable { mutableStateOf(false) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val p = pendingPath
        pendingPath = null
        if (p == null) return@rememberLauncherForActivityResult
        if (taken) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", File(p))
            vm.photoTaken(uri, p, com.acxelinlabs.hisaabsaathi.core.PhotoKind.valueOf(pendingKind))
        } else File(p).delete()
    }
    // The app declares the camera permission (for the QR scanner), so the camera app needs it granted too.
    val takePhoto = rememberWithCamera(s) {
        val file = File(vm.attachmentsDir(), "scan-${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        pendingPath = file.path
        vm.suppressRelockOnce()
        runCatching { camera.launch(uri) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            vm.photoPickedFromGallery(uri, com.acxelinlabs.hisaabsaathi.core.PhotoKind.valueOf(pendingKind))
        }
    }
    val pickFromGallery = {
        vm.suppressRelockOnce()
        runCatching { gallery.launch("image/*") }
    }
    val onScan = { vm.stopSpeaking(); choosingPhoto = true }

    // Voice navigation: "open the ledger", "settings", "today's summary", "take a photo"…
    val navigation by vm.navigation.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(navigation) {
        val to = navigation ?: return@LaunchedEffect
        vm.navigated()
        val screensOff = { showSettings = false; showProfile = false; typing = false }
        when (to) {
            com.acxelinlabs.hisaabsaathi.core.Nav.HOME, com.acxelinlabs.hisaabsaathi.core.Nav.ADD_ENTRY, com.acxelinlabs.hisaabsaathi.core.Nav.ADD_INCOME -> { screensOff(); if (tab != 0) homeVisit++; tab = 0 }
            com.acxelinlabs.hisaabsaathi.core.Nav.LEDGER -> { screensOff(); tab = 1 }
            com.acxelinlabs.hisaabsaathi.core.Nav.TODAY, com.acxelinlabs.hisaabsaathi.core.Nav.SUMMARY -> { screensOff(); tab = 2 }
            com.acxelinlabs.hisaabsaathi.core.Nav.SETTINGS -> { showProfile = false; typing = false; showSettings = true }
            com.acxelinlabs.hisaabsaathi.core.Nav.PROFILE -> { showSettings = false; typing = false; showProfile = true }
            com.acxelinlabs.hisaabsaathi.core.Nav.TYPE -> { showSettings = false; showProfile = false; typing = true }
            com.acxelinlabs.hisaabsaathi.core.Nav.PHOTO -> { screensOff(); tab = 0; choosingPhoto = true }
            else -> Unit // a person: handled by the view model ("who is it?", setup for the new person)
        }
    }
    // The photo choices are said too: "What is this a photo of? Bill, advance slip, …"
    androidx.compose.runtime.LaunchedEffect(choosingPhoto) {
        if (choosingPhoto) vm.speakGuide(s.photoWhat + " " + com.acxelinlabs.hisaabsaathi.core.PhotoKind.entries.joinToString(", ") { s.photoKindName(it) } + ".")
    }
    if (choosingPhoto) PhotoKindDialog(s, onDismiss = { vm.stopSpeaking(); choosingPhoto = false }, onSpeak = { vm.toggleReadAloud(it) }) { k, fromGallery ->
        vm.stopSpeaking()
        choosingPhoto = false
        pendingKind = k.name
        if (fromGallery) pickFromGallery() else takePhoto()
    }

    // Each screen says what is on it and which button does what: on arrival, and each time the
    // app comes back to the front. Not when Home is reached from the confirm or typing screen
    // (they have just said their own piece), nor over something already being said or heard.
    val review = capture as? Capture.Review
    val screen = when {
        review != null -> "review"
        typing -> "type"
        showProfile -> "profile"
        showSettings -> "settings"
        else -> listOf("home", "ledger", "summary")[tab]
    }
    androidx.compose.runtime.LaunchedEffect(screen) {
        if (screen != "review") vm.rememberScreen(if (screen == "settings" || screen == "profile") listOf("home", "ledger", "summary")[tab] else screen)
    }
    val entries by vm.entries.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val muted by vm.muted.collectAsStateWithLifecycle()
    val lastGuideByScreen = remember { mutableMapOf<String, String>() }
    var homeGuideCount by rememberSaveable { mutableIntStateOf(0) }
    val guideFor: (String, Boolean) -> String = { scr, allowPersonal ->
        val usePersonal = scr == "home" && allowPersonal && profile.name.isNotBlank() && (homeGuideCount % 3 == 0)
        if (scr == "home" && allowPersonal) homeGuideCount++
        val next = s.randomGuide(scr, lastGuideByScreen[scr], userName = profile.name, personal = usePersonal)
        lastGuideByScreen[scr] = next
        next
    }
    val comebacks by vm.comebacks.collectAsStateWithLifecycle()
    val availableUpdate by vm.availableUpdate.collectAsStateWithLifecycle()
    var announcedUpdateCode by rememberSaveable { mutableIntStateOf(0) }
    val guided = remember { arrayOf("", "-1") } // screen and comeback last guided
    androidx.compose.runtime.LaunchedEffect(screen, comebacks, availableUpdate?.versionCode) {
        val (lastScreen, lastBack) = guided
        guided[0] = screen; guided[1] = comebacks.toString()
        val returned = lastBack != comebacks.toString()
        val switched = lastScreen.isNotEmpty() && lastScreen != screen
        // Switching screens immediately stops any voice playback or active mic recording so
        // audio never bleeds across screens, and resets speaker mute to unmuted by default.
        // Exception: when switched via a voice command ("open settings"), let the spoken
        // confirmation ("Opening settings.") finish instead of cutting it off mid-sentence.
        val byVoice = vm.justNavigatedByVoice()
        if (switched) {
            vm.unmuteForNewScreen()
            if (screen != "review" && !byVoice) vm.stopSpeaking()
        }
        if (switched && byVoice) return@LaunchedEffect
        if (!returned && screen == "review") return@LaunchedEffect // the read-back says it
        // Home prompt cards (Help improve / Wi-Fi packs) speak their own yes/no prompt.
        if (screen == "home" && (vm.showShareNotice.value || vm.waitingWifiPacksMb() > 0)) return@LaunchedEffect
        kotlinx.coroutines.delay(if (switched) 250 else 500)
        if (!vm.isQuiet()) return@LaunchedEffect
        if (screen != "review" && vm.capture.value != Capture.Idle) return@LaunchedEffect
        val pendingUpdate = availableUpdate
        if (screen == "home" && pendingUpdate != null && announcedUpdateCode != pendingUpdate.versionCode) {
            announcedUpdateCode = pendingUpdate.versionCode
            vm.speakGuide(s.updateAvailableSpoken)
        } else {
            // Returning to the app greets warmly by name again; rapid tab switches only use name every 3rd visit.
            if (returned && screen == "home") homeGuideCount = 0
            vm.speakGuide(guideFor(screen, true))
        }
    }
    // Workers cannot read or press buttons, so each main page starts the conversation itself (after its own guide).
    androidx.compose.runtime.LaunchedEffect(screen) {
        if (screen == "home" || screen == "ledger" || screen == "summary") vm.autoOnPage(screen)
    }
    if (review != null) {
        BackHandler { vm.dismiss() }
        ReviewScreen(vm, review, s, onSpeakAnswer = onAnswer)
        return
    }
    if (typing) {
        BackHandler { vm.stopSpeaking(); typing = false }
        val frequent = remember(entries) { vm.frequentExpenses(entries) }
        TypeScreen(
            s,
            onBack = { vm.stopSpeaking(); typing = false; vm.typedText = "" },
            initial = vm.typedText,
            onChange = { vm.typedText = it },
            onSubmit = { vm.stopSpeaking(); typing = false; vm.typedText = ""; vm.submitText(it) },
            frequentExpenses = frequent,
            onQuickExpense = { e -> vm.stopSpeaking(); typing = false; vm.typedText = ""; vm.startQuickExpense(e) },
            onSpeak = { vm.toggleReadAloud(it) },
        )
        return
    }
    if (showProfile) {
        BackHandler { vm.stopSpeaking(); showProfile = false }
        ProfileScreen(vm, s, onBack = { vm.stopSpeaking(); showProfile = false })
        return
    }
    if (showSettings) {
        BackHandler { vm.stopSpeaking(); showSettings = false }
        SettingsScreen(vm, settings, s, onBack = { vm.stopSpeaking(); showSettings = false })
        return
    }

    val pal = Pal
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        s.appName,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                        color = pal.onBar,
                        lineHeight = 32.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = pal.bar, titleContentColor = pal.onBar, actionIconContentColor = pal.onBar,
                ),
                actions = {
                    // Tap to mute while speaking (shows muted icon) or hear what is on this screen.
                    SpeakerButton(
                        description = if (muted) s.unmuteSpeaker else s.muteSpeaker,
                        tint = pal.onBar,
                        muted = muted,
                    ) { vm.toggleReadAloud(guideFor(screen, false)) }
                    // The worker's photo (or a person sign): opens the profile page.
                    val photo by vm.photo.collectAsStateWithLifecycle()
                    IconButton(onClick = { vm.stopSpeaking(); showProfile = true }) {
                        Avatar(photo, 32.dp, Modifier.semantics { contentDescription = s.profileTitle })
                    }
                    IconButton(onClick = { vm.stopSpeaking(); showSettings = true }) { Icon(Icons.Default.Settings, s.settings) }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = pal.bar) {
                // Pictures that say what is behind each tab: talk (a mic), the khata (a book), the hisaab (₹).
                val tabs = listOf(
                    s.tabTalk to painterResource(R.drawable.ic_mic),
                    s.tabLedger to painterResource(R.drawable.ic_book),
                    s.tabSummary to painterResource(R.drawable.ic_rupee),
                )
                tabs.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = {
                            if (tab != i) {
                                if (vm.capture.value is Capture.Message) vm.dismiss() else vm.stopSpeaking()
                                if (i == 0) homeVisit++
                                tab = i
                            }
                        },
                        icon = { Icon(icon, label) },
                        label = {
                            Text(
                                label,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                color = pal.onBar,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        },
                        colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                            selectedIconColor = pal.onMarigold, indicatorColor = pal.marigold, unselectedIconColor = Color(0xFFB5CDBB),
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> HomeScreen(vm, settings, s, capture, onMic, onScan, onType = { vm.stopSpeaking(); typing = true }, homeVisit = homeVisit)
                    1 -> LedgerScreen(vm, s, onScan, onAddEntry = { vm.stopSpeaking(); homeVisit++; tab = 0; onMic() })
                    else -> SummaryScreen(vm, settings, s)
                }
            }
            if (tab != 0) PageMic(vm, s, if (tab == 1) "ledger" else "summary")
        }
    }

    // Notification permission for the 3 PM / 9 PM reminders (Android 13+), asked once.
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var asked by rememberSaveable { mutableStateOf(false) }
    if (!asked && Build.VERSION.SDK_INT >= 33 && settings.reminders &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            asked = true
            vm.suppressRelockOnce()
            notif.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
