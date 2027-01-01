package uz.abdulaziz.quronsanoq.engine

data class DuaCategory(val id: String, val title: String, val icon: String)

/**
 * Duo. Qur'ondagi duolarda [surah]:[ayahFrom] dan [surahTo]:[ayahTo] gacha beriladi: arabcha matn va ma'no
 * mushaf bazasidan olinadi (harfma-harf mushafdagidek). Boshqa duolarda [arabic] va [meaning] shu yerda.
 */
data class Dua(
    val id: String,
    val category: String,
    val title: String,
    val arabic: String,
    val transliteration: String,
    val meaning: String,
    val source: String,
    val count: Int,
    val note: String,
    val surah: Int,
    val ayahFrom: Int,
    val surahTo: Int,
    val ayahTo: Int
) {
    val isQuranic: Boolean get() = surah > 0
}

data class DuaBook(val categories: List<DuaCategory>, val duas: List<Dua>) {
    fun inCategory(id: String): List<Dua> = duas.filter { it.category == id }

    fun search(q: String): List<Dua> {
        val key = ArabicText.latin(q.trim())
        if (key.length < 2) return emptyList()
        val ar = if (ArabicText.hasArabic(q)) ArabicText.normalize(q) else null
        return duas.filter { d ->
            if (ar != null) {
                d.arabic.isNotEmpty() && ArabicText.normalize(d.arabic).contains(ar)
            } else {
                ArabicText.latin(d.title).contains(key) || ArabicText.latin(d.transliteration).contains(key) ||
                    ArabicText.latin(d.meaning).contains(key)
            }
        }
    }
}

object DuaCatalog {

    private val ayahRx = Regex("""^(\d{1,3}):(\d{1,3})(?:-(?:(\d{1,3}):)?(\d{1,3}))?$""")

    fun parse(text: String): DuaBook {
        val root = (Json.parse(text) as? JsonValue.Obj)?.fields ?: throw JsonFormatException("duolar: ildiz")
        val cats = (root["categories"] as? JsonValue.Arr)?.items.orEmpty().map { c ->
            val f = (c as? JsonValue.Obj)?.fields ?: throw JsonFormatException("bo'lim")
            DuaCategory(str(f, "id"), str(f, "title"), str(f, "icon", "dua"))
        }
        val ids = HashSet<String>()
        val catIds = cats.map { it.id }.toSet()
        val duas = (root["duas"] as? JsonValue.Arr)?.items.orEmpty().map { d ->
            val f = (d as? JsonValue.Obj)?.fields ?: throw JsonFormatException("duo")
            val id = str(f, "id")
            if (!ids.add(id)) throw JsonFormatException("takroriy duo: $id")
            val cat = str(f, "cat")
            if (cat !in catIds) throw JsonFormatException("noma'lum bo'lim: $cat ($id)")
            val ref = (f["ayah"] as? JsonValue.Str)?.value
            var s = 0
            var a1 = 0
            var s2 = 0
            var a2 = 0
            if (ref != null) {
                val m = ayahRx.matchEntire(ref) ?: throw JsonFormatException("oyat manzili: $ref ($id)")
                s = m.groupValues[1].toInt()
                a1 = m.groupValues[2].toInt()
                s2 = m.groupValues[3].ifEmpty { m.groupValues[1] }.toInt()
                a2 = m.groupValues[4].ifEmpty { m.groupValues[2] }.toInt()
                val ordered = s2 > s || (s2 == s && a2 >= a1)
                if (s !in 1..114 || s2 !in 1..114 || a1 < 1 || a2 < 1 || !ordered) {
                    throw JsonFormatException("oyat manzili: $ref ($id)")
                }
            }
            val ar = str(f, "ar", "")
            if (ref == null && ar.isBlank()) throw JsonFormatException("arabcha matn yo'q: $id")
            val uz = str(f, "uz", "")
            if (ref == null && uz.isBlank()) throw JsonFormatException("ma'no yo'q: $id")
            Dua(
                id = id, category = cat, title = str(f, "title"), arabic = ar,
                transliteration = str(f, "tr", ""), meaning = uz, source = str(f, "src", ""),
                count = ((f["count"] as? JsonValue.Num)?.value ?: 1L).toInt().coerceAtLeast(1),
                note = str(f, "note", ""), surah = s, ayahFrom = a1, surahTo = s2, ayahTo = a2
            )
        }
        return DuaBook(cats, duas)
    }

    private fun str(f: Map<String, JsonValue>, key: String, default: String? = null): String =
        (f[key] as? JsonValue.Str)?.value ?: default ?: throw JsonFormatException("$key yo'q")
}
