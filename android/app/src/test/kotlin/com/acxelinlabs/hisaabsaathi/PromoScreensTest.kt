package com.acxelinlabs.hisaabsaathi

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.acxelinlabs.hisaabsaathi.core.ExpenseCategory
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.core.QueryPeriod
import com.acxelinlabs.hisaabsaathi.core.Strings
import com.acxelinlabs.hisaabsaathi.ui.MainActivity
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * App screenshots for the promo film, in all six languages (1080x2340, like AppFlowTest).
 * Raju's line is typed (spoken in the film), then ₹90 on food; the Hisaab tab must show
 * Money in pocket ₹210 and Still owed to you ₹300.
 *
 * Not part of the normal `test` run: it is skipped unless PROMO_SCREENS is set, e.g.
 *   $env:PROMO_SCREENS=1; .\gradlew.bat :app:testDebugUnitTest --tests "com.acxelinlabs.hisaabsaathi.PromoScreensTest"
 * PNGs land in app/build/screens/promo/promo-<lang>-NN-<name>.png.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, qualifiers = "w360dp-h780dp-xxhdpi")
class PromoScreensTest {
    val rule = createAndroidComposeRule<MainActivity>()

    /** Skips before the app opens unless asked for; otherwise starts from a new install, as AppFlowTest does. */
    @get:Rule val newInstall: org.junit.rules.RuleChain = org.junit.rules.RuleChain.outerRule(object : org.junit.rules.ExternalResource() {
        override fun before() {
            org.junit.Assume.assumeTrue("set PROMO_SCREENS=1 to draw the promo screenshots", System.getenv("PROMO_SCREENS") != null)
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<TestApp>()
            kotlinx.coroutines.runBlocking {
                app.settings.clear(); app.profile.clear(); app.people.clear(); app.person.value = 0
                // The "Help improve" notice has its own screenshots; keep it off the promo Home.
                app.settings.setShareNoticed()
            }
            TestApp.heard.clear()
        }
        override fun after() {
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<TestApp>()
            kotlinx.coroutines.runBlocking { app.people.clear() }
        }
    }).around(rule)

    @Test fun english() = film(Lang.EN)
    @Test fun hindi() = film(Lang.HI)
    @Test fun tamil() = film(Lang.TA)
    @Test fun telugu() = film(Lang.TE)
    @Test fun kannada() = film(Lang.KN)
    @Test fun odia() = film(Lang.OR)

    private fun film(lang: Lang) {
        val s = Strings(lang)
        fun shot(n: String) = rule.onRoot().captureRoboImage("build/screens/promo/promo-${lang.code}-$n.png")

        // --- setup, as short as it goes: language (06), name, face (08), no address.
        waitFor("Choose your language")
        shot("06-six-languages")
        click(lang.nativeName)
        waitFor(s.qName)
        rule.onNode(hasSetTextAction()).performTextInput("Raju")
        click(s.next)
        waitFor(s.faceTitle)
        shot("08-private-face-lock")
        click(s.no)
        waitFor(s.qAddress)
        click(s.no)
        rule.waitUntil(15_000) { pump(); rule.onAllNodesWithContentDescription(s.tapAndSpeak).fetchSemanticsNodes().isNotEmpty() }

        // --- Raju's line, typed (said in the film). The English film uses the Hindi line too.
        click(s.typeInstead)
        rule.onNode(hasSetTextAction()).performTextInput(RAJU.getValue(lang))
        click(s.next)
        waitFor(s.isThisRight)
        waitFor("₹600")
        waitFor("₹300")
        waitFor("120")
        shot("02-confirm-by-voice")
        click(s.save)
        waitFor(s.saved)
        closeCard(s)

        // --- ₹90 on food, the same way
        click(s.typeInstead)
        rule.onNode(hasSetTextAction()).performTextInput(FOOD.getValue(lang))
        click(s.next)
        waitFor(s.isThisRight)
        waitFor("₹90")
        click(s.save)
        waitFor(s.saved)
        closeCard(s)

        // --- Home: today's card (Income 600, Expenses 90, Advances 300) and the big mic
        waitFor("₹600"); waitFor("₹90"); waitFor("₹300")
        waitFor(s.typeInstead)
        shot("01-talk-and-record")

        // --- a question and its answer
        click(s.typeInstead)
        rule.onNode(hasSetTextAction()).performTextInput(QUESTION.getValue(lang))
        click(s.next)
        waitFor(QUESTION.getValue(lang))
        waitFor("600")
        shot("03-ask-anything")
        closeCard(s)

        // --- Ledger tab
        click(s.tabLedger)
        waitFor(s.categoryName(ExpenseCategory.FOOD))
        shot("04-day-by-day-ledger")

        // --- Hisaab tab, Week: Cash in hand ₹210 (no sale, loan or loan part due here, so it equals the money in pocket), Still owed to you ₹300
        click(s.tabSummary)
        click(s.periodName(QueryPeriod.WEEK))
        waitFor(s.cashInHand)
        waitFor("₹210")
        waitFor("${s.stillOwed} ₹300")
        shot("05-hisaab-and-proof")
        // the same page scrolled down to the share buttons (the film taps "Share slip")
        rule.onAllNodes(androidx.compose.ui.test.hasText(s.shareSlip, substring = true)).onFirst().performScrollTo(); pump()
        shot("05b-share-slip")

        // --- the photo sheet from Home ("What is this a photo of?")
        click(s.tabTalk)
        click(s.scanBill)
        waitFor(s.photoWhat)
        shot("07-scan-bills")
    }

    private fun closeCard(s: Strings) {
        rule.waitUntil(15_000) { pump(); rule.onAllNodesWithContentDescription(s.done).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithContentDescription(s.done).onFirst().performClick()
        pump()
    }

    private fun pump() = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    private fun waitFor(text: String) = try {
        rule.waitUntil(15_000) {
            pump()
            rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
        throw AssertionError("Never saw \"$text\". On screen:\n" + rule.onRoot().printToString(), e)
    }

    /** Clicks once the control is on screen and enabled, preferring an exact label (as AppFlowTest does). */
    private fun click(text: String) {
        val clickable = isEnabled() and hasClickAction()
        var enabled = hasText(text, substring = true) and clickable
        rule.waitUntil(15_000) { pump(); rule.onAllNodes(enabled).fetchSemanticsNodes().isNotEmpty() }
        (hasText(text) and clickable).let { if (rule.onAllNodes(it).fetchSemanticsNodes().isNotEmpty()) enabled = it }
        val node = rule.onAllNodes(enabled).onFirst()
        runCatching { node.performScrollTo() }
        node.performClick()
        pump()
    }

    companion object {
        // playstore-assets/promo/langs.py RAJU[lang][0]; English uses the Hindi line, as the film does.
        private const val RAJU_HI = "आज आठ घंटे काम किया, एक सौ बीस पीस, पांच रुपये रेट... तीन सौ एडवांस लिया।"
        val RAJU = mapOf(
            Lang.EN to RAJU_HI,
            Lang.HI to RAJU_HI,
            Lang.TA to "இன்னைக்கு எட்டு மணி நேரம் வேலை செஞ்சேன், நூத்தி இருபது பீஸ், அஞ்சு ரூபா ரேட்... முன்னூறு அட்வான்ஸ் வாங்கினேன்.",
            Lang.TE to "ఈ రోజు ఎనిమిది గంటలు పని చేశాను, నూట ఇరవై పీస్‌లు, ఐదు రూపాయల రేటు... మూడు వందలు అడ్వాన్స్ తీసుకున్నాను.",
            Lang.KN to "ಇವತ್ತು ಎಂಟು ಗಂಟೆ ಕೆಲಸ ಮಾಡಿದೆ, ನೂರ ಇಪ್ಪತ್ತು ಪೀಸ್, ಐದು ರೂಪಾಯಿ ರೇಟ್... ಮುನ್ನೂರು ಅಡ್ವಾನ್ಸ್ ತಗೊಂಡೆ.",
            Lang.OR to "ଆଜି ଆଠ ଘଣ୍ଟା କାମ କଲି, ଏକ ଶହ କୋଡ଼ିଏ ପିସ୍, ପାଞ୍ଚ ଟଙ୍କା ରେଟ୍... ତିନି ଶହ ଆଡଭାନ୍ସ ନେଲି।",
        )
        /** ₹90 on food in each language (each parses to EXPENSE ₹90, FOOD). */
        val FOOD = mapOf(
            Lang.EN to "spent 90 rupees on food",
            Lang.HI to "खाने पर 90 रुपये खर्च किए",
            Lang.TA to "சாப்பாட்டுக்கு 90 ரூபாய் செலவு செஞ்சேன்",
            Lang.TE to "భోజనానికి 90 రూపాయలు ఖర్చు చేశాను",
            Lang.KN to "ಊಟಕ್ಕೆ 90 ರೂಪಾಯಿ ಖರ್ಚು ಮಾಡಿದೆ",
            Lang.OR to "ଖାଇବା ପାଇଁ 90 ଟଙ୍କା ଖର୍ଚ୍ଚ କଲି",
        )
        /** "How much did I earn this week", as in AppFlowTest. */
        val QUESTION = mapOf(
            Lang.EN to "how much did I earn this week",
            Lang.HI to "इस हफ्ते कितना कमाया",
            Lang.TA to "இந்த வாரம் எவ்வளவு சம்பாதிச்சேன்",
            Lang.TE to "ఈ వారం ఎంత సంపాదించాను",
            Lang.KN to "ಈ ವಾರ ನಾನು ಎಷ್ಟು ದುಡಿದೆ",
            Lang.OR to "ଏହି ସପ୍ତାହରେ କେତେ ରୋଜଗାର ହେଲା",
        )
    }
}
