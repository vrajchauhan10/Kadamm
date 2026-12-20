package com.stride.run

import android.content.Context
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek

/**
 * Works out a day's figures from the stored readings: the rollup tables, and from the same merge the per-day
 * summaries every screen, widget and notification reads (preferences kadamm_health, through DaySteps and Vitals).
 * One calculation feeds them all, so the same figure can't differ between two screens.
 */
class HealthView(private val context: Context, private val store: HealthStore, private val clock: () -> Long = System::currentTimeMillis) {
    private val dao = store.dao()
    private val prefs = context.getSharedPreferences("kadamm_health", Context.MODE_PRIVATE)
    private fun json(k: String) = try { JSONObject(prefs.getString(k, "{}") ?: "{}") } catch (_: Exception) { JSONObject() }

    /** What a reading must lie within to be believed. */
    private fun ok(m: Metric, v: Double) = when (m) {
        Metric.HEART_RATE -> v in 30.0..230.0; Metric.RESTING_HR -> v in 30.0..120.0; Metric.HRV -> v in 3.0..250.0; Metric.SPO2 -> v in 70.0..100.0; Metric.RESPIRATORY -> v in 4.0..40.0
        Metric.BODY_TEMP -> v in 34.0..42.0; Metric.VO2_MAX -> v in 10.0..90.0; Metric.WEIGHT -> v in 25.0..300.0; Metric.SKIN_TEMP -> v in -5.0..5.0; Metric.BLOOD_PRESSURE -> v in 60.0..250.0
        Metric.GLUCOSE -> v in 1.0..40.0; Metric.BODY_FAT -> v in 2.0..75.0; Metric.HEIGHT -> v in 0.5..2.6; else -> v >= 0
    }

    class Day(val key: String, val range: LongArray, val zone: ZoneId) {
        /** Local clock minute (0–1439) of each minute since the day began: not the same number on a clock-change day. */
        val clock: IntArray by lazy { val n = ((range[1] - range[0] + 59999) / 60000).toInt(); if (n == 1440) IntArray(n) { it } else IntArray(n) { val t = Instant.ofEpochMilli(range[0] + it * 60000L).atZone(zone); t.hour * 60 + t.minute } }
        var steps: HealthMerge.Merged? = null; var apps: HealthMerge.Merged? = null
        val sums = HashMap<Metric, Double>(); var hr = DoubleArray(0); var hrRows: List<HealthRecord> = emptyList()
        val one = HashMap<Metric, List<HealthRecord>>(); var night: HealthRecord? = null
    }

    private suspend fun rows(m: Metric, from: Long, to: Long) = dao.between(m.key, from, to).mapNotNull { it.record() }

    /** Merges one day and stores its hour, day, week and month rollups. */
    suspend fun build(date: LocalDate, zones: Map<String, ZoneId>, order: SourceOrder, hcSteps: Boolean, trips: List<LongArray>): Day {
        val here = ZoneId.systemDefault(); val range = HealthMerge.dayRange(date) { zones[it.toString()] ?: here }; val d = Day(date.toString(), range, zones[date.toString()] ?: here)
        val (from, to) = range[0] to range[1]; val now = clock(); val out = ArrayList<RollupRow>(); var conflicts = 0
        fun hours(m: Metric, v: DoubleArray, sum: Boolean, src: String) {   // v: per minute since the day began
            val t = DoubleArray(24); val n = IntArray(24); val lo = DoubleArray(24) { Double.MAX_VALUE }; val hi = DoubleArray(24)
            for (i in v.indices) if (v[i] > 0) { val h = d.clock[i] / 60; t[h] += v[i]; n[h]++; lo[h] = minOf(lo[h], v[i]); hi[h] = maxOf(hi[h], v[i]) }
            for (h in 0..23) if (n[h] > 0) out.add(RollupRow("H", "%sT%02d".format(java.util.Locale.US, d.key, h), m.key, if (sum) t[h] else t[h] / n[h], lo[h], hi[h], n[h], src))
        }
        for (m in Metric.entries) {
            var rows = if (m == Metric.SLEEP) rows(m, from - 24 * 3600000L, to).filter { it.end >= from - 6 * 3600000L && it.end < to - 6 * 3600000L } else rows(m, from, to).filter { it.end > from && it.start < to || it.start in from until to }
            // Some apps relaying through Google Fit send times ahead of the clock: not real yet.
            rows = rows.filter { it.start <= now + 600000L && (m != Metric.SLEEP || it.end <= now + 600000L) }
            if (m == Metric.STEPS) { val apps = rows.filter { it.pkg != SourceOrder.PHONE }; d.apps = HealthMerge.sum(apps, from, to, order, now); if (!hcSteps) rows = rows - apps.toSet() }
            // Health Connect steps are off, usually because a phone app counts rides: its distance and calories come from the same count. A watch's stay.
            if (!hcSteps && (m == Metric.DISTANCE || m == Metric.ACTIVE_KCAL || m == Metric.TOTAL_KCAL)) rows = rows.filter { SourceOrder.tier(it.pkg) == 1 || it.device == 1 }
            if (rows.isEmpty()) continue
            when (m.dedup) {
                Dedup.SLOT -> if (m.agg == Agg.SUM) {
                    val r = HealthMerge.sum(rows, from, to, order, now, if (m == Metric.STEPS) trips else emptyList()); if (m == Metric.STEPS) d.steps = r; conflicts += r.conflicts
                    val v = r.total; if (v <= 0) continue; d.sums[m] = v; val src = r.used().maxByOrNull { it.value }?.key ?: ""
                    hours(m, r.perMinute(), true, src); out.add(RollupRow("D", d.key, m.key, v, 0.0, v, rows.size, src))
                } else {
                    val v = HealthMerge.minutes(rows, from, to, order) { ok(m, it) }; val have = v.filter { it > 0 }; if (have.isEmpty()) continue
                    if (m == Metric.HEART_RATE) { d.hr = v; d.hrRows = rows }; val src = HealthMerge.daySource(rows, order).first().pkg
                    hours(m, v, false, src); out.add(RollupRow("D", d.key, m.key, have.average(), have.min(), have.max(), have.size, src))
                }
                Dedup.DAY, Dedup.LATEST -> {
                    val good = rows.filter { it.start >= from && ok(m, it.value) && (m != Metric.BLOOD_PRESSURE || (it.value2 ?: 0.0) in 30.0..150.0) }; if (good.isEmpty()) continue
                    val use = if (m.dedup == Dedup.LATEST) listOf(good.maxBy { it.start }) else HealthMerge.daySource(good, order); d.one[m] = use; val v = use.map { it.value }
                    out.add(RollupRow("D", d.key, m.key, if (m.agg == Agg.SUM) v.sum() else HealthMerge.median(v), v.min(), v.max(), v.size, use[0].pkg))
                }
                Dedup.NIGHT -> { val n = HealthMerge.night(rows.filter { it.value in 60.0..960.0 }, order) ?: continue; d.night = n; val a = asleep(n).toDouble(); out.add(RollupRow("D", d.key, m.key, a, a, a, 1, n.pkg)) }
                Dedup.WORKOUT -> { val w = HealthMerge.workouts(rows.filter { it.start >= from }, order); if (w.isEmpty()) continue; val v = w.map { it.value }; out.add(RollupRow("D", d.key, m.key, v.sum(), v.min(), v.max(), v.size, w[0].pkg)) }
            }
        }
        store.withTransaction {
            dao.dropRollups("H", d.key); dao.dropRollups("D", d.key); dao.putRollups(out); dao.put(DayRow(d.key, d.zone.id, conflicts))
            val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)); longer("W", monday.toString(), monday, monday.plusDays(6)); longer("M", d.key.substring(0, 7), date.withDayOfMonth(1), date.with(TemporalAdjusters.lastDayOfMonth()))
        }
        return d
    }
    private suspend fun longer(period: String, key: String, a: LocalDate, b: LocalDate) {
        dao.dropRollups(period, key)
        dao.putRollups(dao.rollups("D", a.toString(), b.toString()).groupBy { it.metric }.mapNotNull { (k, r) -> val m = Metric.of(k) ?: return@mapNotNull null
            RollupRow(period, key, k, when (m.agg) { Agg.SUM -> r.sumOf { it.value }; Agg.LAST -> r.maxBy { it.key }.value; else -> r.map { it.value }.average() }, r.minOf { it.min }, r.maxOf { it.max }, r.sumOf { it.n }, r.maxBy { it.n }.source) })
    }
    private fun asleep(n: HealthRecord): Long { val s = n.stages(); return if (s.isEmpty()) n.value.toLong() else s.filter { it[2] != 1L && it[2] != 3L && it[2] != 7L }.sumOf { (it[1] - it[0]) / 60000 } }

    /**
     * Hands the days to the screens. Days from before the sync engine keep the totals they were shown with, so goals
     * and streaks already earned don't move; days that had none are filled in.
     */
    suspend fun publish(days: List<Day>, phoneAt: Long, available: Set<Metric>) {
        val today = Instant.ofEpochMilli(clock()).atZone(ZoneId.systemDefault()).toLocalDate().toString(); val since = prefs.getString("engineSince", today)!!; val frozen = json("frozenDays"); val e = prefs.edit()
        val totals = json("healthDays"); val minutes = json("minuteDays"); val metres = json("healthMetres"); val kcal = json("healthKcalDays")
        for (d in days) {
            val mine = d.key >= since || !frozen.has(d.key)
            if (mine) d.steps?.let { totals.put(d.key, Math.round(it.total)) }
            fun set(o: JSONObject, v: Double?) { if (v != null && v > 0) o.put(d.key, Math.round(v)) else o.remove(d.key) }
            set(metres, d.sums[Metric.DISTANCE]); set(kcal, d.sums[Metric.ACTIVE_KCAL])
            if ((d.apps?.total ?: 0.0) > 0 && d.steps != null) minutes.put(d.key, minuteDay(d, d.key == today))
        }
        e.putString("healthDays", totals.toString()).putString("minuteDays", minutes.toString()).putString("healthMetres", metres.toString()).putString("healthKcalDays", kcal.toString())
        days.firstOrNull { it.key == today }?.let { d ->
            val apps = d.apps; val raw = apps?.raw ?: emptyMap(); val best = apps?.used()?.maxByOrNull { it.value }?.key ?: ""
            e.putString("healthDate", today).putString("healthDistDate", today).putLong("healthDayTotal", Math.round(apps?.total ?: 0.0)).putString("healthOrigin", best).putString("healthSources", raw.keys.joinToString(","))
                .putString("healthSourceTotals", raw.entries.joinToString(" · ") { "${HealthSync.label(it.key)} %,d".format(Math.round(it.value)) }).putLong("healthPhoneAtSync", phoneAt)
                .putString("mergedDate", today).putLong("mergedToday", Math.round(d.steps?.total ?: 0.0)).putLong("mergedPhoneAt", phoneAt)
                .putString("mergedUsed", JSONObject((d.steps?.used() ?: emptyMap()).mapValues { Math.round(it.value) }).toString()).putString("mergedRaw", JSONObject((d.steps?.raw ?: emptyMap()).mapValues { Math.round(it.value) }).toString())
            fun f(k: String, v: Double?) { if (v != null && v > 0) e.putFloat(k, v.toFloat()) else e.remove(k) }
            f("healthDistanceM", d.sums[Metric.DISTANCE]); f("healthActiveKcal", d.sums[Metric.ACTIVE_KCAL]); f("healthKcal", d.sums[Metric.TOTAL_KCAL])
            if (raw.isNotEmpty()) e.putInt("healthActiveMin", d.steps!!.perMinute().count { it >= 60 }) else e.remove("healthActiveMin")
        }
        e.apply()   // before the vitals: stress looks at the hours just saved
        val v = json("vitals"); for (d in days.sortedBy { it.key }) vitals(v, d, d.key == today)
        val from = clock() - WatchHealth.DAYS * 86400000L; val c = dao.counts(from).filter { it.pkg != SourceOrder.PHONE && it.metric in WatchHealth.readTypes }
        val by = JSONObject(); val counts = JSONObject(); for ((m, l) in c.groupBy { it.metric }) { by.put(m, JSONArray(l.map { it.pkg })); counts.put(m, l.sumOf { it.n }) }
        if (counts.has("hr")) counts.put("hr", dao.samples("hr", from))
        v.put("sources", JSONArray(c.map { it.pkg }.distinct().sorted())).put("by", by).put("counts", counts).put("at", clock()).put("granted", JSONArray(WatchHealth.readTypes.keys.filter { k -> available.any { it.key == k } }))
        prefs.edit().putString("vitals", Snapshot.withArchive(context, v)).putLong("syncRev", prefs.getLong("syncRev", 0) + 1).apply()
    }

    /** Peak-30 cadence, brisk minutes, sitting stretches (7 am to 11 pm, under 10 steps a minute) and steps per hour. */
    private fun minuteDay(d: Day, isToday: Boolean): JSONObject {
        val per = d.steps!!.perMinute(); val m = LongArray(1440); for (i in per.indices) m[d.clock[i]] += Math.round(per[i])
        val hours = LongArray(24); val exact = DoubleArray(24); for (i in per.indices) exact[d.clock[i] / 60] += per[i]; for (h in 0..23) hours[h] = Math.round(exact[h])
        val last = if (isToday) (Instant.ofEpochMilli(clock()).atZone(d.zone).let { it.hour * 60 + it.minute }).coerceAtMost(1380) else 1380
        var sit = 0; var run = 0; val sits = JSONArray()
        for (i in 420 until last) if (m[i] < 10) { run++; if (run > sit) sit = run } else { if (run >= 30) sits.put(JSONArray().put(i - run).put(run)); run = 0 }
        return JSONObject().put("p30", Math.round(m.sortedDescending().take(30).average())).put("brisk", m.count { it >= 100 }).put("sit", sit).put("sits", sits).put("h", JSONArray(hours.toList()))
            .put("b", JSONArray(listOf(m.count { it in 20L..59L }, m.count { it in 60L..99L }, m.count { it in 100L..129L }, m.count { it >= 130L }))).put("lastMove", m.indexOfLast { it >= 10 })
    }

    /** One day's watch measurements, put over what was saved for it. Other days and measures are left as they are. */
    private fun vitals(v: JSONObject, d: Day, isToday: Boolean) {
        fun of(k: String) = v.optJSONObject(k) ?: JSONObject().also { v.put(k, it) }
        fun r1(x: Double) = Math.round(x * 10) / 10.0
        d.night?.let { n ->
            var light = 0L; var deep = 0L; var rem = 0L; var awake = 0L; val st = JSONArray()
            for (s in n.stages()) { val m = (s[1] - s[0]) / 60000; if (m <= 0) continue; when (s[2]) { 4L -> light += m; 5L -> deep += m; 6L -> rem += m; 1L, 3L, 7L -> awake += m }; st.put(JSONArray().put((s[0] - n.start) / 60000).put(m).put(s[2])) }
            val a = asleep(n); of("sleep").put(d.key, a)
            of("sleepDetail").put(d.key, JSONObject().put("s", n.start).put("e", n.end).put("inBed", n.value.toLong()).put("asleep", a).put("light", light).put("deep", deep).put("rem", rem).put("awake", awake).put("staged", light + deep + rem > 0).put("st", st).put("src", n.pkg))
        }
        for ((m, rows) in d.one) when (m) {
            // Compared night to night: readings from inside the night's sleep when there are 5 or more.
            Metric.HRV, Metric.RESPIRATORY -> { val asleep = d.night?.let { n -> rows.filter { it.start in n.start..n.end } } ?: emptyList(); val night = asleep.size >= 5
                of(m.key).put(d.key, r1(HealthMerge.median((if (night) asleep else rows).map { it.value }))); if (night) of(m.key + "Night").put(d.key, true) else of(m.key + "Night").remove(d.key) }
            Metric.SPO2 -> { val s = rows.map { it.value }.sorted(); of("spo2").put(d.key, r1(HealthMerge.median(s))); of("spo2Low").put(d.key, if (s.size >= 10) s[(s.size * .05).toInt()] else s.first()) }
            Metric.BLOOD_PRESSURE -> { of("bpSys").put(d.key, r1(HealthMerge.median(rows.map { it.value }))); of("bpDia").put(d.key, r1(HealthMerge.median(rows.map { it.value2 ?: 0.0 }))) }
            else -> of(m.key).put(d.key, r1(if (m.agg == Agg.SUM) rows.sumOf { it.value } else HealthMerge.median(rows.map { it.value })))
        }
        d.sums[Metric.FLOORS]?.let { if (it <= 500) of("floors").put(d.key, r1(it)) }
        if (d.hr.any { it > 0 }) {
            val minute = IntArray(1440); for (i in d.hr.indices) if (d.hr[i] > 0) minute[d.clock[i]] = Math.round(d.hr[i]).toInt()
            WatchHealth.heartDay(context, v, d.key, minute, isToday)
            var at = 0L; var bpm = 0.0; var src = ""; for (r in d.hrRows) for ((t, x) in r.samples()) if (t > at && t <= clock() + 600000L && ok(Metric.HEART_RATE, x)) { at = t; bpm = x; src = r.pkg }
            if (at > (v.optJSONObject("hrLast")?.optLong("at") ?: 0)) v.put("hrLast", JSONObject().put("bpm", Math.round(bpm)).put("at", at).put("src", src))
        }
    }

    // ---- Sessions ----
    /** What the sources recorded during a session: only the fields that differ from what's saved, or null. */
    suspend fun sessionPatch(s: JSONObject, order: SourceOrder, heart: Boolean): JSONObject? {
        val from = s.optLong("startTimeMs"); val to = s.optLong("endTimeMs"); if (to <= from || to - from > 86400000L) return null
        val p = JSONObject(); fun put(k: String, v: Any) { if (s.opt(k)?.toString() != v.toString()) p.put(k, v) }
        // Heart rate Kadamm's own watch app sent live stays.
        if (heart && s.optString("hrSource") != "Your watch") {
            val hr = rows(Metric.HEART_RATE, from - 60000, to + 300000)
            fun buckets(rows: List<HealthRecord>, zero: Long, a: Long, b: Long): JSONArray? { val m = java.util.TreeMap<Long, MutableList<Double>>()
                for (r in rows) for ((t, x) in r.samples()) if (t in a..b && ok(Metric.HEART_RATE, x)) m.getOrPut(Math.floorDiv(Math.floorDiv(t - zero, 1000L), 5L) * 5) { ArrayList() }.add(x)
                return if (m.size < 6) null else JSONArray().apply { for ((sec, x) in m) put(JSONArray().put(sec).put(Math.round(x.average()))) } }
            for (pkg in hr.map { it.pkg }.distinct().sortedBy { order.rank(it) }) { val mine = hr.filter { it.pkg == pkg }; val during = buckets(mine, from, from, to) ?: continue
                put("hr", during); put("hrSource", HealthSync.label(pkg)); buckets(mine, to, to - 60000, to + 300000)?.let { put("hrAfter", it) }; break }
            if (clock() - to > 30 * 60000L) put("hrChecked", true)
        }
        val steps = HealthMerge.sum(rows(Metric.STEPS, from, to).filter { it.pkg != SourceOrder.PHONE }, from, to, order)
        if (steps.total >= 1) { put("hcSteps", Math.round(steps.total))
            if (to - from >= 3 * 60000L) put("hcMin", JSONArray().apply { steps.perMinute().forEachIndexed { i, x -> if (x >= .5) put(JSONArray().put(i * 60L).put(Math.round(x))) } }) }
        val kcal = HealthMerge.sum(rows(Metric.ACTIVE_KCAL, from, to), from, to, order).total; if (kcal >= 1) put("hcActiveKcal", Math.round(kcal))
        return if (p.length() > 0) p else null
    }
}
