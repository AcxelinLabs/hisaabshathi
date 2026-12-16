package com.acxelinlabs.hisaabsaathi

import android.graphics.BitmapFactory
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.acxelinlabs.hisaabsaathi.core.AppRelease
import com.acxelinlabs.hisaabsaathi.core.AppUpdates
import com.acxelinlabs.hisaabsaathi.core.Detail
import com.acxelinlabs.hisaabsaathi.core.Entry
import com.acxelinlabs.hisaabsaathi.core.EntryType
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.core.Strings
import com.acxelinlabs.hisaabsaathi.export.Exporter
import com.acxelinlabs.hisaabsaathi.ui.AppViewModel
import com.acxelinlabs.hisaabsaathi.ui.Capture
import com.acxelinlabs.hisaabsaathi.work.AppUpdateStore
import com.acxelinlabs.hisaabsaathi.work.AppUpdater
import com.acxelinlabs.hisaabsaathi.work.Reminders
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.time.LocalDate
import java.util.Base64

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class)
class NewFeaturesTest {
    private val app get() = ApplicationProvider.getApplicationContext<TestApp>()

    @Test fun slipPngGeneratesCleanlyWithAnekFontsAndContractorBreakdown() {
        val today = LocalDate.now().toEpochDay()
        val entries = listOf(
            Entry(1, today, 1000L, EntryType.WORK, 80_000, hours = 8.0, detail = Detail(contractor = "Raju").encode()),
            Entry(2, today, 2000L, EntryType.ADVANCE, 30_000, detail = Detail(contractor = "Raju").encode()),
            Entry(3, today, 3000L, EntryType.WORK, 60_000, hours = 6.0, detail = Detail(contractor = "Suresh").encode()),
        )
        val exporter = Exporter(app)
        for (lang in Lang.entries) {
            val s = Strings(lang)
            val png = exporter.slipPng(s.periodName(com.acxelinlabs.hisaabsaathi.core.QueryPeriod.WEEK), entries, s, chainIntact = true, owner = "Ramesh · Khordha, Odisha")
            assertTrue("Expected PNG for $lang", png.exists() && png.length() > 1000)
            val bmp = BitmapFactory.decodeFile(png.path)
            assertNotNull("Expected valid PNG bitmap for $lang", bmp)
            assertEquals(1080, bmp.width)
            assertTrue(bmp.height > 700)
            bmp.recycle()
        }
    }

    @Test fun appUpdaterVerifiesSignatureAndStoresNewerRelease() = runTest {
        val kp = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val pub = Base64.getEncoder().encodeToString(kp.public.encoded)
        val rel = AppRelease(
            versionCode = 40,
            versionName = "0.9.22",
            url = "https://huggingface.co/AcxelinLabs/hisaabsaathi-model/resolve/main/HisaabSaathi.apk",
        )
        val bytes = AppUpdates.encode(rel).toByteArray(Charsets.UTF_8)
        val sig = Signature.getInstance("SHA256withECDSA").run {
            initSign(kp.private); update(bytes); Base64.getEncoder().encodeToString(sign())
        }
        val store = AppUpdateStore(app, currentVersionCode = 37)

        // Tampered payload is ignored
        val badUpdater = AppUpdater(pub, "https://example/release.json", 37, store, fetch = { url ->
            if (url.endsWith(".sig")) sig.toByteArray() else (bytes + "!".toByteArray())
        })
        assertTrue(badUpdater.run())
        assertNull(store.available.value)

        // Valid signed payload is stored and fires onAvailable once-per-version notification flag
        var notifiedRelease: AppRelease? = null
        val goodUpdater = AppUpdater(pub, "https://example/release.json", 37, store, fetch = { url ->
            if (url.endsWith(".sig")) sig.toByteArray() else bytes
        }, onAvailable = { notifiedRelease = it })
        assertTrue(goodUpdater.run())
        assertEquals(rel, store.available.value)
        assertEquals(rel, notifiedRelease)
        assertTrue(store.markNotifiedIfNew(40))
        assertTrue(!store.markNotifiedIfNew(40))
        assertTrue(store.markNotifiedIfNew(41))

        // Dismissing hides it for that versionCode
        store.dismiss()
        assertNull(store.available.value)

        // Already on that versionCode clears it
        val alreadyCurrent = AppUpdateStore(app, currentVersionCode = 40)
        assertNull(alreadyCurrent.available.value)
    }

    @Test fun reminderScheduleAndCancelDoNotThrow() {
        Reminders.schedule(app)
        Reminders.notifyIfDue(app, "reminder_15", Strings(Lang.EN))
        Reminders.notifyIfDue(app, "reminder_15", Strings(Lang.EN))
        Reminders.cancel(app)
    }

    @Test fun slipPngHandlesLongOwnerWithPinAndNegativeBalanceAcrossLanguages() {
        val today = LocalDate.now().toEpochDay()
        val entries = listOf(
            Entry(1, today, 1000L, EntryType.WORK, 50_000, hours = 8.0, detail = Detail(contractor = "Raju Contractor Site 12").encode()),
            Entry(2, today, 2000L, EntryType.ADVANCE, 70_000, detail = Detail(contractor = "Raju Contractor Site 12").encode()),
        )
        val exporter = Exporter(app)
        val longOwner = "Ramesh Kumar Pradhan · Khordha, Odisha · 751002"
        for (lang in Lang.entries) {
            val s = Strings(lang)
            val png = exporter.slipPng(s.periodName(com.acxelinlabs.hisaabsaathi.core.QueryPeriod.MONTH), entries, s, chainIntact = false, owner = longOwner)
            assertTrue("Expected PNG for $lang", png.exists() && png.length() > 1000)
            val bmp = BitmapFactory.decodeFile(png.path)
            assertNotNull("Expected valid PNG bitmap for $lang", bmp)
            assertEquals(1080, bmp.width)
            assertTrue(bmp.height > 700)
            bmp.recycle()
        }
    }

    private fun awaitCondition(timeoutMs: Long = 5_000, check: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (check()) return
            Thread.sleep(20)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition timed out after ${timeoutMs}ms", check())
    }

    @Test fun voiceUndoAfterSavingNewEntryDeletesLatestInsteadOfRestoringOld() {
        runBlocking {
            app.settings.clear()
            app.profile.clear()
            app.people.clear()
            app.person.value = 0
            app.ledger.eraseAll()
        }
        val vm = AppViewModel(app)
        awaitCondition { vm.entries.value.isEmpty() }

        // Save Entry A (₹500 work)
        vm.submitText("worked 8 hours 500")
        awaitCondition { vm.capture.value is Capture.Review }
        vm.confirmSave()
        awaitCondition { vm.entries.value.size == 1 && vm.entries.value.single().amountPaise == 50_000L }

        // Undo deletes Entry A and remembers it in lastDeleted
        vm.submitText("undo")
        awaitCondition { vm.entries.value.isEmpty() && vm.lastDeleted.value?.amountPaise == 50_000L }

        // Saving a brand-new Entry B (₹700 advance) must clear lastDeleted
        vm.submitText("took 700 advance")
        awaitCondition { vm.capture.value is Capture.Review }
        vm.confirmSave()
        awaitCondition { vm.entries.value.size == 1 && vm.entries.value.single().amountPaise == 70_000L }
        assertNull("Saving a new entry should clear old lastDeleted", vm.lastDeleted.value)

        // Next "undo" must delete Entry B, NOT resurrect Entry A
        vm.submitText("undo")
        awaitCondition { vm.entries.value.isEmpty() && vm.lastDeleted.value?.amountPaise == 70_000L }
    }
}
