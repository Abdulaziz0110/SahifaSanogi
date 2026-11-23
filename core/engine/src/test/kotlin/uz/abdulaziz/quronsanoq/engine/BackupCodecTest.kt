package uz.abdulaziz.quronsanoq.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupCodecTest {

    /** Eski ilova (Gson) yaratgan fayl ko'rinishi. */
    private val legacyJson = """
        {"targetCount":20,"totalPages":604,"khatmCount":3,
         "pages":[{"pageNumber":1,"juz":1,"readCount":7,"lastUpdated":1752900000000},
                  {"pageNumber":22,"juz":2,"readCount":12,"lastUpdated":1752900000001}],
         "exportedAt":1752900000999}
    """.trimIndent()

    @Test
    fun readsLegacyGsonBackup() {
        val d = BackupCodec.decode(legacyJson)
        assertEquals(1, d.formatVersion)
        assertEquals(20, d.targetCount)
        assertEquals(604, d.totalPages)
        assertEquals(3, d.khatmCount)
        assertNull(d.dailyGoalMinutes)
        assertEquals(listOf(BackupPage(1, 7, 1752900000000), BackupPage(22, 12, 1752900000001)), d.pages)
        assertTrue(d.sessions.isEmpty())
        assertTrue(d.readings.isEmpty())
    }

    @Test
    fun roundTripV2() {
        val original = BackupData(
            formatVersion = 2,
            exportedAt = 1_800_000_000_000,
            targetCount = 10,
            totalPages = 604,
            khatmCount = 1,
            dailyGoalMinutes = 60,
            pages = listOf(BackupPage(1, 3, 5), BackupPage(604, 0, 6)),
            sessions = listOf(
                BackupSession(1, 100, 200, 90, false),
                BackupSession(2, 300, null, 0, true)
            ),
            readings = listOf(BackupReading(1, 1, 61_000, 150))
        )
        val text = BackupCodec.encode(original)
        val back = BackupCodec.decode(text)
        assertEquals(original, back)
        assertTrue(text.contains("\"juz\":30"))
    }

    @Test
    fun parsesEscapesAndWhitespace() {
        val v = Json.parse(" { \"a\" : \"x\\\"y\\u0041\\n\" , \"b\" : [ -5 , true , null ] } ")
        val o = v as JsonValue.Obj
        assertEquals(JsonValue.Str("x\"yA\n"), o.fields["a"])
        assertEquals(JsonValue.Arr(listOf(JsonValue.Num(-5), JsonValue.Bool(true), JsonValue.Null)), o.fields["b"])
        assertEquals("{\"s\":\"q\\\"\\\\\\n\"}", Json.write(JsonValue.Obj(mapOf("s" to JsonValue.Str("q\"\\\n")))))
    }

    @Test
    fun rejectsBadFiles() {
        val bad = listOf(
            "",
            "[]",
            "{\"totalPages\":604,\"targetCount\":20,\"pages\":[]}",
            "{\"totalPages\":604,\"targetCount\":20,\"pages\":[{\"pageNumber\":700,\"readCount\":1}]}",
            "{\"totalPages\":604,\"targetCount\":20,\"pages\":[{\"pageNumber\":1,\"readCount\":-1}]}",
            "{\"totalPages\":604,\"targetCount\":20,\"pages\":[{\"pageNumber\":1,\"readCount\":1},{\"pageNumber\":1,\"readCount\":2}]}",
            "{\"totalPages\":604,\"targetCount\":20,\"pages\":[{\"pageNumber\":1,\"readCount\":1.5}]}",
            "{\"formatVersion\":9,\"totalPages\":604,\"targetCount\":20,\"pages\":[{\"pageNumber\":1,\"readCount\":1}]}",
            "{\"formatVersion\":2,\"totalPages\":604,\"targetCount\":20,\"pages\":[{\"pageNumber\":1,\"readCount\":1}]," +
                "\"sessions\":[],\"readings\":[{\"sessionId\":5,\"pageNumber\":1,\"durationMillis\":1,\"readAt\":1}]}",
            "{\"totalPages\":604,\"targetCount\":20,\"pages\":[{\"pageNumber\":1,\"readCount\":1}]} x"
        )
        for (b in bad) {
            try {
                BackupCodec.decode(b)
                fail("Qabul qilinmasligi kerak edi: $b")
            } catch (e: BackupFormatException) {
                // kutilgan
            }
        }
    }
}
