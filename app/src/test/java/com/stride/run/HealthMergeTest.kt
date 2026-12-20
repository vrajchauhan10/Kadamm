package com.stride.run

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** The rules that decide one figure from several sources, on a made-up day of Amazfit + Vivo Health + Google Fit + phone. */
class HealthMergeTest {
    private val ist = ZoneId.of("Asia/Kolkata"); private val day = LocalDate.of(2026, 12, 20)
    private val range = HealthMerge.dayRange(day) { ist }; private val from = range[0]; private val to = range[1]
    private val order = SourceOrder(emptyList())
    private val Z = SourceOrder.ZEPP; private val V = SourceOrder.VIVO; private val F = SourceOrder.FIT; private val P = SourceOrder.PHONE
    private fun at(h: Int, m: Int = 0) = from + (h * 60 + m) * 60000L
    private var n = 0
    private fun steps(pkg: String, a: Long, b: Long, v: Int, dev: Int = 0) = HealthRecord(Metric.STEPS, pkg, "r${n++}", a, b, v.toDouble(), device = dev)
    private fun total(r: List<HealthRecord>, o: SourceOrder = order, now: Long = Long.MAX_VALUE, trips: List<LongArray> = emptyList()) = Math.round(HealthMerge.sum(r, from, to, o, now, trips).total)

    @Test fun watchOnly() = assertEquals(1500, total(listOf(steps(Z, at(9), at(9, 10), 1000), steps(Z, at(12), at(12, 5), 500))))
    @Test fun phoneOnly() = assertEquals(700, total(listOf(steps(P, at(9), at(9, 15), 700))))

    @Test fun sameWalkFromFourSourcesCountsOnce() {
        val r = listOf(steps(Z, at(9), at(9, 15), 1000), steps(F, at(9), at(9, 15), 1900), steps(V, at(9), at(9, 15), 1040), steps(P, at(9), at(9, 15), 960))
        assertEquals(1000, total(r)); val m = HealthMerge.sum(r, from, to, order); assertEquals(1, m.conflicts); assertEquals(setOf(Z), m.used().keys); assertEquals(4, m.raw.size)
    }
    @Test fun watchMorningPhoneAfternoonKeepsBoth() =
        assertEquals(5000, total(listOf(steps(Z, at(9), at(9, 15), 3000), steps(P, at(9), at(9, 15), 100), steps(P, at(16), at(16, 15), 2000))))
    @Test fun ownOrderWins() =
        assertEquals(960, total(listOf(steps(Z, at(9), at(9, 15), 1000), steps(P, at(9), at(9, 15), 960)), SourceOrder(listOf(P, Z))))
    @Test fun googleFitOnlyFillsGaps() =
        assertEquals(1300, total(listOf(steps(V, at(9), at(9, 15), 1000), steps(F, at(9), at(9, 15), 1400), steps(F, at(11), at(11, 15), 300))))

    @Test fun overlappingRecordsOfOneAppCountOnce() {
        assertEquals("a duplicate", 500, total(listOf(steps(Z, at(9), at(9, 10), 500), steps(Z, at(9), at(9, 10), 500))))
        assertEquals("an hour's summary over its minutes", 900, total(listOf(steps(Z, at(9), at(9, 10), 600), steps(Z, at(9), at(10), 900))))
        assertEquals("half overlapping", 150, total(listOf(steps(Z, at(9), at(9, 10), 100), steps(Z, at(9, 5), at(9, 15), 100))))
    }
    @Test fun dayTotalOnlySource() {
        assertEquals("first in order: its total is the day", 8000, total(listOf(steps(Z, from, to, 8000), steps(P, at(9), at(9, 15), 900))))
        assertEquals("later in order: can't be placed, so it adds nothing", 900, total(listOf(steps(V, at(9), at(9, 15), 900), steps(F, from, to, 8000))))
    }
    @Test fun recordOverMidnightIsShared() = assertEquals(50, total(listOf(steps(Z, from - 600000, from + 600000, 100))))

    @Test fun newestSlotStillFilling() {
        val r = listOf(steps(V, at(9), at(9, 2), 50), steps(P, at(9), at(9, 14), 800))
        assertEquals("Vivo Health hasn't caught up", 800, total(r, now = at(9, 14)))
        assertEquals("later Vivo data makes the slot final", 350, total(r + steps(V, at(9, 30), at(9, 40), 300), now = at(9, 41)))
    }
    @Test fun rideStepsLeftOutForPhoneAppsNotWatches() {
        val trip = listOf(longArrayOf(at(10), at(10, 30)))
        assertEquals("app and phone agree it was a ride", 5, total(listOf(steps(V, at(10), at(10, 15), 400), steps(P, at(10), at(10, 15), 5)), trips = trip))
        assertEquals("the watch isn't shaken", 60, total(listOf(steps(Z, at(10), at(10, 15), 60), steps(P, at(10), at(10, 15), 5)), trips = trip))
    }
    @Test fun lateWatchDataReplacesThePhones() {
        val phone = listOf(steps(P, at(9), at(9, 15), 700), steps(P, at(10), at(10, 15), 300)); assertEquals(1000, total(phone))
        assertEquals(1100, total(phone + steps(Z, at(9), at(9, 15), 800)))
    }

    @Test fun clockChangeDays() {
        val berlin = ZoneId.of("Europe/Berlin"); fun hours(d: LocalDate) = HealthMerge.dayRange(d) { berlin }.let { (it[1] - it[0]) / 3600000 }
        assertEquals(23, hours(LocalDate.of(2026, 3, 29))); assertEquals(25, hours(LocalDate.of(2026, 10, 25)))
        val r = HealthMerge.dayRange(LocalDate.of(2026, 10, 25)) { berlin }
        val late = HealthRecord(Metric.STEPS, Z, "x", r[1] - 600000, r[1] - 60000, 400.0)
        assertEquals("the 25th hour counts", 400, Math.round(HealthMerge.sum(listOf(late), r[0], r[1], order).total))
    }
    @Test fun travelNeitherDropsNorRepeatsTime() {
        val fly = LocalDate.of(2026, 12, 21); val zone = { d: LocalDate -> if (d.isBefore(fly)) ist else ZoneId.of("America/New_York") }
        val before = HealthMerge.dayRange(fly.minusDays(1), zone); val on = HealthMerge.dayRange(fly, zone); val after = HealthMerge.dayRange(fly.plusDays(1), zone)
        assertEquals(before[1], on[0]); assertEquals(on[1], after[0]); assertEquals(24, (after[1] - after[0]) / 3600000)
    }
    @Test fun nightsTouchTheNextMorning() {
        val s = from + 22 * 3600000L; assertEquals(setOf(day, day.plusDays(1)), HealthMerge.days(s, s + 3600000L, ist, true)); assertEquals(setOf(day), HealthMerge.days(s, s + 3600000L, ist, false))
    }

    @Test fun heartRateFromOneSourcePerSlot() {
        fun hr(pkg: String, t: Long, v: Double) = HealthRecord(Metric.HEART_RATE, pkg, "h${n++}", t, t + 60000, v, data = "0,$v;60000,$v")
        val m = HealthMerge.minutes(listOf(hr(Z, at(9), 80.0), hr(V, at(9), 120.0), hr(V, at(9, 5), 130.0), hr(V, at(10), 70.0)), from, to, order) { it in 30.0..230.0 }
        assertEquals(80.0, m[540], .01); assertEquals("not mixed with the other app", 0.0, m[545], .01); assertEquals(70.0, m[600], .01)
    }
    @Test fun nightPrefersStages() {
        fun sleep(pkg: String, h: Long, data: String?) = HealthRecord(Metric.SLEEP, pkg, "s${n++}", from, from + h * 3600000, h * 60.0, data = data)
        assertEquals(V, HealthMerge.night(listOf(sleep(Z, 8, null), sleep(V, 7, "0,3600000,5"), sleep(F, 8, "0,3600000,5")), order)!!.pkg)
        assertEquals(Z, HealthMerge.night(listOf(sleep(F, 9, null), sleep(Z, 7, null)), order)!!.pkg)
    }
    @Test fun sameWorkoutFromTwoAppsIsOne() {
        fun w(pkg: String, a: Long, b: Long) = HealthRecord(Metric.EXERCISE, pkg, "w${n++}", a, b, (b - a) / 60000.0)
        val k = HealthMerge.workouts(listOf(w(F, at(8, 58), at(9, 31)), w(Z, at(9), at(9, 30)), w(V, at(18), at(18, 20))), order)
        assertEquals(listOf(Z, V), k.map { it.pkg })
    }
    @Test fun defaultOrder() = assertEquals(listOf(Z, V, P, F), listOf(F, P, V, Z).sortedBy { order.rank(it) })
    @Test fun registryKeysAreUnique() { assertEquals(Metric.entries.size, Metric.entries.map { it.key }.toSet().size); for (m in Metric.entries) assertSame(m, Metric.of(m.key)) }
}
