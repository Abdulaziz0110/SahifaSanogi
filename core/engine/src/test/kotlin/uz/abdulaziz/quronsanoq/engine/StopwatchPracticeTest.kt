package uz.abdulaziz.quronsanoq.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StopwatchPracticeTest {

    @Test
    fun lapsExcludePausedTime() {
        var sw = Stopwatch().start(1_000)
        assertEquals(5_000, sw.lapMillis(6_000))
        sw = sw.pause(6_000)
        assertEquals(5_000, sw.lapMillis(60_000))
        sw = sw.start(60_000)
        val r = sw.lap(63_000)
        assertEquals(8_000, r.durationMillis)
        assertEquals(8_000, r.stopwatch.totalMillis(63_000))
        assertEquals(0, r.stopwatch.lapMillis(63_000))
        assertEquals(2_000, r.stopwatch.lapMillis(65_000))
        assertEquals(10_000, r.stopwatch.totalMillis(65_000))
    }

    @Test
    fun lapWhilePausedKeepsPaused() {
        val sw = Stopwatch().start(0).pause(4_000)
        val r = sw.lap(10_000)
        assertEquals(4_000, r.durationMillis)
        assertFalse(r.stopwatch.isRunning)
        assertEquals(4_000, r.stopwatch.totalMillis(20_000))
    }

    @Test
    fun restoreLapReturnsTimeToCurrentReading() {
        val sw = Stopwatch().start(0)
        val r = sw.lap(3_000)
        val restored = r.stopwatch.restoreLap(r.durationMillis)
        assertEquals(5_000, restored.lapMillis(5_000))
        assertEquals(5_000, restored.totalMillis(5_000))
    }

    @Test
    fun clockGoingBackwardsIsClamped() {
        val sw = Stopwatch().start(10_000)
        assertEquals(0, sw.totalMillis(5_000))
        assertTrue(sw.start(20_000) === sw)
    }

    @Test
    fun planWrapsAroundMushafEnd() {
        val plan = PracticePlan.create(602, 5, 3, 604)
        assertEquals(listOf(602, 603, 604, 1, 2), plan.pages)
        assertEquals(15, plan.totalReadings)
    }

    @Test
    fun planClampsInputs() {
        val plan = PracticePlan.create(0, 0, 0, 604)
        assertEquals(listOf(1), plan.pages)
        assertEquals(1, plan.repsPerPage)
        val big = PracticePlan.create(1, 1000, 1000, 10)
        assertEquals(10, big.pages.size)
        assertEquals(PracticePlan.MAX_REPS, big.repsPerPage)
    }

    @Test
    fun nextStartPage() {
        assertEquals(1, PracticePlan.nextStartPage(null, 604))
        assertEquals(13, PracticePlan.nextStartPage(12, 604))
        assertEquals(1, PracticePlan.nextStartPage(604, 604))
    }

    @Test
    fun progressAdvancesAndUndoes() {
        val plan = PracticePlan.create(10, 2, 2, 604)
        var p = PracticeProgress(plan)
        assertEquals(10, p.currentPage)
        assertEquals(1, p.currentRep)
        p = p.advance()
        assertEquals(10, p.currentPage)
        assertEquals(2, p.currentRep)
        p = p.advance()
        assertEquals(11, p.currentPage)
        assertEquals(2, p.completedReadings)
        p = p.advance().advance()
        assertTrue(p.isFinished)
        assertNull(p.currentPage)
        assertEquals(4, p.completedReadings)
        assertTrue(p.advance() == p)
        p = p.undo()
        assertEquals(11, p.currentPage)
        assertEquals(2, p.currentRep)
        assertEquals(3, p.completedReadings)
        p = p.undo().undo().undo()
        assertEquals(0, p.completedReadings)
        assertEquals(p, p.undo())
    }
}
