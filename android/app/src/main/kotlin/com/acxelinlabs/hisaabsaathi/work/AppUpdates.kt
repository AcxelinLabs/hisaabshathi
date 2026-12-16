package com.acxelinlabs.hisaabsaathi.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.acxelinlabs.hisaabsaathi.BuildConfig
import com.acxelinlabs.hisaabsaathi.HisaabApp
import com.acxelinlabs.hisaabsaathi.R
import com.acxelinlabs.hisaabsaathi.core.AppRelease
import com.acxelinlabs.hisaabsaathi.core.AppUpdates
import com.acxelinlabs.hisaabsaathi.core.Strings
import com.acxelinlabs.hisaabsaathi.data.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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

    /** Returns true the first time a system notification should be posted for [versionCode]. */
    fun markNotifiedIfNew(versionCode: Int): Boolean {
        if (prefs.getInt(KEY_DISMISSED, 0) >= versionCode) return false
        if (prefs.getInt(KEY_NOTIFIED, 0) >= versionCode) return false
        prefs.edit().putInt(KEY_NOTIFIED, versionCode).apply()
        return true
    }

    private companion object {
        const val KEY_RELEASE = "release_json"
        const val KEY_DISMISSED = "dismissed_code"
        const val KEY_NOTIFIED = "notified_code"
    }
}

/**
 * Checks a signed `release.json` (+ `release.json.sig`) on Hugging Face every 12 hours (and on app
 * launch) so workers with sideloaded / pilot APKs get a one-tap notification and in-app banner
 * whenever a newer signed build is published.
 * Silently no-ops when `publicKey` is empty or `release.json` is not published yet (404).
 */
class AppUpdater(
    private val publicKey: String,
    private val releaseUrl: String,
    private val currentVersionCode: Int,
    private val store: AppUpdateStore,
    private val fetch: suspend (String) -> ByteArray?,
    private val note: (String) -> Unit = {},
    private val onAvailable: suspend (AppRelease) -> Unit = {},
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
        if (newer != null) {
            note("app release available: ${newer.versionName} (${newer.versionCode})")
            onAvailable(newer)
        }
        return true
    }
}

/**
 * Posts one localized Android notification per newer signed release whose single tap immediately
 * opens the signed APK download URL (no extra screens or dangerous install permissions needed).
 */
object AppUpdateNotifier {
    private const val CHANNEL = "app_updates"
    private const val NOTIF_ID = 4201

    suspend fun notifyIfNew(context: Context, release: AppRelease, store: AppUpdateStore, settings: SettingsStore) {
        if (!store.markNotifiedIfNew(release.versionCode)) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val lang = runCatching { settings.flow.first().lang }.getOrDefault(com.acxelinlabs.hisaabsaathi.core.Lang.HI)
        val s = Strings(lang)
        val nm = NotificationManagerCompat.from(context)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, s.updateAvailableTitle, NotificationManager.IMPORTANCE_DEFAULT),
        )
        val downloadIntent = Intent(Intent.ACTION_VIEW, Uri.parse(release.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val tap = PendingIntent.getActivity(
            context, NOTIF_ID, downloadIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val body = s.updateAvailableBody(release.versionName)
        val bigText = if (release.notes.isNotBlank()) "$body\n${release.notes}" else body
        nm.notify(
            NOTIF_ID,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif_ledger)
                .setColor(0xFF14432A.toInt())
                .setContentTitle(s.updateAvailableTitle)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
                .setContentIntent(tap)
                .addAction(0, s.updateNow, tap)
                .setAutoCancel(true)
                .build(),
        )
    }
}

class AppUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        if ((applicationContext as HisaabApp).appUpdater.run()) Result.success() else Result.retry()
}

object AppUpdateSchedule {
    private const val NAME = "app_update_weekly"

    /** Every 12 hours on any internet connection (`release.json` is <500 bytes). Never throws. */
    fun schedule(context: Context) = runCatching {
        val request = PeriodicWorkRequestBuilder<AppUpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true).build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }.let { }
}
