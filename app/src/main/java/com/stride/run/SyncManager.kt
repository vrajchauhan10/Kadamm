package com.stride.run

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.room.withTransaction
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class SourceState(val lastSuccess: Long = 0, val lastError: String? = null, val pausedUntil: Long = 0)
data class SyncState(val running: Boolean = false, val revision: Long = 0, val sources: Map<String, SourceState> = emptyMap())

/**
 * One sync: read what's new from every source, store it, work out the days it touches again, and hand them to the
 * screens. Each step is saved before the next, so a sync Android cuts short is finished by the next one.
 */
class SyncEngine(context: Context, private val store: HealthStore, private val sources: List<HealthDataSource>, private val clock: () -> Long = System::currentTimeMillis) {
    private val app = context.applicationContext; private val dao = store.dao(); private val view = HealthView(app, store, clock)
    private val prefs = app.getSharedPreferences("kadamm_health", Context.MODE_PRIVATE); private val settings = app.getSharedPreferences("kadamm_settings", Context.MODE_PRIVATE)
    class Result(val changedDays: Int, val failed: Map<String, String>, val states: Map<String, SourceState>)
    /** After 3 failed syncs in a row a source rests: 5 minutes, doubling up to 2 hours. */
    private class Breaker { var fails = 0; var until = 0L }
    private val breakers = HashMap<String, Breaker>(); private val states = LinkedHashMap<String, SourceState>()

    private suspend fun log(level: String, source: String, text: String) {
        if (level == "E") Log.w("KadammSync", "$source: $text") else Log.i("KadammSync", "$source: $text")
        try { dao.log(LogRow(at = clock(), level = level, source = source, text = text)) } catch (e: Exception) { Log.w("KadammSync", "log not saved", e) }
    }

    suspend fun run(): Result {
        val t0 = clock(); val zone = ZoneId.systemDefault(); val today = Instant.ofEpochMilli(t0).atZone(zone).toLocalDate()
        if (!prefs.contains("engineSince")) {   // the first sync with this engine: remember the days as they were shown
            prefs.edit().putString("frozenDays", JSONObject(DaySteps.allDayTotals(app).filterKeys { it < today.toString() }).toString()).putString("engineSince", today.toString()).apply()
        }
        val phoneAt = DaySteps.phoneOn(app, today.toString()); val failed = LinkedHashMap<String, String>(); val available = HashSet<Metric>(); var stored = 0
        val cursors = dao.cursors().associateBy { it.source to it.metric }; val zones = dao.days().associate { it.day to ZoneId.of(it.zone) }.toMutableMap()
        for (src in sources) {
            val b = breakers.getOrPut(src.name) { Breaker() }; if (b.until > t0) { failed[src.name] = "resting after repeated errors"; continue }
            try {
                val can = src.available(); if (src.name != "phone_sensor") available += can; var errors = 0
                for (c in cursors.values) if (c.source == src.name && Metric.of(c.metric)?.let { it !in can } == true && c.state != "denied") { dao.put(c.copy(token = null, state = "denied", error = null)); log("I", src.name, "${c.metric}: no longer allowed; what was read stays") }
                for (m in can) {
                    val cur = cursors[src.name to m.key] ?: CursorRow(src.name, m.key)
                    try { stored += store(src, m, retry { src.read(m, cur.token, WatchHealth.DAYS) }, cur, zone, zones) }
                    catch (e: CancellationException) { throw e }
                    catch (e: SecurityException) { dao.put(cur.copy(token = null, state = "denied", lastAttempt = t0, error = e.message)); log("E", src.name, "${m.key}: not allowed") }
                    catch (e: Exception) { errors++; failed[src.name] = "${m.title}: ${e.message ?: e.javaClass.simpleName}"; dao.put(cur.copy(state = "failed", lastAttempt = t0, error = e.message ?: e.javaClass.simpleName)); log("E", src.name, "${m.key}: $e"); if (errors >= 3) break }
                }
                if (errors > 0) throw IllegalStateException(failed[src.name])
                b.fails = 0; b.until = 0; states[src.name] = SourceState(clock())
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (src.name !in failed) { failed[src.name] = e.message ?: e.javaClass.simpleName; log("E", src.name, e.toString()) }
                if (++b.fails >= 3) { b.until = clock() + minOf(120L, 5L shl (b.fails - 3).coerceAtMost(5)) * 60000L; log("E", src.name, "resting until ${Instant.ofEpochMilli(b.until)}") }
                states[src.name] = SourceState(states[src.name]?.lastSuccess ?: 0, failed[src.name], b.until)
            }
        }
        // Settings that change how days are merged (the leading number: the rules themselves): the recent ones are worked out again.
        val hcSteps = DaySteps.hcSteps(app); val heart = settings.getBoolean("hcHeart", true); val chosen = settings.getString("sourceOrder", "") ?: ""; val order = order(chosen)
        val trips = if (VehicleSteps.enabled(app)) VehicleSteps.recompute(app).filter { !it.ignored }.map { longArrayOf(it.start, it.end) } else emptyList()
        val sign = "2|$chosen|$hcSteps|${VehicleSteps.enabled(app)}|$heart"; if (prefs.getString("mergeSign", sign) != sign) dao.dirty((0L..35L).map { DirtyRow(today.minusDays(it).toString()) })
        prefs.edit().putString("mergeSign", sign).apply(); dao.dirty(listOf(DirtyRow(today.toString())))
        if (zones[today.toString()] != zone) { zones[today.toString()] = zone; dao.put(DayRow(today.toString(), zone.id)) }   // also after landing in another time zone
        val due = dao.dirtyDays().filter { it <= today.toString() }; val patches = HashMap<Long, JSONObject>(); val oldest = today.minusDays(31).toString()
        for (group in due.chunked(6)) {
            view.publish(group.map { view.build(LocalDate.parse(it), zones, order, hcSteps, trips) }, phoneAt, available)
            for (d in group) if (d >= oldest) { val on = DaySteps.sessionsOn(app, d); for (i in 0 until on.length()) { val s = on.optJSONObject(i) ?: continue; view.sessionPatch(s, order, heart)?.let { patches[s.optLong("id")] = it } } }
            if (patches.isNotEmpty()) { Snapshot.patchSessions(app, patches); patches.clear() }
            dao.clean(group)
        }
        val added = try { HealthImport.fromStore(app, store, order, clock()) } catch (e: CancellationException) { throw e } catch (e: Exception) { log("E", "workouts", e.toString()); 0 }
        val e = prefs.edit().putBoolean("healthConnected", Metric.STEPS in available).putBoolean("hcAvailable", true).putBoolean("hcBackground", HealthSync.backgroundNow(app))
        if ("health_connect" !in failed && available.isNotEmpty()) e.putLong("vitalsCheckedAt", clock()).putLong("healthSyncedAt", clock()).remove("syncError") else failed["health_connect"]?.let { e.putString("syncError", it) }
        e.putString("healthStatus", status(failed["health_connect"], Metric.STEPS in available)).apply()
        if (clock() - prefs.getLong("prunedAt", 0) > 86400000L) { dao.prune(clock() - 400L * 86400000L); dao.trimLog(); prefs.edit().putLong("prunedAt", clock()).apply() }
        if (stored > 0 || due.size > 1 || failed.isNotEmpty()) log("I", "sync", "$stored records changed, ${due.size} days worked out, $added workouts added, ${clock() - t0} ms")
        return Result(due.size, failed, states.toMap())
    }
    private fun status(error: String?, allowed: Boolean): String {
        val n = prefs.getLong("healthDayTotal", 0); val o = prefs.getString("healthOrigin", "") ?: ""
        return when { error != null -> "The last sync didn't finish: $error. Kadamm tries again by itself."; !allowed -> "Kadamm isn't allowed to read steps in Health Connect yet."
            n > 0 -> "Connected · %,d steps today from %s.".format(n, HealthSync.label(o)); else -> "Connected, but Health Connect has no steps for today yet. Check that your watch's or health app is allowed to share them there." }
    }
    private suspend fun <T> retry(block: suspend () -> T): T {
        var wait = 400L
        repeat(2) { try { return block() } catch (e: CancellationException) { throw e } catch (e: SecurityException) { throw e } catch (e: Exception) { delay(wait); wait *= 4 } }
        return block()
    }

    /** Saves a batch, the days it touches and how far it got, all or nothing. Returns how many records really changed. */
    private suspend fun store(src: HealthDataSource, m: Metric, b: Batch, cur: CursorRow, zone: ZoneId, zones: Map<String, ZoneId>): Int = store.withTransaction {
        val phone = src.name == "phone_sensor"; val notPkg = if (phone) "" else SourceOrder.PHONE
        val old = LinkedHashMap<Pair<String, String>, RecordRow>()
        if (b.window != null) for (r in dao.between(m.key, b.window[0], b.window[1])) { if ((r.pkg == SourceOrder.PHONE) == phone && r.start >= b.window[0]) old[r.pkg to r.id] = r }
        for (ids in (b.records.map { it.id } + b.deletedIds).distinct().chunked(400)) for (r in dao.byIds(ids, notPkg)) old[r.pkg to r.id] = r
        val fresh = b.records.map { it.row() }.filter { val o = old[it.pkg to it.id]; o != it && !(phone && o == null && it.value == 0.0) }
        val have = b.records.map { it.pkg to it.id }.toSet(); val gone = old.values.filter { it.id in b.deletedIds || b.window != null && (it.pkg to it.id) !in have }
        for (g in gone.chunked(400)) dao.deleteIds(g.map { it.id }, notPkg); for (f in fresh.chunked(500)) dao.put(f)
        val days = HashSet<LocalDate>(); for (r in fresh + gone + fresh.mapNotNull { old[it.pkg to it.id] }) days += HealthMerge.days(r.start, r.end, zone, m == Metric.SLEEP)
        // Days lived in another time zone start and end elsewhere: take their neighbours too.
        if (zones.values.any { it != zone }) days += days.flatMap { listOf(it.minusDays(1), it.plusDays(1)) }
        dao.dirty(days.map { DirtyRow(it.toString()) })
        dao.put(cur.copy(token = b.token, lastSuccess = clock(), lastAttempt = clock(), state = "ok", error = null)); fresh.size + gone.size
    }
    companion object { fun order(chosen: String) = SourceOrder(chosen.split(',').filter { it.isNotBlank() }) }
}

/** The only way in: every trigger (opening the app, pull to refresh, the background job, a new permission) ends up here, one at a time. */
object SyncManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default); private val one = Mutex(); private val main = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(SyncState()); val state: StateFlow<SyncState> = _state
    @Volatile private var engine: SyncEngine? = null; private var queued: Deferred<SyncEngine.Result?>? = null
    @JvmStatic fun running() = _state.value.running
    private fun engine(c: Context) = engine ?: synchronized(this) { engine ?: SyncEngine(c, HealthStore.get(c), listOf(PhoneSensorSource(c.applicationContext), HealthConnectSource(c.applicationContext))).also { engine = it } }

    /** Asks for a sync. Requests made while one is waiting to start share it, so many triggers never pile up. */
    @Synchronized fun request(context: Context): Deferred<SyncEngine.Result?> {
        queued?.let { return it }; val app = context.applicationContext
        val d = scope.async { one.withLock {
            synchronized(this@SyncManager) { queued = null }; if (Snapshot.applying) return@withLock null
            _state.value = _state.value.copy(running = true); var states = _state.value.sources
            try { engine(app).run().also { states = it.states } }
            catch (e: CancellationException) { throw e } catch (e: Throwable) { Log.e("KadammSync", "sync failed", e); app.getSharedPreferences("kadamm_health", Context.MODE_PRIVATE).edit().putString("syncError", e.message ?: e.javaClass.simpleName).apply(); null }
            finally { _state.value = SyncState(false, app.getSharedPreferences("kadamm_health", Context.MODE_PRIVATE).getLong("syncRev", 0), states) }
        } }
        queued = d; return d
    }
    /** Nothing else may rewrite the synced days while this runs. */
    suspend fun <T> exclusive(block: suspend () -> T): T = one.withLock { block() }
    @JvmStatic fun refresh(context: Context, done: Runnable?) { val d = request(context); scope.launch { try { d.await() } catch (_: CancellationException) { }; if (done != null) main.post(done) } }
    /** Calls back on the main thread when a sync starts or ends; close it to stop. */
    @JvmStatic fun observe(listener: java.util.function.Consumer<SyncState>): java.io.Closeable { val j = scope.launch { state.collect { s -> main.post { listener.accept(s) } } }; return java.io.Closeable { j.cancel() } }

    // ---- Background ----
    @JvmStatic fun schedule(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        wm.enqueueUniquePeriodicWork("kadamm-sync", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build())
        // The first read of 30 days can outlast a quick look at the app: it carries on behind a notification.
        if (!context.getSharedPreferences("kadamm_health", Context.MODE_PRIVATE).contains("engineSince")) now(context)
    }
    @JvmStatic fun now(context: Context) { WorkManager.getInstance(context.applicationContext).enqueueUniqueWork("kadamm-sync-now", ExistingWorkPolicy.KEEP,
        OneTimeWorkRequestBuilder<SyncWorker>().setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build()) }

    // ---- Sources page ----
    /** Everything the Sources page shows, as JSON, on the main thread. */
    @JvmStatic fun report(context: Context, done: java.util.function.Consumer<JSONObject>) { val app = context.applicationContext
        scope.launch { val o = try { report(app) } catch (e: Exception) { Log.w("KadammSync", "report", e); JSONObject() }; main.post { done.accept(o) } } }
    private suspend fun report(c: Context): JSONObject {
        val dao = HealthStore.get(c).dao(); val o = JSONObject(); val apps = JSONObject()
        for (x in dao.counts(System.currentTimeMillis() - 30L * 86400000L)) { val a = apps.optJSONObject(x.pkg) ?: JSONObject().put("last", 0L).put("m", JSONArray()).also { apps.put(x.pkg, it) }
            a.put("last", maxOf(a.optLong("last"), x.last)); a.getJSONArray("m").put(JSONArray().put(Metric.of(x.metric)?.title ?: x.metric).put(x.n).put(x.last)) }
        val more = JSONArray(); for (m in listOf(Metric.GLUCOSE, Metric.BODY_FAT, Metric.HEIGHT, Metric.HYDRATION, Metric.NUTRITION, Metric.BASAL_KCAL, Metric.TOTAL_KCAL, Metric.ELEVATION, Metric.SPEED, Metric.STEP_CADENCE, Metric.PEDAL_CADENCE, Metric.POWER, Metric.EXERCISE)) {
            val r = dao.rollups("D", "", "9999").filter { it.metric == m.key }.maxByOrNull { it.key } ?: continue; more.put(JSONArray().put(m.title).put(r.value).put(m.unit).put(r.key).put(HealthSync.label(r.source))) }
        val cur = JSONArray(); for (x in dao.cursors()) cur.put(JSONObject().put("source", x.source).put("metric", Metric.of(x.metric)?.title ?: x.metric).put("state", x.state).put("at", x.lastSuccess).put("error", x.error ?: ""))
        val log = JSONArray(); for (l in dao.logs(40)) log.put(JSONArray().put(l.at).put(l.level).put(l.source + ": " + l.text))
        val st = JSONObject(); for ((k, v) in state.value.sources) st.put(k, JSONObject().put("at", v.lastSuccess).put("error", v.lastError ?: "").put("paused", v.pausedUntil))
        return o.put("apps", apps).put("more", more).put("cursors", cur).put("log", log).put("state", st).put("conflicts", dao.days().filter { it.day == LocalDate.now().toString() }.sumOf { it.conflicts })
    }
}

/** The 15-minute background sync and what follows from new data: reminders, alerts, the watch and the widgets. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun getForegroundInfo(): ForegroundInfo {
        val nm = applicationContext.getSystemService(android.app.NotificationManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(android.app.NotificationChannel("kadamm_sync", "Bringing in health data", android.app.NotificationManager.IMPORTANCE_MIN))
        val b = if (android.os.Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(applicationContext, "kadamm_sync") else @Suppress("DEPRECATION") android.app.Notification.Builder(applicationContext)
        val n = b.setSmallIcon(R.drawable.ic_stat_kadamm).setContentTitle("Bringing in your health data").setContentText("The last 30 days, only this once").setOngoing(true).build()
        return if (android.os.Build.VERSION.SDK_INT >= 34) ForegroundInfo(31, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH) else ForegroundInfo(31, n)
    }
    override suspend fun doWork(): Result {
        val c = applicationContext; withContext(Dispatchers.Main) { StepWatch.sync(c) }; DriveSync.soonIfOlder(c, 360)
        if (!c.getSharedPreferences("kadamm_health", Context.MODE_PRIVATE).contains("engineSince")) try { setForeground(getForegroundInfo()) } catch (e: Exception) { Log.i("KadammSync", "first read stays in the background: ${e.message}") }
        withContext(Dispatchers.Main) { suspendCancellableCoroutine<Unit> { k -> DaySteps.sample(c) { if (k.isActive) k.resume(Unit) } } }
        VehicleSteps.importLedger(c)
        val r = SyncManager.request(c).await()
        withContext(Dispatchers.Main) { StepSyncJob.after(c) }
        // A failed read is tried again after 30 s, 1 min, 2 min; after that the next 15-minute run does.
        return if (r != null && r.failed.isNotEmpty() && runAttemptCount < 3) Result.retry() else Result.success()
    }
}
