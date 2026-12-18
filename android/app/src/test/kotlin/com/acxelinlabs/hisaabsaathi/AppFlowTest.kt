package com.acxelinlabs.hisaabsaathi

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.printToString
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.core.Strings
import com.acxelinlabs.hisaabsaathi.data.LedgerDb
import com.acxelinlabs.hisaabsaathi.ui.MainActivity
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Same app, but the ledger lives in memory (SQLCipher's native library cannot load on a PC). */
class TestApp : HisaabApp() {
    override fun openDb(): LedgerDb =
        Room.inMemoryDatabaseBuilder(this, LedgerDb::class.java).allowMainThreadQueries().build()

    /** Each person added in a test gets an in-memory ledger of their own too. */
    override fun openPersonDb(id: Int): LedgerDb =
        Room.inMemoryDatabaseBuilder(this, LedgerDb::class.java).allowMainThreadQueries().build()

    /** No network in tests: setup must not start the voice downloads by itself. */
    override val autoDownloadVoice: Boolean = false

    /** Tests start on the app itself; the welcome has its own test. */
    override val showWelcome: Boolean = false

    /** What the worker "says", one answer per listen, while [heard] has any (else no speech engine, as before). */
    override val testListener: (suspend () -> com.acxelinlabs.hisaabsaathi.speech.Heard)?
        get() = if (heard.isEmpty()) null else ({ micOpenWhenHeard += speaker.micOpen; heard.removeFirstOrNull()?.let { com.acxelinlabs.hisaabsaathi.speech.Heard.Text(it) } ?: com.acxelinlabs.hisaabsaathi.speech.Heard.Silence })

    /** What the text reader "sees" on a photo in tests. */
    override suspend fun readPhoto(photo: android.net.Uri): String = fakePhotoText

    /** Where "Use my location" finds the phone in tests (Robolectric's location service is not used). */
    override suspend fun oneLocation(): android.location.Location? = fakeLocation?.let { (la, lo) ->
        android.location.Location("test").apply { latitude = la; longitude = lo; time = System.currentTimeMillis() }
    }

    companion object {
        var fakeLocation: Pair<Double, Double>? = null
        var fakePhotoText: String = ""
        val heard = ArrayDeque<String>()
        /** For each listen: was the app's voice blocked (mic open) at that moment? Must always be true. */
        val micOpenWhenHeard = mutableListOf<Boolean>()
    }
}

/**
 * Drives the real screens, view model and database through one worker's first session:
 * setup, a typed entry, confirmation, the ledger, the summary, a question, the wage check.
 * Voice capture itself needs a phone; here the transcript is typed in.
 * Screenshots are written to app/build/screens.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, qualifiers = "w360dp-h780dp-xxhdpi")
class AppFlowTest {
    val rule = createAndroidComposeRule<MainActivity>()

    /**
     * Each test starts from a new install, before the app opens: settings (and the screen and
     * setup step the app remembers) outlive one test in the same process.
     */
    @get:Rule val newInstall: org.junit.rules.RuleChain = org.junit.rules.RuleChain.outerRule(object : org.junit.rules.ExternalResource() {
        override fun before() {
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<TestApp>()
            kotlinx.coroutines.runBlocking { app.settings.clear(); app.profile.clear(); app.people.clear(); app.person.value = 0 }
        }
        override fun after() {
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<TestApp>()
            kotlinx.coroutines.runBlocking { app.people.clear() }
        }
    }).around(rule)

    private fun shot(name: String) = rule.onRoot().captureRoboImage("build/screens/$name.png")

    /** Background work (settings, database) posts back to the main thread; let it run. */
    private fun pump() = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    private fun waitFor(text: String) = try {
        rule.waitUntil(15_000) {
            pump()
            rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
        throw AssertionError("Never saw \"$text\". On screen:\n" + rule.onRoot().printToString(), e)
    }

    /** Clicks once the control is on screen and enabled (settings are saved in the background). */
    private fun click(text: String) {
        val clickable = androidx.compose.ui.test.isEnabled() and androidx.compose.ui.test.hasClickAction()
        var enabled = hasText(text, substring = true) and clickable
        rule.waitUntil(15_000) { pump(); rule.onAllNodes(enabled).fetchSemanticsNodes().isNotEmpty() }
        // Prefer the control whose label is exactly this text ("हिसाब" tab, not the "हिसाब साथी" title).
        (hasText(text) and clickable).let { if (rule.onAllNodes(it).fetchSemanticsNodes().isNotEmpty()) enabled = it }
        val node = rule.onAllNodes(enabled).onFirst()
        runCatching { node.performScrollTo() } // only works inside scrolling screens
        node.performClick()
        pump()
    }

    /**
     * The whole address by voice: each question is said, the app listens, reads back what it
     * understood and asks the next one. Nothing is tapped after the name.
     */
    @Test fun addressByVoice() {
        org.robolectric.Shadows.shadowOf(rule.activity.application).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        waitFor("Choose your language")
        TestApp.heard.clear()
        // Name → yes confirm → face: no → address: yes → location: no → state → yes → district → yes → PIN: don't know (village is no longer asked).
        TestApp.heard.addAll(listOf("मेरा नाम रमेश है", "हाँ", "नहीं", "हाँ", "नहीं", "मैं ओडिशा में रहता हूँ", "हाँ", "खोरधा", "हाँ", "पता नहीं"))
        try {
            click("हिन्दी")
            waitFor("आपका नाम क्या है?")
            // Name is required: "Skip for now" must not appear on the name screen.
            org.junit.Assert.assertTrue(rule.onAllNodesWithText("अभी छोड़ें").fetchSemanticsNodes().isEmpty())
            // From here on, only the voice — confirms the name and advances automatically.
            rule.waitUntil(60_000) { pump(); Thread.sleep(20); rule.onAllNodesWithContentDescription("मेरी प्रोफ़ाइल").fetchSemanticsNodes().isNotEmpty() }
            val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[com.acxelinlabs.hisaabsaathi.ui.AppViewModel::class.java]
            val p = vm.profile.value
            org.junit.Assert.assertEquals(listOf("रमेश", "Odisha", "Khordha (Khurda)", ""), listOf(p.name, p.state, p.district, p.pin))
        } finally { TestApp.heard.clear() }
    }

    @Test fun firstSession() {
        org.robolectric.shadows.ShadowLog.stream = System.out
        // --- setup. The first screen asks in every language, and each language has a number:
        // "हिंदी के लिए एक दबाइए … For English, press six". Pressing one goes straight on.
        waitFor("Choose your language")
        rule.onNodeWithText("6").assertExists()
        shot("01-language")
        // While the menu is said, the line being said shows in its own script and its button lights up.
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[com.acxelinlabs.hisaabsaathi.ui.AppViewModel::class.java]
        vm.stopSpeaking(); repeat(5) { pump(); Thread.sleep(70) }
        vm.menuSpeaking.value = Lang.TE
        waitFor("తెలుగు కోసం, తెలుగు అని చెప్పండి")
        shot("01a-language-telugu")
        vm.menuSpeaking.value = null
        click("हिन्दी")
        // Setup: language, name (required, no skip), face, then the address, asked and never required.
        waitFor("आपका नाम क्या है?")
        org.junit.Assert.assertTrue(rule.onAllNodesWithText("अभी छोड़ें").fetchSemanticsNodes().isEmpty())
        rule.onNode(hasSetTextAction()).performTextInput("Ramesh Behera")
        shot("01b-name")
        click("आगे बढ़ें")
        // "Shall I remember your face?": asked once, Yes and No the same, nothing chosen. No keeps nothing.
        waitFor("चेहरा याद रखें?")
        shot("01c-face")
        click("नहीं")
        // "Would you like to tell us your address?" Yes → "from your phone's location?" No → the questions.
        waitFor("क्या आप अपना पता बताना चाहेंगे?")
        shot("02-address")
        click("हाँ")
        waitFor("क्या फ़ोन की लोकेशन से पता भर दें?")
        click("नहीं")
        waitFor("आप किस राज्य में रहते हैं?")
        rule.onNode(hasSetTextAction()).performClick(); pump()
        rule.onNode(hasSetTextAction()).performTextInput("odi"); pump()
        waitFor("ओडिशा")
        rule.onAllNodes(hasText("ओडिशा") and androidx.compose.ui.test.hasClickAction() and !hasSetTextAction()).onFirst().performClick(); pump()
        click("आगे बढ़ें")
        waitFor("आपका ज़िला कौन सा है?")
        rule.onNode(hasSetTextAction()).performClick(); pump()
        rule.onNode(hasSetTextAction()).performTextInput("khor"); pump()
        waitFor("खोरधा")
        rule.onAllNodes(hasText("खोरधा") and androidx.compose.ui.test.hasClickAction() and !hasSetTextAction()).onFirst().performClick(); pump()
        click("आगे बढ़ें")
        // The PIN only if they know it; the place so far is shown to check.
        waitFor("पिन कोड पता है?")
        waitFor("खोरधा, ओडिशा")
        rule.onNode(hasSetTextAction()).performTextInput("751002")
        shot("02-place")
        click("चलिए, शुरू करें")

        // --- the profile page, from the photo button at the top of the home screen
        // Setup saves in the background: wait for the home screen before tapping.
        rule.waitUntil(15_000) { pump(); rule.onAllNodesWithContentDescription("मेरी प्रोफ़ाइल").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("मेरी प्रोफ़ाइल").performClick()
        waitFor("Ramesh Behera")
        rule.onNodeWithText("751002").assertExists()
        // Age and village / town are no longer on the profile page.
        org.junit.Assert.assertTrue(rule.onAllNodesWithText("Balianta").fetchSemanticsNodes().isEmpty())
        shot("03c-profile")
        rule.onNodeWithContentDescription("हो गया").performClick()

        // --- home. "Help improve" is on from the start: the first Home says so, once, with a way to turn it off.
        waitFor("आपकी आवाज़ से ऐप बेहतर बनता है")
        rule.onNodeWithText("बंद करें").assertExists()
        shot("04a-share-notice")
        click("ठीक है")
        rule.waitUntil(10_000) { pump(); rule.onAllNodesWithText("आपकी आवाज़ से ऐप बेहतर बनता है").fetchSemanticsNodes().isEmpty() }
        check((rule.activity.application as HisaabApp).settings.let { kotlinx.coroutines.runBlocking { it.flow.first() } }.share == true)
        waitFor("माइक दबाइए और अपनी कमाई या खर्च बताइए")
        shot("04-home-empty")

        // --- mic before the voice pack is downloaded: say so, never "not understood"
        org.robolectric.Shadows.shadowOf(rule.activity.application).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        rule.onNodeWithContentDescription("माइक दबाइए और अपनी कमाई या खर्च बताइए").performClick()
        // The phone's own recogniser has no offline Hindi model: it fails at once with "language unavailable".
        // (after the short "listening" sound: let the clock move on)
        rule.waitUntil(10_000) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50))
            org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer() != null
        }
        org.robolectric.Shadows.shadowOf(org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer()).triggerOnError(13)
        waitFor("आवाज़ पैक नहीं है")
        check(rule.onAllNodesWithText("समझ नहीं आया", substring = true).fetchSemanticsNodes().isEmpty())
        shot("04b-mic-without-voice-pack")
        rule.onNodeWithContentDescription("हो गया").performClick()

        // --- an entry (typed here; spoken on a phone)
        click("लिखकर डालें")
        rule.onNode(hasSetTextAction())
            .performTextInput("आज आठ घंटे काम किया एक सौ बीस पीस पांच रुपये रेट तीन सौ एडवांस लिया")
        click("आगे बढ़ें")
        waitFor("क्या यह सही है?")
        // Each line is a short summary with a big amount; nothing to edit unless asked.
        rule.onNodeWithText("₹600", substring = true).assertIsDisplayed()
        rule.onNodeWithText("₹300", substring = true).assertExists()
        check(rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty()) { "amount boxes should stay folded" }
        rule.onNodeWithText("120 पीस × ₹5, 8 घंटे", substring = true).assertExists()
        shot("05-confirm")
        click("सही है, सेव करें")

        // --- saved: today's card shows income 600, advance 300 (signed "+ ₹…") and cash in hand 300 (the advance; the work is unpaid)
        waitFor("हिसाब में लिख लिया")
        rule.waitUntil(15_000) { pump(); rule.onAllNodesWithText("₹600", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("₹300", substring = true).onFirst().assertExists()
        org.junit.Assert.assertTrue("income and advance are never added into a ₹900", rule.onAllNodesWithText("₹900", substring = true).fetchSemanticsNodes().isEmpty())
        shot("06-home-after-save")
        rule.onNodeWithContentDescription("हो गया").performClick()

        // --- an expense, to prove more than one kind of entry
        click("लिखकर डालें")
        rule.onNode(hasSetTextAction()).performTextInput("सब्जी पर अस्सी रुपये खर्च किए")
        click("आगे बढ़ें")
        waitFor("क्या यह सही है?")
        rule.onNodeWithText("₹80", substring = true).assertExists()
        shot("05b-confirm-expense")
        rule.onNodeWithText("₹80", substring = true).performClick() // the whole line opens it
        rule.onNode(hasSetTextAction() and hasText("80")).assertExists()
        shot("05c-confirm-change")
        rule.onNode(hasSetTextAction() and hasText("80")).performTextReplacement("90")
        click("सही है, सेव करें")
        waitFor("हिसाब में लिख लिया")
        rule.onNodeWithContentDescription("हो गया").performClick()

        // --- a question
        click("लिखकर डालें")
        rule.onNode(hasSetTextAction()).performTextInput("इस हफ्ते कितना कमाया")
        click("आगे बढ़ें")
        waitFor("इस हफ्ते आपने 600 रुपये कमाए")
        shot("07-question-answer")
        rule.onNodeWithContentDescription("हो गया").performClick()

        // --- simple questions always get an answer
        click("लिखकर डालें")
        rule.onNode(hasSetTextAction()).performTextInput("आपका नाम क्या है")
        click("आगे बढ़ें")
        waitFor("मैं हिसाब साथी हूँ")
        shot("07b-name-answer")
        rule.onNodeWithContentDescription("हो गया").performClick()
        click("लिखकर डालें")
        rule.onNode(hasSetTextAction()).performTextInput("एक चुटकुला सुनाओ")
        click("आगे बढ़ें")
        // Not understood: said politely (in a woman's voice), then the four main things the app does.
        waitFor("मैं यह समझ नहीं पाई")
        waitFor("आज का हिसाब")
        rule.onNodeWithContentDescription("हो गया").performClick()

        // --- other tabs
        click("खाता")
        waitFor("खाना")
        shot("08-ledger")
        // Delete a line, then undo (the edit dialog is drawn in EditFormScreenshotTest).
        rule.onAllNodesWithContentDescription("हटाएं").onFirst().performClick(); pump()
        click("हटाएं")
        waitFor("हटा दिया")
        shot("08c-undo")
        click("वापस लाएं")
        waitFor("खाना")
        click("हिसाब")
        waitFor("काम के दिन")
        shot("09-summary")
        // Streamlined Summary: three tabs only, Share slip + Share PDF (no Evidence pack or Set a goal).
        check(rule.onAllNodesWithText("मजदूरी व मदद").fetchSemanticsNodes().isEmpty()) { "three tabs only" }
        rule.onNodeWithText("PDF बनाएं", substring = true).performScrollTo().assertExists()
        check(rule.onAllNodesWithText("लक्ष्य तय करें").fetchSemanticsNodes().isEmpty()) { "no set a goal section" }
        shot("10-summary-share")

        // --- settings, then the same home screen in Odia and English
        rule.onNodeWithContentDescription("सेटिंग").performClick()
        waitFor("ऐप को बेहतर बनाने में मदद")
        shot("11-settings")
        // On from the start: every exchange this session waits to be sent (on Wi-Fi).
        waitFor("भेजने बाकी")
        rule.onNodeWithText("फोन पर बाकी रिकॉर्डिंग हटाएं").performScrollTo()
        shot("11b-settings-help-improve")
        rule.onRoot().performTouchInput { swipeDown() } // back to the top for the language buttons
        // --- a question and its answer in every language (home screen, typed; spoken on a phone)
        val questions = listOf(
            Lang.OR to "ଏହି ସପ୍ତାହରେ କେତେ ରୋଜଗାର ହେଲା",
            Lang.TE to "ఈ వారం ఎంత సంపాదించాను",
            Lang.KN to "ಈ ವಾರ ನಾನು ಎಷ್ಟು ದುಡಿದೆ",
            Lang.TA to "இந்த வாரம் எவ்வளவு சம்பாதிச்சேன்",
            Lang.EN to "how much did I earn this week",
            Lang.HI to "इस हफ्ते कितना कमाया",
        )
        var current = Strings(Lang.HI)
        for ((lang, question) in questions) {
            val s = Strings(lang)
            click(lang.nativeName)
            waitFor(s.settings)
            rule.onNodeWithContentDescription(s.done).performClick()
            click(s.tabTalk)
            waitFor(s.tapAndSpeak)
            shot("20-home-${lang.code}")
            click(s.typeInstead)
            rule.onNode(hasSetTextAction()).performTextInput(question)
            shot("21-typing-${lang.code}")
            click(s.next)
            waitFor("600")
            waitFor(question)
            shot("22-answer-${lang.code}")
            rule.onNodeWithContentDescription(s.done).performClick()
            rule.onNodeWithContentDescription(s.settings).performClick()
            current = s
        }
        // --- a simple question in English, and the other tabs in English
        rule.onNodeWithContentDescription(current.done).performClick()
    }
}
