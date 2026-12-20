package com.stride.run

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

/** A source whose readings, permissions and errors the test sets. Follows the same contract as Health Connect. */
class FakeSource(override val name: String, private val clock: () -> Long) : HealthDataSource {
    val records = LinkedHashMap<String, HealthRecord>(); private val changed = ArrayList<String>(); private val deleted = ArrayList<String>()
    var allowed = Metric.entries.toSet(); var expired = false; var fail: Exception? = null; var denied: Metric? = null; var reads = 0
    fun put(vararg r: HealthRecord) { for (x in r) { records[x.id] = x; changed.add(x.id) } }
    fun remove(id: String, tell: Boolean = true) { records.remove(id); if (tell) deleted.add(id) }
    override suspend fun available() = allowed
    override suspend fun read(metric: Metric, token: String?, backDays: Int): Batch {
        reads++; fail?.let { throw it }; if (denied == metric) throw SecurityException("not allowed")
        val at = changed.size.toString() + ":" + deleted.size
        if (token == null || expired) return Batch(records.values.filter { it.metric == metric }, emptyList(), at, longArrayOf(clock() - backDays * 86400000L, clock() + 86400000L))
        val (c, d) = token.split(":").map { it.toInt() }
        return Batch(changed.drop(c).distinct().mapNotNull { records[it] }.filter { it.metric == metric }, deleted.drop(d), at)
    }
}

/**
 * The whole sync against a real database and the app's own preferences. Runs only in the separate "Kadamm TEST" app
 * (tests/instrumented.sh): it clears the app's data.
 */
@RunWith(AndroidJUnit4::class)
class SyncEngineTest {
    private val c: Context = InstrumentationRegistry.getInstrumentation().targetContext
    @get:Rule val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), HealthStore::class.java)
    private lateinit var store: HealthStore; private lateinit var hc: FakeSource; private lateinit var phone: FakeSource; private lateinit var engine: SyncEngine
    private var shift = 0L; private val clock = { System.currentTimeMillis() + shift }; private val zone = TimeZone.getDefault(); private val day = LocalDate.now().minusDays(1)
    private fun at(h: Int, m: Int = 0, d: LocalDate = day) = d.atTime(h, m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun prefs() = c.getSharedPreferences("kadamm_health", Context.MODE_PRIVATE)
    private fun total(d: LocalDate = day) = JSONObject(prefs().getString("healthDays", "{}")!!).optLong(d.toString(), -1)
    /** Steps every 15 minutes from [from] to [to] o'clock. */
    private fun walk(src: FakeSource, pkg: String, from: Int, to: Int, each: Int, d: LocalDate = day) { for (q in from * 4 until to * 4) src.put(HealthRecord(Metric.STEPS, pkg, "$pkg|$d|$q", at(q / 4, q % 4 * 15, d), at(q / 4, q % 4 * 15, d) + 15 * 60000, each.toDouble())) }
    private fun sync() = runBlocking { engine.run() }

    @Before fun clean() {
        assertTrue("Only in the test app: this clears the app's data", c.packageName.endsWith(".stress"))
        for (p in listOf("kadamm_health", "kadamm_steps", "kadamm_settings")) c.getSharedPreferences(p, Context.MODE_PRIVATE).edit().clear().commit()
        store = Room.inMemoryDatabaseBuilder(c, HealthStore::class.java).build(); hc = FakeSource("health_connect", clock); phone = FakeSource("phone_sensor", clock); engine = SyncEngine(c, store, listOf(phone, hc), clock)
    }
    @After fun done() { store.close(); TimeZone.setDefault(zone) }

    /** Watch 8–10, phone 9–12, Vivo 8–13 (the watch's and phone's time too), and Fit repeating the watch. */
    private fun allSources() { walk(hc, SourceOrder.ZEPP, 8, 10, 100); walk(phone, SourceOrder.PHONE, 9, 12, 90); walk(hc, SourceOrder.VIVO, 8, 13, 80); walk(hc, SourceOrder.FIT, 8, 10, 100) }

    @Test fun overlappingSourcesAreNeverAdded() {
        allSources(); sync()
        // 8 quarter hours from the watch, then 12 from Vivo, which comes before the phone by default.
        assertEquals(8 * 100L + 12 * 80L, total())
        assertEquals(1760.0, runBlocking { store.dao().rollups("D", day.toString(), day.toString()) }.first { it.metric == "steps" }.value, .5)
        assertEquals(1760.0, runBlocking { store.dao().rollups("H", "$day", "${day}Z") }.filter { it.metric == "steps" }.sumOf { it.value }, .5)
    }
    @Test fun watchOnlyAndPhoneOnly() {
        walk(hc, SourceOrder.ZEPP, 8, 10, 100); walk(phone, SourceOrder.PHONE, 8, 9, 50, day.minusDays(1)); sync()
        assertEquals(800L, total()); assertEquals(200L, total(day.minusDays(1)))
    }
    @Test fun orderFromSettingsIsUsed() {
        allSources(); sync(); c.getSharedPreferences("kadamm_settings", Context.MODE_PRIVATE).edit().putString("sourceOrder", SourceOrder.PHONE + "," + SourceOrder.ZEPP).commit(); sync()
        assertEquals(12 * 90L + 4 * 100L + 4 * 80L, total())   // phone 9–12, watch 8–9, Vivo 12–13
    }
    @Test fun otherAppsStepsOffLeavesOutTheirDistanceButNotAWatchs() {
        c.getSharedPreferences("kadamm_settings", Context.MODE_PRIVATE).edit().putBoolean("hcSteps", false).commit(); allSources()
        hc.put(HealthRecord(Metric.DISTANCE, SourceOrder.VIVO, "dv", at(12), at(12, 15), 900.0)); hc.put(HealthRecord(Metric.DISTANCE, SourceOrder.ZEPP, "dz", at(8), at(8, 15), 500.0)); sync()
        assertEquals(12 * 90L, total()); assertEquals(500L, JSONObject(prefs().getString("healthMetres", "{}")!!).optLong(day.toString()))
    }
    @Test fun sameSyncTwiceChangesNothing() { allSources(); sync(); val before = prefs().getString("healthDays", ""); assertEquals(1, sync().changedDays); assertEquals(before, prefs().getString("healthDays", "")) }
    @Test fun lateBackdatedRecordsUpdateTheirDay() {
        allSources(); sync(); walk(hc, SourceOrder.ZEPP, 18, 19, 200); val r = sync()
        assertEquals(1760L + 800L, total()); assertEquals(2, r.changedDays)   // that day and today
        assertEquals(2560.0, runBlocking { store.dao().rollups("M", day.toString().substring(0, 7), day.toString().substring(0, 7)) }.first { it.metric == "steps" }.value, .5)
    }
    @Test fun deletedAndChangedRecords() { walk(hc, SourceOrder.ZEPP, 8, 10, 100); sync(); hc.remove("${SourceOrder.ZEPP}|$day|32"); hc.put(HealthRecord(Metric.STEPS, SourceOrder.ZEPP, "${SourceOrder.ZEPP}|$day|33", at(8, 15), at(8, 30), 150.0)); sync(); assertEquals(750L, total()) }
    @Test fun expiredTokenReadsAgainAndDropsWhatIsGone() { walk(hc, SourceOrder.ZEPP, 8, 10, 100); sync(); hc.remove("${SourceOrder.ZEPP}|$day|32", tell = false); hc.expired = true; sync(); assertEquals(700L, total()) }
    @Test fun permissionTakenAwayKeepsDataAndTheOtherMeasures() {
        allSources(); sync(); hc.denied = Metric.STEPS; hc.put(HealthRecord(Metric.WEIGHT, SourceOrder.ZEPP, "w1", at(7), at(7), 71.5)); val r = sync()
        assertEquals(1760L, total()); assertTrue(r.failed.isEmpty()); assertEquals("denied", runBlocking { store.dao().cursors() }.first { it.metric == "steps" && it.source == "health_connect" }.state)
        assertEquals(71.5, JSONObject(prefs().getString("vitals", "{}")!!).getJSONObject("weight").getDouble(day.toString()), .01)
        hc.denied = null; walk(hc, SourceOrder.ZEPP, 18, 19, 100); sync(); assertEquals(2160L, total())   // allowed again: catches up
    }
    @Test fun brokenSourceRestsThenRecovers() {
        walk(phone, SourceOrder.PHONE, 8, 9, 50); hc.allowed = setOf(Metric.STEPS); hc.fail = IOException("service gone"); assertTrue("health_connect" in sync().failed); assertEquals("the phone still counts", 200L, total())
        assertNotNull(prefs().getString("syncError", null)); assertFalse(prefs().contains("healthSyncedAt")); sync(); sync(); val n = hc.reads; sync(); assertEquals("resting: not asked", n, hc.reads)
        hc.fail = null; walk(hc, SourceOrder.ZEPP, 8, 9, 100); shift = 6 * 60000L; assertTrue(sync().failed.isEmpty()); assertEquals(400L, total()); assertFalse(prefs().contains("syncError"))
    }
    @Test fun aSyncCutShortIsFinishedByTheNext() { allSources(); sync(); prefs().edit().remove("healthDays").commit(); runBlocking { store.dao().dirty(listOf(DirtyRow(day.toString()))) }; sync(); assertEquals(1760L, total()); assertTrue(runBlocking { store.dao().dirtyDays() }.isEmpty()) }
    @Test fun daysFromBeforeTheUpgradeKeepTheirTotals() { prefs().edit().putString("healthDays", JSONObject().put(day.toString(), 5000).toString()).commit(); allSources(); sync(); assertEquals(5000L, total()) }
    @Test fun travellingDoesNotMoveYesterday() {
        allSources(); sync(); runBlocking { store.dao().put(DayRow(day.toString(), zone.id)); store.dao().put(DayRow(day.minusDays(1).toString(), zone.id)) }
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Auckland")); runBlocking { store.dao().dirty(listOf(DirtyRow(day.toString()))) }; sync(); assertEquals(1760L, total())
    }
    @Test fun sleepHeartRateAndWorkout() {
        c.getSharedPreferences("stride_state", Context.MODE_PRIVATE).edit().putBoolean("active", false).commit()
        val a = at(23, 0, day.minusDays(1)); hc.put(HealthRecord(Metric.SLEEP, SourceOrder.ZEPP, "n", a, a + 8 * 3600000L, 480.0, data = "0,14400000,4;14400000,7200000,5;21600000,5400000,6;27000000,1800000,1"))
        hc.put(HealthRecord(Metric.SLEEP, SourceOrder.FIT, "n2", a, a + 9 * 3600000L, 540.0))
        hc.put(HealthRecord(Metric.EXERCISE, SourceOrder.ZEPP, "run1", at(18), at(18, 30), 30.0, data = JSONObject().put("type", 56).put("started", true).toString()))
        hc.put(HealthRecord(Metric.HEART_RATE, SourceOrder.ZEPP, "h", at(18), at(18, 30), 140.0, data = (0 until 1800 step 5).joinToString(";") { "${it * 1000},140" }))
        hc.put(HealthRecord(Metric.DISTANCE, SourceOrder.ZEPP, "d", at(18), at(18, 30), 5000.0)); sync()
        val n = JSONObject(prefs().getString("vitals", "{}")!!).getJSONObject("sleepDetail").getJSONObject(day.toString()); assertEquals(450, n.getInt("asleep")); assertEquals(SourceOrder.ZEPP, n.getString("src"))
        fun mine(): List<JSONObject> { val all = Sessions.all(c); return (0 until all.length()).map { all.optJSONObject(it)!! }.filter { it.optString("importId") == "run1" } }
        assertEquals(1, mine().size); val s = mine()[0]; assertEquals("Run", s.optString("type")); assertEquals(5.0, s.optDouble("distanceKm"), .01); assertTrue(Sessions.size(s, "hr") > 100)
        sync(); assertEquals(1, mine().size)
        // Deleted by the user: it must not come back.
        Snapshot.deleteSessions(c, setOf(s.optLong("id"))); sync(); assertEquals(0, mine().size)
    }
    @Test fun databaseOpensFromEveryEarlierVersion() {
        migrations.createDatabase("migrate.db", 1).apply { execSQL("INSERT INTO record(pkg,id,metric,start,`end`,value,device,modified) VALUES('a','1','steps',1,2,3,0,0)"); close() }
        val db = Room.databaseBuilder(c, HealthStore::class.java, "migrate.db").addMigrations(*HealthStore.MIGRATIONS).build(); assertEquals(1, runBlocking { db.dao().between("steps", 0, 10) }.size); db.close(); c.deleteDatabase("migrate.db")
    }
    @Test fun workerFinishes() { assertEquals(ListenableWorker.Result.success(), runBlocking { TestListenableWorkerBuilder<SyncWorker>(c).build().doWork() }) }
}
