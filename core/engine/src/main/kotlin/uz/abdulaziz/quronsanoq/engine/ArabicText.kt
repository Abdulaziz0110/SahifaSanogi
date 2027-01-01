package uz.abdulaziz.quronsanoq.engine

/**
 * Qidiruv uchun matnni bir xil ko'rinishga keltirish.
 * Arabcha: harakat, Qur'on belgilari, tatvil va raqamlar olib tashlanadi, alif/yo/ta marbuta turlari bittaga keltiriladi —
 * shunda oddiy klaviaturada yozilgan "الرحمن" mushafdagi "ٱلرَّحۡمَٰنِ" bilan mos keladi.
 * Lotin: kichik harf, o'/g' belgilari bitta apostrofga, ortiqcha bo'shliqlar bittaga.
 */
object ArabicText {

    fun isArabicLetter(c: Char): Boolean = c in '\u0621'..'\u064A' || c in '\u0671'..'\u06D3' || c == '\u06D5'

    fun hasArabic(s: String): Boolean = s.count { isArabicLetter(it) } >= 2

    private fun dropped(c: Char): Boolean =
        c in '\u0610'..'\u061A' ||
            c in '\u064B'..'\u065F' ||
            c == '\u0670' ||
            c in '\u06D6'..'\u06ED' ||
            c == '\u0640' ||
            c in '\u08D3'..'\u08FF' ||
            c in '\u0660'..'\u0669' ||
            c in '\u06F0'..'\u06F9' ||
            c == '\u200C' || c == '\u200D' || c == '\u200E' || c == '\u200F' ||
            c == '\u0621'

    private fun mapped(c: Char): Char = when (c) {
        '\u0623', '\u0625', '\u0622', '\u0671', '\u0672', '\u0673', '\u0675' -> '\u0627'
        '\u0649', '\u0626', '\u06CC', '\u06D2' -> '\u064A'
        '\u0624' -> '\u0648'
        '\u0629', '\u06C0' -> '\u0647'
        '\u06A9' -> '\u0643'
        else -> c
    }

    fun normalize(s: String): String {
        val sb = StringBuilder(s.length)
        var space = false
        for (ch in s) {
            if (dropped(ch)) continue
            val c = mapped(ch)
            if (c.isWhitespace() || c == '\u00A0' || c == '\u060C' || c == '\u061B' || c == '.' || c == ',') {
                space = sb.isNotEmpty()
                continue
            }
            if (!isArabicLetter(c)) continue
            if (space) {
                sb.append(' ')
                space = false
            }
            sb.append(c)
        }
        return sb.toString()
    }

    /** Lotin matn: "Mo`min" va "mo'min" bir xil. */
    fun latin(s: String): String {
        val sb = StringBuilder(s.length)
        var space = false
        for (raw in s.lowercase()) {
            val c = when (raw) {
                '`', '\u2018', '\u2019', '\u02BB', '\u02BC', '\u00B4' -> '\''
                else -> raw
            }
            if (c.isWhitespace()) {
                space = sb.isNotEmpty()
                continue
            }
            if (space) {
                sb.append(' ')
                space = false
            }
            sb.append(c)
        }
        return sb.toString()
    }

    /**
     * Sura nomlarini yozilish farqlariga chidamli solishtirish: "Yasin"/"Yosin", "Fatiha"/"Fotiha",
     * "Kahf"/"Kaxf", "Al-Baqara"/"baqara" bir xil bo'ladi.
     */
    fun foldName(s: String): String {
        var t = latin(s).filter { it.isLetter() }
        for (p in listOf("al", "an", "ar", "as", "at", "az", "ash", "ad", "ath")) {
            if (t.length > p.length + 2 && t.startsWith(p) && s.trim().lowercase().startsWith("$p-")) {
                t = t.removePrefix(p)
                break
            }
        }
        val sb = StringBuilder()
        var i = 0
        while (i < t.length) {
            val two = if (i + 1 < t.length) t.substring(i, i + 2) else ""
            val c = when {
                two == "kh" -> { i++; 'x' }
                two == "sh" -> { i++; 'S' }
                two == "ch" -> { i++; 'C' }
                two == "gh" -> { i++; 'g' }
                two == "th" -> { i++; 's' }
                two == "dh" -> { i++; 'z' }
                else -> when (t[i]) {
                    'o' -> 'a'
                    'q' -> 'k'
                    'w' -> 'v'
                    'e' -> 'i'
                    'h' -> 'h'
                    else -> t[i]
                }
            }
            if (sb.isEmpty() || sb[sb.length - 1] != c) sb.append(c)
            i++
        }
        return sb.toString()
    }
}
