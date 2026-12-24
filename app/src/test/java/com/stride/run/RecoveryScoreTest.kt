package com.stride.run

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.ln

class RecoveryScoreTest {
    private val hrvNormal = ln(50.0)
    private fun usual() = listOf(RecoveryScore.hrv(50.0, hrvNormal, .15), RecoveryScore.restingHr(55.0, 55.0, 2.0), RecoveryScore.sleep(70, "8h 00m"))
    private fun of(vararg f: RecoveryScore.Factor) = RecoveryScore.of(f.toList())

    @Test fun usualDayIsFifty() = assertEquals(50, RecoveryScore.of(usual()).total)
    /** The effects add up exactly to the distance from 50, so the rows explain the whole score. */
    @Test fun effectsAddUp() {
        val r = of(RecoveryScore.hrv(60.0, hrvNormal, .15), RecoveryScore.restingHr(58.0, 55.0, 2.0), RecoveryScore.sleep(85, "7h 40m"))
        assertEquals(r.total - 50.0, r.factors.sumOf { it.effect }, 1.0)
    }
    @Test fun goodNightAndHighHrvIsGreen() = assertTrue(of(RecoveryScore.hrv(65.0, hrvNormal, .15), RecoveryScore.restingHr(52.0, 55.0, 2.0), RecoveryScore.sleep(90, "8h")).total >= 67)
    @Test fun poorNightAndLowHrvIsRed() = assertTrue(of(RecoveryScore.hrv(35.0, hrvNormal, .15), RecoveryScore.restingHr(61.0, 55.0, 2.0), RecoveryScore.sleep(40, "4h")).total < 34)
    /** A good sleep doesn't hide a stressed body: low HRV and high resting heart rate still pull it under 50. */
    @Test fun goodSleepButStressedBody() = assertTrue(of(RecoveryScore.hrv(38.0, hrvNormal, .15), RecoveryScore.restingHr(60.0, 55.0, 2.0), RecoveryScore.sleep(88, "8h")).total < 50)
    /** Warning signs in their normal range change nothing; outside it they only lower the score. */
    @Test fun warningSignsOnlyLower() {
        val normal = RecoveryScore.of(usual() + listOf(RecoveryScore.breathing(14.2, 14.0), RecoveryScore.skin(.1, 0.0), RecoveryScore.oxygen(97.0, 97.0)))
        assertEquals(50, normal.total)
        val ill = RecoveryScore.of(usual() + listOf(RecoveryScore.breathing(16.0, 14.0), RecoveryScore.skin(1.2, 0.0)))
        assertTrue(ill.total < 50); assertEquals("Breathing rate", ill.worst()!![0])
        assertEquals(50, RecoveryScore.breathing(10.0, 14.0).points)
    }
    @Test fun lowOxygenIsAlwaysLow() = assertTrue(RecoveryScore.oxygen(91.0, 92.0).points <= 20)
    /** Without HRV, resting heart rate or sleep there's nothing to score. */
    @Test fun warningSignsAloneGiveNoScore() = assertEquals(-1, of(RecoveryScore.breathing(14.0, 14.0)).total)
    @Test fun signs() { val r = of(RecoveryScore.hrv(65.0, hrvNormal, .15), RecoveryScore.sleep(40, "4h")); assertTrue(r.factors[0].signed().startsWith("+")); assertTrue(r.factors[1].signed().startsWith("−")); assertEquals("HRV", r.best()!![0]); assertEquals("Sleep", r.worst()!![0]) }
}
