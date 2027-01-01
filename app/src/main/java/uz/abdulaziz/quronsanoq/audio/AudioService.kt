package uz.abdulaziz.quronsanoq.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.MainActivity
import uz.abdulaziz.quronsanoq.QuronApp
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.engine.AudioPlan
import uz.abdulaziz.quronsanoq.work.Notifications

/** Ekran o'chganda ham tilovat davom etishi uchun oldingi plan xizmati (bildirishnoma bilan). */
class AudioService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as? QuronApp ?: return START_NOT_STICKY
        val audio = app.container.audio
        when (intent?.action) {
            ACTION_TOGGLE -> audio.toggle()
            ACTION_NEXT -> audio.next()
            ACTION_STOP -> audio.stop()
        }
        if (!started) {
            started = true
            ensureChannel(this)
            val first = build(audio.state.value)
            try {
                ServiceCompat.startForeground(
                    this, NOTIF_ID, first,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
                )
            } catch (e: RuntimeException) {
                stopSelf()
                return START_NOT_STICKY
            }
            scope.launch {
                audio.state.collect { s ->
                    if (!s.active && s.status != AudioStatus.ERROR) {
                        ServiceCompat.stopForeground(this@AudioService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        notifySafe(build(s))
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun notifySafe(n: Notification) {
        if (!Notifications.canNotify(this)) return
        try {
            NotificationManagerCompat.from(this).notify(NOTIF_ID, n)
        } catch (e: SecurityException) {
            // bildirishnoma ruxsati yo'q
        }
    }

    private fun build(s: AudioState): Notification {
        val open = PendingIntent.getActivity(
            this, 10, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val title = if (s.surah > 0) getString(R.string.audio_notif_title, s.surah, s.ayah) else getString(R.string.audio_title)
        val reciter = AudioPlan.reciter(s.reciterId).nameUz
        val playing = s.status == AudioStatus.PLAYING || s.status == AudioStatus.LOADING
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(reciter)
            .setContentIntent(open)
            .setOngoing(playing)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                if (playing) R.drawable.ic_pause else R.drawable.ic_play,
                getString(if (playing) R.string.audio_pause else R.string.audio_play),
                action(ACTION_TOGGLE, 11)
            )
            .addAction(R.drawable.ic_next, getString(R.string.audio_next), action(ACTION_NEXT, 12))
            .addAction(R.drawable.ic_stop, getString(R.string.audio_stop), action(ACTION_STOP, 13))
            .build()
    }

    private fun action(name: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code, Intent(this, AudioService::class.java).setAction(name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL = "tilovat"
        private const val NOTIF_ID = 2001
        const val ACTION_TOGGLE = "uz.abdulaziz.quronsanoq.audio.TOGGLE"
        const val ACTION_NEXT = "uz.abdulaziz.quronsanoq.audio.NEXT"
        const val ACTION_STOP = "uz.abdulaziz.quronsanoq.audio.STOP"

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL) != null) return
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.audio_channel), NotificationManager.IMPORTANCE_LOW)
            )
        }
    }
}
