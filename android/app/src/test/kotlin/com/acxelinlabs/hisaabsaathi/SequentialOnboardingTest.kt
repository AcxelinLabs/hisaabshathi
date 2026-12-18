package com.acxelinlabs.hisaabsaathi

import android.Manifest
import android.location.Location
import android.location.LocationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.ui.AppViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@Config(application = TestApp::class)
class SequentialOnboardingTest {
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val vm by lazy { AppViewModel(app) }

    private fun waitUntil(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!ok()) {
            shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            Thread.sleep(10)
            check(System.currentTimeMillis() < end) { "never: $what" }
        }
    }

    @Before fun ready() { TestApp.heard.clear(); TestApp.fakeLocation = null; waitUntil("settings") { vm.settings.value != null } }
    @After fun quiet() { TestApp.heard.clear(); TestApp.fakeLocation = null }

    @Test fun switchingLanguageTransliteratesDraftInsteadOfDeleting() {
        vm.setLang(Lang.HI)
        waitUntil("lang HI") { vm.settings.value?.lang == Lang.HI }
        vm.editDraft { it.copy(name = "रंजन", village = "रामनगर") }

        // User goes back to Screen 1 and switches Hindi -> English.
        vm.setLang(Lang.EN)
        waitUntil("lang EN") { vm.settings.value?.lang == Lang.EN && vm.draft.value.name == "Ranjan" }
        assertEquals("Ranjan", vm.draft.value.name)
        assertTrue("Village should be transliterated to Latin, got: ${vm.draft.value.village}",
            vm.draft.value.village.isNotBlank() && vm.draft.value.village.all { it in 'A'..'Z' || it in 'a'..'z' || it == ' ' })

        // Switching English -> Telugu converts cleanly to Telugu script.
        vm.setLang(Lang.TE)
        waitUntil("lang TE") { vm.settings.value?.lang == Lang.TE && vm.draft.value.name.any { it.code in 0x0C00..0x0C7F } }
        assertEquals("రంజన్", vm.draft.value.name)

        // Switching back to English restores "Ranjan".
        vm.setLang(Lang.EN)
        waitUntil("lang EN again") { vm.settings.value?.lang == Lang.EN && vm.draft.value.name == "Ranjan" }
        assertEquals("Ranjan", vm.draft.value.name)
    }

    @Test fun gpsLocationWorksFirstTimeAndAfterLanguageChange() {
        // 1) Verify OneLocation.get works directly with coarse permission + last known fix.
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        assertTrue(com.acxelinlabs.hisaabsaathi.data.OneLocation.hasPermission(app))
        val lm = app.getSystemService(LocationManager::class.java)
        val shadowLm = shadowOf(lm)
        shadowLm.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        val hyd = Location(LocationManager.NETWORK_PROVIDER).apply {
            latitude = 17.3850
            longitude = 78.4867
            time = System.currentTimeMillis()
        }
        @Suppress("DEPRECATION")
        shadowLm.setLastKnownLocation(LocationManager.NETWORK_PROVIDER, hyd)
        val directFix = runBlocking { com.acxelinlabs.hisaabsaathi.data.OneLocation.get(app, timeoutMs = 2_000) }
        assertNotNull("OneLocation.get should resolve known fix", directFix)
        assertEquals(17.3850, directFix!!.latitude, 0.001)

        // 2) Verify vm.locatePlace() resolves Hyderabad on first try AND after switching language.
        TestApp.fakeLocation = 17.3850 to 78.4867
        vm.setLang(Lang.HI)
        waitUntil("lang HI") { vm.settings.value?.lang == Lang.HI }
        val first = runBlocking { vm.locatePlace() }
        assertNotNull("GPS should find Telangana/Hyderabad on first try", first)
        assertEquals("Telangana", vm.draft.value.state)

        // Switch language to English and locate again
        vm.setLang(Lang.EN)
        waitUntil("lang EN") { vm.settings.value?.lang == Lang.EN }
        vm.editDraft { it.copy(state = "", district = "", pin = "") }
        val second = runBlocking { vm.locatePlace() }
        assertNotNull("GPS should still work after switching language", second)
        assertEquals("Telangana", vm.draft.value.state)
        assertEquals(Lang.EN, vm.settings.value?.lang)
    }

    @Test fun stopSpeakingClearsAnsweringCleanly() {
        vm.stopSpeaking()
        assertFalse(vm.answering.value)
    }
}
