package com.stride.run

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/**
 * Brings past activity into Kadamm through Health Connect: walks and runs recorded by Samsung Health, Zepp,
 * Google Fit or any app that shares workouts there (with their distance, steps, calories, heart rate and route
 * when shared), and daily step totals for the calendar. Nothing is counted twice: a workout overlapping a Kadamm
 * session is skipped, re-imports are recognised by the workout's id, and only days without a total are filled in.
 * Beyond 30 days back needs Health Connect's "past data" permission.
 */
object HealthImport {
    const val ROUTES = "android.permission.health.READ_EXERCISE_ROUTES"
    val exercise = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    @JvmStatic fun wanted(): Set<String> = setOf(exercise, HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY, ROUTES)

    interface Listener { fun progress(message: String); fun done(sessions: Int, days: Int, note: String?) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val walkTypes = setOf(ExerciseSessionRecord.EXERCISE_TYPE_WALKING, ExerciseSessionRecord.EXERCISE_TYPE_HIKING)
    val runTypes = setOf(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL)

    /**
     * Brings in walks and runs a watch saved, without anyone tapping Import: any of the last 30 days that the sync has
     * stored and that wasn't looked at before, so one a watch hands over days late still arrives. Never while a session
     * is recording (both write the history). Other kinds of workout are kept and counted, but a ride or a swim isn't
     * made a Kadamm session: it would count as walking in every record and average.
     */
    suspend fun fromStore(app: Context, store: HealthStore, order: SourceOrder, now: Long): Int {
        val dao = store.dao()
        if (app.getSharedPreferences("stride_state", Context.MODE_PRIVATE).getBoolean("active", false)) return 0
        val p = app.getSharedPreferences("kadamm_health", Context.MODE_PRIVATE); val seen = LinkedHashSet((p.getString("importSeen", "") ?: "").split(',').filter { it.isNotEmpty() }); val first = !p.contains("importSeen")
        val rows = HealthMerge.workouts(dao.between(Metric.EXERCISE.key, now - 30L * 86400000L, now).mapNotNull { it.record() }.filter { it.pkg != app.packageName && JSONObject(it.data ?: "{}").optInt("type", -1).let { t -> t in walkTypes || t in runTypes } }, order)
        if (rows.isEmpty() && !first) return 0
        val have = have(app); val fresh = ArrayList<JSONObject>()
        for (r in rows) {
            if (r.id in seen || r.id in have.known) continue
            // The first time, only the last 3 days, as before 12.0: a month of old walks shouldn't appear by itself.
            if (first && now - r.end > 3 * 86400000L) { seen.add(r.id); continue }
            if (r.end - r.start < 3 * 60000L || have.covers(r.start, r.end)) continue
            suspend fun sum(m: Metric) = HealthMerge.sum(dao.between(m.key, r.start, r.end).mapNotNull { it.record() }.filter { it.pkg == r.pkg }, r.start, r.end, order).total
            val d = JSONObject(r.data ?: "{}"); val steps = Math.round(sum(Metric.STEPS)); var noPhone = false
            // A workout someone started, or one with a route. A walk an app detected by itself only when this phone was left
            // behind (it counted under a quarter of the steps): the walk that would otherwise be missing.
            if (!d.optBoolean("started") && !d.has("route") && !d.optBoolean("askRoute")) { val phone = VehicleSteps.phoneStepsBetween(app, r.start, r.end); noPhone = steps >= 300 && phone >= 0 && phone < steps / 4; if (!noPhone) continue }
            val kcal = sum(Metric.ACTIVE_KCAL); fresh.add(session(app, r, d, steps, sum(Metric.DISTANCE), if (kcal > 0) kcal else -1.0, noPhone, have)); seen.add(r.id)
        }
        if (fresh.isNotEmpty()) {
            Snapshot.updateSessions(app, JSONArray(fresh), true)   // adds them in time order
            // Their heart rate and minute steps, from the same stored readings as for Kadamm's own sessions.
            val view = HealthView(app, store) { now }; val patches = HashMap<Long, JSONObject>()
            for (s in fresh) view.sessionPatch(s, order, true)?.let { patches[s.optLong("id")] = it }; if (patches.isNotEmpty()) Snapshot.patchSessions(app, patches)
            fresh.takeLast(3).forEachIndexed { i, x -> try { Reminders.postSynced(app, x, i) } catch (e: Exception) { android.util.Log.w("KadammImport", "notification", e) } }
        }
        p.edit().putString("importSeen", seen.toList().takeLast(500).joinToString(",").ifEmpty { "-" }).apply(); return fresh.size
    }
    /** What's in the history already. */
    private class Have(val known: Set<String>, val windows: MutableList<LongArray>, val ids: MutableSet<Long>) {
        /** True when a saved session covers half or more of it: that walk is already here. */
        fun covers(a: Long, b: Long) = windows.any { w -> val ov = minOf(b, w[1]) - maxOf(a, w[0]); ov > 0 && ov >= (b - a) / 2 }
    }
    private fun have(app: Context): Have { val all = Sessions.all(app); val h = Have(HashSet(), ArrayList(), HashSet())
        for (i in 0 until all.length()) { val o = all.optJSONObject(i) ?: continue; o.optString("importId").takeIf { it.isNotEmpty() }?.let { (h.known as HashSet).add(it) }; h.windows.add(longArrayOf(o.optLong("startTimeMs"), o.optLong("endTimeMs"))); h.ids.add(o.optLong("id")) }; return h }
    /** A Kadamm session made from a workout record. */
    private fun session(app: Context, r: HealthRecord, d: JSONObject, steps: Long, metres: Double, kcal: Double, noPhone: Boolean, have: Have): JSONObject {
        val type = d.optInt("type"); val run = type in runTypes; val indoor = type == ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL; val s0 = r.start; val e0 = r.end; val ms = e0 - s0; val km = metres / 1000.0; val source = HealthSync.label(r.pkg)
        var sid = e0; while (sid in have.ids) sid++; have.ids.add(sid); have.windows.add(longArrayOf(s0, e0))
        val s = JSONObject().put("id", sid).put("startTimeMs", s0).put("endTimeMs", e0)
        s.put("day", SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(s0))).put("date", SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(e0))).put("time", SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(e0)))
        s.put("type", if (run) "Run" else "Walk").put("activityMode", if (indoor) "indoor" else "outdoor").put("activityLabel", (if (indoor) "Indoor " else "Outdoor ") + (if (run) "run" else "walk") + " · imported from " + source)
        s.put("imported", true).put("importId", r.id).put("source", source)
        if (noPhone) s.put("noPhone", true).put("activityLabel", (if (run) "Run" else "Walk") + " without the phone · from " + source)
        s.put("durationMs", ms).put("movingMs", ms).put("distanceKm", km).put("distanceEstimated", false).put("steps", steps).put("stepsAvailable", steps > 0)
        s.put("walkDistanceKm", if (run) 0.0 else km).put("runDistanceKm", if (run) km else 0.0).put("walkDurationMs", if (run) 0L else ms).put("runDurationMs", if (run) ms else 0L)
        s.put("calories", if (kcal >= 0) Math.round(kcal) else Calories.estimate(app, if (run) 0.0 else km, if (run) 0L else ms, if (run) km else 0.0, if (run) ms else 0L, steps))
        if (d.optString("title").isNotBlank()) s.put("name", d.optString("title"))
        s.put("route", d.optJSONArray("route")?.toString() ?: "[]"); if (d.optBoolean("askRoute")) s.put("askRoute", true)
        return s
    }
    @Volatile private var importing = false
    @JvmStatic fun isRunning() = importing
    /** Imports the last {@code days} days; the listener is called on the main thread. */
    @JvmStatic fun run(context: Context, days: Int, listener: Listener) {
        val app = context.applicationContext; val main = Handler(Looper.getMainLooper())
        fun say(m: String) = main.post { listener.progress(m) }
        importing = true
        scope.launch { SyncManager.exclusive {
            var sessions = 0; var dayCount = 0; var note: String? = null
            try {
                if (HealthConnectClient.getSdkStatus(app) != HealthConnectClient.SDK_AVAILABLE) throw IllegalStateException("Health Connect isn't available on this phone.")
                val hc = HealthConnectClient.getOrCreate(app)
                val granted = hc.permissionController.getGrantedPermissions()
                if (!granted.contains(exercise)) throw IllegalStateException("Allow \"Exercise\" for Kadamm in Health Connect first.")
                val history = granted.contains(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
                val back = if (history) days else minOf(days, 30)
                if (!history && days > 30) note = "Health Connect only shares the last 30 days until you allow \"past data\"; imported 30 days."
                val zone = ZoneId.systemDefault(); val end = Instant.now(); val start = end.minusSeconds(back * 86400L)
                val range = TimeRangeFilter.between(start, end)

                // Daily steps for days Kadamm has none for: each app's own total, then the highest in the source order.
                say("Reading daily steps…"); val order = SyncEngine.order(app.getSharedPreferences("kadamm_settings", Context.MODE_PRIVATE).getString("sourceOrder", "") ?: "")
                val healthPrefs = app.getSharedPreferences("kadamm_health", Context.MODE_PRIVATE); val stepDays = try { JSONObject(healthPrefs.getString("healthDays", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
                try {
                    val days = TimeRangeFilter.between(LocalDateTime.ofInstant(start, zone).toLocalDate().atStartOfDay(), LocalDateTime.now(zone)); val shown = DaySteps.allDayTotals(app)
                    val best = HashMap<String, Pair<Int, Long>>()
                    for (o in hc.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), days)).dataOrigins) for (r in hc.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(setOf(StepsRecord.COUNT_TOTAL), days, Period.ofDays(1), setOf(o)))) {
                        val n = r.result[StepsRecord.COUNT_TOTAL] ?: continue; if (n <= 0) continue; val k = r.startTime.toLocalDate().toString(); val rank = order.rank(o.packageName); if ((best[k]?.first ?: Int.MAX_VALUE) > rank) best[k] = rank to n }
                    for ((k, v) in best) { dayCount++; if ((shown[k] ?: 0L) <= 0L) stepDays.put(k, v.second) }
                    healthPrefs.edit().putString("healthDays", stepDays.toString()).apply()
                } catch (e: Exception) { android.util.Log.w("KadammImport", "daily steps", e); note = "Daily steps couldn't be read: ${e.message}" }

                // Workouts
                say("Finding walks and runs…")
                val have = have(app); val fresh = JSONArray(); var token: String? = null; val found = ArrayList<HealthRecord>()
                do {
                    val page = hc.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range, pageToken = token))
                    for (r in page.records) if ((r.exerciseType in walkTypes || r.exerciseType in runTypes) && r.metadata.dataOrigin.packageName != app.packageName) HealthConnectSource.record(r)?.let { found.add(it) }
                    token = page.pageToken
                } while (!token.isNullOrEmpty())
                var n = 0; val one = HealthMerge.workouts(found, order)   // the same workout from two apps comes in once
                for (r in one) {
                    n++; if (n % 5 == 0) say("Importing workout $n of ${one.size}…")
                    if (r.id in have.known || r.end - r.start < 3 * 60000L || have.covers(r.start, r.end)) continue
                    val o = setOf(DataOrigin(r.pkg)); val win = TimeRangeFilter.between(Instant.ofEpochMilli(r.start), Instant.ofEpochMilli(r.end))
                    val x = hc.aggregate(AggregateRequest(listOfNotNull(StepsRecord.COUNT_TOTAL, DistanceRecord.DISTANCE_TOTAL.takeIf { HealthPermission.getReadPermission(DistanceRecord::class) in granted },
                        ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL.takeIf { HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class) in granted }).toSet(), win, o))
                    val s = session(app, r, JSONObject(r.data ?: "{}"), x[StepsRecord.COUNT_TOTAL] ?: 0L, x[DistanceRecord.DISTANCE_TOTAL]?.inMeters ?: 0.0, x[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: -1.0, false, have)
                    if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) heart(hc, s, win, r)
                    fresh.put(s); sessions++
                }
                if (sessions > 0) { Snapshot.updateSessions(app, fresh, true); try { Weather.fill(app) } catch (e: Exception) { android.util.Log.w("KadammImport", "weather", e) } }
                app.getSharedPreferences("kadamm_settings", Context.MODE_PRIVATE).edit().putLong("importedAt", System.currentTimeMillis()).putInt("importedDays", back).apply()
            } catch (e: Exception) {
                note = e.message ?: "Import stopped."
            }
            importing = false
            val s = sessions; val d = dayCount; val m = note
            main.post { listener.done(s, d, m) }
        } }
    }
    /** Heart rate for an imported workout from its own app, averaged into 5-second steps. */
    private suspend fun heart(hc: HealthConnectClient, s: JSONObject, win: TimeRangeFilter, w: HealthRecord) {
        val b = java.util.TreeMap<Long, MutableList<Double>>(); var token: String? = null
        do { val page = hc.readRecords(ReadRecordsRequest(HeartRateRecord::class, win, setOf(DataOrigin(w.pkg)), pageToken = token))
            for (r in page.records) for (x in r.samples) { val t = x.time.toEpochMilli(); if (t in w.start..w.end && x.beatsPerMinute in 30L..230L) b.getOrPut((t - w.start) / 5000L * 5) { ArrayList() }.add(x.beatsPerMinute.toDouble()) }
            token = page.pageToken } while (!token.isNullOrEmpty())
        if (b.size >= 6) { s.put("hr", JSONArray().apply { for ((k, v) in b) put(JSONArray().put(k).put(Math.round(v.average()))) }); s.put("hrSource", HealthSync.label(w.pkg)) }
        s.put("hrChecked", true)
    }
}
