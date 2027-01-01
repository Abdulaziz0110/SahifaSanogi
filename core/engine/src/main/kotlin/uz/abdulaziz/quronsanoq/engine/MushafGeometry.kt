package uz.abdulaziz.quronsanoq.engine

/** Bir qatordagi so'zlarning joylashuvi (o'ngdan chapga). */
data class LinePlacement(
    /** Har so'zning chap cheti (px), so'zlar tartibida (birinchisi eng o'ngda). */
    val left: FloatArray,
    /** Qator sig'masa, so'zlar shunchaga kichraytiriladi (1 = o'z o'lchami). */
    val scale: Float,
    val gap: Float
) {
    override fun equals(other: Any?): Boolean =
        other is LinePlacement && left.contentEquals(other.left) && scale == other.scale && gap == other.gap

    override fun hashCode(): Int = left.contentHashCode() * 31 + scale.hashCode()
}

/**
 * Mushaf qatorlari: bosma nusxadagidek har qator to'liq enga tekislanadi (so'zlar orasi teng),
 * qisqa qatorlar (1-2-betlar, sura oxiri) o'rtaga qo'yiladi.
 */
object MushafGeometry {

    fun place(widths: FloatArray, available: Float, centered: Boolean, minGap: Float): LinePlacement {
        val n = widths.size
        if (n == 0) return LinePlacement(FloatArray(0), 1f, 0f)
        val sum = widths.sum()
        val natural = sum + minGap * (n - 1)
        val scale = if (natural > available && natural > 0f) available / natural else 1f
        val w = FloatArray(n) { widths[it] * scale }
        val gapMin = minGap * scale
        val left = FloatArray(n)
        if (centered || n == 1) {
            val total = w.sum() + gapMin * (n - 1)
            var right = (available + total) / 2f
            for (i in 0 until n) {
                left[i] = right - w[i]
                right = left[i] - gapMin
            }
            return LinePlacement(left, scale, gapMin)
        }
        val gap = ((available - w.sum()) / (n - 1)).coerceAtLeast(gapMin)
        var right = available
        for (i in 0 until n) {
            left[i] = right - w[i]
            right = left[i] - gap
        }
        return LinePlacement(left, scale, gap)
    }

    /**
     * Betdagi eng keng to'liq qator ekranga sig'adigan shrift koeffitsienti.
     * @param naturalAtBase har to'liq qatorning asosiy o'lchamdagi eni (so'zlar + eng kichik oraliqlar)
     */
    fun fitScale(naturalAtBase: List<Float>, available: Float): Float {
        val widest = naturalAtBase.maxOrNull() ?: return 1f
        return if (widest <= 0f) 1f else available / widest
    }

    /** Bosilgan nuqta qaysi so'z ustida: so'z indeksi yoki -1. */
    fun hit(left: FloatArray, widths: FloatArray, scale: Float, x: Float, slop: Float): Int {
        var best = -1
        var bestDist = Float.MAX_VALUE
        for (i in left.indices) {
            val l = left[i]
            val r = l + widths[i] * scale
            val d = when {
                x < l -> l - x
                x > r -> x - r
                else -> 0f
            }
            if (d < bestDist) {
                bestDist = d
                best = i
            }
        }
        return if (bestDist <= slop) best else -1
    }
}
