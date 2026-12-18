package com.acxelinlabs.hisaabsaathi.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.acxelinlabs.hisaabsaathi.HisaabApp
import com.acxelinlabs.hisaabsaathi.core.Improve
import com.acxelinlabs.hisaabsaathi.core.Seal
import com.acxelinlabs.hisaabsaathi.core.ShareClient
import com.acxelinlabs.hisaabsaathi.core.ShareServer
import com.acxelinlabs.hisaabsaathi.data.SampleQueue
import com.acxelinlabs.hisaabsaathi.data.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Sends what the worker agreed to share, and carries out "delete what I shared". Runs in the
 * background (WorkManager), on Wi-Fi with the battery not low unless the worker taps "Send now".
 * One run at a time, so a deletion never overtakes an upload still in flight.
 */
class Uploader(
    private val settings: SettingsStore,
    private val queue: SampleQueue,
    /** null when this build has no upload service: samples wait on the phone (at most [Improve.LIMIT]). */
    private val server: ShareServer?,
    /** The team's key: batches leave the phone sealed, readable only by the training pipeline. */
    private val seal: Seal?,
    private val appVersion: String,
) {
    private val lock = Mutex()

    /** true when done for now; false to try again later (offline, or the service is down). */
    suspend fun run(maxBatches: Int = 8, onError: (String) -> Unit = {}): Boolean = lock.withLock {
        val server = server ?: return true
        val seal = seal ?: return true // never send in the clear
        withContext(Dispatchers.IO) {
            try {
                for ((id, token) in settings.pendingDeletes()) {
                    try {
                        server.deleteInstall(id, token)
                    } catch (e: ShareClient.Refused) {
                        if (e.code != 404 && e.code != 401) throw e // already gone: nothing left to delete
                    }
                    settings.deleteDone(id)
                }
                if (settings.flow.first().share != true) return@withContext true
                repeat(maxBatches) { round ->
                    val batch = queue.oldest(Improve.BATCH)
                    // Finished weeks' counts go with the first upload of a run (alone if nothing else waits).
                    val weeks = if (round == 0) settings.usageToSend(java.time.LocalDate.now(), appVersion) else emptyList()
                    if (batch.isEmpty() && weeks.isEmpty()) return@withContext true
                    val stored = settings.install()
                    var (id, token) = stored ?: server.register(appVersion).also { settings.setInstall(it.installId, it.token) }
                        .let { it.installId to it.token }
                    val clips = batch.filter { it.hasAudio }.associate { it.id to queue.audio(it.id) }
                    val sealed = seal.seal(Improve.batch(batch, { clips[it] }, appVersion, System.currentTimeMillis(), weeks))
                    try {
                        server.upload(token, sealed, batch.size + weeks.size)
                    } catch (e: ShareClient.Refused) {
                        if (e.code == 401) {
                            settings.forgetInstall()
                            if (stored != null) {
                                // A previously saved token was rejected (e.g. server moved or rotated
                                // its signing secret): re-register right away and finish this upload
                                // instead of aborting into a WorkManager backoff.
                                val fresh = server.register(appVersion)
                                settings.setInstall(fresh.installId, fresh.token)
                                id = fresh.installId
                                token = fresh.token
                                try {
                                    server.upload(token, sealed, batch.size + weeks.size)
                                } catch (e2: ShareClient.Refused) {
                                    if (e2.code == 401) settings.forgetInstall()
                                    throw e2
                                }
                            } else {
                                throw e
                            }
                        } else {
                            throw e
                        }
                    }
                    queue.delete(batch.map { it.id })
                    settings.usageSent(weeks.map { it.week })
                    settings.addShared(id, batch.size)
                }
                true
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = "${e.javaClass.simpleName}: ${e.message.orEmpty()}".trimEnd(':', ' ')
                runCatching { android.util.Log.w("HisaabSaathi", "share upload failed: $msg") }
                onError(msg)
                false
            }
        }
    }
}

class ShareWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        if ((applicationContext as HisaabApp).uploader.run()) Result.success() else Result.retry()
}

object Sharing {
    private const val DAILY = "share_daily"
    private const val NOW = "share_now"

    /** Every 3 hours on Wi-Fi (battery not low) in addition to manual "Send now". Never throws. */
    fun schedule(context: Context) = runCatching {
        val request = PeriodicWorkRequestBuilder<ShareWorker>(3, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).setRequiresBatteryNotLow(true).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.UPDATE, request)
    }.let { }

    /** As soon as there is any internet (background retry for "Send now" or a pending deletion). */
    fun now(context: Context) = runCatching {
        val request = OneTimeWorkRequestBuilder<ShareWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        // KEEP so repeated triggers never cancel an in-flight upload during a server cold start.
        WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, request)
    }.let { }

    fun cancel(context: Context) = runCatching { WorkManager.getInstance(context).cancelUniqueWork(DAILY) }.let { }
}
