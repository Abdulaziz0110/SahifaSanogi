package uz.abdulaziz.quronsanoq.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import uz.abdulaziz.quronsanoq.MainActivity
import uz.abdulaziz.quronsanoq.QuronApp
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.data.DayMath
import uz.abdulaziz.quronsanoq.engine.DurationFormat

object Notifications {
    const val CHANNEL_REMINDER = "daily_reminder"
    private const val ID_REMINDER = 1001

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_REMINDER,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = context.getString(R.string.notif_channel_desc) }
        manager.createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun showReminder(context: Context, minutesDone: Long, goalMinutes: Int) {
        if (!canNotify(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val text = context.getString(R.string.notif_reminder_text, minutesDone, goalMinutes)
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_reminder_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                NotificationManagerCompat.from(context).notify(ID_REMINDER, notification)
            }
        } catch (e: SecurityException) {
            // Ruxsat shu orada olib qo'yilgan bo'lsa, bildirishnoma ko'rsatilmaydi.
        }
    }
}

/** Kunlik eslatma: maqsad hali bajarilmagan bo'lsa bildirishnoma chiqaradi. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? QuronApp ?: return Result.success()
        val container = app.container
        val settings = container.settings.current
        if (!settings.reminderEnabled) return Result.success()
        val today = DayMath.today()
        val from = DayMath.startOfDay(today)
        val to = DayMath.startOfDay(today.plusDays(1))
        val active = container.repository.activeMillisBetween(from, to)
        val doneMinutes = DurationFormat.minutes(active)
        if (doneMinutes < settings.dailyGoalMinutes) {
            Notifications.showReminder(applicationContext, doneMinutes, settings.dailyGoalMinutes)
        }
        return Result.success()
    }
}

/** Kunlik xizmat: avto-zaxira va vidjetni yangilash. */
class MaintenanceWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? QuronApp ?: return Result.success()
        val container = app.container
        if (container.settings.current.autoBackupEnabled) {
            container.backupManager.runAutoBackup()
        }
        container.refreshWidgetNow()
        return Result.success()
    }
}

class WorkScheduler(private val context: Context) {

    private val wm get() = WorkManager.getInstance(context)

    fun scheduleReminder(hour: Int, minute: Int) {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(hour, minute)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val zone = ZoneId.systemDefault()
        val delay = next.atZone(zone).toInstant().toEpochMilli() - System.currentTimeMillis()
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork(REMINDER, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }

    fun cancelReminder() {
        wm.cancelUniqueWork(REMINDER)
    }

    fun ensureMaintenance() {
        val request = PeriodicWorkRequestBuilder<MaintenanceWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        wm.enqueueUniquePeriodicWork(MAINTENANCE, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    companion object {
        private const val REMINDER = "daily_reminder"
        private const val MAINTENANCE = "daily_maintenance"
    }
}
