package uz.abdulaziz.quronsanoq.engine

import kotlin.random.Random

/** Hofiz uchun sinov: tasodifiy oyatdan davom ettirish va "qaysi sura?" savoli. */
data class QuizAyah(val id: Int, val surah: Int, val ayah: Int, val page: Int)

data class SurahQuestion(val ayah: QuizAyah, val options: List<Int>, val correct: Int)

object Quiz {

    /** Havzadan oxirgi chiqqanlarini takrorlamasdan bittasini tanlaydi. */
    fun pick(pool: List<QuizAyah>, recent: Collection<Int>, rnd: Random): QuizAyah? {
        if (pool.isEmpty()) return null
        val fresh = pool.filter { it.id !in recent }
        val from = fresh.ifEmpty { pool }
        return from[rnd.nextInt(from.size)]
    }

    /**
     * To'g'ri sura va 3 ta chalg'ituvchi: avval havzadagi boshqa suralar (yaqinlari birinchi), yetmasa qo'shni suralar.
     */
    fun surahQuestion(a: QuizAyah, poolSurahs: Collection<Int>, rnd: Random, count: Int = 4): SurahQuestion {
        val others = poolSurahs.filter { it != a.surah }.distinct()
            .sortedBy { kotlin.math.abs(it - a.surah) }
            .take(8)
            .shuffled(rnd)
            .toMutableList()
        var d = 1
        while (others.size < count - 1 && d < 114) {
            for (c in listOf(a.surah - d, a.surah + d)) {
                if (c in 1..114 && c != a.surah && c !in others && others.size < count - 1) others.add(c)
            }
            d++
        }
        val options = (others.take(count - 1) + a.surah).shuffled(rnd)
        return SurahQuestion(a, options, a.surah)
    }

    /** Oyat boshidan ko'rsatiladigan so'zlar soni: qisqa oyatda 1-2, uzunida 3. */
    fun hintWords(wordCount: Int): Int = when {
        wordCount <= 3 -> 1
        wordCount <= 7 -> 2
        else -> 3
    }

    /**
     * "Davomini ayt" javobida nechta oyat ko'rsatiladi: qisqa oyatdan keyin davomi ham chiqsin
     * (masalan, bir so'zli oyatdan keyin keyingi 1-2 oyat), jami kamida [minWords] so'z, ko'pi bilan [maxAyahs] oyat.
     */
    fun continuationCount(wordCounts: List<Int>, minWords: Int = 12, maxAyahs: Int = 3): Int {
        var total = 0
        var n = 0
        for (w in wordCounts) {
            if (n >= maxAyahs) break
            total += w
            n++
            if (total >= minWords) break
        }
        return n
    }
}
