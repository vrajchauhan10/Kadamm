package com.stride.run

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Turns several sources' readings of the same thing into one figure. Plain Kotlin with no Android in it, so every
 * rule is covered by unit tests (HealthMergeTest).
 *
 * Adding sources together counts a step twice; taking the highest daily count loses the half of the day another
 * device saw. So each 15 minutes comes from one source: the first in your order that has data there.
 */
object HealthMerge {
    const val SLOT_MS = 15 * 60000L
    /** A single record longer than this says how much, not when, so it can't be placed into slots next to finer ones. */
    const val COARSE_MS = 2 * 3600000L

    /** One merged stretch: per second values, who each slot came from, and what each source counted on its own. */
    class Merged(val from: Long, val perSecond: DoubleArray, val slotSource: Array<String?>, val raw: Map<String, Double>, val conflicts: Int) {
        val total: Double get() = perSecond.sum()
        /** What each source contributed to the total. */
        fun used(): Map<String, Double> {
            val m = LinkedHashMap<String, Double>(); val per = (SLOT_MS / 1000).toInt()
            for (s in slotSource.indices) { val p = slotSource[s] ?: continue; var v = 0.0; for (i in s * per until minOf(perSecond.size, (s + 1) * per)) v += perSecond[i]; m[p] = (m[p] ?: 0.0) + v }
            return m
        }
        fun perMinute(): DoubleArray { val o = DoubleArray((perSecond.size + 59) / 60); for (i in perSecond.indices) o[i / 60] += perSecond[i]; return o }
    }

    /**
     * One source's amounts per second in [from, to). Overlapping records of the same app are never counted twice: the
     * shorter (more exact) ones are placed first, and a longer one only adds what it has beyond them, where they're silent.
     */
    fun spread(records: List<HealthRecord>, from: Long, to: Long): DoubleArray {
        val n = maxOf(0, ((to - from + 999) / 1000).toInt()); val out = DoubleArray(n); val covered = BooleanArray(n)
        for (r in records.sortedWith(compareBy<HealthRecord> { it.end - it.start }.thenByDescending { it.modified })) {
            val a0 = Math.floorDiv(r.start - from, 1000L); val b0 = maxOf(a0 + 1, Math.floorDiv(r.end - from + 999, 1000L)); val len = (b0 - a0).toDouble()
            val a = maxOf(0L, a0).toInt(); val b = minOf(n.toLong(), b0).toInt(); if (a >= b || r.value <= 0) continue
            // Only the part of the record inside the window belongs to it.
            var left = r.value * (b - a) / len; var free = 0
            for (i in a until b) if (covered[i]) left -= out[i] else free++
            if (free > 0) { val each = maxOf(0.0, left) / free; for (i in a until b) if (!covered[i]) { out[i] = each; covered[i] = true } }
        }
        return out
    }

    /**
     * Merges amounts (steps, distance, calories…) in [from, to).
     * [trips]: rides. Phones and their health apps count road vibration as steps; a watch doesn't. During a ride an
     * app's count is left out where this phone's own sensor, already corrected for the ride, has been read.
     * [now]: a source's newest slot may still be filling, so in it the larger count is used until the source moves on.
     */
    fun sum(records: List<HealthRecord>, from: Long, to: Long, order: SourceOrder, now: Long = Long.MAX_VALUE, trips: List<LongArray> = emptyList()): Merged {
        val by = records.filter { it.end >= from && it.start < to }.groupBy { it.pkg }
        val slots = maxOf(0, ((to - from + SLOT_MS - 1) / SLOT_MS).toInt()); val per = (SLOT_MS / 1000).toInt()
        val series = LinkedHashMap<String, DoubleArray>(); val raw = LinkedHashMap<String, Double>(); val coarse = HashSet<String>(); val last = HashMap<String, Long>()
        for ((pkg, list) in by.entries.sortedWith(compareBy({ order.rank(it.key) }, { it.key }))) {
            val fine = list.filter { it.end - it.start <= COARSE_MS }; val f = spread(fine, from, to); val all = if (fine.size == list.size) f else spread(list, from, to)
            val rough = f.sum() < all.sum() * .5; val use = if (rough) all else f
            if (use.sum() <= 0) continue
            if (rough) coarse.add(pkg); series[pkg] = use; raw[pkg] = use.sum(); last[pkg] = list.maxOf { it.end }
        }
        val out = DoubleArray(maxOf(0, ((to - from + 999) / 1000).toInt())); val src = arrayOfNulls<String>(slots); var conflicts = 0
        val top = series.keys.firstOrNull() ?: return Merged(from, out, src, raw, 0)
        // The first source only gave a total for the day: its total is the day. Rough totals of later sources can't fill gaps.
        if (top in coarse) { series[top]!!.copyInto(out); src.fill(top); return Merged(from, out, src, raw, if (series.size > 1) slots else 0) }
        val use = series.filterKeys { it !in coarse }
        val wrist = by.mapValues { (p, l) -> SourceOrder.tier(p) == 1 || l.any { it.device == 1 || it.device == 4 || it.device == 6 } }
        for (s in 0 until slots) {
            val a = s * per; val b = minOf(out.size, a + per); val at = from + s * SLOT_MS
            val amount = LinkedHashMap<String, Double>(); for ((p, v) in use) { var t = 0.0; for (i in a until b) t += v[i]; amount[p] = t }
            val riding = trips.any { it[0] < at + SLOT_MS && it[1] > at } && by.containsKey(SourceOrder.PHONE)
            val ok = amount.filter { (p, v) -> v > 0 && !(riding && p != SourceOrder.PHONE && wrist[p] != true) }
            if (ok.isEmpty()) continue
            if (ok.size > 1) conflicts++
            var pick = ok.keys.first()
            if (now < to && (last[pick] ?: 0) < at + SLOT_MS) pick = ok.maxByOrNull { it.value }!!.key
            src[s] = pick; use[pick]!!.copyInto(out, a, a, b)
        }
        return Merged(from, out, src, raw, conflicts)
    }

    /** Samples (heart rate, speed…) averaged per minute, each 15 minutes from one source. 0 where there's no reading. */
    fun minutes(records: List<HealthRecord>, from: Long, to: Long, order: SourceOrder, ok: (Double) -> Boolean): DoubleArray {
        val n = maxOf(0, ((to - from + 59999) / 60000).toInt()); val out = DoubleArray(n); val taken = arrayOfNulls<String>(n / 15 + 1)
        for ((pkg, list) in records.groupBy { it.pkg }.entries.sortedWith(compareBy({ order.rank(it.key) }, { it.key }))) {
            val sum = DoubleArray(n); val cnt = IntArray(n)
            for (r in list) for ((t, v) in r.samples()) { if (t < from || t >= to || !ok(v)) continue; val m = ((t - from) / 60000).toInt(); sum[m] += v; cnt[m]++ }
            for (m in 0 until n) if (cnt[m] > 0) { val q = m / 15; if (taken[q] == null) taken[q] = pkg; if (taken[q] == pkg) out[m] = sum[m] / cnt[m] }
        }
        return out
    }

    /** One source's readings for a day: the first in your order that has any. */
    fun daySource(records: List<HealthRecord>, order: SourceOrder): List<HealthRecord> =
        records.groupBy { it.pkg }.minWithOrNull(compareBy({ order.rank(it.key) }, { it.key }))?.value ?: emptyList()

    fun median(v: List<Double>): Double { val s = v.sorted(); return if (s.isEmpty()) 0.0 else if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2 }

    private fun staged(r: HealthRecord) = r.stages().any { it[2] in 4L..6L }
    /** A night written by several apps: one with real stages first, then your order, then the longer one. */
    fun night(records: List<HealthRecord>, order: SourceOrder): HealthRecord? =
        records.minWithOrNull(compareBy<HealthRecord>({ if (staged(it)) 0 else 1 }, { order.rank(it.pkg) }).thenByDescending { it.end - it.start })

    /** Workouts, with copies of the same one (overlapping by half or more) reduced to the highest source's. */
    fun workouts(records: List<HealthRecord>, order: SourceOrder): List<HealthRecord> {
        val keep = ArrayList<HealthRecord>()
        for (r in records.sortedWith(compareBy({ order.rank(it.pkg) }, { it.start })))
            if (keep.none { k -> val o = minOf(k.end, r.end) - maxOf(k.start, r.start); o > 0 && o * 2 >= minOf(k.end - k.start, r.end - r.start) }) keep.add(r)
        return keep.sortedBy { it.start }
    }

    // ---- Days ----
    /**
     * The start and end of a day. Each day keeps the time zone it was lived in, and starts where the one before
     * ended, so flying somewhere neither drops hours nor counts them in two days. 23 or 25 hours on a clock change.
     */
    fun dayRange(day: LocalDate, zoneOf: (LocalDate) -> ZoneId): LongArray {
        val from = day.atStartOfDay(zoneOf(day.minusDays(1))).toInstant().toEpochMilli(); val to = day.plusDays(1).atStartOfDay(zoneOf(day)).toInstant().toEpochMilli()
        return longArrayOf(from, maxOf(from, to))
    }
    /** The days a reading touches (a night also belongs to the morning it ends on, up to 6 hours later). */
    fun days(start: Long, end: Long, zone: ZoneId, sleep: Boolean): Set<LocalDate> {
        val out = LinkedHashSet<LocalDate>(); var d = Instant.ofEpochMilli(start).atZone(zone).toLocalDate(); val to = Instant.ofEpochMilli(maxOf(start, end) + if (sleep) 6 * 3600000L else 0).atZone(zone).toLocalDate()
        while (!d.isAfter(to) && out.size < 40) { out.add(d); d = d.plusDays(1) }
        return out
    }
}
