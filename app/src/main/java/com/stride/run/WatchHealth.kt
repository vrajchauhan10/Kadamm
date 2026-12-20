package com.stride.run

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Pressure
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.reflect.KClass
import kotlinx.coroutines.launch

/**
 * Everything a watch shares into Health Connect, from any brand (Galaxy Watch through Samsung Health, Pixel Watch
 * and Fitbit, Garmin, Zepp/Amazfit, Withings, Oura, Polar, Wear OS apps): sleep with stages, heart rate all day,
 * resting heart rate, HRV, breathing rate, SpO2, skin and body temperature, blood pressure, VO2max and weight.
 *
 * Saved as kadamm_health "vitals": one value per day for each measure (only days that really have a reading),
 * plus heart rate summarised per day as a histogram of minutes (for strain and stress with your own resting and
 * maximum heart rate), today's heart rate minute by minute, and which apps supplied what. [SyncEngine] reads and stores
 * the readings; [HealthView] makes these figures from them, again for any day whose readings change.
 */
object WatchHealth {
    const val DAYS = 30
    /** Heart-rate histogram bins: 5 bpm each from 30 bpm, 39 bins (30–224). */
    const val BIN0 = 30; const val BIN = 5; const val BINS = 39

    @JvmField val readTypes: Map<String, KClass<out Record>> = linkedMapOf(
        "sleep" to SleepSessionRecord::class, "hr" to HeartRateRecord::class, "rhr" to RestingHeartRateRecord::class,
        "hrv" to HeartRateVariabilityRmssdRecord::class, "resp" to RespiratoryRateRecord::class, "spo2" to OxygenSaturationRecord::class,
        "skin" to SkinTemperatureRecord::class, "btemp" to BodyTemperatureRecord::class, "bp" to BloodPressureRecord::class,
        "vo2" to Vo2MaxRecord::class, "weight" to WeightRecord::class, "floors" to FloorsClimbedRecord::class,
    )
    val readPermissions: Set<String> get() = readTypes.values.map { HealthPermission.getReadPermission(it) }.toSet()
    /** What you can add yourself and save to Health Connect too. */
    val writePermissions: Set<String> = setOf(
        HealthPermission.getWritePermission(SleepSessionRecord::class), HealthPermission.getWritePermission(WeightRecord::class),
        HealthPermission.getWritePermission(BloodPressureRecord::class),
    )
    @JvmStatic fun permissionFor(key: String): String? = readTypes[key]?.let { HealthPermission.getReadPermission(it) }

    /** Skin temperature is a newer Health Connect type; it only exists where the Health Connect module supports it. */
    @JvmStatic fun skinSupported(context: Context): Boolean = try {
        HealthConnectClient.getOrCreate(context).features.getFeatureStatus(HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
    } catch (_: Throwable) { false }

    /** A day's heart rate from its minute averages: histogram, highest, resting (the lowest 30 minutes) and stress. */
    fun heartDay(context: Context, v: JSONObject, key: String, minute: IntArray, today: Boolean) {
        fun of(k: String) = v.optJSONObject(k) ?: JSONObject().also { v.put(k, it) }
        val h = IntArray(BINS); var mx = 0; for (x in minute) if (x > 0) { h[((x - BIN0) / BIN).coerceIn(0, BINS - 1)]++; if (x > mx) mx = x }
        of("hrHist").put(key, JSONArray(h.toList())); of("hrMax").put(key, mx)
        var best = 0.0   // 20+ readings needed in the 30 minutes
        for (s in 0..1410 step 5) { var a = 0.0; var c = 0; for (i in s until s + 30) if (minute[i] > 0) { a += minute[i]; c++ }; if (c >= 20) { val avg = a / c; if (best == 0.0 || avg < best) best = avg } }
        if (best > 0) of("hrRest").put(key, Math.round(best * 10) / 10.0)
        val rest = restBaseline(v.optJSONObject("rhr"), of("hrRest")); val max = SessionMetrics.maxHeartRate(context)
        if (rest > 0 && max > rest) { val sd = stressDay(minute, rest, max, today, Trends.hours(context, key)); if (sd != null) of("stress").put(key, sd) else of("stress").remove(key) }
        v.put("stressV", 2); if (today) v.put("hrToday", JSONArray(minute.toList())).put("hrTodayDay", key)
    }

    /** Resting heart rate baseline: the median of the last 14 days, from the watch's own figure or else the readings. */
    private fun restBaseline(rhr: JSONObject?, low: JSONObject): Double {
        val v = mutableListOf<Double>(); val src = if (rhr != null && rhr.length() >= 3) rhr else low
        val keys = src.keys().asSequence().sorted().toList().takeLast(14); for (k in keys) v.add(src.optDouble(k))
        if (v.isEmpty()) return 0.0; v.sort(); return v[v.size / 2]
    }

    /**
     * Stress from heart rate while still (no stress data type exists in Health Connect, so it's worked out here):
     * minutes between 7 am and 11 pm count when heart rate is under 30 % of your heart-rate reserve, not within 5
     * minutes of activity, and in an hour with under 250 steps (phone or Health Connect). Each counts by how far heart
     * rate sits above resting: up to 8 % of reserve (calm sitting) is 0, 28 % or more is 100. Levels: rest 0–25, low
     * 26–50, medium 51–75, high 76–100. Needs 12+ such readings over 2+ hours.
     */
    private fun stressDay(minute: IntArray, rest: Double, max: Int, today: Boolean, hours: DoubleArray?): JSONObject? {
        val reserve = max - rest; var sum = 0.0; var n = 0; val lv = IntArray(4)
        val end = if (today) minOf(1380, (java.time.LocalTime.now().toSecondOfDay() / 60)) else 1380
        var first = -1; var last = -1
        for (m in 420 until end) {
            val v = minute[m]; if (v <= 0) continue
            val f = (v - rest) / reserve; if (f > .30) continue
            if (hours != null && hours[m / 60] >= 250) continue
            var recent = false; for (k in maxOf(0, m - 5) until m) if (minute[k] > 0 && (minute[k] - rest) / reserve > .30) recent = true
            if (recent) continue
            val s = ((f - .08) / .20 * 100).coerceIn(0.0, 100.0); sum += s; n++; if (first < 0) first = m; last = m
            lv[when { s <= 25 -> 0; s <= 50 -> 1; s <= 75 -> 2; else -> 3 }]++
        }
        if (n < 12 || last - first < 120) return null
        return JSONObject().put("score", Math.round(sum / n)).put("min", n).put("rest", lv[0]).put("low", lv[1]).put("med", lv[2]).put("high", lv[3])
    }

    // ---- Your own entries, also saved to Health Connect when allowed ----
    @JvmStatic fun writeSleep(context: Context, startMs: Long, endMs: Long, done: java.util.function.Consumer<String?>) = write(context, done) { hc ->
        val z = ZoneId.systemDefault().rules
        hc.insertRecords(listOf(SleepSessionRecord(Instant.ofEpochMilli(startMs), z.getOffset(Instant.ofEpochMilli(startMs)), Instant.ofEpochMilli(endMs), z.getOffset(Instant.ofEpochMilli(endMs)), Metadata.manualEntry(), "Added in Kadamm", null, emptyList())))
    }
    @JvmStatic fun writeWeight(context: Context, kg: Double, done: java.util.function.Consumer<String?>) = write(context, done) { hc ->
        val now = Instant.now(); hc.insertRecords(listOf(WeightRecord(now, ZoneId.systemDefault().rules.getOffset(now), Mass.kilograms(kg), Metadata.manualEntry())))
    }
    @JvmStatic fun writeBloodPressure(context: Context, sys: Double, dia: Double, done: java.util.function.Consumer<String?>) = write(context, done) { hc ->
        val now = Instant.now(); hc.insertRecords(listOf(BloodPressureRecord(now, ZoneId.systemDefault().rules.getOffset(now), Metadata.manualEntry(), Pressure.millimetersOfMercury(sys), Pressure.millimetersOfMercury(dia))))
    }
    /** Runs a Health Connect write when its permission is granted; the callback gets null when saved there, else why not. */
    private fun write(context: Context, done: java.util.function.Consumer<String?>, block: suspend (HealthConnectClient) -> Unit) {
        val app = context.applicationContext; val main = android.os.Handler(android.os.Looper.getMainLooper())
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            val result: String? = try {
                if (HealthConnectClient.getSdkStatus(app) != HealthConnectClient.SDK_AVAILABLE) "Health Connect isn't available"
                else { val hc = HealthConnectClient.getOrCreate(app); block(hc); null }
            } catch (e: SecurityException) { "Saved in Kadamm. Allow Kadamm to write this in Health Connect to share it with other apps." }
            catch (e: Exception) { "Saved in Kadamm only (Health Connect didn't accept it)" }
            main.post { done.accept(result) }
        }
    }
}
