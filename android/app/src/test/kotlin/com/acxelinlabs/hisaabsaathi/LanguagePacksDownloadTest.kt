package com.acxelinlabs.hisaabsaathi

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.acxelinlabs.hisaabsaathi.core.Lang
import com.acxelinlabs.hisaabsaathi.models.Catalog
import com.acxelinlabs.hisaabsaathi.models.Pack
import com.acxelinlabs.hisaabsaathi.models.PackDownloadWorker
import com.acxelinlabs.hisaabsaathi.models.PackState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.RandomAccessFile
import java.time.Duration

/** Never hits the network in Robolectric tests even if WorkManager executes a job. */
private class NoOpWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result = Result.retry()
}

private class NoOpWorkerFactory : WorkerFactory() {
    override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker =
        NoOpWorker(appContext, workerParameters)
}

/** Same as TestApp, with automatic language downloads turned on and test WorkManager initialised first. */
class AutoDownloadTestApp : HisaabApp() {
    override fun openDb(): com.acxelinlabs.hisaabsaathi.data.LedgerDb =
        androidx.room.Room.inMemoryDatabaseBuilder(this, com.acxelinlabs.hisaabsaathi.data.LedgerDb::class.java).allowMainThreadQueries().build()

    override fun openPersonDb(id: Int): com.acxelinlabs.hisaabsaathi.data.LedgerDb =
        androidx.room.Room.inMemoryDatabaseBuilder(this, com.acxelinlabs.hisaabsaathi.data.LedgerDb::class.java).allowMainThreadQueries().build()

    override val autoDownloadVoice: Boolean = true
    override val showWelcome: Boolean = false

    override fun onCreate() {
        // Keep jobs ENQUEUED (not immediately run) so tests can inspect constraints cleanly.
        val cm = getSystemService(ConnectivityManager::class.java)
        shadowOf(cm).setActiveNetworkInfo(null)
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork, null)
        val config = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setWorkerFactory(NoOpWorkerFactory())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(this, config)
        super.onCreate()
    }
}

/**
 * Changing the language queues that language's speech pack, voice (when auto-downloaded) and
 * smart model on Wi-Fi (UNMETERED), skips packs already ready, keeps old languages' packs, and
 * allows an explicit Download tap to replace a Wi-Fi-only job with a mobile-data one.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = AutoDownloadTestApp::class)
class LanguagePacksDownloadTest {
    private val app = ApplicationProvider.getApplicationContext<AutoDownloadTestApp>()
    private val wm get() = WorkManager.getInstance(app)

    private fun workOf(pack: Pack): List<WorkInfo> =
        wm.getWorkInfosForUniqueWork(PackDownloadWorker.name(pack.id)).get()

    private fun waitUntil(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!ok()) {
            shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            Thread.sleep(10)
            check(System.currentTimeMillis() < end) {
                val summary = Catalog.all.mapNotNull { p -> workOf(p).firstOrNull()?.let { "${p.id}=${it.state}/${it.constraints.requiredNetworkType}" } }
                "timed out waiting for: $what; works=$summary; states=${app.packs.states.value.filterValues { it !is PackState.Missing }}"
            }
        }
    }

    /** Creates sparse files of the exact expected sizes so [PackManager.isReady] reports true. */
    private fun markReady(pack: Pack) {
        for (f in pack.files) {
            val target = app.packs.file(f)
            target.parentFile?.mkdirs()
            RandomAccessFile(target, "rw").use { it.setLength(f.bytes) }
        }
        app.packs.refresh(pack)
    }

    @Before fun reset() {
        Catalog.slmSupportedOverride = true
        app.packs.directFallbackDelayMs = Long.MAX_VALUE
        wm.cancelAllWork().result.get()
        wm.pruneWork().result.get()
        java.io.File(app.filesDir, "models").deleteRecursively()
        Catalog.all.forEach { app.packs.refresh(it) }
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            kotlinx.coroutines.withTimeout(5_000) { app.settings.flow.first() }
            kotlinx.coroutines.withTimeout(5_000) { app.people.clear() }
            app.person.value = 0
        }
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
    }

    @After fun tearDown() {
        Catalog.slmSupportedOverride = null
    }

    @Test fun changingLanguageQueuesSpeechVoiceAndSmartModelOnWifi() {
        assertTrue("SLM download URL must be configured", Catalog.canDownloadSlm)
        assertEquals(listOf(Catalog.sttTamil, Catalog.voiceTamil, Catalog.slmHisaab), Catalog.languagePacks(Lang.TA))
        assertEquals(listOf(Catalog.sttEnglish, Catalog.slmHisaab), Catalog.languagePacks(Lang.EN))

        runBlocking { app.settings.setLang(Lang.TA) }

        waitUntil("Tamil packs and smart model queued") {
            workOf(Catalog.sttTamil).any { it.state == WorkInfo.State.ENQUEUED } &&
                workOf(Catalog.voiceTamil).any { it.state == WorkInfo.State.ENQUEUED } &&
                workOf(Catalog.slmHisaab).any { it.state == WorkInfo.State.ENQUEUED }
        }

        // Speech pack downloads immediately on any internet (CONNECTED) so voice never stalls at 0%.
        val sttInfo = workOf(Catalog.sttTamil).single()
        assertEquals(NetworkType.CONNECTED, sttInfo.constraints.requiredNetworkType)

        // Larger reply voice and 617 MB smart model still wait for Wi-Fi (UNMETERED).
        val voiceInfo = workOf(Catalog.voiceTamil).single()
        assertEquals(NetworkType.UNMETERED, voiceInfo.constraints.requiredNetworkType)

        val slmInfo = workOf(Catalog.slmHisaab).single()
        assertEquals(NetworkType.UNMETERED, slmInfo.constraints.requiredNetworkType)
        assertEquals(true, (app.packs.states.value[Catalog.slmHisaab.id] as? PackState.Downloading)?.waiting)
    }

    @Test fun englishDoesNotAutoQueueVoiceAndReadyPacksAreNotRequeued() {
        markReady(Catalog.sttEnglish)
        markReady(Catalog.slmHisaab)

        runBlocking { app.settings.setLang(Lang.EN) }
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
        Thread.sleep(100)

        assertTrue("ready speech pack must not be queued", workOf(Catalog.sttEnglish).isEmpty())
        assertTrue("English voice stays opt-in", workOf(Catalog.voiceEnglish).isEmpty())
        assertTrue("ready smart model must not be queued", workOf(Catalog.slmHisaab).isEmpty())
    }

    @Test fun switchingLanguageKeepsOldPacksAndQueuesNewOnes() {
        markReady(Catalog.sttTamil)
        runBlocking { app.settings.setLang(Lang.TE) }

        waitUntil("Telugu packs queued") {
            workOf(Catalog.sttTelugu).any { it.state == WorkInfo.State.ENQUEUED } &&
                workOf(Catalog.voiceTelugu).any { it.state == WorkInfo.State.ENQUEUED }
        }

        assertTrue("previous language pack must stay on disk", app.packs.isReady(Catalog.sttTamil))
        assertEquals(NetworkType.CONNECTED, workOf(Catalog.sttTelugu).single().constraints.requiredNetworkType)
        assertEquals(NetworkType.UNMETERED, workOf(Catalog.voiceTelugu).single().constraints.requiredNetworkType)
    }

    @Test fun explicitDownloadTapReplacesWifiOnlySmartModelJob() {
        // Reproduces the smart-model bug: a Wi-Fi-only job sitting in ENQUEUED (runAttemptCount == 0)
        // previously set waiting = false and caused PackManager.download(pack, wifiOnly = false) to
        // return early instead of replacing the UNMETERED job with a CONNECTED one.
        app.packs.download(Catalog.slmHisaab, wifiOnly = true)
        waitUntil("SLM enqueued on Wi-Fi") {
            workOf(Catalog.slmHisaab).any { it.state == WorkInfo.State.ENQUEUED }
        }
        assertEquals(NetworkType.UNMETERED, workOf(Catalog.slmHisaab).single().constraints.requiredNetworkType)
        val waitingState = app.packs.states.value[Catalog.slmHisaab.id] as PackState.Downloading
        assertTrue("Wi-Fi-only queued job should report waiting=true", waitingState.waiting)
        assertTrue(waitingState.wifiOnly)

        // Worker taps Download in Settings (may use mobile data).
        app.packs.download(Catalog.slmHisaab, wifiOnly = false)
        waitUntil("SLM replaced with CONNECTED") {
            workOf(Catalog.slmHisaab).any { it.state == WorkInfo.State.ENQUEUED && it.constraints.requiredNetworkType == NetworkType.CONNECTED }
        }
        val mobileState = app.packs.states.value[Catalog.slmHisaab.id] as PackState.Downloading
        assertFalse(mobileState.wifiOnly)
    }

    @Test fun switchingPersonQueuesTheirLanguagePacksOnWifi() {
        runBlocking {
            val people = app.ensurePeople().add("Sita", Lang.KN)
            app.people.save(people)
            app.usePerson(people.current)
        }

        waitUntil("Kannada packs queued for switched person") {
            workOf(Catalog.sttKannada).any { it.state == WorkInfo.State.ENQUEUED } &&
                workOf(Catalog.voiceKannada).any { it.state == WorkInfo.State.ENQUEUED }
        }
        assertEquals(NetworkType.CONNECTED, workOf(Catalog.sttKannada).single().constraints.requiredNetworkType)
        assertEquals(NetworkType.UNMETERED, workOf(Catalog.voiceKannada).single().constraints.requiredNetworkType)
    }

    @Test fun cancelledSmartModelJobIsRequeuedByEnsureLanguagePacks() {
        app.packs.download(Catalog.slmHisaab, wifiOnly = true)
        waitUntil("SLM initially enqueued") { workOf(Catalog.slmHisaab).any { it.state == WorkInfo.State.ENQUEUED } }

        // Simulate Android cancelling the work (or the worker deleting it).
        app.packs.delete(Catalog.slmHisaab)
        waitUntil("SLM cancelled") {
            app.packs.states.value[Catalog.slmHisaab.id] == PackState.Missing &&
                workOf(Catalog.slmHisaab).all { it.state == WorkInfo.State.CANCELLED }
        }

        // Next app start / ensureLanguagePacks re-queues it cleanly on Wi-Fi.
        app.ensureLanguagePacks(Lang.HI)
        waitUntil("SLM re-queued") {
            workOf(Catalog.slmHisaab).any { it.state == WorkInfo.State.ENQUEUED }
        }
        assertEquals(NetworkType.UNMETERED, workOf(Catalog.slmHisaab).single().constraints.requiredNetworkType)
    }
}
