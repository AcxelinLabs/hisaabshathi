package com.acxelinlabs.hisaabsaathi

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.acxelinlabs.hisaabsaathi.core.EntryType
import com.acxelinlabs.hisaabsaathi.ui.AppViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * Voice first, end to end with a fake "worker" (what they say, one answer per listen): the app
 * asks for what is missing, reads it back, hears "yes" and saves, without a single tap. And the
 * reminder opens the app listening.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApp::class)
class VoiceFirstTest {
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val vm by lazy { AppViewModel(app) }

    private fun waitUntil(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!ok()) {
            shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(50)); Thread.sleep(10)
            check(System.currentTimeMillis() < end) { "never: $what; still to say: ${TestApp.heard}; capture=${vm.capture.value}" }
        }
    }

    @Before fun ready() { TestApp.heard.clear(); TestApp.micOpenWhenHeard.clear(); waitUntil("settings") { vm.settings.value != null } }
    @After fun quiet() { TestApp.heard.clear() }

    @Test fun piecesWithoutARateAreAskedForThenSavedByYes() {
        // Says the work, is asked the rate, says it, hears it back, says yes.
        // After the rate it asks "paid, part or later?", who will pay and when (money first), then the part of the day (4 follow-ups at most, each once).
        TestApp.heard.addAll(listOf("आज एक सौ बीस पीस बनाए", "पांच रुपये", "बाद में", "रमेश", "कल", "शाम", "हाँ"))
        vm.micTapped()
        waitUntil("saved") { vm.entries.value.isNotEmpty() }
        val e = vm.entries.value.single()
        assertEquals(EntryType.WORK, e.type)
        val shift = com.acxelinlabs.hisaabsaathi.core.Detail.decode(e.detail)
        assertEquals(com.acxelinlabs.hisaabsaathi.core.WorkSlot.EVENING, shift.slot)
        assertEquals(com.acxelinlabs.hisaabsaathi.core.PayState.LATER, shift.pay)
        assertTrue(shift.contractor.isNotBlank())
        assertEquals(java.time.LocalDate.now().plusDays(1).toEpochDay(), shift.payDay)
        assertEquals(120, e.pieces)
        assertEquals(500L, e.ratePaise)
        assertEquals(60_000L, e.amountPaise) // 120 × ₹5, worked out by the app, never by the model
        assertEquals("voice", e.source)
        assertTrue(TestApp.heard.isEmpty())
    }

    @Test fun theAppNeverSpeaksWhileTheMicIsOpen() {
        // Every listen of a whole conversation (entry, questions, yes/no) happens with the app's voice blocked, and it is free again after.
        TestApp.heard.addAll(listOf("आज आठ घंटे काम किया", "पांच सौ", "पूरे मिले", "सुबह", "6 से 2", "हाँ"))
        vm.micTapped()
        waitUntil("saved") { vm.entries.value.size == 2 }
        assertTrue(TestApp.micOpenWhenHeard.size >= 6)
        assertTrue("the voice was not blocked during a listen: ${TestApp.micOpenWhenHeard}", TestApp.micOpenWhenHeard.all { it })
        assertEquals(false, app.speaker.micOpen)
    }

    @Test fun anOpenMicSilencesTheVoiceAndNothingStartsUntilItCloses() {
        app.speaker.micOpen = true
        try {
            // Reported as spoken (no text fallback), but nothing is playing.
            assertTrue(app.speaker.speak("नमस्ते", com.acxelinlabs.hisaabsaathi.core.Lang.HI))
            assertEquals(false, app.speaker.isSpeaking())
            vm.readAloud("नमस्ते")
            assertEquals(false, vm.isSpeakingNow())
        } finally { app.speaker.micOpen = false }
    }

    @Test fun hoursWithoutAnAmountAreAskedFor() {
        // Paid in full: saved as the work and the wage received.
        TestApp.heard.addAll(listOf("आज आठ घंटे काम किया", "पांच सौ", "पूरे मिले", "सुबह", "6 से 2", "हाँ"))
        vm.micTapped()
        waitUntil("saved") { vm.entries.value.size == 2 }
        val e = vm.entries.value.single { it.type == EntryType.WORK }
        assertEquals(8.0, e.hours!!, 0.0)
        assertEquals(50_000L, e.amountPaise)
        assertEquals(50_000L, vm.entries.value.single { it.type == EntryType.PAYMENT }.amountPaise)
    }

    @Test fun earningPaidInPartKeepsTheRestOwedWithADate() {
        // Earned 600, got 300, the rest from Ramesh tomorrow: the work and the part received, 300 owed, collect tomorrow.
        TestApp.heard.addAll(listOf("आज छह सौ रुपये कमाए", "सब्जी बेचना", "तीन सौ मिले", "रमेश", "कल", "सुबह", "हाँ"))
        vm.micTapped()
        waitUntil("saved") { vm.entries.value.size == 2 }
        assertEquals(60_000L, vm.entries.value.single { it.type == EntryType.WORK }.amountPaise)
        assertEquals(30_000L, vm.entries.value.single { it.type == EntryType.PAYMENT }.amountPaise)
        val t = vm.totals(com.acxelinlabs.hisaabsaathi.core.QueryPeriod.DAY)
        assertEquals(30_000L, t.owedPaise)
        assertEquals(30_000L, t.cashInHandPaise)
        val tomorrow = java.time.LocalDate.now().plusDays(1).toEpochDay()
        assertEquals(30_000L, com.acxelinlabs.hisaabsaathi.core.WageDues.duePaise(vm.entries.value, tomorrow..tomorrow))
        assertEquals(0L, com.acxelinlabs.hisaabsaathi.core.WageDues.duePaise(vm.entries.value, tomorrow - 1..tomorrow - 1))
    }

    @Test fun earningPaidLaterIsOwedNotCashInHand() {
        TestApp.heard.addAll(listOf("आज छह सौ रुपये कमाए", "सब्जी बेचना", "बाद में", "रमेश", "कल", "सुबह", "हाँ"))
        vm.micTapped()
        waitUntil("saved") { vm.entries.value.isNotEmpty() }
        assertEquals(EntryType.WORK, vm.entries.value.single().type)
        val t = vm.totals(com.acxelinlabs.hisaabsaathi.core.QueryPeriod.DAY)
        assertEquals(60_000L, t.owedPaise)
        assertEquals(0L, t.cashInHandPaise)
    }

    @Test fun noAnswerLeavesItForTheWorkerAndSavesNothing() {
        TestApp.heard.addAll(listOf("आज एक सौ बीस पीस बनाए", "कुछ नहीं पता"))
        vm.micTapped()
        waitUntil("asked and left") { TestApp.heard.isEmpty() && vm.capture.value is com.acxelinlabs.hisaabsaathi.ui.Capture.Review }
        repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(50)) }
        assertTrue("nothing saved without an amount", vm.entries.value.isEmpty())
        assertEquals(0L, (vm.capture.value as com.acxelinlabs.hisaabsaathi.ui.Capture.Review).drafts.single().amountPaise)
    }

    @Test fun theReminderOpensTheAppListening() {
        // An advance with no name is asked who gave it, then confirmed.
        TestApp.heard.addAll(listOf("तीन सौ एडवांस लिया", "रमेश", "हाँ"))
        vm.requestListen()
        vm.listenFromReminder()
        waitUntil("saved") { vm.entries.value.isNotEmpty() }
        assertEquals(EntryType.ADVANCE, vm.entries.value.single().type)
        assertTrue(com.acxelinlabs.hisaabsaathi.core.Detail.decode(vm.entries.value.single().detail).contractor.isNotBlank())
        assertEquals(30_000L, vm.entries.value.single().amountPaise)
    }

    @Test fun setupReadsTheQuestionThenListensForTheAnswer() {
        // A fresh install: no speech pack yet. The question is said, then the app listens.
        TestApp.heard.add("मेरा नाम रमेश है")
        var name: String? = null
        vm.askAndListen("q_name", "आपका नाम क्या है?", { text -> com.acxelinlabs.hisaabsaathi.core.SpokenDetails.name(text).also { name = it } })
        waitUntil("heard the name") { name != null }
        assertEquals("रमेश", name)
        assertTrue(TestApp.heard.isEmpty())
    }

    @Test fun languageScreenAcceptsSpokenLanguageChoice() {
        TestApp.heard.add("Tamil")
        var picked: com.acxelinlabs.hisaabsaathi.core.Lang? = null
        vm.listenForLanguage { picked = it }
        waitUntil("language picked by voice") { picked == com.acxelinlabs.hisaabsaathi.core.Lang.TA }
        waitUntil("settings updated") { vm.settings.value?.lang == com.acxelinlabs.hisaabsaathi.core.Lang.TA }
        assertTrue(TestApp.heard.isEmpty())
    }
}
