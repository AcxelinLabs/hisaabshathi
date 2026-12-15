package com.acxelin.hisaabsaathi.work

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
import com.acxelin.hisaabsaathi.R
import com.acxelin.hisaabsaathi.core.Strings
import com.acxelin.hisaabsaathi.data.SettingsStore
import com.acxelin.hisaabsaathi.ui.MainActivity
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
 * Two local reminders a day, at 3 PM and 9 PM phone time, scheduled on the phone itself, plus an 8 AM
 * loan check that shows a notification only when a loan or udhar part is due today or overdue.
 * Uses BOTH AlarmManager (`setAndAllowWhileIdle`, which requires no exact-alarm permission and
 * survives Doze / aggressive OEM battery savers on Vivo, Xiaomi and Oppo) AND WorkManager as a
 * backup, deduplicated per slot per day so the worker never gets a duplicate notification.
 */
object Reminders {
    private const val CHANNEL = "reminders_v2"
    internal const val ACTION_FIRE = "com.acxelinlabs.hisaabsaathi.REMINDER_FIRE"
    internal const val EXTRA_SLOT = "slot"
    private const val PREFS = "reminders_sent"
    internal const val LOAN_SLOT = "loan_due_8"
    private val times = listOf(
        Triple("reminder_15", 1501, LocalTime.of(15, 0)),
        Triple("reminder_21", 2101, LocalTime.of(21, 0)),
        // Morning loan check: only speaks up when a loan/udhar part is due today or overdue.
        Triple(LOAN_SLOT, 801, LocalTime.of(8, 0)),
    )

    /** Never throws: a reminder problem must not interrupt the worker. */
    fun schedule(context: Context) = runCatching {
        scheduleAlarms(context)
        scheduleWork(context)
    }.let { }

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

    /** Shows the reminder at most once per [slot] per calendar day (prevents Alarm + WorkManager duplicates). */
    fun notifyIfDue(context: Context, slot: String, strings: Strings) {
        val today = LocalDate.now().toEpochDay()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong(slot, Long.MIN_VALUE) == today) return
        prefs.edit().putLong(slot, today).apply()
        val notifId = if (slot == "reminder_15") 1501 else 2101
        notify(context, strings, notifId)
    }

    /** Whichever slot fired: the loan check or one of the two daily reminders. */
    suspend fun fire(context: Context, slot: String, strings: Strings) {
        if (slot == LOAN_SLOT) notifyLoanDue(context, strings) else notifyIfDue(context, slot, strings)
    }

    /**
     * Tells the worker which loan or udhar parts they must pay back today (and any overdue), once per day.
     * Silent when nothing is due, so the worker is never nagged for nothing.
     */
    suspend fun notifyLoanDue(context: Context, strings: Strings) {
        val app = context.applicationContext as? com.acxelin.hisaabsaathi.HisaabApp ?: return
        val today = LocalDate.now().toEpochDay()
        val dues = com.acxelin.hisaabsaathi.core.Loans.dues(app.ledger.oldestFirst(), today..today)
        if (dues.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong(LOAN_SLOT, Long.MIN_VALUE) == today) return
        prefs.edit().putLong(LOAN_SLOT, today).apply()
        post(context, 801, strings.loanDueLabel, strings.loanDueLines(dues), listen = false, strings = strings)
    }

    fun notify(context: Context, strings: Strings, notifId: Int = 1) =
        post(context, notifId, strings.reminderTitle, strings.reminderBody, listen = true, strings = strings)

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

/** Receives 3 PM / 9 PM AlarmManager wakeups and re-arms alarms after phone reboot or clock/timezone change. */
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
                        ?: if (LocalTime.now().hour < 18) "reminder_15" else "reminder_21"
                    Reminders.fire(appCtx, slot, Strings(settings.lang))
                    Reminders.scheduleAlarms(appCtx)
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
                ?: if (LocalTime.now().hour < 18) "reminder_15" else "reminder_21"
            Reminders.fire(applicationContext, slot, Strings(settings.lang))
            Reminders.scheduleAlarms(applicationContext)
        }
        return Result.success()
    }
}
