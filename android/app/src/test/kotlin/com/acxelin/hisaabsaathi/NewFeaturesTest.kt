package com.acxelin.hisaabsaathi

import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.acxelin.hisaabsaathi.core.AppRelease
import com.acxelin.hisaabsaathi.core.AppUpdates
import com.acxelin.hisaabsaathi.core.Detail
import com.acxelin.hisaabsaathi.core.Entry
import com.acxelin.hisaabsaathi.core.EntryType
import com.acxelin.hisaabsaathi.core.Lang
import com.acxelin.hisaabsaathi.core.Strings
import com.acxelin.hisaabsaathi.export.Exporter
import com.acxelin.hisaabsaathi.work.AppUpdateStore
import com.acxelin.hisaabsaathi.work.AppUpdater
import com.acxelin.hisaabsaathi.work.Reminders
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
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
            val png = exporter.slipPng(s.periodName(com.acxelin.hisaabsaathi.core.QueryPeriod.WEEK), entries, s, chainIntact = true, owner = "Ramesh · Khordha, Odisha")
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

        // Valid signed payload is stored
        val goodUpdater = AppUpdater(pub, "https://example/release.json", 37, store, fetch = { url ->
            if (url.endsWith(".sig")) sig.toByteArray() else bytes
        })
        assertTrue(goodUpdater.run())
        assertEquals(rel, store.available.value)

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
}
