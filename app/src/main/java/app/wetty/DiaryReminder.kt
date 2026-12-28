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

    suspend fun refresh(context: Context, store: ProfileStore, reset: Boolean = false, delivered: Instant? = null) {
        lock.withLock {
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

    suspend fun dismiss(context: Context) {
        lock.withLock { context.getSystemService(NotificationManager::class.java).cancel(ID) }
    }

    private fun post(context: Context, manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val launch = Intent(context, MainActivity::class.java)
            .setAction(OPEN_DIARY)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val open = PendingIntent.getActivity(context, ID, launch, PendingIntent.FLAG_IMMUTABLE)
        manager.notify(ID, Notification.Builder(context, CHANNEL)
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
        val pending = goAsync()
        val app = context.applicationContext as WettyApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                DiaryReminder.refresh(app, app.profileStore, reset = delivered == null, delivered = delivered)
            } catch (_: IOException) {
                // A failed read must never generate a notification.
            } finally {
                pending.finish()
            }
        }
    }
}
