package uz.abdulaziz.quronsanoq.engine

/** Qidiruv maydoniga yozilgan narsani tushunish: bet, juz, sura:oyat, sura nomi yoki matn. */
data class ParsedQuery(
    val raw: String,
    val page: Int? = null,
    val juz: Int? = null,
    val surah: Int? = null,
    val ayah: Int? = null,
    val arabic: String? = null,
    val latin: String? = null
)

data class SurahName(val id: Int, val names: List<String>)

object SearchQuery {

    private val pageRx = Regex("""^(?:bet\s*)?(\d{1,3})\s*-?\s*(?:bet|sahifa|page|с|стр)?\.?$""")
    private val juzRx = Regex("""^(\d{1,2})\s*-?\s*(?:juz|pora|para|пора|жуз)$|^(?:juz|pora|para)\s*(\d{1,2})$""")
    private val refRx = Regex("""^(\d{1,3})\s*[:.\s/]\s*(\d{1,3})$""")
    private val namedRefRx = Regex("""^(.+?)\s+(\d{1,3})$""")

    /**
     * @param ayahCount sura raqami -> oyatlar soni (oyat raqamini tekshirish uchun)
     */
    fun parse(input: String, totalPages: Int, surahs: List<SurahName>, ayahCount: (Int) -> Int): ParsedQuery {
        val raw = input.trim()
        if (raw.isEmpty()) return ParsedQuery(raw)
        val low = ArabicText.latin(raw)
        val arabic = if (ArabicText.hasArabic(raw)) ArabicText.normalize(raw).takeIf { it.length >= 2 } else null

        refRx.matchEntire(low)?.let { m ->
            val s = m.groupValues[1].toInt()
            val a = m.groupValues[2].toInt()
            if (s in 1..114 && a in 1..ayahCount(s)) return ParsedQuery(raw, surah = s, ayah = a)
        }
        juzRx.matchEntire(low)?.let { m ->
            val j = (m.groupValues[1].ifEmpty { m.groupValues[2] }).toInt()
            if (j in 1..30) return ParsedQuery(raw, juz = j)
        }
        pageRx.matchEntire(low)?.let { m ->
            val p = m.groupValues[1].toInt()
            if (p in 1..totalPages) return ParsedQuery(raw, page = p)
        }
        if (arabic != null) {
            val s = matchSurah(raw, surahs)
            return ParsedQuery(raw, surah = s, arabic = arabic)
        }
        namedRefRx.matchEntire(low)?.let { m ->
            val s = matchSurah(m.groupValues[1], surahs)
            val a = m.groupValues[2].toInt()
            if (s != null && a in 1..ayahCount(s)) return ParsedQuery(raw, surah = s, ayah = a)
        }
        val s = matchSurah(raw, surahs)
        val latin = low.takeIf { it.length >= 3 }
        return ParsedQuery(raw, surah = s, latin = latin)
    }

    /** Eng mos sura (to'liq mos kelgani, keyin boshlanishi, keyin ichida bo'lgani). */
    fun matchSurah(q: String, surahs: List<SurahName>): Int? {
        val isAr = ArabicText.hasArabic(q)
        val key = if (isAr) ArabicText.normalize(q).removePrefix("سوره ").removePrefix("ال") else ArabicText.foldName(q)
        if (key.length < 2) return null
        var best: Int? = null
        var bestScore = 0
        for (s in surahs) {
            for (n in s.names) {
                val nk = if (isAr) {
                    if (!ArabicText.hasArabic(n)) continue
                    ArabicText.normalize(n).removePrefix("ال")
                } else {
                    if (ArabicText.hasArabic(n)) continue
                    ArabicText.foldName(n)
                }
                if (nk.isEmpty()) continue
                val score = when {
                    nk == key -> 3
                    nk.startsWith(key) && key.length >= 3 -> 2
                    key.length >= 4 && (nk.contains(key) || key.contains(nk) && nk.length >= 3) -> 1
                    else -> 0
                }
                if (score > bestScore) {
                    bestScore = score
                    best = s.id
                }
            }
        }
        return best
    }
}
