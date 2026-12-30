package app.wetty

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.time.Instant
import java.time.ZonedDateTime

internal object DiaryReminder {
    const val CHANNEL = "wetty_reminders"
    const val OPEN_DIARY = "app.wetty.OPEN_DIARY"
    const val OPEN_CYCLE = "app.wetty.OPEN_CYCLE"
    internal const val EXTRA_KIND = "kind"
    internal const val ACTION = "app.wetty.REMINDER"
    internal const val EXTRA_DUE = "due"
    private const val ID = 1
    private const val ALARM_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT
    private val lock = Mutex()

    fun canNotify(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    suspend fun refresh(
        context: Context, store: ProfileStore, reset: Boolean = false,
        delivered: Instant? = null, deliveredKind: CycleReminder? = null
    ) {
        lock.withLock {
            refreshCycles(context, store, reset, delivered, deliveredKind)
            refreshDiary(context, store, reset, delivered.takeIf { deliveredKind == null })
        }
    }

    private suspend fun refreshDiary(context: Context, store: ProfileStore, reset: Boolean, delivered: Instant?) {
        run {
            val alarms = context.getSystemService(AlarmManager::class.java)
            val manager = context.getSystemService(NotificationManager::class.java)
            val operation = Intent(context, ReminderReceiver::class.java).setAction(ACTION)
            val existing = PendingIntent.getBroadcast(context, ID, operation, ALARM_FLAGS or PendingIntent.FLAG_NO_CREATE)
            val minute = store.activeReminderMinute()
            if (minute == null || !canNotify(context)) {
                existing?.let { alarms.cancel(it); it.cancel() }
                manager.cancel(ID)
                return
            }
            val now = ZonedDateTime.now()
            if (reset || existing == null) {
                existing?.let { alarms.cancel(it); it.cancel() }
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL, "Напоминания Ветти", NotificationManager.IMPORTANCE_DEFAULT)
                )
                val next = nextReminder(now, minute).toInstant().toEpochMilli()
                operation.putExtra(EXTRA_DUE, next)
                val alarm = PendingIntent.getBroadcast(context, ID, operation, ALARM_FLAGS)
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm)
            }

            if (delivered != null && isReminderDue(now, minute, delivered) &&
                store.claimDiaryReminder(now.toLocalDate(), minute)
            ) {
                post(context, manager)
            }
        }
    }

    private suspend fun refreshCycles(
        context: Context, store: ProfileStore, reset: Boolean, delivered: Instant?, deliveredKind: CycleReminder?
    ) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val manager = context.getSystemService(NotificationManager::class.java)
        val profile = store.reminderProfile()
        val now = ZonedDateTime.now()
        val allowed = canNotify(context)
        for (kind in CycleReminder.entries) {
            val operation = Intent(context, ReminderReceiver::class.java).setAction(ACTION)
                .setData(android.net.Uri.parse("wetty://reminder/" + kind.id))
            val existing = PendingIntent.getBroadcast(context, kind.requestCode, operation,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)
            val active = profile != null && allowed && kind in profile.preferences.cycleReminders
            val due = if (active) nextCycleReminder(checkNotNull(profile), kind, now) else null
            if (reset || !active || kind == deliveredKind) existing?.let { alarms.cancel(it); it.cancel() }
            if (reset || !active) manager.cancel(kind.requestCode)
            if (due != null && (reset || kind == deliveredKind || existing == null)) {
                operation.putExtra(EXTRA_DUE, due.toInstant().toEpochMilli()).putExtra(EXTRA_KIND, kind.id)
                val pending = PendingIntent.getBroadcast(context, kind.requestCode, operation,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due.toInstant().toEpochMilli(), pending)
            }
        }
        if (allowed && delivered != null && deliveredKind != null &&
            store.claimCycleReminder(deliveredKind, delivered.atZone(now.zone), now)
        ) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Напоминания Ветти", NotificationManager.IMPORTANCE_DEFAULT)
            )
            post(context, manager, deliveredKind.requestCode, OPEN_CYCLE, deliveredKind)
        }
    }

    suspend fun dismiss(context: Context) {
        lock.withLock { context.getSystemService(NotificationManager::class.java).cancel(ID) }
    }

    private fun post(
        context: Context, manager: NotificationManager, id: Int = ID, action: String = OPEN_DIARY, kind: CycleReminder? = null
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val launch = Intent(context, MainActivity::class.java)
            .setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        kind?.let { launch.putExtra(EXTRA_KIND, it.id) }
        val open = PendingIntent.getActivity(context, id, launch,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(id, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder_drop)
            .setContentTitle("Ветти")
            .setContentText("Время твоего напоминания")
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val delivered = when (intent.action) {
            DiaryReminder.ACTION -> intent.getLongExtra(DiaryReminder.EXTRA_DUE, 0)
                .takeIf { it > 0 }?.let(Instant::ofEpochMilli) ?: return
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> null
            else -> return
        }
        val kind = intent.getStringExtra(DiaryReminder.EXTRA_KIND)?.let { id ->
            CycleReminder.entries.firstOrNull { it.id == id } ?: return
        }
        val pending = goAsync()
        val app = context.applicationContext as WettyApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                DiaryReminder.refresh(app, app.profileStore, reset = delivered == null, delivered = delivered, deliveredKind = kind)
            } catch (_: IOException) {
                // A failed read must never generate a notification.
            } finally {
                pending.finish()
            }
        }
    }
}
