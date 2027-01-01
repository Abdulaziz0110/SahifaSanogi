package uz.abdulaziz.quronsanoq.data

import android.content.Context
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import uz.abdulaziz.quronsanoq.data.mushaf.QuranDb
import uz.abdulaziz.quronsanoq.engine.DuaBook
import uz.abdulaziz.quronsanoq.engine.DuaCatalog
import uz.abdulaziz.quronsanoq.engine.JsonFormatException

/**
 * Duolar: assets/duas.json. Qur'ondagi duolarning arabcha matni va ma'nosi mushaf bazasidan
 * qo'shiladi, shuning uchun ular mushafdagi bilan harfma-harf bir xil va qidiruvda ham topiladi.
 */
class DuaRepository(private val context: Context, private val quran: QuranDb, db: AppDatabase) {

    private val dao = db.duaDao()
    private val mutex = Mutex()
    @Volatile private var cache: DuaBook? = null

    val favorites: Flow<List<String>> = dao.observeFavorites()

    suspend fun book(): DuaBook {
        cache?.let { return it }
        return mutex.withLock {
            cache ?: load().also { cache = it }
        }
    }

    private suspend fun load(): DuaBook {
        val text = withContext(Dispatchers.IO) {
            try {
                context.assets.open(ASSET).use { it.readBytes().toString(Charsets.UTF_8) }
            } catch (e: IOException) {
                null
            }
        } ?: return DuaBook(emptyList(), emptyList())
        val raw = try {
            DuaCatalog.parse(text)
        } catch (e: JsonFormatException) {
            return DuaBook(emptyList(), emptyList())
        }
        val duas = raw.duas.map { d ->
            if (!d.isQuranic) return@map d
            val from = quran.ayah(d.surah, d.ayahFrom)
            val to = quran.ayah(d.surahTo, d.ayahTo)
            if (from == null || to == null) return@map d
            val ayahs = quran.ayahRange(from.id, to.id)
            d.copy(
                arabic = ayahs.joinToString(" ") { it.text },
                meaning = ayahs.joinToString(" ") { it.uz }
            )
        }
        return DuaBook(raw.categories, duas)
    }

    suspend fun setFavorite(id: String, favorite: Boolean) {
        if (favorite) dao.add(DuaFavoriteEntity(id, System.currentTimeMillis())) else dao.remove(id)
    }

    companion object {
        const val ASSET = "duas.json"
    }
}
