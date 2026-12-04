package com.acxelin.hisaabsaathi

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.acxelin.hisaabsaathi.core.EntryType
import com.acxelin.hisaabsaathi.core.Nav
import com.acxelin.hisaabsaathi.ui.AppViewModel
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
 * Going anywhere by voice, "how do I…", the polite offer of the four main actions, and several
 * people on one phone, end to end with a fake worker (one answer per listen).
 */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApp::class)
class VoiceNavigationTest {
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val vm by lazy { AppViewModel(app) }

    private fun waitUntil(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!ok()) {
            shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(50)); Thread.sleep(10)
            check(System.currentTimeMillis() < end) { "never: $what; still to say: ${TestApp.heard}; capture=${vm.capture.value}; nav=${vm.navigation.value}; person=${app.person.value}; entries=${vm.entries.value.map { it.type to it.amountPaise }}; people=${vm.people.value}" }
        }
    }

    @Before fun ready() {
        TestApp.heard.clear()
        kotlinx.coroutines.runBlocking { app.people.clear(); app.person.value = 0 }
        waitUntil("settings") { vm.settings.value != null }
    }
    @After fun quiet() { TestApp.heard.clear() }

    @Test fun aCommandOpensTheScreen() {
        TestApp.heard.addAll(listOf("खाता खोलो"))
        vm.micTapped()
        waitUntil("ledger") { vm.navigation.value == Nav.LEDGER }
    }

    @Test fun addIncomeThenANumberIsMoneyReceived() {
        TestApp.heard.addAll(listOf("इनकम जोड़ो", "पांच सौ", "हाँ"))
        vm.micTapped()
        waitUntil("saved") { vm.entries.value.isNotEmpty() }
        val e = vm.entries.value.single()
        assertEquals(EntryType.PAYMENT, e.type)
        assertEquals(50_000L, e.amountPaise)
    }

    @Test fun somethingTheAppCannotDoIsSaidPolitelyThenOneWordGoesThere() {
        TestApp.heard.addAll(listOf("मुझे लोन चाहिए", "खाता"))
        vm.micTapped()
        waitUntil("ledger after the offer") { vm.navigation.value == Nav.LEDGER }
        assertTrue(TestApp.heard.isEmpty())
    }

    @Test fun howDoIIsExplainedAndYesOpensIt() {
        TestApp.heard.addAll(listOf("भाषा कैसे बदलें", "हाँ"))
        vm.micTapped()
        waitUntil("settings opened") { vm.navigation.value == Nav.SETTINGS }
    }

    @Test fun eachPersonHasTheirOwnLedger() {
        // Person 0 saves a line.
        TestApp.heard.addAll(listOf("तीन सौ एडवांस लिया", "हाँ"))
        vm.micTapped()
        waitUntil("first person's line") { vm.entries.value.size == 1 }
        // A second person: their own, empty ledger.
        vm.startAddPerson()
        waitUntil("second person") { app.person.value != 0 && vm.entries.value.isEmpty() }
        val second = app.person.value
        TestApp.heard.addAll(listOf("पांच सौ मजदूरी मिली", "हाँ"))
        vm.micTapped()
        // (Wages received are written as the day's work and the payment: both are this person's.)
        waitUntil("second person's lines") { vm.entries.value.isNotEmpty() && vm.entries.value.all { it.amountPaise == 50_000L } }
        // Back to the first: only their line.
        vm.choosePerson(0)
        waitUntil("first person again") { app.person.value == 0 && vm.entries.value.size == 1 && vm.entries.value.single().amountPaise == 30_000L }
        assertEquals(2, vm.people.value.persons.size)
        assertTrue(vm.people.value.persons.any { it.id == second })
    }
}
