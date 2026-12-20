package com.stride.run

import org.junit.Assert.*
import org.junit.Test

class SleepScoreTest {
    private fun score(asleep: Int, staged: Boolean = false, l: Int = 0, d: Int = 0, r: Int = 0, a: Int = 0, off: Int = -1) = SleepScore.of(asleep, 480, staged, l, d, r, a, off)
    private fun tip(asleep: Int, staged: Boolean = false, l: Int = 0, d: Int = 0, r: Int = 0, a: Int = 0, off: Int = -1, no: Set<String> = emptySet()) = SleepScore.advice(asleep, 480, staged, l, d, r, a, off, no)[0]

    @Test fun fullTypicalNight() = assertEquals(100, score(480, true, 280, 90, 110, 15, 0).total)
    /** Parts nobody measured are left out, not counted as nought or as full marks. */
    @Test fun timesOnly() { val s = score(360); assertEquals(1, s.parts.size); assertEquals(75, s.total) }
    @Test fun sleepingLongerIsNotBetter() = assertEquals(100, score(700).total)
    @Test fun brokenNightScoresLower() = assertTrue(score(420, true, 260, 70, 90, 120).total < score(420, true, 260, 70, 90, 10).total)
    @Test fun irregularTimes() { assertEquals(0, score(480, off = 180).parts.last().points); assertEquals(50, score(480, off = 60).parts.last().points) }
    @Test fun neverOutsideRange() { for (m in listOf(0, 1, 60, 1000)) assertTrue(score(m, true, 0, 0, m, 900, 900).total in 0..100) }
    @Test fun words() { assertEquals("Poor", SleepScore.word(59)); assertEquals("Fair", SleepScore.word(78)); assertEquals("Good", SleepScore.word(80)); assertEquals("Excellent", SleepScore.word(90)) }
    @Test fun adviceInOrder() { assertEquals("short", tip(300, true, 200, 20, 80, 60)); assertEquals("awake", tip(470, true, 280, 90, 100, 60)); assertEquals("good", tip(480, true, 280, 90, 110, 10)) }
    @Test fun mutedAdviceMovesOn() { assertEquals("awake", tip(300, true, 200, 20, 80, 60, no = setOf("short"))); assertEquals("rest", tip(300, no = setOf("short"))) }
    /** Stage advice only for nights whose stages were measured. */
    @Test fun noStageAdviceWithoutStages() = assertEquals("good", tip(480))
}
