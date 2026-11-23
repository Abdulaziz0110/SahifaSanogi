package uz.abdulaziz.quronsanoq.engine

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsTest {

    @Test
    fun summarizeIgnoresAccidentalTaps() {
        val s = SpeedStats.summarize(listOf(1_000, 60_000, 90_000, 120_000))
        requireNotNull(s)
        assertEquals(3, s.count)
        assertEquals(90_000, s.averageMillis)
        assertEquals(90_000, s.medianMillis)
        assertEquals(60_000, s.bestMillis)
        assertEquals(120_000, s.worstMillis)
        assertNull(SpeedStats.summarize(listOf(100, 200)))
    }

    @Test
    fun medianEvenCount() {
        val s = SpeedStats.summarize(listOf(60_000, 80_000))
        assertEquals(70_000L, s?.medianMillis)
    }

    @Test
    fun levels() {
        assertNull(SpeedStats.level(60_000, 4))
        assertEquals(SpeedLevel.BEGINNER, SpeedStats.level(300_000, 5))
        assertEquals(SpeedLevel.DEVELOPING, SpeedStats.level(239_000, 5))
        assertEquals(SpeedLevel.CONFIDENT, SpeedStats.level(149_999, 5))
        assertEquals(SpeedLevel.FLUENT, SpeedStats.level(99_000, 9))
        assertEquals(SpeedLevel.MASTER, SpeedStats.level(69_000, 9))
        assertEquals(240L, SpeedLevel.BEGINNER.nextThresholdSeconds)
        assertNull(SpeedLevel.MASTER.nextThresholdSeconds)
    }

    @Test
    fun changePercent() {
        assertEquals(-25, SpeedStats.changePercent(120_000, 90_000))
        assertEquals(50, SpeedStats.changePercent(60_000, 90_000))
        assertNull(SpeedStats.changePercent(0, 90_000))
    }

    @Test
    fun dailyAndPerPageAverages() {
        val d1 = LocalDate.of(2026, 11, 20)
        val d2 = d1.plusDays(1)
        val samples = listOf(
            ReadingSample(d2, 5, 100_000),
            ReadingSample(d1, 5, 60_000),
            ReadingSample(d1, 6, 80_000),
            ReadingSample(d1, 6, 1_000),
            ReadingSample(d2, 5, 80_000)
        )
        val daily = SpeedStats.dailyAverages(samples)
        assertEquals(listOf(d1 to 70_000L, d2 to 90_000L), daily)
        val perPage = SpeedStats.perPageAverages(samples, minSamples = 2)
        assertEquals(mapOf(5 to 80_000L), perPage)
    }

    @Test
    fun streakCountsFromYesterdayWhenTodayPending() {
        val today = LocalDate.of(2026, 11, 23)
        val days = setOf(today.minusDays(1), today.minusDays(2), today.minusDays(3), today.minusDays(10))
        val r = Streaks.compute(days, today)
        assertEquals(3, r.current)
        assertEquals(3, r.longest)
        assertFalse(r.todayDone)
    }

    @Test
    fun streakIncludesToday() {
        val today = LocalDate.of(2026, 11, 23)
        val days = setOf(today, today.minusDays(1))
        val r = Streaks.compute(days, today)
        assertEquals(2, r.current)
        assertTrue(r.todayDone)
    }

    @Test
    fun streakBrokenAndAcrossMonths() {
        val today = LocalDate.of(2026, 3, 2)
        val days = setOf(LocalDate.of(2026, 2, 27), LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 1))
        assertEquals(3, Streaks.compute(days, today).current)
        assertEquals(0, Streaks.compute(days, today.plusDays(2)).current)
        assertEquals(3, Streaks.compute(days, today.plusDays(2)).longest)
        assertEquals(0, Streaks.compute(emptySet(), today).longest)
    }

    @Test
    fun goalDays() {
        val d = LocalDate.of(2026, 1, 1)
        val map = mapOf(d to 3_600_000L, d.plusDays(1) to 3_599_999L)
        assertEquals(setOf(d), Streaks.goalDays(map, 60))
    }

    @Test
    fun durationFormat() {
        assertEquals("0:00", DurationFormat.clock(0))
        assertEquals("1:15", DurationFormat.clock(75_000))
        assertEquals("1:02:05", DurationFormat.clock(3_725_000))
        assertEquals("0:00", DurationFormat.clock(-5))
        assertEquals(1L, DurationFormat.minutes(119_999))
    }
}
