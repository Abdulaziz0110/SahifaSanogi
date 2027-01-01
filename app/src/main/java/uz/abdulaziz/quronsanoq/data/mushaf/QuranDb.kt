package uz.abdulaziz.quronsanoq.data.mushaf

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.LruCache
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException

data class Surah(
    val id: Int,
    val nameAr: String,
    val nameUz: String,
    val meaningUz: String,
    val ayahCount: Int,
    val makki: Boolean,
    val revelationOrder: Int,
    val pageStart: Int,
    val pageEnd: Int
)

data class Ayah(
    val id: Int,
    val surah: Int,
    val ayah: Int,
    val page: Int,
    val pageEnd: Int,
    val juz: Int,
    val hizb: Int,
    val rub: Int,
    val sajda: Boolean,
    val text: String,
    val uz: String
) {
    /** Oyat raqamisiz matn (oxiridagi bo'shliq va arabcha raqamlar olib tashlanadi). */
    val textNoNumber: String
        get() {
            val i = text.lastIndexOf('\u00A0')
            return if (i > 0) text.substring(0, i) else text
        }
}

/** Mushaf qatoridagi bitta so'z: [text] — KFGQPC Hafs matni, [code] — 1441-h. bosma nusxa (QCF V4) bet shrifti glifi. */
data class MushafWord(val ayahId: Int, val isEnd: Boolean, val text: String, val code: String)

/** [kind]: 0 — matn, 1 — sura sarlavhasi, 2 — basmala. */
data class MushafLine(
    val line: Int,
    val kind: Int,
    val surah: Int,
    val centered: Boolean,
    val width: Int,
    val words: List<MushafWord>
) {
    companion object {
        const val TEXT = 0
        const val HEADER = 1
        const val BASMALA = 2
    }
}

data class MushafPageData(val page: Int, val lines: List<MushafLine>, val ayahs: List<Ayah>) {
    val juz: Int get() = ayahs.firstOrNull()?.juz ?: 1
    val hizb: Int get() = ayahs.firstOrNull()?.hizb ?: 1
    val rub: Int get() = ayahs.firstOrNull()?.rub ?: 1
    val surahIds: List<Int> get() = ayahs.map { it.surah }.distinct()
    val firstAyah: Ayah? get() = ayahs.firstOrNull()
}

data class JuzInfo(val juz: Int, val firstAyah: Ayah, val page: Int)

/** Yengil ko'rsatkich: sinov va rejalar uchun barcha oyatlar ro'yxati. */
data class AyahIndex(val id: Int, val surah: Int, val ayah: Int, val page: Int)

/** [basmalaCodes] — 1-betdagi "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ" so'zlarining 1441 shrift kodlari (sura boshidagi basmala uchun). */
data class QuranMeta(
    val upem: Int,
    val refWidth: Int,
    val space: Int,
    val basmala: String,
    val source: String,
    val basmalaCodes: List<String> = emptyList()
)

/**
 * Ilovaga qo'shilgan mushaf bazasi (assets/quran/quran.db) — faqat o'qish uchun.
 * Birinchi ochilishda (yoki versiya o'zgarsa) ichki xotiraga nusxalanadi.
 */
class QuranDb(private val context: Context) {

    private val mutex = Mutex()
    @Volatile private var db: SQLiteDatabase? = null
    @Volatile private var surahCache: List<Surah>? = null
    @Volatile private var metaCache: QuranMeta? = null
    @Volatile private var juzCache: List<JuzInfo>? = null
    @Volatile private var indexCache: List<AyahIndex>? = null
    private val pageCache = LruCache<Int, MushafPageData>(24)

    private suspend fun open(): SQLiteDatabase {
        db?.let { return it }
        return mutex.withLock {
            db ?: withContext(Dispatchers.IO) { openLocked() }.also { db = it }
        }
    }

    private fun openLocked(): SQLiteDatabase {
        val dir = File(context.filesDir, "quran")
        if (!dir.exists() && !dir.mkdirs()) throw IOException("quran papkasi yaratilmadi")
        val target = File(dir, "quran-v$DATA_VERSION.db")
        if (!target.exists() || target.length() == 0L) {
            val tmp = File(dir, "quran.tmp")
            context.assets.open(ASSET).use { input -> tmp.outputStream().use { input.copyTo(it, 256 * 1024) } }
            if (!tmp.renameTo(target)) throw IOException("mushaf bazasi nusxalanmadi")
            dir.listFiles()?.forEach { f -> if (f.name != target.name) f.delete() }
        }
        return SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY)
    }

    suspend fun meta(): QuranMeta {
        metaCache?.let { return it }
        val d = open()
        return withContext(Dispatchers.IO) {
            val map = HashMap<String, String>()
            d.rawQuery("SELECT key, value FROM meta", null).use { c ->
                while (c.moveToNext()) map[c.getString(0)] = c.getString(1)
            }
            val codes = ArrayList<String>(4)
            d.rawQuery("SELECT words FROM line WHERE page = 1 AND kind = 0 ORDER BY line LIMIT 1", null).use { c ->
                if (c.moveToFirst()) parseWords(c.getString(0)).filter { !it.isEnd && it.ayahId == 1 }.mapTo(codes) { it.code }
            }
            QuranMeta(
                upem = map["upem"]?.toIntOrNull() ?: 2048,
                refWidth = map["ref_width"]?.toIntOrNull() ?: 41704,
                space = map["space"]?.toIntOrNull() ?: 450,
                basmala = map["basmala"] ?: "",
                source = map["source"] ?: "",
                basmalaCodes = codes
            ).also { metaCache = it }
        }
    }

    suspend fun surahs(): List<Surah> {
        surahCache?.let { return it }
        val d = open()
        return withContext(Dispatchers.IO) {
            val list = ArrayList<Surah>(114)
            d.rawQuery(
                "SELECT id, name_ar, name_uz, meaning_uz, ayah_count, makki, revelation_order, page_start, page_end FROM surah ORDER BY id",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    list.add(
                        Surah(
                            c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getInt(4),
                            c.getInt(5) == 1, c.getInt(6), c.getInt(7), c.getInt(8)
                        )
                    )
                }
            }
            list.toList().also { surahCache = it }
        }
    }

    suspend fun surah(id: Int): Surah? = surahs().getOrNull(id - 1)

    private fun ayahFrom(c: Cursor): Ayah = Ayah(
        id = c.getInt(0), surah = c.getInt(1), ayah = c.getInt(2), page = c.getInt(3), pageEnd = c.getInt(4),
        juz = c.getInt(5), hizb = c.getInt(6), rub = c.getInt(7), sajda = c.getInt(8) != 0,
        text = c.getString(9), uz = c.getString(10)
    )

    private fun queryAyahs(d: SQLiteDatabase, where: String, args: Array<String>, limit: Int = 0): List<Ayah> {
        val sql = "SELECT $AYAH_COLS FROM ayah WHERE $where ORDER BY id" + if (limit > 0) " LIMIT $limit" else ""
        val out = ArrayList<Ayah>()
        d.rawQuery(sql, args).use { c -> while (c.moveToNext()) out.add(ayahFrom(c)) }
        return out
    }

    suspend fun ayah(id: Int): Ayah? {
        val d = open()
        return withContext(Dispatchers.IO) { queryAyahs(d, "id = ?", arrayOf(id.toString())).firstOrNull() }
    }

    suspend fun ayah(surah: Int, ayah: Int): Ayah? {
        val d = open()
        return withContext(Dispatchers.IO) {
            queryAyahs(d, "surah = ? AND ayah = ?", arrayOf(surah.toString(), ayah.toString())).firstOrNull()
        }
    }

    suspend fun ayahRange(fromId: Int, toId: Int): List<Ayah> {
        val d = open()
        return withContext(Dispatchers.IO) { queryAyahs(d, "id BETWEEN ? AND ?", arrayOf(fromId.toString(), toId.toString())) }
    }

    suspend fun ayahsOfPage(page: Int): List<Ayah> = page(page).ayahs

    suspend fun ayahsOfSurah(surah: Int): List<Ayah> {
        val d = open()
        return withContext(Dispatchers.IO) { queryAyahs(d, "surah = ?", arrayOf(surah.toString())) }
    }

    /** Betning to'liq joylashuvi (15 qator). */
    suspend fun page(page: Int): MushafPageData {
        pageCache.get(page)?.let { return it }
        val d = open()
        return withContext(Dispatchers.IO) {
            val lines = ArrayList<MushafLine>(15)
            d.rawQuery(
                "SELECT line, kind, surah, centered, width, words FROM line WHERE page = ? ORDER BY line",
                arrayOf(page.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    lines.add(MushafLine(c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3) == 1, c.getInt(4), parseWords(c.getString(5))))
                }
            }
            val ids = lines.flatMap { l -> l.words.map { it.ayahId } }.distinct()
            val ayahs = if (ids.isEmpty()) emptyList() else queryAyahs(d, "id BETWEEN ? AND ?", arrayOf(ids.min().toString(), ids.max().toString()))
            MushafPageData(page, lines, ayahs).also { pageCache.put(page, it) }
        }
    }

    private fun parseWords(json: String): List<MushafWord> = try {
        val arr = JSONArray(json)
        List(arr.length()) { i ->
            val w = arr.getJSONArray(i)
            MushafWord(w.getInt(0), w.getInt(1) == 1, w.getString(2), w.getString(3))
        }
    } catch (e: JSONException) {
        emptyList()
    }

    suspend fun juzStarts(): List<JuzInfo> {
        juzCache?.let { return it }
        val d = open()
        return withContext(Dispatchers.IO) {
            val out = ArrayList<JuzInfo>(30)
            for (ay in queryAyahs(d, "id IN (SELECT MIN(id) FROM ayah GROUP BY juz)", emptyArray())) {
                out.add(JuzInfo(ay.juz, ay, ay.page))
            }
            out.toList().also { juzCache = it }
        }
    }

    suspend fun ayahIndex(): List<AyahIndex> {
        indexCache?.let { return it }
        val d = open()
        return withContext(Dispatchers.IO) {
            val out = ArrayList<AyahIndex>(6236)
            d.rawQuery("SELECT id, surah, ayah, page FROM ayah ORDER BY id", null).use { c ->
                while (c.moveToNext()) out.add(AyahIndex(c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3)))
            }
            out.toList().also { indexCache = it }
        }
    }

    /** Betdagi suralar nomi (o'zbekcha) — rejalar ro'yxati uchun. */
    suspend fun surahNamesOnPage(page: Int): String {
        val idx = ayahIndex()
        val ids = idx.filter { it.page == page }.map { it.surah }.distinct()
        val s = surahs()
        return ids.mapNotNull { s.getOrNull(it - 1)?.nameUz }.joinToString(", ")
    }

    /** Hizb choraklari (rub') boshlanishi — juz ro'yxatida ko'rsatish uchun. */
    suspend fun rubStarts(juz: Int): List<Ayah> {
        val d = open()
        return withContext(Dispatchers.IO) {
            queryAyahs(d, "id IN (SELECT MIN(id) FROM ayah WHERE juz = ? GROUP BY rub)", arrayOf(juz.toString()))
        }
    }

    /**
     * Matn bo'yicha qidiruv. [arabic] — ArabicText.normalize natijasi, [latin] — ArabicText.latin natijasi.
     * Bazadagi norm/norm_u/uz_norm ustunlari xuddi shu qoidalar bilan yozilgan (test bilan tekshirilgan).
     */
    suspend fun search(arabic: String?, latin: String?, limit: Int = 200): List<Ayah> {
        if (arabic.isNullOrBlank() && latin.isNullOrBlank()) return emptyList()
        val d = open()
        return withContext(Dispatchers.IO) {
            try {
                if (!arabic.isNullOrBlank()) {
                    val like = "%" + escapeLike(arabic) + "%"
                    queryAyahs(d, "norm LIKE ? ESCAPE '\\' OR norm_u LIKE ? ESCAPE '\\'", arrayOf(like, like), limit)
                } else {
                    val like = "%" + escapeLike(latin ?: "") + "%"
                    queryAyahs(d, "uz_norm LIKE ? ESCAPE '\\'", arrayOf(like), limit)
                }
            } catch (e: SQLiteException) {
                emptyList()
            }
        }
    }

    private fun escapeLike(s: String): String = s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    companion object {
        const val ASSET = "quran/quran.db"
        /** Bazadagi meta.version bilan bir xil bo'lishi shart (tools/quran/build_quran_db.py DATA_VERSION). */
        const val DATA_VERSION = 3
        const val PAGES = 604
        private const val AYAH_COLS = "id, surah, ayah, page, page_end, juz, hizb, rub, sajda, text, uz"
    }
}
