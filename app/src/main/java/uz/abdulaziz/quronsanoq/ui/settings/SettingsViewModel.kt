package uz.abdulaziz.quronsanoq.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.data.AppSettings
import uz.abdulaziz.quronsanoq.data.BackupResult

data class SettingsUiState(
    val settings: AppSettings,
    val latestSnapshotAt: Long?,
    val busy: Boolean,
    val audioBytes: Long
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val store = container.settings
    private val backup = container.backupManager
    private val snapshotAt = MutableStateFlow(backup.latestSnapshotTime())
    private val busy = MutableStateFlow(false)
    private val audioBytes = MutableStateFlow(0L)
    private val _messages = Channel<Int>(Channel.BUFFERED)
    val messages: Flow<Int> = _messages.receiveAsFlow()

    val fontPack = container.mushafFonts.state
    val update = container.updater.state

    init {
        refreshAudioSize()
    }

    val state: StateFlow<SettingsUiState> = combine(store.state, snapshotAt, busy, audioBytes) { s, snap, b, a ->
        SettingsUiState(s, snap, b, a)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState(store.current, snapshotAt.value, false, 0L))

    private fun message(@StringRes id: Int) {
        _messages.trySend(id)
    }

    private fun runBusy(block: suspend () -> Unit) {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                busy.value = false
                snapshotAt.value = backup.latestSnapshotTime()
            }
        }
    }

    fun setGoal(minutes: Int) {
        store.setDailyGoal(minutes)
        container.refreshWidget()
    }

    fun setTarget(value: Int) = store.setTarget(value)
    fun setKhatm(value: Int) = store.setKhatmCount(value)
    fun setTheme(mode: Int) = store.setThemeMode(mode)
    fun setReaderTheme(mode: Int) = store.setReaderTheme(mode)
    fun setUseV1(v: Boolean) = store.setUseV1Font(v)
    fun setKeepScreenOn(v: Boolean) = store.setKeepScreenOn(v)
    fun setReciter(id: String) = store.setReciter(id)
    fun downloadFonts() = container.mushafFonts.start()
    fun cancelFonts() = container.mushafFonts.cancel()
    fun removeFonts() = container.mushafFonts.remove()

    fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        store.setReminder(enabled, hour, minute)
        if (enabled) {
            container.workScheduler.scheduleReminder(hour, minute)
            message(R.string.reminder_set)
        } else {
            container.workScheduler.cancelReminder()
        }
    }

    fun notificationDenied() = message(R.string.reminder_permission_denied)

    private fun refreshAudioSize() {
        viewModelScope.launch { audioBytes.value = withContext(Dispatchers.IO) { container.audio.cacheSize() } }
    }

    fun clearAudio() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { container.audio.clearCache() }
            refreshAudioSize()
            message(R.string.audio_cleared)
        }
    }

    fun checkUpdate() = container.updater.check(manual = true)
    fun installUpdate() = container.updater.install(userInitiated = true)

    fun export(uri: Uri) = runBusy {
        message(if (backup.exportTo(uri) == BackupResult.Success) R.string.export_ok else R.string.export_fail)
    }

    fun import(uri: Uri) = runBusy {
        val result = backup.importFrom(uri)
        message(
            when (result) {
                BackupResult.Success -> R.string.import_ok
                BackupResult.FormatError -> R.string.import_bad_format
                else -> R.string.import_fail
            }
        )
        if (result == BackupResult.Success) {
            restartScheduling()
            container.refreshWidget()
        }
    }

    fun setAutoBackupTarget(uri: Uri) = runBusy {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        try {
            container.appContext.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (e: SecurityException) {
            // Ba'zi provayderlar doimiy ruxsat bermaydi — yozib ko'ramiz, natija xabarda ko'rinadi.
        }
        store.setAutoBackup(uri.toString(), true)
        val result = backup.runAutoBackup()
        message(if (result == BackupResult.Success) R.string.auto_backup_ok else R.string.auto_backup_fail)
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        val uri = store.current.autoBackupUri ?: return
        store.setAutoBackup(uri, enabled)
    }

    fun runAutoBackupNow() = runBusy {
        val result = backup.runAutoBackup()
        message(if (result == BackupResult.Success) R.string.auto_backup_ok else R.string.auto_backup_fail)
    }

    fun resetAll() = runBusy {
        backup.saveSafetySnapshot()
        container.repository.resetAllCounts()
        message(R.string.reset_done)
    }

    fun restoreSnapshot() = runBusy {
        val result = backup.restoreLatestSnapshot()
        message(if (result == BackupResult.Success) R.string.snapshot_restored else R.string.snapshot_fail)
        if (result == BackupResult.Success) container.refreshWidget()
    }

    private fun restartScheduling() {
        val s = store.current
        if (s.reminderEnabled) container.workScheduler.scheduleReminder(s.reminderHour, s.reminderMinute)
    }
}
