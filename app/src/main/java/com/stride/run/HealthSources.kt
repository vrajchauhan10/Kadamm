package com.stride.run

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.reflect.KClass

/** What one read brought. [window]: the read covered this whole time, so stored records in it that are missing now were deleted. */
class Batch(val records: List<HealthRecord>, val deletedIds: List<String>, val token: String?, val window: LongArray? = null)

/**
 * Somewhere readings come from. The sync manager only knows this, so a new kind of source is one more class; a new
 * app that writes to Health Connect needs nothing at all, as every record carries the app that wrote it.
 */
interface HealthDataSource {
    val name: String
    /** What can be read right now: measures not allowed are left out. */
    suspend fun available(): Set<Metric>
    /** Everything new since [token]; with none, or one that has expired, the last [backDays] days. */
    suspend fun read(metric: Metric, token: String?, backDays: Int): Batch
}

/** Health Connect: where Zepp, Vivo Health, Samsung Health, Google Fit and others leave their data. */
class HealthConnectSource(private val context: Context) : HealthDataSource {
    override val name = "health_connect"
    private val hc by lazy { HealthConnectClient.getOrCreate(context) }

    override suspend fun available(): Set<Metric> {
        if (HealthConnectClient.getSdkStatus(context) != HealthConnectClient.SDK_AVAILABLE) return emptySet()
        val granted = hc.permissionController.getGrantedPermissions(); val skin = WatchHealth.skinSupported(context)
        return TYPES.filter { (m, t) -> HealthPermission.getReadPermission(t) in granted && (m != Metric.SKIN_TEMP || skin) }.keys
    }

    override suspend fun read(metric: Metric, token: String?, backDays: Int): Batch {
        val type = TYPES[metric] ?: return Batch(emptyList(), emptyList(), null)
        if (token != null) changes(token)?.let { return it }
        // The token is taken before reading, so anything written meanwhile is seen next time instead of being missed.
        val next = hc.getChangesToken(ChangesTokenRequest(recordTypes = setOf(type)))
        val from = LocalDate.now().minusDays(backDays.toLong()).atStartOfDay(ZoneId.systemDefault()).toInstant(); val to = Instant.now().plusSeconds(86400)
        return Batch(page(type, TimeRangeFilter.between(from, to)), emptyList(), next, longArrayOf(from.toEpochMilli(), to.toEpochMilli()))
    }
    /** Null when the token is too old (30 days unused) and everything has to be read again. */
    private suspend fun changes(first: String): Batch? {
        var token = first; val put = LinkedHashMap<String, HealthRecord>(); val gone = LinkedHashSet<String>()
        do {
            val r = hc.getChanges(token); if (r.changesTokenExpired) return null
            for (c in r.changes) when (c) {
                is UpsertionChange -> record(c.record)?.let { put[it.id] = it; gone.remove(it.id) }
                is DeletionChange -> { gone.add(c.recordId); put.remove(c.recordId) }
            }
            token = r.nextChangesToken
        } while (r.hasMore)
        return Batch(put.values.toList(), gone.toList(), token)
    }
    private suspend fun <T : Record> page(type: KClass<T>, range: TimeRangeFilter): List<HealthRecord> {
        val out = ArrayList<HealthRecord>(); var token: String? = null
        do { val p = hc.readRecords(ReadRecordsRequest(type, range, pageToken = token)); p.records.mapNotNullTo(out) { record(it) }; token = p.pageToken } while (!token.isNullOrEmpty())
        return out
    }

    companion object {
        val TYPES: Map<Metric, KClass<out Record>> = linkedMapOf(
            Metric.STEPS to StepsRecord::class, Metric.DISTANCE to DistanceRecord::class, Metric.ACTIVE_KCAL to ActiveCaloriesBurnedRecord::class,
            Metric.TOTAL_KCAL to TotalCaloriesBurnedRecord::class, Metric.BASAL_KCAL to BasalMetabolicRateRecord::class, Metric.FLOORS to FloorsClimbedRecord::class,
            Metric.ELEVATION to ElevationGainedRecord::class, Metric.SPEED to SpeedRecord::class, Metric.HEART_RATE to HeartRateRecord::class,
            Metric.RESTING_HR to RestingHeartRateRecord::class, Metric.HRV to HeartRateVariabilityRmssdRecord::class, Metric.SPO2 to OxygenSaturationRecord::class,
            Metric.RESPIRATORY to RespiratoryRateRecord::class, Metric.SLEEP to SleepSessionRecord::class, Metric.SKIN_TEMP to SkinTemperatureRecord::class,
            Metric.BODY_TEMP to BodyTemperatureRecord::class, Metric.BLOOD_PRESSURE to BloodPressureRecord::class, Metric.GLUCOSE to BloodGlucoseRecord::class,
            Metric.VO2_MAX to Vo2MaxRecord::class, Metric.WEIGHT to WeightRecord::class, Metric.BODY_FAT to BodyFatRecord::class, Metric.HEIGHT to HeightRecord::class,
            Metric.HYDRATION to HydrationRecord::class, Metric.NUTRITION to NutritionRecord::class, Metric.EXERCISE to ExerciseSessionRecord::class,
            Metric.STEP_CADENCE to StepsCadenceRecord::class, Metric.PEDAL_CADENCE to CyclingPedalingCadenceRecord::class, Metric.POWER to PowerRecord::class)
        val permissions: Set<String> get() = TYPES.values.map { HealthPermission.getReadPermission(it) }.toSet()

        private fun one(m: Metric, md: Metadata, t: Instant, z: ZoneOffset?, v: Double, v2: Double? = null) = span(m, md, t, t, z, z, v, v2)
        private fun span(m: Metric, md: Metadata, a: Instant, b: Instant, za: ZoneOffset?, zb: ZoneOffset?, v: Double, v2: Double? = null, data: String? = null) =
            HealthRecord(m, md.dataOrigin.packageName, md.id, a.toEpochMilli(), b.toEpochMilli(), v, v2, za?.totalSeconds, zb?.totalSeconds, md.device?.type ?: 0, md.lastModifiedTime.toEpochMilli(), data)
        private fun series(m: Metric, md: Metadata, a: Instant, b: Instant, za: ZoneOffset?, zb: ZoneOffset?, s: List<Pair<Instant, Double>>): HealthRecord? {
            if (s.isEmpty()) return null; val t0 = a.toEpochMilli()
            return span(m, md, a, b, za, zb, s.map { it.second }.average(), null, s.joinToString(";") { (t, v) -> "${t.toEpochMilli() - t0},${if (v == Math.rint(v)) v.toLong().toString() else String.format(java.util.Locale.US, "%.2f", v)}" })
        }
        /** A Health Connect record in Kadamm's units; null for one with nothing in it. */
        fun record(r: Record): HealthRecord? = when (r) {
            is StepsRecord -> span(Metric.STEPS, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.count.toDouble())
            is DistanceRecord -> span(Metric.DISTANCE, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.distance.inMeters)
            is ActiveCaloriesBurnedRecord -> span(Metric.ACTIVE_KCAL, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.energy.inKilocalories)
            is TotalCaloriesBurnedRecord -> span(Metric.TOTAL_KCAL, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.energy.inKilocalories)
            is BasalMetabolicRateRecord -> one(Metric.BASAL_KCAL, r.metadata, r.time, r.zoneOffset, r.basalMetabolicRate.inKilocaloriesPerDay)
            is FloorsClimbedRecord -> span(Metric.FLOORS, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.floors)
            is ElevationGainedRecord -> span(Metric.ELEVATION, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.elevation.inMeters)
            is SpeedRecord -> series(Metric.SPEED, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.samples.map { it.time to it.speed.inMetersPerSecond })
            is HeartRateRecord -> series(Metric.HEART_RATE, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.samples.map { it.time to it.beatsPerMinute.toDouble() })
            is StepsCadenceRecord -> series(Metric.STEP_CADENCE, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.samples.map { it.time to it.rate })
            is CyclingPedalingCadenceRecord -> series(Metric.PEDAL_CADENCE, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.samples.map { it.time to it.revolutionsPerMinute })
            is PowerRecord -> series(Metric.POWER, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.samples.map { it.time to it.power.inWatts })
            is RestingHeartRateRecord -> one(Metric.RESTING_HR, r.metadata, r.time, r.zoneOffset, r.beatsPerMinute.toDouble())
            is HeartRateVariabilityRmssdRecord -> one(Metric.HRV, r.metadata, r.time, r.zoneOffset, r.heartRateVariabilityMillis)
            is OxygenSaturationRecord -> one(Metric.SPO2, r.metadata, r.time, r.zoneOffset, r.percentage.value)
            is RespiratoryRateRecord -> one(Metric.RESPIRATORY, r.metadata, r.time, r.zoneOffset, r.rate)
            is BodyTemperatureRecord -> one(Metric.BODY_TEMP, r.metadata, r.time, r.zoneOffset, r.temperature.inCelsius)
            is BloodPressureRecord -> one(Metric.BLOOD_PRESSURE, r.metadata, r.time, r.zoneOffset, r.systolic.inMillimetersOfMercury, r.diastolic.inMillimetersOfMercury)
            is BloodGlucoseRecord -> one(Metric.GLUCOSE, r.metadata, r.time, r.zoneOffset, r.level.inMillimolesPerLiter)
            is Vo2MaxRecord -> one(Metric.VO2_MAX, r.metadata, r.time, r.zoneOffset, r.vo2MillilitersPerMinuteKilogram)
            is WeightRecord -> one(Metric.WEIGHT, r.metadata, r.time, r.zoneOffset, r.weight.inKilograms)
            is BodyFatRecord -> one(Metric.BODY_FAT, r.metadata, r.time, r.zoneOffset, r.percentage.value)
            is HeightRecord -> one(Metric.HEIGHT, r.metadata, r.time, r.zoneOffset, r.height.inMeters)
            is HydrationRecord -> span(Metric.HYDRATION, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.volume.inMilliliters)
            is NutritionRecord -> r.energy?.let { span(Metric.NUTRITION, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, it.inKilocalories) }
            is SkinTemperatureRecord -> if (r.deltas.isEmpty()) null else span(Metric.SKIN_TEMP, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, r.deltas.map { it.delta.inCelsius }.average())
            is SleepSessionRecord -> span(Metric.SLEEP, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, (r.endTime.toEpochMilli() - r.startTime.toEpochMilli()) / 60000.0, null,
                r.stages.joinToString(";") { "${it.startTime.toEpochMilli() - r.startTime.toEpochMilli()},${it.endTime.toEpochMilli() - it.startTime.toEpochMilli()},${it.stage}" }.ifEmpty { null })
            is ExerciseSessionRecord -> span(Metric.EXERCISE, r.metadata, r.startTime, r.endTime, r.startZoneOffset, r.endZoneOffset, (r.endTime.toEpochMilli() - r.startTime.toEpochMilli()) / 60000.0, null, workout(r))
            else -> null
        }
        private fun workout(r: ExerciseSessionRecord): String {
            val o = JSONObject().put("type", r.exerciseType).put("started", r.metadata.recordingMethod == Metadata.RECORDING_METHOD_ACTIVELY_RECORDED); if (!r.title.isNullOrBlank()) o.put("title", r.title)
            when (val x = r.exerciseRouteResult) {
                is ExerciseRouteResult.Data -> o.put("route", route(x.exerciseRoute, r.startTime.toEpochMilli(), run = r.exerciseType in HealthImport.runTypes))
                is ExerciseRouteResult.ConsentRequired -> o.put("askRoute", true)   // there is a route; Android wants a yes for each workout
                else -> {}
            }
            return o.toString()
        }
        fun route(x: ExerciseRoute, start: Long, run: Boolean): JSONArray {
            val pts = JSONArray(); for (p in x.route) { val q = JSONObject().put("lat", p.latitude).put("lon", p.longitude).put("s", (p.time.toEpochMilli() - start) / 1000L); p.altitude?.let { q.put("a", Math.round(it.inMeters * 10) / 10.0) }; if (run) q.put("t", "r"); pts.put(q) }
            return pts
        }
    }
}

/**
 * This phone's own step counter, in 15-minute rows. DaySteps stays the keeper of the count (hours, long gaps, rides
 * left out); this only gives it the same shape as every other source.
 */
class PhoneSensorSource(private val context: Context) : HealthDataSource {
    override val name = "phone_sensor"
    override suspend fun available() = if (DaySteps.ready(context)) setOf(Metric.STEPS) else emptySet()
    override suspend fun read(metric: Metric, token: String?, backDays: Int): Batch {
        val zone = ZoneId.systemDefault(); val today = LocalDate.now(zone); val out = ArrayList<HealthRecord>(); val now = System.currentTimeMillis()
        // The readings behind the hourly totals are kept 3 days; before that an hour is shared evenly.
        val readings = try { JSONArray(context.getSharedPreferences(DaySteps.PREFS, Context.MODE_PRIVATE).getString("vehReadings", "[]")) } catch (_: Exception) { JSONArray() }
        val list = (0 until readings.length()).mapNotNull { readings.optJSONArray(it) }.map { longArrayOf(it.optLong(0), it.optLong(1), it.optLong(2)) }.filter { it[1] > it[0] && it[1] - it[0] <= HealthMerge.COARSE_MS }
        for (back in 0..(if (token == null) 35 else 3)) {
            val day = today.minusDays(back.toLong()); val hours = DaySteps.hoursOn(context, day.toString()) ?: continue
            val from = day.atStartOfDay(zone).toInstant().toEpochMilli(); val to = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(); val slots = ((to - from) / HealthMerge.SLOT_MS).toInt()
            val hourOf = IntArray(slots) { Instant.ofEpochMilli(from + it * HealthMerge.SLOT_MS).atZone(zone).hour }; val weight = DoubleArray(slots)
            for (r in list) { if (r[1] <= from || r[0] >= to) continue
                for (s in maxOf(0, ((r[0] - from) / HealthMerge.SLOT_MS).toInt())..minOf(slots - 1, ((r[1] - from) / HealthMerge.SLOT_MS).toInt())) { val a = from + s * HealthMerge.SLOT_MS; val o = minOf(r[1], a + HealthMerge.SLOT_MS) - maxOf(r[0], a); if (o > 0) weight[s] += r[2] * o / (r[1] - r[0]).toDouble() } }
            for (h in 0..23) { val mine = (0 until slots).filter { hourOf[it] == h && from + it * HealthMerge.SLOT_MS < now }; if (mine.isEmpty()) continue; val w = mine.sumOf { weight[it] }
                for (s in mine) { val v = if (w > 0) hours[h] * weight[s] / w else hours[h] / mine.size; val a = from + s * HealthMerge.SLOT_MS
                    out.add(HealthRecord(Metric.STEPS, SourceOrder.PHONE, "$day|$s", a, a + HealthMerge.SLOT_MS, Math.round(v * 100) / 100.0, device = 2)) } }
        }
        return Batch(out, emptyList(), "1")
    }
}
