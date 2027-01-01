package uz.abdulaziz.quronsanoq

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.audio.AudioController
import uz.abdulaziz.quronsanoq.audio.AudioService
import uz.abdulaziz.quronsanoq.data.AppDatabase
import uz.abdulaziz.quronsanoq.data.BackupManager
import uz.abdulaziz.quronsanoq.data.BookmarkRepository
import uz.abdulaziz.quronsanoq.data.DuaRepository
import uz.abdulaziz.quronsanoq.data.HifzRepository
import uz.abdulaziz.quronsanoq.data.QuranRepository
import uz.abdulaziz.quronsanoq.data.SettingsStore
import uz.abdulaziz.quronsanoq.data.mushaf.MushafFonts
import uz.abdulaziz.quronsanoq.data.mushaf.QuranDb
import uz.abdulaziz.quronsanoq.update.CrashLog
import uz.abdulaziz.quronsanoq.update.Updater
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
    val quranDb = QuranDb(appContext)
    val mushafFonts = MushafFonts(appContext, applicationScope)
    val hifz = HifzRepository(database)
    val bookmarks = BookmarkRepository(database)
    val duas = DuaRepository(appContext, quranDb, database)
    val audio = AudioController(appContext, applicationScope, settings, quranDb)
    val updater = Updater(appContext, applicationScope, settings, backupManager)

    suspend fun refreshWidgetNow() {
        TodayWidget().updateAll(appContext)
    }

    fun refreshWidget() {
        applicationScope.launch { refreshWidgetNow() }
    }
}

open class QuronApp : Application() {

    lateinit var container: AppContainer
        private set

    private var started = 0

    /** Ilova oynasi ko'rinib turibdimi (yangilanishni o'rnatish vaqtini tanlash uchun). */
    val isInForeground: Boolean get() = started > 0

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        container = AppContainer(this)
        Notifications.createChannels(this)
        AudioService.ensureChannel(this)
        container.workScheduler.ensureMaintenance()
        val s = container.settings.current
        if (s.reminderEnabled) container.workScheduler.scheduleReminder(s.reminderHour, s.reminderMinute)
        container.applicationScope.launch {
            container.repository.ensureInitialized()
            container.repository.closeOrphanSessions()
        }
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                started++
            }

            override fun onActivityStopped(activity: Activity) {
                started = (started - 1).coerceAtLeast(0)
                // Ilova fonga o'tdi: tayyor yangilanish bo'lsa, shu payt o'rnatiladi (ishlatayotganda emas).
                if (started == 0 && !activity.isChangingConfigurations && !container.audio.state.value.active) {
                    container.updater.install(userInitiated = false)
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}
