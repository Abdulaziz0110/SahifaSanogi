package uz.abdulaziz.quronsanoq.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import uz.abdulaziz.quronsanoq.engine.StreakResult
import uz.abdulaziz.quronsanoq.engine.Streaks

/** Vaqt (millis) va mahalliy kunlar o'rtasidagi hisob-kitoblar. */
object DayMath {

    fun zone(): ZoneId = ZoneId.systemDefault()

    fun dayOf(millis: Long, zone: ZoneId = zone()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun startOfDay(day: LocalDate, zone: ZoneId = zone()): Long =
        day.atStartOfDay(zone).toInstant().toEpochMilli()

    fun today(zone: ZoneId = zone()): LocalDate = LocalDate.now(zone)

    /** Yodlash rejasi uchun kun raqami (1970-01-01 dan beri). */
    fun epochDay(day: LocalDate = today()): Long = day.toEpochDay()

    /** Har bir kun uchun jami faol o'qish vaqti. */
    fun activeByDay(sessions: List<SessionEntity>, zone: ZoneId = zone()): Map<LocalDate, Long> {
        val map = HashMap<LocalDate, Long>()
        for (s in sessions) {
            val d = dayOf(s.startedAt, zone)
            map[d] = (map[d] ?: 0L) + s.activeMillis
        }
        return map
    }

    fun streak(sessions: List<SessionEntity>, goalMinutes: Int, today: LocalDate = today()): StreakResult =
        Streaks.compute(Streaks.goalDays(activeByDay(sessions), goalMinutes), today)
}
