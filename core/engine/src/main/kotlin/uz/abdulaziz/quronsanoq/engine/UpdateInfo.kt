package uz.abdulaziz.quronsanoq.engine

/**
 * GitHub Release'dagi version.json:
 * {"versionCode":12,"versionName":"3.0.12","apk":"SahifaSanogi.apk","sha256":"…","size":123,"notes":["…"]}
 */
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apk: String,
    val sha256: String,
    val size: Long,
    val notes: List<String>
) {
    fun isNewerThan(current: Int): Boolean = versionCode > current

    companion object {
        fun parse(text: String): UpdateInfo? {
            val root = try {
                Json.parse(text)
            } catch (e: JsonFormatException) {
                return null
            }
            val f = (root as? JsonValue.Obj)?.fields ?: return null
            val code = (f["versionCode"] as? JsonValue.Num)?.value?.toInt() ?: return null
            val name = (f["versionName"] as? JsonValue.Str)?.value ?: code.toString()
            val apk = (f["apk"] as? JsonValue.Str)?.value?.takeIf { it.endsWith(".apk") } ?: return null
            val sha = (f["sha256"] as? JsonValue.Str)?.value?.lowercase()
                ?.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } } ?: return null
            val size = (f["size"] as? JsonValue.Num)?.value ?: 0L
            val notes = (f["notes"] as? JsonValue.Arr)?.items?.mapNotNull { (it as? JsonValue.Str)?.value?.trim()?.takeIf { s -> s.isNotEmpty() } }
                ?: emptyList()
            return UpdateInfo(code, name, apk, sha, size, notes.take(6))
        }

        fun toHex(bytes: ByteArray): String {
            val sb = StringBuilder(bytes.size * 2)
            for (b in bytes) {
                val v = b.toInt() and 0xFF
                sb.append("0123456789abcdef"[v ushr 4]).append("0123456789abcdef"[v and 0x0F])
            }
            return sb.toString()
        }
    }
}

/** Yangilanishni qachon tekshirish: ko'pi bilan 6 soatda bir marta (qo'lda bosilsa har doim). */
object UpdatePolicy {
    const val INTERVAL_MILLIS = 6L * 60 * 60 * 1000

    fun shouldCheck(lastCheck: Long, now: Long, manual: Boolean): Boolean =
        manual || lastCheck <= 0L || now - lastCheck >= INTERVAL_MILLIS || now < lastCheck
}
