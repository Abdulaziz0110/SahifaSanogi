package uz.abdulaziz.quronsanoq.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.BuildConfig
import uz.abdulaziz.quronsanoq.data.BackupManager
import uz.abdulaziz.quronsanoq.data.SettingsStore
import uz.abdulaziz.quronsanoq.data.mushaf.MushafFonts
import uz.abdulaziz.quronsanoq.engine.UpdateInfo
import uz.abdulaziz.quronsanoq.engine.UpdatePolicy

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Downloading(val info: UpdateInfo, val done: Long, val total: Long) : UpdateState {
        val fraction: Float get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
    }
    data class Ready(val info: UpdateInfo) : UpdateState
    data class Installing(val info: UpdateInfo) : UpdateState
    data class NeedsPermission(val info: UpdateInfo) : UpdateState
    data class Failed(val reason: Reason) : UpdateState
    enum class Reason { NETWORK, CHECKSUM, INSTALL }
}

/**
 * O'zi yangilanish: GitHub Release'dagi version.json → SahifaSanogi.apk (SHA-256 bilan tekshiriladi).
 * Android 12+ da so'ramasdan o'rnatishga uriniladi; tizim so'rasa, o'rnatish oynasi ochiladi.
 * Ilova ishlatilayotganda o'rnatilmaydi: "Yangilash" bosilganda yoki ilova fonga o'tganda.
 */
class Updater(
    private val context: Context,
    private val scope: CoroutineScope,
    private val settings: SettingsStore,
    private val backup: BackupManager
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var job: Job? = null
    private val apkFile: File get() = File(File(context.cacheDir, "update"), "SahifaSanogi.apk")

    val currentVersion: Int get() = BuildConfig.VERSION_CODE
    val currentName: String get() = BuildConfig.VERSION_NAME

    /** Ilova ochilganda: ko'pi bilan 6 soatda bir marta. */
    fun checkIfDue() {
        if (UpdatePolicy.shouldCheck(settings.lastUpdateCheck, System.currentTimeMillis(), manual = false)) check(manual = false)
    }

    fun check(manual: Boolean) {
        if (job?.isActive == true) return
        val s = _state.value
        if (s is UpdateState.Ready || s is UpdateState.Installing) return
        job = scope.launch(Dispatchers.IO) {
            _state.value = UpdateState.Checking
            val info = try {
                fetchInfo()
            } catch (e: IOException) {
                _state.value = if (manual) UpdateState.Failed(UpdateState.Reason.NETWORK) else UpdateState.Idle
                return@launch
            }
            settings.lastUpdateCheck = System.currentTimeMillis()
            if (info == null || !info.isNewerThan(currentVersion)) {
                _state.value = if (manual) UpdateState.UpToDate else UpdateState.Idle
                return@launch
            }
            download(info)
        }
    }

    private fun fetchInfo(): UpdateInfo? {
        val conn = open(VERSION_URL)
        try {
            if (conn.responseCode == HttpURLConnection.HTTP_NOT_FOUND) return null
            if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
            return UpdateInfo.parse(conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) })
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun download(info: UpdateInfo) {
        val out = apkFile
        out.parentFile?.mkdirs()
        if (out.exists() && MushafFonts.sha256(out) == info.sha256) {
            ready(info)
            return
        }
        out.delete()
        val conn = open(BASE + info.apk)
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.size
            var done = 0L
            _state.value = UpdateState.Downloading(info, 0L, total)
            conn.inputStream.use { input ->
                out.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024)
                    var last = 0L
                    while (scope.isActive) {
                        val n = input.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                        done += n
                        if (done - last > 128 * 1024) {
                            last = done
                            _state.value = UpdateState.Downloading(info, done, total)
                        }
                    }
                }
            }
        } catch (e: IOException) {
            out.delete()
            _state.value = UpdateState.Failed(UpdateState.Reason.NETWORK)
            return
        } finally {
            conn.disconnect()
        }
        if (MushafFonts.sha256(out) != info.sha256) {
            out.delete()
            _state.value = UpdateState.Failed(UpdateState.Reason.CHECKSUM)
            return
        }
        ready(info)
    }

    private fun ready(info: UpdateInfo) {
        settings.pendingNotes = info.notes.joinToString("\n")
        _state.value = UpdateState.Ready(info)
    }

    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission() {
        val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(i)
        } catch (e: android.content.ActivityNotFoundException) {
            // eski/boshqacha qurilma: o'rnatish oynasi o'zi so'raydi
        }
    }

    /**
     * O'rnatish. [userInitiated] — "Yangilash" bosildi; aks holda ilova fonga o'tganda chaqiriladi.
     * O'rnatishdan oldin avtomatik zaxira olinadi.
     */
    fun install(userInitiated: Boolean) {
        val s = _state.value
        val info = when (s) {
            is UpdateState.Ready -> s.info
            is UpdateState.NeedsPermission -> s.info
            else -> return
        }
        if (!canInstall()) {
            _state.value = UpdateState.NeedsPermission(info)
            if (userInitiated) openInstallPermission()
            return
        }
        _state.value = UpdateState.Installing(info)
        scope.launch(Dispatchers.IO) {
            backup.saveSafetySnapshot()
            if (settings.current.autoBackupEnabled) backup.runAutoBackup()
            try {
                commit(apkFile)
            } catch (e: IOException) {
                _state.value = UpdateState.Failed(UpdateState.Reason.INSTALL)
            } catch (e: SecurityException) {
                _state.value = UpdateState.Failed(UpdateState.Reason.INSTALL)
            }
        }
    }

    private fun commit(file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(file.length())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out, 64 * 1024) }
                session.fsync(out)
            }
            val intent = Intent(context, InstallReceiver::class.java).setAction(InstallReceiver.ACTION)
            // Istisno: PackageInstaller natijani shu PendingIntent'ga qo'shimcha (extra) sifatida yozadi,
            // shuning uchun u o'zgaruvchan (MUTABLE) bo'lishi shart. Faqat ilovaning o'z receiver'iga yo'naltirilgan.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pending = PendingIntent.getBroadcast(context, id, intent, flags)
            session.commit(pending.intentSender)
        }
    }

    internal fun onInstallFailed() {
        val s = _state.value
        _state.value = if (s is UpdateState.Installing) UpdateState.Ready(s.info) else UpdateState.Failed(UpdateState.Reason.INSTALL)
    }

    internal fun onUserActionShown() {
        val s = _state.value
        if (s is UpdateState.Installing) _state.value = UpdateState.Ready(s.info)
    }

    fun dismissError() {
        if (_state.value is UpdateState.Failed || _state.value is UpdateState.UpToDate) _state.value = UpdateState.Idle
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "SahifaSanogi/" + BuildConfig.VERSION_NAME)
        setRequestProperty("Cache-Control", "no-cache")
    }

    companion object {
        const val REPO = "Abdulaziz0110/SahifaSanogi"
        const val BASE = "https://github.com/$REPO/releases/latest/download/"
        const val VERSION_URL = BASE + "version.json"
        const val APK_URL = BASE + "SahifaSanogi.apk"
    }
}
