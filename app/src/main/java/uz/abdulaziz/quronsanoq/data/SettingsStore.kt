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
    val practiceReps: Int,
    val themeMode: Int,
    val readerTheme: Int,
    val useV1Font: Boolean,
    val reciterId: String,
    val ayahRepeat: Int,
    val rangeRepeat: Int,
    val lastPage: Int,
    val lastPageAt: Long,
    val hifzDailyNew: Int,
    val hifzDailyReview: Int,
    val hifzBackward: Boolean,
    val hifzStarted: Boolean,
    val keepScreenOn: Boolean
) {
    val hasLastPage: Boolean get() = lastPage in 1..QuranLayout.STANDARD_PAGES && lastPageAt > 0L
}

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
        // 3.0 dan boshlab ilova ichida haqiqiy 604 betlik Madina mushafi bor: betlar soni o'zgarmaydi.
        totalPages = QuranLayout.STANDARD_PAGES,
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
        practiceReps = prefs.getInt(KEY_PRACTICE_REPS, DEFAULT_PRACTICE_REPS).coerceAtLeast(1),
        themeMode = prefs.getInt(KEY_THEME, 0).coerceIn(0, 2),
        readerTheme = prefs.getInt(KEY_READER_THEME, 0).coerceIn(0, 2),
        useV1Font = prefs.getBoolean(KEY_USE_V1, true),
        reciterId = prefs.getString(KEY_RECITER, null) ?: "alafasy",
        ayahRepeat = prefs.getInt(KEY_AYAH_REPEAT, 1).coerceIn(1, 20),
        rangeRepeat = prefs.getInt(KEY_RANGE_REPEAT, 1).coerceIn(1, 20),
        lastPage = prefs.getInt(KEY_LAST_PAGE, 0),
        lastPageAt = prefs.getLong(KEY_LAST_PAGE_AT, 0L),
        hifzDailyNew = prefs.getInt(KEY_HIFZ_NEW, 1).coerceIn(1, 5),
        hifzDailyReview = prefs.getInt(KEY_HIFZ_REVIEW, 10).coerceIn(2, 40),
        hifzBackward = prefs.getBoolean(KEY_HIFZ_BACKWARD, true),
        hifzStarted = prefs.getBoolean(KEY_HIFZ_STARTED, false),
        keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true)
    )

    private inline fun edit(block: SharedPreferences.Editor.() -> Unit) {
        val editor = prefs.edit()
        editor.block()
        editor.apply()
        _state.value = read()
    }

    fun setCoreValues(targetCount: Int, khatmCount: Int, dailyGoalMinutes: Int) = edit {
        putInt(KEY_TARGET, targetCount.coerceIn(1, MAX_TARGET))
        putInt(KEY_TOTAL_PAGES, QuranLayout.STANDARD_PAGES)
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

    fun setTarget(value: Int) = edit { putInt(KEY_TARGET, value.coerceIn(1, MAX_TARGET)) }

    fun setDailyGoal(minutes: Int) = edit { putInt(KEY_DAILY_GOAL, minutes.coerceIn(1, MAX_DAILY_GOAL)) }

    fun setThemeMode(mode: Int) = edit { putInt(KEY_THEME, mode.coerceIn(0, 2)) }

    fun setReaderTheme(mode: Int) = edit { putInt(KEY_READER_THEME, mode.coerceIn(0, 2)) }

    fun setUseV1Font(value: Boolean) = edit { putBoolean(KEY_USE_V1, value) }

    fun setKeepScreenOn(value: Boolean) = edit { putBoolean(KEY_KEEP_SCREEN_ON, value) }

    fun setReciter(id: String) = edit { putString(KEY_RECITER, id) }

    fun setRepeats(ayahRepeat: Int, rangeRepeat: Int) = edit {
        putInt(KEY_AYAH_REPEAT, ayahRepeat.coerceIn(1, 20))
        putInt(KEY_RANGE_REPEAT, rangeRepeat.coerceIn(1, 20))
    }

    /** O'quvchida ochilgan oxirgi bet ("Davom etish" uchun). Tez-tez chaqiriladi, holat faqat bet o'zgarsa yangilanadi. */
    fun setLastPage(page: Int, time: Long) {
        if (page == current.lastPage && time - current.lastPageAt < 60_000L) return
        edit {
            putInt(KEY_LAST_PAGE, page)
            putLong(KEY_LAST_PAGE_AT, time)
        }
    }

    fun setHifz(dailyNew: Int, dailyReview: Int, backward: Boolean) = edit {
        putInt(KEY_HIFZ_NEW, dailyNew.coerceIn(1, 5))
        putInt(KEY_HIFZ_REVIEW, dailyReview.coerceIn(2, 40))
        putBoolean(KEY_HIFZ_BACKWARD, backward)
        putBoolean(KEY_HIFZ_STARTED, true)
    }

    // --- yangilanish (ilova holati, foydalanuvchi ko'rmaydi)
    var lastUpdateCheck: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) { prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, value).apply() }

    var lastSeenVersion: Int
        get() = prefs.getInt(KEY_LAST_SEEN_VERSION, 0)
        set(value) { prefs.edit().putInt(KEY_LAST_SEEN_VERSION, value).apply() }

    /** Yuklab olingan yangilanishning "Nima yangi" qatorlari (yangi versiya birinchi ochilganda ko'rsatiladi). */
    var pendingNotes: String
        get() = prefs.getString(KEY_PENDING_NOTES, null) ?: ""
        set(value) { prefs.edit().putString(KEY_PENDING_NOTES, value).apply() }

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
        private const val KEY_THEME = "theme_mode"
        private const val KEY_READER_THEME = "reader_theme"
        private const val KEY_USE_V1 = "use_v1_font"
        private const val KEY_RECITER = "reciter"
        private const val KEY_AYAH_REPEAT = "ayah_repeat"
        private const val KEY_RANGE_REPEAT = "range_repeat"
        private const val KEY_LAST_PAGE = "last_page"
        private const val KEY_LAST_PAGE_AT = "last_page_at"
        private const val KEY_HIFZ_NEW = "hifz_daily_new"
        private const val KEY_HIFZ_REVIEW = "hifz_daily_review"
        private const val KEY_HIFZ_BACKWARD = "hifz_backward"
        private const val KEY_HIFZ_STARTED = "hifz_started"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        private const val KEY_LAST_SEEN_VERSION = "last_seen_version"
        private const val KEY_PENDING_NOTES = "pending_notes"

        const val DEFAULT_TARGET = 20
        const val DEFAULT_DAILY_GOAL = 60
        const val DEFAULT_REMINDER_HOUR = 20
        const val DEFAULT_PRACTICE_PAGES = 5
        const val DEFAULT_PRACTICE_REPS = 5
        const val MAX_TOTAL_PAGES = 2000
        const val MAX_DAILY_GOAL = 600
        const val MAX_TARGET = 200

        /** 2: juzlar haqiqiy mushaf bo'yicha (QuranLayout). */
        const val CURRENT_JUZ_MAPPING_VERSION = 2
    }
}
