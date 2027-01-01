package uz.abdulaziz.quronsanoq.data.mushaf

import android.content.Context
import android.graphics.Typeface
import android.util.LruCache
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.engine.UpdateInfo

sealed interface FontPackState {
    data object NotInstalled : FontPackState
    /** [done]/[total] — baytlar. */
    data class Downloading(val done: Long, val total: Long) : FontPackState {
        val fraction: Float get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
    }
    data class Installing(val done: Int, val total: Int) : FontPackState {
        val fraction: Float get() = if (total > 0) done.toFloat() / total else 0f
    }
    data object Installed : FontPackState
    data class Failed(val reason: Reason) : FontPackState
    enum class Reason { NETWORK, CHECKSUM, STORAGE }
}

/**
 * 1441-h. Madina mushafi (King Fahd majmuasi) bilan bir xil ko'rinish uchun 604 ta bet shrifti (QCF V4, bir rangli).
 * Ilova hajmini oshirmaslik uchun alohida: GitHub Release'dan (mushaf-1441) bir marta yuklab olinadi (≈53 MB).
 * Release'ni workflow o'zi yasaydi; yonidagi mushaf-1441.json da SHA-256 va hajm bor — zip shu bilan tekshiriladi.
 * Uzilib qolsa, qolgan joyidan davom etadi. Wi-Fi'da o'qish oynasi ochilganda o'zi boshlanadi.
 */
class MushafFonts(private val context: Context, private val scope: CoroutineScope) {

    private val dir: File get() = File(context.filesDir, "mushaf_1441")
    private val marker: File get() = File(dir, "ok-$PACK_VERSION")
    private val partFile: File get() = File(context.cacheDir, "mushaf-1441.zip.part")

    init {
        // 1405 nashrining eski shriftlari (3.0.9 gacha) endi kerak emas — qatorlar 1441 bo'yicha
        scope.launch(Dispatchers.IO) {
            File(context.filesDir, "mushaf_v1").deleteRecursively()
            File(context.filesDir, "mushaf_v1.tmp").deleteRecursively()
            File(context.cacheDir, "mushaf-v1.zip.part").delete()
        }
    }

    private val _state = MutableStateFlow(if (isInstalled()) FontPackState.Installed else FontPackState.NotInstalled)
    val state: StateFlow<FontPackState> = _state.asStateFlow()

    private var job: Job? = null
    private val typefaces = LruCache<Int, Typeface>(10)

    fun isInstalled(): Boolean = marker.exists()

    /** Bet shrifti; o'rnatilmagan yoki fayl buzilgan bo'lsa null (unda Hafs shrifti ishlatiladi). */
    fun typeface(page: Int): Typeface? {
        if (!isInstalled()) return null
        typefaces.get(page)?.let { return it }
        val f = File(dir, "p$page.ttf")
        if (!f.exists()) return null
        return try {
            Typeface.createFromFile(f).also { typefaces.put(page, it) }
        } catch (e: RuntimeException) {
            null
        }
    }

    /** Fayllar tashqaridan o'zgargan bo'lsa (masalan, sinovda), holatni qayta o'qiydi. */
    fun refresh() {
        if (job?.isActive == true) return
        typefaces.evictAll()
        _state.value = if (isInstalled()) FontPackState.Installed else FontPackState.NotInstalled
    }

    fun sizeOnDisk(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    fun start() {
        if (job?.isActive == true || isInstalled()) return
        job = scope.launch(Dispatchers.IO) { run() }
    }

    /** Pullik bo'lmagan tarmoqda (Wi-Fi) o'zi yuklay boshlaydi; mobil internetda foydalanuvchi tugmani bosadi. */
    fun startIfUnmetered() {
        if (job?.isActive == true || isInstalled()) return
        if (_state.value is FontPackState.Failed) return
        val cm = context.getSystemService(android.net.ConnectivityManager::class.java) ?: return
        val caps = try {
            cm.getNetworkCapabilities(cm.activeNetwork)
        } catch (e: SecurityException) {
            null
        } ?: return
        if (caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        ) {
            start()
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _state.value = if (isInstalled()) FontPackState.Installed else FontPackState.NotInstalled
    }

    fun remove() {
        cancel()
        typefaces.evictAll()
        dir.deleteRecursively()
        partFile.delete()
        _state.value = FontPackState.NotInstalled
    }

    private data class Manifest(val sha256: String, val size: Long)

    private fun fetchManifest(): Manifest {
        val conn = (URL(MANIFEST_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "SahifaSanogi")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
            val text = conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            val o = try {
                org.json.JSONObject(text)
            } catch (e: org.json.JSONException) {
                throw IOException("manifest")
            }
            val sha = o.optString("sha256").lowercase()
            val size = o.optLong("size", 0L)
            if (sha.length != 64 || size <= 0L) throw IOException("manifest")
            return Manifest(sha, size)
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun run() {
        _state.value = FontPackState.Downloading(0L, 0L)
        val manifest: Manifest
        val zip = try {
            manifest = fetchManifest()
            download(manifest.size)
        } catch (e: IOException) {
            _state.value = FontPackState.Failed(FontPackState.Reason.NETWORK)
            return
        } ?: return
        if (sha256(zip) != manifest.sha256) {
            zip.delete()
            _state.value = FontPackState.Failed(FontPackState.Reason.CHECKSUM)
            return
        }
        try {
            install(zip)
            zip.delete()
            _state.value = FontPackState.Installed
        } catch (e: IOException) {
            dir.deleteRecursively()
            _state.value = FontPackState.Failed(FontPackState.Reason.STORAGE)
        }
    }

    private suspend fun download(expectedSize: Long): File? {
        val part = partFile
        var have = if (part.exists()) part.length() else 0L
        if (have > expectedSize) {
            part.delete()
            have = 0L
        }
        val conn = (URL(PACK_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "SahifaSanogi")
            if (have > 0) setRequestProperty("Range", "bytes=$have-")
        }
        try {
            val code = conn.responseCode
            val append = code == HttpURLConnection.HTTP_PARTIAL && have > 0
            if (code != HttpURLConnection.HTTP_OK && !append) throw IOException("HTTP $code")
            if (!append) have = 0L
            val total = if (append) have + conn.contentLengthLong.coerceAtLeast(0L) else conn.contentLengthLong.takeIf { it > 0 } ?: expectedSize
            _state.value = FontPackState.Downloading(have, total)
            conn.inputStream.use { input ->
                java.io.FileOutputStream(part, append).use { out ->
                    val buf = ByteArray(64 * 1024)
                    var last = 0L
                    while (scope.isActive) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        have += n
                        if (have - last >= 256 * 1024) {
                            last = have
                            _state.value = FontPackState.Downloading(have, total)
                        }
                    }
                }
            }
            if (!scope.isActive) return null
            _state.value = FontPackState.Downloading(have, total)
            return part
        } finally {
            conn.disconnect()
        }
    }

    private fun install(zip: File) {
        val tmp = File(context.filesDir, "mushaf_1441.tmp")
        tmp.deleteRecursively()
        if (!tmp.mkdirs()) throw IOException("papka yaratilmadi")
        var count = 0
        ZipInputStream(zip.inputStream().buffered()).use { zin ->
            while (true) {
                val e = zin.nextEntry ?: break
                val name = e.name.substringAfterLast('/')
                if (!e.isDirectory && NAME_RX.matches(name)) {
                    File(tmp, name).outputStream().use { zin.copyTo(it, 64 * 1024) }
                    count++
                    if (count % 20 == 0) _state.value = FontPackState.Installing(count, PAGES)
                }
                zin.closeEntry()
            }
        }
        if (count != PAGES) throw IOException("shriftlar soni $count")
        File(tmp, "ok-$PACK_VERSION").writeText("$count")
        dir.deleteRecursively()
        if (!tmp.renameTo(dir)) throw IOException("papka nomlanmadi")
        typefaces.evictAll()
    }

    companion object {
        const val PAGES = 604
        const val PACK_VERSION = 1
        private const val BASE = "https://github.com/Abdulaziz0110/SahifaSanogi/releases/download/mushaf-1441/"
        const val PACK_URL = BASE + "mushaf-1441.zip"
        const val MANIFEST_URL = BASE + "mushaf-1441.json"
        /** Taxminiy hajm: manifest kelguncha foiz chizig'i uchun. */
        const val APPROX_SIZE = 52_900_000L
        private val NAME_RX = Regex("""p\d{1,3}\.ttf""")

        fun sha256(file: File): String = file.inputStream().use { sha256(it) }

        fun sha256(input: InputStream): String {
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
            return UpdateInfo.toHex(md.digest())
        }
    }
}
