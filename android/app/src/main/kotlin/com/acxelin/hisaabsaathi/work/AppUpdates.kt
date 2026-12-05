package com.acxelin.hisaabsaathi.work

import android.content.Context
import android.content.SharedPreferences
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.acxelin.hisaabsaathi.BuildConfig
import com.acxelin.hisaabsaathi.HisaabApp
import com.acxelin.hisaabsaathi.core.AppRelease
import com.acxelin.hisaabsaathi.core.AppUpdates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.TimeUnit

/**
 * Remembers the newest verified APK release found in the background until the user installs it
 * or dismisses the notice for that versionCode.
 */
class AppUpdateStore(context: Context, private val currentVersionCode: Int = BuildConfig.VERSION_CODE) {
    private val prefs: SharedPreferences = context.getSharedPreferences("app_updates", Context.MODE_PRIVATE)
    private val _available = MutableStateFlow(load())
    val available: StateFlow<AppRelease?> = _available.asStateFlow()

    private fun load(): AppRelease? {
        val raw = prefs.getString(KEY_RELEASE, null) ?: return null
        val parsed = AppUpdates.parse(raw) ?: return null
        val newer = AppUpdates.newer(parsed, currentVersionCode)
        if (newer == null) {
            prefs.edit().remove(KEY_RELEASE).apply()
            return null
        }
        if (prefs.getInt(KEY_DISMISSED, 0) >= newer.versionCode) return null
        return newer
    }

    fun save(release: AppRelease?) {
        val newer = release?.let { AppUpdates.newer(it, currentVersionCode) }
        if (newer == null) {
            prefs.edit().remove(KEY_RELEASE).apply()
            _available.value = null
            return
        }
        prefs.edit().putString(KEY_RELEASE, AppUpdates.encode(newer)).apply()
        _available.value = if (prefs.getInt(KEY_DISMISSED, 0) >= newer.versionCode) null else newer
    }

    fun dismiss() {
        val cur = _available.value ?: return
        prefs.edit().putInt(KEY_DISMISSED, cur.versionCode).apply()
        _available.value = null
    }

    private companion object {
        const val KEY_RELEASE = "release_json"
        const val KEY_DISMISSED = "dismissed_code"
    }
}

/**
 * Checks a signed `release.json` (+ `release.json.sig`) on Hugging Face once a week on Wi-Fi so
 * workers with sideloaded / NGO-pilot APKs learn when a newer signed build is available.
 * Silently no-ops when `publicKey` is empty or `release.json` is not published yet (404).
 */
class AppUpdater(
    private val publicKey: String,
    private val releaseUrl: String,
    private val currentVersionCode: Int,
    private val store: AppUpdateStore,
    private val fetch: suspend (String) -> ByteArray?,
    private val note: (String) -> Unit = {},
) {
    suspend fun run(): Boolean {
        if (publicKey.isBlank() || releaseUrl.isBlank()) return true
        val manifest = fetch(releaseUrl) ?: return true
        val sig = fetch("$releaseUrl.sig") ?: return true
        if (!AppUpdates.verify(manifest, String(sig), publicKey)) {
            note("app release: signature does not match; ignored")
            return true
        }
        val parsed = AppUpdates.parse(String(manifest)) ?: return true
        val newer = AppUpdates.newer(parsed, currentVersionCode)
        store.save(newer)
        if (newer != null) note("app release available: ${newer.versionName} (${newer.versionCode})")
        return true
    }
}

class AppUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        if ((applicationContext as HisaabApp).appUpdater.run()) Result.success() else Result.retry()
}

object AppUpdateSchedule {
    private const val NAME = "app_update_weekly"

    /** Once a week, on Wi-Fi, battery not low. Never throws. */
    fun schedule(context: Context) = runCatching {
        val request = PeriodicWorkRequestBuilder<AppUpdateWorker>(7, TimeUnit.DAYS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED)
                    .setRequiresBatteryNotLow(true).build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }.let { }
}
