package uz.abdulaziz.quronsanoq

import android.app.Application
import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.data.AppDatabase
import uz.abdulaziz.quronsanoq.data.BackupManager
import uz.abdulaziz.quronsanoq.data.QuranRepository
import uz.abdulaziz.quronsanoq.data.SettingsStore
import uz.abdulaziz.quronsanoq.widget.TodayWidget
import uz.abdulaziz.quronsanoq.work.Notifications
import uz.abdulaziz.quronsanoq.work.WorkScheduler

/** Qo'lda bog'liqliklar (DI) konteyneri. Ilova bo'yicha bitta nusxa. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val database: AppDatabase = AppDatabase.build(appContext)
    val settings = SettingsStore(appContext)
    val repository = QuranRepository(database, settings)
    val backupManager = BackupManager(appContext, repository, settings)
    val workScheduler = WorkScheduler(appContext)

    suspend fun refreshWidgetNow() {
        TodayWidget().updateAll(appContext)
    }

    fun refreshWidget() {
        applicationScope.launch { refreshWidgetNow() }
    }
}

class QuronApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannels(this)
        container.workScheduler.ensureMaintenance()
        val s = container.settings.current
        if (s.reminderEnabled) container.workScheduler.scheduleReminder(s.reminderHour, s.reminderMinute)
        container.applicationScope.launch {
            container.repository.ensureInitialized()
            container.repository.closeOrphanSessions()
        }
    }
}
