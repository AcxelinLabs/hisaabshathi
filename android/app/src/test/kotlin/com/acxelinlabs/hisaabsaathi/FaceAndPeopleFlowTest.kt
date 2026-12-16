package com.acxelinlabs.hisaabsaathi

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.core.Profile
import com.acxelinlabs.hisaabsaathi.ui.AppViewModel
import com.acxelinlabs.hisaabsaathi.ui.Capture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.Duration

/**
 * Face recognition, consent, reminders and multi-person separation end to end in AppViewModel.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = TestApp::class)
class FaceAndPeopleFlowTest {
    private val app = ApplicationProvider.getApplicationContext<TestApp>()

    private fun waitUntil(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 15_000
        while (!ok()) {
            shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            Thread.sleep(10)
            check(System.currentTimeMillis() < end) { "timed out waiting for: $what" }
        }
    }

    @Before fun reset() {
        TestApp.heard.clear()
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            // Each Robolectric test gets an isolated DataStore; read once so onCreate's write settles.
            kotlinx.coroutines.withTimeout(5_000) { app.settings.flow.first() }
            kotlinx.coroutines.withTimeout(5_000) { app.people.clear() }
            app.person.value = 0
            kotlinx.coroutines.withTimeout(5_000) { app.profileOf(0).clear() }
        }
        File(app.filesDir, "attachments").deleteRecursively()
    }

    @After fun cleanup() { TestApp.heard.clear() }

    @Test fun singlePersonNeverShowsWhoIsIt() {
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            app.settings.setOnboarded(true)
            app.settings.setSetupDone(com.acxelinlabs.hisaabsaathi.data.Settings.SETUP_VERSION)
        }
        val vm = AppViewModel(app)
        waitUntil("settings loaded") { vm.settings.value != null }
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
        assertFalse(vm.whoIsIt.value)
    }

    @Test fun reminderDoesNotGetBlockedByWhoIsIt() {
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            app.settings.setOnboarded(true)
            app.settings.setSetupDone(com.acxelinlabs.hisaabsaathi.data.Settings.SETUP_VERSION)
            val two = app.ensurePeople().update(0) { it.copy(name = "Ramesh") }.add("Sita", Lang.TE)
            app.people.save(two)
            app.person.value = two.current
        }

        val vm = AppViewModel(app)
        vm.requestListen()
        waitUntil("settings loaded") { vm.settings.value != null }
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
        assertFalse("reminder must not be blocked by WhoIsIt", vm.whoIsIt.value)
        assertTrue(vm.listenRequested.value)
    }

    @Test fun consentNoNeverTurnsCameraOnAndMarksAsked() {
        val vm = AppViewModel(app)
        waitUntil("settings") { vm.settings.value != null }
        vm.faceConsent(false)
        waitUntil("faceAsked recorded") { vm.faceAsked() }
        assertNull(vm.faceMode.value)
        assertFalse(vm.hasFace.value)
    }

    @Test fun cameraFailureExitsFaceModeCleanly() {
        val vm = AppViewModel(app)
        waitUntil("settings") { vm.settings.value != null }
        vm.faceConsent(true)
        waitUntil("faceMode ENROLL") { vm.faceMode.value == AppViewModel.FaceMode.ENROLL }
        vm.faceCameraFailed()
        assertNull(vm.faceMode.value)
        waitUntil("faceAsked marked after failure") { vm.faceAsked() }
    }

    @Test fun forgetFaceDeletesDiskFileAndUpdatesFlag() {
        val faceFile = File(app.filesDir, "face.enc").apply { writeText("cipher") }
        val tmpFile = File(app.filesDir, "face.enc.tmp").apply { writeText("tmp") }
        runBlocking { app.people.save(app.ensurePeople().update(0) { it.copy(face = true, faceAsked = true) }) }

        val vm = AppViewModel(app)
        waitUntil("hasFace true") { vm.hasFace.value }
        vm.forgetFace()
        waitUntil("hasFace false") { !vm.hasFace.value }

        assertFalse("face.enc must be deleted", faceFile.exists())
        assertFalse("face.enc.tmp must be deleted", tmpFile.exists())
    }

    @Test fun switchingPersonClearsPreviousReviewAndSeparatesAttachments() {
        val vm = AppViewModel(app)
        waitUntil("settings") { vm.settings.value != null }
        val p0Dir = vm.attachmentsDir()

        // Person 0 has an in-progress typed text and review.
        vm.typedText = "400 advance"
        vm.submitText("आज तीन सौ एडवांस लिया")
        waitUntil("review showing") { vm.capture.value is Capture.Review }

        // Add person 1.
        vm.startAddPerson()
        waitUntil("person 1 active") { app.person.value == 1 }
        val p1Dir = vm.attachmentsDir()
        assertNotEquals(p0Dir, p1Dir)

        vm.choosePerson(1)
        waitUntil("switched cleanly") { vm.capture.value == Capture.Idle && vm.typedText.isEmpty() }
        assertNull(vm.lastDeleted.value)
    }

    @Test fun cancelAddPersonWipesPartialDataSoNextPersonStartsClean() {
        val vm = AppViewModel(app)
        waitUntil("settings") { vm.settings.value != null }
        vm.startAddPerson()
        waitUntil("person 1 created") { app.person.value == 1 }
        val partialFace = File(app.filesDir, "face-p1.enc").apply { writeText("leftover") }
        val partialPaper = File(app.attachmentsDir(1), "paper-OTHER-123.jpg").apply { writeText("img") }

        vm.cancelAddPerson()
        waitUntil("back to person 0 and files cleaned") { app.person.value == 0 && vm.people.value.persons.size == 1 && !partialFace.exists() && !partialPaper.exists() }

        assertFalse("cancelled person's face file must be deleted", partialFace.exists())
        assertFalse("cancelled person's attachments must be deleted", partialPaper.exists())
    }

    @Test fun saveDraftUpdatesPeopleNameAndUnknownSpokenNameDoesNotConfirmStaleCandidate() {
        runBlocking {
            val two = app.ensurePeople().update(0) { it.copy(name = "Ramesh") }.add("Sita", Lang.HI)
            app.people.save(two)
            app.person.value = 0
        }

        val vm = AppViewModel(app)
        waitUntil("settings") { vm.settings.value != null }

        // Renaming person 0 updates people registry too.
        vm.editDraft { Profile(name = "Mohan") }
        vm.saveDraft()
        waitUntil("people updated") { vm.people.value.person(0)?.name == "Mohan" }
        assertEquals(0, vm.people.value.byName("मोहन")?.id)

        // Unknown spoken name clears any candidate and does not consume a yes/no turn.
        TestApp.heard.addAll(listOf("अजनबी", "हाँ"))
        vm.sayWhoByName()
        waitUntil("name not found handled") { TestApp.heard.size == 1 }
        assertNull(vm.candidate.value)
        assertEquals("yes must NOT be consumed for a missing match", "हाँ", TestApp.heard.first())
    }

    @Test fun eraseAllClearsCurrentPersonFaceFlagOnly() {
        runBlocking {
            val two = app.ensurePeople()
                .update(0) { it.copy(name = "Ramesh", face = true, faceAsked = true) }
                .add("Sita", Lang.TE)
                .update(1) { it.copy(face = true, faceAsked = true) }
            app.people.save(two)
            app.person.value = 0
        }
        val p1Paper = File(app.attachmentsDir(1), "paper-OTHER-999.jpg").apply { writeText("keep") }

        val vm = AppViewModel(app)
        waitUntil("settings") { vm.settings.value != null }
        vm.eraseAll()
        waitUntil("person 0 face cleared") { vm.people.value.person(0)?.face == false }

        assertEquals(true, vm.people.value.person(1)?.face)
        assertTrue("other person's photos must not be erased", p1Paper.exists())
    }

    @Test fun removeCurrentPersonDeletesDataAndSwitchesToRemainingPerson() {
        runBlocking {
            val two = app.ensurePeople()
                .update(0) { it.copy(name = "Ramesh") }
                .add("Sita", Lang.TE)
            app.people.save(two)
            app.person.value = 1
        }
        val p1Paper = File(app.attachmentsDir(1), "paper-DEL-123.jpg").apply { writeText("del") }

        val vm = AppViewModel(app)
        waitUntil("settings") { vm.settings.value != null }
        vm.removeCurrentPerson()
        waitUntil("switched back to person 0") { app.person.value == 0 && vm.people.value.persons.size == 1 }

        assertFalse("removed person's attachments must be deleted", p1Paper.exists())
        assertEquals("Ramesh", vm.people.value.persons.single().name)
    }

    @Test fun singlePersonWithFaceEnrolledLocksOnLaunchAndRelocksOnReturn() {
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            app.settings.setOnboarded(true)
            app.settings.setSetupDone(com.acxelinlabs.hisaabsaathi.data.Settings.SETUP_VERSION)
            app.people.save(app.ensurePeople().update(0) { it.copy(name = "Ramesh", face = true, faceAsked = true) })
        }
        val vm = AppViewModel(app)
        waitUntil("face lock active on cold launch") { vm.whoIsIt.value }

        // Unlock via verified device credential, then leave app -> must re-lock on return.
        vm.unlockWithDeviceCredential(0)
        waitUntil("unlocked") { !vm.whoIsIt.value }

        // In-app camera / share sheet must NOT trigger re-lock.
        vm.suppressRelockOnce()
        vm.wentAway()
        vm.cameBack()
        assertFalse("in-app picker must not re-lock", vm.whoIsIt.value)

        // Actually leaving the app MUST re-lock on return.
        vm.wentAway()
        vm.cameBack()
        assertTrue("returning after leaving app must re-lock", vm.whoIsIt.value)
    }

    @Test fun strangerFaceTapAndNameCannotBypassFaceLock() {
        val ownerVec = com.acxelinlabs.hisaabsaathi.core.Faces.unit(FloatArray(com.acxelinlabs.hisaabsaathi.core.Faces.DIM) { if (it == 0) 1f else 0f })
        val strangerVec = com.acxelinlabs.hisaabsaathi.core.Faces.unit(FloatArray(com.acxelinlabs.hisaabsaathi.core.Faces.DIM) { if (it == 1) 1f else 0f })
        val weakVec = com.acxelinlabs.hisaabsaathi.core.Faces.unit(FloatArray(com.acxelinlabs.hisaabsaathi.core.Faces.DIM) { when (it) { 0 -> 0.44f; 1 -> 0.898f; else -> 0f } })
        val templates = mapOf(0 to ownerVec)
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            app.settings.setOnboarded(true)
            app.settings.setSetupDone(com.acxelinlabs.hisaabsaathi.data.Settings.SETUP_VERSION)
            app.people.save(app.ensurePeople().update(0) { it.copy(name = "Ramesh", face = true, faceAsked = true) })
        }
        val vm = AppViewModel(app)
        waitUntil("locked on launch") { vm.whoIsIt.value }

        // 1. Tapping a face-locked person's card cannot bypass lock.
        vm.selectPersonFromList(0)
        assertTrue("tapping face-locked person must stay locked", vm.whoIsIt.value)
        assertTrue("must show face-locked hint", !vm.faceUnlockMessage.value.isNullOrBlank())

        // 2. Saying a face-locked person's name cannot bypass lock or show Yes/No candidate.
        TestApp.heard.add("Ramesh")
        vm.sayWhoByName()
        waitUntil("spoken name handled") { TestApp.heard.isEmpty() }
        assertTrue("saying name must stay locked", vm.whoIsIt.value)
        assertNull("must never offer Yes/No bypass for face-locked person", vm.candidate.value)

        // 3. Stranger face and weak/borderline (0.44 < 0.50) face MUST stay locked and never show candidate.
        runBlocking {
            repeat(4) { vm.identifyWith(strangerVec, templates) }
            repeat(4) { vm.identifyWith(weakVec, templates) }
        }
        assertTrue("stranger/weak face must remain locked", vm.whoIsIt.value)
        assertNull("must never show candidate on mismatch", vm.candidate.value)

        // 4. Real owner face requires 2 consecutive matching frames to unlock.
        runBlocking { vm.identifyWith(ownerVec, templates) }
        assertTrue("single matching frame must wait for second confirmation frame", vm.whoIsIt.value)
        runBlocking { vm.identifyWith(ownerVec, templates) }
        waitUntil("two consecutive matching frames unlock") { !vm.whoIsIt.value }
    }
}
