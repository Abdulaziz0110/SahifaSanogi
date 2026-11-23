package uz.abdulaziz.quronsanoq.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.abdulaziz.quronsanoq.engine.BackupCodec
import uz.abdulaziz.quronsanoq.engine.BackupFormatException

sealed class BackupResult {
    data object Success : BackupResult()
    data object IoError : BackupResult()
    data object FormatError : BackupResult()
    data object NoTarget : BackupResult()
    data object NoSnapshot : BackupResult()
}

/**
 * Zaxira nusxalar:
 *  - qo'lda eksport/import (foydalanuvchi tanlagan fayl, masalan Google Drive),
 *  - avto-zaxira (bir marta tanlangan faylni har kuni qayta yozish),
 *  - xavfsizlik nusxalari (import, tozalash va betlar sonini o'zgartirishdan oldin ilova ichida).
 */
class BackupManager(
    private val context: Context,
    private val repository: QuranRepository,
    private val settings: SettingsStore
) {
    private val resolver get() = context.contentResolver
    private val safetyDir: File get() = File(context.filesDir, "safety")

    suspend fun exportTo(uri: Uri): BackupResult = withContext(Dispatchers.IO) {
        val result = writeJson(uri, BackupCodec.encode(repository.snapshot()))
        if (result == BackupResult.Success) settings.markManualBackup(System.currentTimeMillis())
        result
    }

    suspend fun importFrom(uri: Uri): BackupResult = withContext(Dispatchers.IO) {
        val text = try {
            resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        } ?: return@withContext BackupResult.IoError
        val data = try {
            BackupCodec.decode(text)
        } catch (e: BackupFormatException) {
            return@withContext BackupResult.FormatError
        }
        saveSafetySnapshot()
        repository.restore(data)
        BackupResult.Success
    }

    /** Avto-zaxira: tanlangan faylga joriy holatni yozadi. */
    suspend fun runAutoBackup(): BackupResult = withContext(Dispatchers.IO) {
        val s = settings.current
        val target = s.autoBackupUri ?: return@withContext BackupResult.NoTarget
        val uri = try {
            Uri.parse(target)
        } catch (e: IllegalArgumentException) {
            return@withContext BackupResult.NoTarget
        }
        val result = writeJson(uri, BackupCodec.encode(repository.snapshot()))
        settings.markAutoBackup(System.currentTimeMillis(), result == BackupResult.Success)
        result
    }

    /** Xavf tug'diruvchi amaldan oldin ilova ichida nusxa saqlaydi (oxirgi 5 tasi qoladi). */
    suspend fun saveSafetySnapshot(): Boolean = withContext(Dispatchers.IO) {
        try {
            val dir = safetyDir
            if (!dir.exists() && !dir.mkdirs()) return@withContext false
            val file = File(dir, "snapshot_${System.currentTimeMillis()}.json")
            file.writeText(BackupCodec.encode(repository.snapshot()), Charsets.UTF_8)
            val all = snapshotFiles()
            if (all.size > MAX_SNAPSHOTS) {
                all.drop(MAX_SNAPSHOTS).forEach { it.delete() }
            }
            true
        } catch (e: IOException) {
            false
        }
    }

    /** Eng yangi xavfsizlik nusxasi vaqti, bo'lmasa null. */
    fun latestSnapshotTime(): Long? = snapshotFiles().firstOrNull()?.lastModified()

    suspend fun restoreLatestSnapshot(): BackupResult = withContext(Dispatchers.IO) {
        val file = snapshotFiles().firstOrNull() ?: return@withContext BackupResult.NoSnapshot
        val data = try {
            BackupCodec.decode(file.readText(Charsets.UTF_8))
        } catch (e: IOException) {
            return@withContext BackupResult.IoError
        } catch (e: BackupFormatException) {
            return@withContext BackupResult.FormatError
        }
        repository.restore(data)
        file.delete()
        BackupResult.Success
    }

    private fun snapshotFiles(): List<File> =
        (safetyDir.listFiles()?.toList() ?: emptyList())
            .filter { it.isFile && it.name.startsWith("snapshot_") && it.name.endsWith(".json") }
            .sortedByDescending { it.lastModified() }

    private fun writeJson(uri: Uri, json: String): BackupResult {
        val bytes = json.toByteArray(Charsets.UTF_8)
        return try {
            val stream = try {
                resolver.openOutputStream(uri, "wt")
            } catch (e: FileNotFoundException) {
                resolver.openOutputStream(uri, "w")
            } catch (e: IllegalArgumentException) {
                resolver.openOutputStream(uri, "w")
            } catch (e: UnsupportedOperationException) {
                resolver.openOutputStream(uri, "w")
            }
            if (stream == null) {
                BackupResult.IoError
            } else {
                stream.use { it.write(bytes) }
                BackupResult.Success
            }
        } catch (e: IOException) {
            BackupResult.IoError
        } catch (e: SecurityException) {
            BackupResult.IoError
        } catch (e: IllegalArgumentException) {
            BackupResult.IoError
        }
    }

    companion object {
        private const val MAX_SNAPSHOTS = 5
    }
}
