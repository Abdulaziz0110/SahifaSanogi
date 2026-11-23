package uz.abdulaziz.quronsanoq.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uz.abdulaziz.quronsanoq.engine.QuranLayout

data class AppSettings(
    val targetCount: Int,
    val totalPages: Int,
    val khatmCount: Int,
    val dailyGoalMinutes: Int,
    val reminderEnabled: Boolean,
    val reminderHour: Int,
    val reminderMinute: Int,
    val autoBackupUri: String?,
    val autoBackupEnabled: Boolean,
    val lastBackupAt: Long,
    val lastAutoBackupAt: Long,
    val lastAutoBackupOk: Boolean,
    val practicePageCount: Int,
    val practiceReps: Int
)

/**
 * Sozlamalar. Eski ilovadagi fayl nomi va kalitlari saqlangan,
 * shuning uchun yangilanganda maqsad, betlar soni va hatmlar yo'qolmaydi.
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    val current: AppSettings get() = _state.value

    var juzMappingVersion: Int
        get() = prefs.getInt(KEY_JUZ_MAPPING_VERSION, 0)
        set(value) { prefs.edit().putInt(KEY_JUZ_MAPPING_VERSION, value).apply() }

    private fun read(): AppSettings = AppSettings(
        targetCount = prefs.getInt(KEY_TARGET, DEFAULT_TARGET).coerceAtLeast(1),
        totalPages = prefs.getInt(KEY_TOTAL_PAGES, QuranLayout.STANDARD_PAGES).coerceIn(1, MAX_TOTAL_PAGES),
        khatmCount = prefs.getInt(KEY_KHATM_COUNT, 0).coerceAtLeast(0),
        dailyGoalMinutes = prefs.getInt(KEY_DAILY_GOAL, DEFAULT_DAILY_GOAL).coerceIn(1, MAX_DAILY_GOAL),
        reminderEnabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false),
        reminderHour = prefs.getInt(KEY_REMINDER_HOUR, DEFAULT_REMINDER_HOUR).coerceIn(0, 23),
        reminderMinute = prefs.getInt(KEY_REMINDER_MINUTE, 0).coerceIn(0, 59),
        autoBackupUri = prefs.getString(KEY_AUTO_BACKUP_URI, null),
        autoBackupEnabled = prefs.getBoolean(KEY_AUTO_BACKUP_ENABLED, false),
        lastBackupAt = prefs.getLong(KEY_LAST_BACKUP_AT, 0L),
        lastAutoBackupAt = prefs.getLong(KEY_LAST_AUTO_BACKUP_AT, 0L),
        lastAutoBackupOk = prefs.getBoolean(KEY_LAST_AUTO_BACKUP_OK, true),
        practicePageCount = prefs.getInt(KEY_PRACTICE_PAGES, DEFAULT_PRACTICE_PAGES).coerceAtLeast(1),
        practiceReps = prefs.getInt(KEY_PRACTICE_REPS, DEFAULT_PRACTICE_REPS).coerceAtLeast(1)
    )

    private inline fun edit(block: SharedPreferences.Editor.() -> Unit) {
        val editor = prefs.edit()
        editor.block()
        editor.apply()
        _state.value = read()
    }

    fun setCoreValues(targetCount: Int, totalPages: Int, khatmCount: Int, dailyGoalMinutes: Int) = edit {
        putInt(KEY_TARGET, targetCount.coerceAtLeast(1))
        putInt(KEY_TOTAL_PAGES, totalPages.coerceIn(1, MAX_TOTAL_PAGES))
        putInt(KEY_KHATM_COUNT, khatmCount.coerceAtLeast(0))
        putInt(KEY_DAILY_GOAL, dailyGoalMinutes.coerceIn(1, MAX_DAILY_GOAL))
    }

    fun setKhatmCount(value: Int) = edit { putInt(KEY_KHATM_COUNT, value.coerceAtLeast(0)) }

    fun setReminder(enabled: Boolean, hour: Int, minute: Int) = edit {
        putBoolean(KEY_REMINDER_ENABLED, enabled)
        putInt(KEY_REMINDER_HOUR, hour.coerceIn(0, 23))
        putInt(KEY_REMINDER_MINUTE, minute.coerceIn(0, 59))
    }

    fun setAutoBackup(uri: String?, enabled: Boolean) = edit {
        if (uri == null) remove(KEY_AUTO_BACKUP_URI) else putString(KEY_AUTO_BACKUP_URI, uri)
        putBoolean(KEY_AUTO_BACKUP_ENABLED, enabled && uri != null)
    }

    fun markManualBackup(time: Long) = edit { putLong(KEY_LAST_BACKUP_AT, time) }

    fun markAutoBackup(time: Long, ok: Boolean) = edit {
        putBoolean(KEY_LAST_AUTO_BACKUP_OK, ok)
        if (ok) {
            putLong(KEY_LAST_AUTO_BACKUP_AT, time)
            putLong(KEY_LAST_BACKUP_AT, time)
        }
    }

    fun setPracticeDefaults(pageCount: Int, reps: Int) = edit {
        putInt(KEY_PRACTICE_PAGES, pageCount.coerceAtLeast(1))
        putInt(KEY_PRACTICE_REPS, reps.coerceAtLeast(1))
    }

    companion object {
        private const val FILE = "quron_sanoq_prefs"
        private const val KEY_TARGET = "target_count"
        private const val KEY_TOTAL_PAGES = "total_pages"
        private const val KEY_KHATM_COUNT = "khatm_count"
        private const val KEY_JUZ_MAPPING_VERSION = "juz_mapping_version"
        private const val KEY_LAST_BACKUP_AT = "last_backup_at"
        private const val KEY_DAILY_GOAL = "daily_goal_minutes"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"
        private const val KEY_AUTO_BACKUP_URI = "auto_backup_uri"
        private const val KEY_AUTO_BACKUP_ENABLED = "auto_backup_enabled"
        private const val KEY_LAST_AUTO_BACKUP_AT = "last_auto_backup_at"
        private const val KEY_LAST_AUTO_BACKUP_OK = "last_auto_backup_ok"
        private const val KEY_PRACTICE_PAGES = "practice_page_count"
        private const val KEY_PRACTICE_REPS = "practice_reps"

        const val DEFAULT_TARGET = 20
        const val DEFAULT_DAILY_GOAL = 60
        const val DEFAULT_REMINDER_HOUR = 20
        const val DEFAULT_PRACTICE_PAGES = 5
        const val DEFAULT_PRACTICE_REPS = 5
        const val MAX_TOTAL_PAGES = 2000
        const val MAX_DAILY_GOAL = 600

        /** 2: juzlar haqiqiy mushaf bo'yicha (QuranLayout). */
        const val CURRENT_JUZ_MAPPING_VERSION = 2
    }
}
