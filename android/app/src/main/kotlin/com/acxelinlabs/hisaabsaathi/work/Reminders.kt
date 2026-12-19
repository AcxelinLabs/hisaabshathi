package com.acxelinlabs.hisaabsaathi.work

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.acxelinlabs.hisaabsaathi.R
import com.acxelinlabs.hisaabsaathi.core.Strings
import com.acxelinlabs.hisaabsaathi.data.SettingsStore
import com.acxelinlabs.hisaabsaathi.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Three local reminders a day, at 7:55 AM, 3 PM and 5:05 PM phone time, scheduled on the phone itself. Each one asks the
 * worker to record their entries and, when a loan or udhar part is due today or overdue (amount > 0), lists it too.
 * A reminder is only shown while the phone is unlocked: if the phone is locked when the time comes, it waits and is shown
 * the moment the worker unlocks (for up to [WAIT_MS]), so it is seen rather than buried on a lock screen.
 * Uses BOTH AlarmManager (`setAlarmClock`, which survives Doze / aggressive OEM battery savers on Vivo, Xiaomi and Oppo)
 * AND WorkManager as a backup, deduplicated per slot per day so the worker never gets a duplicate notification.
 */
object Reminders {
    private const val CHANNEL = "reminders_v2"
    internal const val ACTION_FIRE = "com.acxelinlabs.hisaabsaathi.REMINDER_FIRE"
    internal const val EXTRA_SLOT = "slot"
    private const val PREFS = "reminders_sent"
    private const val PENDING_SLOT = "pending_slot"
    private const val PENDING_AT = "pending_at_ms"
    /** How long a reminder missed behind a lock screen is still worth showing at the next unlock. */
    private const val WAIT_MS = 3 * 60 * 60 * 1000L
    private val times = listOf(
        Triple("reminder_0755", 755, LocalTime.of(7, 55)),
        Triple("reminder_15", 1501, LocalTime.of(15, 0)),
        Triple("reminder_1705", 1705, LocalTime.of(17, 5)),
    )
    /** Slots of earlier versions (9 PM, 8 AM loan check): cancelled on the next schedule so they stop firing. */
    private val legacy = listOf(Triple("reminder_21", 2101, 0), Triple("loan_due_8", 801, 0))

    /** Never throws: a reminder problem must not interrupt the worker. */
    fun schedule(context: Context) = runCatching {
        cancelLegacy(context)
        scheduleAlarms(context)
        scheduleWork(context)
    }.let { }

    private fun cancelLegacy(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        val wm = WorkManager.getInstance(context)
        for ((name, reqCode, _) in legacy) {
            am?.cancel(alarmIntent(context, name, reqCode))
            wm.cancelUniqueWork(name)
        }
    }

    internal fun scheduleAlarms(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()
        val showIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        for ((name, reqCode, time) in times) {
            var next = now.toLocalDate().atTime(time)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val triggerAtMs = next.atZone(zone).toInstant().toEpochMilli()
            val fire = alarmIntent(context, name, reqCode)
            // setAlarmClock wakes Doze & OEM battery savers (Samsung, Xiaomi, Vivo, Oppo) right on time.
            val scheduled = runCatching {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMs, showIntent), fire)
            }.isSuccess
            if (!scheduled) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, fire)
            }
        }
    }

    private fun scheduleWork(context: Context) {
        val wm = WorkManager.getInstance(context)
        val now = LocalDateTime.now()
        for ((name, _, time) in times) {
            var next = now.toLocalDate().atTime(time)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val data = androidx.work.Data.Builder().putString(EXTRA_SLOT, name).build()
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
                .setInputData(data)
                .build()
            wm.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }

    private fun alarmIntent(context: Context, slot: String, reqCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            reqCode,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_SLOT, slot),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun cancel(context: Context) {
        runCatching {
            val am = context.getSystemService(AlarmManager::class.java)
            times.forEach { (name, reqCode, _) -> am?.cancel(alarmIntent(context, name, reqCode)) }
            val wm = WorkManager.getInstance(context)
            times.forEach { wm.cancelUniqueWork(it.first) }
        }
    }

    private fun notifIdOf(slot: String) = times.firstOrNull { it.first == slot }?.second ?: 1501

    /** Shows the reminder at most once per [slot] per calendar day (prevents Alarm + WorkManager duplicates). [loanText] lists the loan parts to pay and the wages to collect. */
    fun notifyIfDue(context: Context, slot: String, strings: Strings, loanText: String = "") {
        val today = LocalDate.now().toEpochDay()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong(slot, Long.MIN_VALUE) == today) return
        prefs.edit().putLong(slot, today).apply()
        val body = if (loanText.isBlank()) strings.reminderBody else strings.reminderBody + "\n" + loanText
        post(context, notifIdOf(slot), strings.reminderTitle, body, listen = true, strings = strings)
    }

    /** True while the screen is off or the lock screen is showing. */
    private fun phoneLocked(context: Context): Boolean {
        val km = context.getSystemService(android.app.KeyguardManager::class.java)
        val pm = context.getSystemService(android.os.PowerManager::class.java)
        return (km?.isKeyguardLocked == true) || (pm?.isInteractive == false)
    }

    /** The loan or udhar parts due today or overdue, one per line (empty when nothing is due or the app is not ready). */
    private suspend fun loanLines(context: Context, strings: Strings): String {
        val app = context.applicationContext as? com.acxelinlabs.hisaabsaathi.HisaabApp ?: return ""
        val today = LocalDate.now().toEpochDay()
        val all = app.ledger.oldestFirst()
        val loans = com.acxelinlabs.hisaabsaathi.core.Loans.dues(all, today..today).filter { it.amountPaise > 0 }
        val wages = com.acxelinlabs.hisaabsaathi.core.WageDues.dues(all, today..today).filter { it.amountPaise > 0 }
        val sales = com.acxelinlabs.hisaabsaathi.core.SaleDues.dues(all, today..today).filter { it.amountPaise > 0 }
        return listOfNotNull(
            loans.takeIf { it.isNotEmpty() }?.let { strings.loanDueLabel + ": " + strings.loanDueLines(it) },
            wages.takeIf { it.isNotEmpty() }?.let { strings.wageDueLabel + ": " + strings.wageDueLines(it) },
            sales.takeIf { it.isNotEmpty() }?.let { strings.saleDueLabel + ": " + strings.saleDueLines(it) },
        ).joinToString("\n")
    }

    /** A reminder time has come: show it now if the phone is unlocked, else keep it for the next unlock. */
    suspend fun fire(context: Context, slot: String, strings: Strings) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong(slot, Long.MIN_VALUE) == LocalDate.now().toEpochDay()) return
        if (phoneLocked(context)) {
            prefs.edit().putString(PENDING_SLOT, slot).putLong(PENDING_AT, System.currentTimeMillis()).apply()
            return
        }
        notifyIfDue(context, slot, strings, loanLines(context, strings))
    }

    /** The worker unlocked the phone: shows a reminder that came due while it was locked (not one older than [WAIT_MS]). */
    suspend fun onUnlock(context: Context, strings: Strings) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val slot = prefs.getString(PENDING_SLOT, null) ?: return
        val at = prefs.getLong(PENDING_AT, 0L)
        prefs.edit().remove(PENDING_SLOT).remove(PENDING_AT).apply()
        if (System.currentTimeMillis() - at > WAIT_MS) return
        notifyIfDue(context, slot, strings, loanLines(context, strings))
    }

    private fun post(context: Context, notifId: Int, title: String, text: String, listen: Boolean, strings: Strings) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            android.os.Build.VERSION.SDK_INT >= 33
        ) return
        val nm = NotificationManagerCompat.from(context)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, strings.reminderTitle, NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
            },
        )
        val open = PendingIntent.getActivity(
            context, notifId,
            // Opens the app already listening: from the lock screen to a saved entry without a search for the mic.
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(MainActivity.EXTRA_LISTEN, listen),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        nm.notify(
            notifId,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif_ledger)
                .setColor(0xFF14432A.toInt())
                .setContentTitle(title)
                .setContentText(text.lineSequence().first())
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }
}

/** Receives the 7:55 AM / 3 PM / 5:05 PM AlarmManager wakeups, the unlock that releases a held one, and re-arms alarms after phone reboot or clock/timezone change. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appCtx = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsStore(appCtx).flow.first()
                if (!settings.reminders || !settings.onboarded) return@launch
                if (action == Reminders.ACTION_FIRE) {
                    val slot = intent.getStringExtra(Reminders.EXTRA_SLOT)
                        ?: if (LocalTime.now().hour < 12) "reminder_0755" else if (LocalTime.now().hour < 16) "reminder_15" else "reminder_1705"
                    Reminders.fire(appCtx, slot, Strings(settings.lang))
                    Reminders.scheduleAlarms(appCtx)
                } else if (action == Intent.ACTION_USER_PRESENT) {
                    Reminders.onUnlock(appCtx, Strings(settings.lang))
                } else if (action in setOf(
                        Intent.ACTION_BOOT_COMPLETED,
                        Intent.ACTION_TIMEZONE_CHANGED,
                        Intent.ACTION_TIME_CHANGED,
                        Intent.ACTION_MY_PACKAGE_REPLACED,
                    )
                ) {
                    Reminders.schedule(appCtx)
                }
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = SettingsStore(applicationContext).flow.first()
        if (settings.reminders && settings.onboarded) {
            val slot = inputData.getString(Reminders.EXTRA_SLOT)
                ?: if (LocalTime.now().hour < 12) "reminder_0755" else if (LocalTime.now().hour < 16) "reminder_15" else "reminder_1705"
            Reminders.fire(applicationContext, slot, Strings(settings.lang))
            Reminders.scheduleAlarms(applicationContext)
        }
        return Result.success()
    }
}
