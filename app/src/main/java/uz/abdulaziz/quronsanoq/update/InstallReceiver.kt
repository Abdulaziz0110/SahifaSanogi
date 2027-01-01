package uz.abdulaziz.quronsanoq.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import uz.abdulaziz.quronsanoq.QuronApp
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.work.Notifications

/** PackageInstaller natijasi. Tizim tasdiq so'rasa — ilova ochiq bo'lsa oynani ochadi, aks holda bildirishnoma. */
class InstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val app = context.applicationContext as? QuronApp ?: return
        val updater = app.container.updater
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                } ?: return
                updater.onUserActionShown()
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (app.isInForeground) {
                    try {
                        context.startActivity(confirm)
                        return
                    } catch (e: RuntimeException) {
                        // pastdagi bildirishnoma orqali
                    }
                }
                showNotification(context, confirm)
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> updater.onInstallFailed()
        }
    }

    private fun showNotification(context: Context, confirm: Intent) {
        if (!Notifications.canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT))
        }
        val pi = PendingIntent.getActivity(context, 30, confirm, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.update_ready_title))
            .setContentText(context.getString(R.string.update_ready_text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(3001, n)
        } catch (e: SecurityException) {
            // ruxsat yo'q
        }
    }

    companion object {
        const val ACTION = "uz.abdulaziz.quronsanoq.INSTALL_STATUS"
        private const val CHANNEL = "yangilanish"
    }
}
