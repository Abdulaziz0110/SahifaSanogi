package uz.abdulaziz.quronsanoq.engine

data class BackupPage(val pageNumber: Int, val readCount: Int, val lastUpdated: Long)

data class BackupSession(
    val id: Long,
    val startedAt: Long,
    val endedAt: Long?,
    val activeMillis: Long,
    val isManual: Boolean
)

data class BackupReading(
    val sessionId: Long,
    val pageNumber: Int,
    val durationMillis: Long,
    val readAt: Long
)

data class BackupData(
    val formatVersion: Int,
    val exportedAt: Long,
    val targetCount: Int,
    val totalPages: Int,
    val khatmCount: Int,
    val dailyGoalMinutes: Int?,
    val pages: List<BackupPage>,
    val sessions: List<BackupSession>,
    val readings: List<BackupReading>
)

class BackupFormatException(message: String) : Exception(message)

/**
 * Zaxira formati.
 * v1 — eski ilova (Gson): targetCount, totalPages, khatmCount, pages[], exportedAt.
 * v2 — yangi: formatVersion=2, qo'shimcha dailyGoalMinutes, sessions[], readings[].
 * Eski v1 fayllar ham to'liq o'qiladi (juz raqami qayta hisoblanadi, shuning uchun saqlanmaydi).
 */
object BackupCodec {

    const val CURRENT_VERSION = 2
    const val MAX_TOTAL_PAGES = 2000

    fun encode(data: BackupData): String {
        val root = LinkedHashMap<String, JsonValue>()
        root["formatVersion"] = JsonValue.Num(CURRENT_VERSION.toLong())
        root["app"] = JsonValue.Str("SahifaSanogi")
        root["exportedAt"] = JsonValue.Num(data.exportedAt)
        root["targetCount"] = JsonValue.Num(data.targetCount.toLong())
        root["totalPages"] = JsonValue.Num(data.totalPages.toLong())
        root["khatmCount"] = JsonValue.Num(data.khatmCount.toLong())
        root["dailyGoalMinutes"] = data.dailyGoalMinutes?.let { JsonValue.Num(it.toLong()) } ?: JsonValue.Null
        root["pages"] = JsonValue.Arr(data.pages.map { p ->
            JsonValue.Obj(
                linkedMapOf(
                    "pageNumber" to JsonValue.Num(p.pageNumber.toLong()),
                    "juz" to JsonValue.Num(QuranLayout.juzForPage(p.pageNumber, data.totalPages).toLong()),
                    "readCount" to JsonValue.Num(p.readCount.toLong()),
                    "lastUpdated" to JsonValue.Num(p.lastUpdated)
                )
            )
        })
        root["sessions"] = JsonValue.Arr(data.sessions.map { s ->
            JsonValue.Obj(
                linkedMapOf(
                    "id" to JsonValue.Num(s.id),
                    "startedAt" to JsonValue.Num(s.startedAt),
                    "endedAt" to (s.endedAt?.let { JsonValue.Num(it) } ?: JsonValue.Null),
                    "activeMillis" to JsonValue.Num(s.activeMillis),
                    "isManual" to JsonValue.Bool(s.isManual)
                )
            )
        })
        root["readings"] = JsonValue.Arr(data.readings.map { r ->
            JsonValue.Obj(
                linkedMapOf(
                    "sessionId" to JsonValue.Num(r.sessionId),
                    "pageNumber" to JsonValue.Num(r.pageNumber.toLong()),
                    "durationMillis" to JsonValue.Num(r.durationMillis),
                    "readAt" to JsonValue.Num(r.readAt)
                )
            )
        })
        return Json.write(JsonValue.Obj(root))
    }

    fun decode(text: String): BackupData {
        val root = try {
            Json.parse(text)
        } catch (e: JsonFormatException) {
            throw BackupFormatException("JSON xato: ${e.message}")
        }
        if (root !is JsonValue.Obj) throw BackupFormatException("Ildiz obyekt emas")
        val f = root.fields

        val version = optLong(f, "formatVersion")?.toInt() ?: 1
        if (version < 1 || version > CURRENT_VERSION) throw BackupFormatException("Noma'lum versiya: $version")

        val totalPages = reqLong(f, "totalPages").toInt()
        if (totalPages !in 1..MAX_TOTAL_PAGES) throw BackupFormatException("totalPages noto'g'ri")
        val targetCount = reqLong(f, "targetCount").toInt()
        if (targetCount < 1) throw BackupFormatException("targetCount noto'g'ri")
        val khatmCount = (optLong(f, "khatmCount") ?: 0L).toInt().coerceAtLeast(0)
        val exportedAt = optLong(f, "exportedAt") ?: 0L
        val dailyGoal = optLong(f, "dailyGoalMinutes")?.toInt()?.takeIf { it > 0 }

        val pagesArr = f["pages"] as? JsonValue.Arr ?: throw BackupFormatException("pages yo'q")
        if (pagesArr.items.isEmpty()) throw BackupFormatException("pages bo'sh")
        val seen = HashSet<Int>()
        val pages = pagesArr.items.map { item ->
            val o = (item as? JsonValue.Obj)?.fields ?: throw BackupFormatException("pages elementi noto'g'ri")
            val num = reqLong(o, "pageNumber").toInt()
            if (num !in 1..totalPages) throw BackupFormatException("Bet raqami diapazondan tashqarida: $num")
            if (!seen.add(num)) throw BackupFormatException("Takroriy bet: $num")
            val count = reqLong(o, "readCount").toInt()
            if (count < 0) throw BackupFormatException("Manfiy sanoq: $num")
            BackupPage(num, count, optLong(o, "lastUpdated") ?: 0L)
        }

        val sessions = (f["sessions"] as? JsonValue.Arr)?.items?.map { item ->
            val o = (item as? JsonValue.Obj)?.fields ?: throw BackupFormatException("sessions elementi noto'g'ri")
            BackupSession(
                id = reqLong(o, "id"),
                startedAt = reqLong(o, "startedAt"),
                endedAt = optLong(o, "endedAt"),
                activeMillis = reqLong(o, "activeMillis").coerceAtLeast(0L),
                isManual = (o["isManual"] as? JsonValue.Bool)?.value ?: false
            )
        } ?: emptyList()

        val sessionIds = sessions.map { it.id }.toHashSet()
        val readings = (f["readings"] as? JsonValue.Arr)?.items?.map { item ->
            val o = (item as? JsonValue.Obj)?.fields ?: throw BackupFormatException("readings elementi noto'g'ri")
            val sid = reqLong(o, "sessionId")
            if (sid !in sessionIds) throw BackupFormatException("O'qish noma'lum sessiyaga bog'langan: $sid")
            val page = reqLong(o, "pageNumber").toInt()
            if (page !in 1..totalPages) throw BackupFormatException("O'qishdagi bet noto'g'ri: $page")
            BackupReading(sid, page, reqLong(o, "durationMillis").coerceAtLeast(0L), reqLong(o, "readAt"))
        } ?: emptyList()

        return BackupData(
            formatVersion = version,
            exportedAt = exportedAt,
            targetCount = targetCount,
            totalPages = totalPages,
            khatmCount = khatmCount,
            dailyGoalMinutes = dailyGoal,
            pages = pages,
            sessions = sessions,
            readings = readings
        )
    }

    private fun optLong(f: Map<String, JsonValue>, key: String): Long? = when (val v = f[key]) {
        is JsonValue.Num -> v.value
        null, JsonValue.Null -> null
        else -> throw BackupFormatException("$key son emas")
    }

    private fun reqLong(f: Map<String, JsonValue>, key: String): Long =
        optLong(f, key) ?: throw BackupFormatException("$key yo'q")
}
