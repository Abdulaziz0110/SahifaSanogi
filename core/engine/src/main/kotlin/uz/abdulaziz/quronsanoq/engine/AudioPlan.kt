package uz.abdulaziz.quronsanoq.engine

/** Qori (everyayah.com papkasi). */
data class Reciter(val id: String, val folder: String, val nameUz: String, val note: String = "")

/** Tinglash navbatidagi bitta qadam. [basmala] — sura boshidagi "Bismilloh" (alohida fayl). */
data class AudioStep(val ayahId: Int, val surah: Int, val ayah: Int, val basmala: Boolean, val round: Int, val repeat: Int)

data class AyahRef(val id: Int, val surah: Int, val ayah: Int)

object AudioPlan {

    val RECITERS = listOf(
        Reciter("alafasy", "Alafasy_128kbps", "Mishari Alafasiy"),
        Reciter("husary", "Husary_128kbps", "Mahmud Xalil Husariy"),
        Reciter("husary_muallim", "Husary_Muallim_128kbps", "Husariy — ta'lim", "bolalar va yodlovchilar uchun sekin"),
        Reciter("minshawi", "Minshawy_Murattal_128kbps", "Muhammad Siddiq Minshaviy"),
        Reciter("abdulbasit", "Abdul_Basit_Murattal_192kbps", "Abdulbosit Abdussamad"),
        Reciter("sudais", "Abdurrahmaan_As-Sudais_192kbps", "Abdurrahmon as-Sudays"),
        Reciter("muaiqly", "MaherAlMuaiqly128kbps", "Mohir al-Mu'ayqiliy"),
        Reciter("hudhaify", "Hudhaify_128kbps", "Ali al-Huzayfiy"),
        Reciter("ayyoub", "Muhammad_Ayyoub_128kbps", "Muhammad Ayyub"),
        Reciter("ghamadi", "Ghamadi_40kbps", "Sa'd al-G'omidiy", "kichik hajm"),
    )

    fun reciter(id: String?): Reciter = RECITERS.firstOrNull { it.id == id } ?: RECITERS[0]

    fun url(r: Reciter, surah: Int, ayah: Int): String {
        val s = surah.toString().padStart(3, '0')
        val a = ayah.toString().padStart(3, '0')
        return "https://everyayah.com/data/${r.folder}/$s$a.mp3"
    }

    fun fileName(r: Reciter, surah: Int, ayah: Int): String =
        r.id + "_" + surah.toString().padStart(3, '0') + ayah.toString().padStart(3, '0') + ".mp3"

    /**
     * @param ayahs tartibdagi oyatlar (oraliq)
     * @param ayahRepeat har oyat necha marta (1..)
     * @param rangeRepeat butun oraliq necha marta (1..)
     */
    fun build(ayahs: List<AyahRef>, ayahRepeat: Int, rangeRepeat: Int, withBasmala: Boolean = true): List<AudioStep> {
        val out = ArrayList<AudioStep>()
        val ar = ayahRepeat.coerceIn(1, 99)
        val rr = rangeRepeat.coerceIn(1, 99)
        for (round in 1..rr) {
            for (a in ayahs) {
                if (withBasmala && a.ayah == 1 && a.surah != 1 && a.surah != 9) {
                    out.add(AudioStep(a.id, a.surah, 0, basmala = true, round = round, repeat = 1))
                }
                for (k in 1..ar) out.add(AudioStep(a.id, a.surah, a.ayah, basmala = false, round = round, repeat = k))
            }
        }
        return out
    }
}
