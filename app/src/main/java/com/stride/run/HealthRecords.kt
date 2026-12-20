package com.stride.run

/** How a day's figure is made from its readings. */
enum class Agg { SUM, AVG, MEDIAN, LAST }

/**
 * How several apps reporting the same thing become one figure.
 * SLOT: each 15 minutes comes from one source, the highest in your order that has data there. DAY: one source for the
 * day. LATEST: the newest reading, whoever wrote it. NIGHT and WORKOUT: whole records are matched by overlap.
 */
enum class Dedup { SLOT, DAY, LATEST, NIGHT, WORKOUT }

/** Every measure Kadamm stores. To add one: a line here, and its Health Connect type in [HealthConnectSource]. */
enum class Metric(val key: String, val title: String, val unit: String, val agg: Agg, val dedup: Dedup) {
    STEPS("steps", "Steps", "steps", Agg.SUM, Dedup.SLOT),
    DISTANCE("distance", "Distance", "m", Agg.SUM, Dedup.SLOT),
    ACTIVE_KCAL("activeKcal", "Active calories", "kcal", Agg.SUM, Dedup.SLOT),
    TOTAL_KCAL("totalKcal", "Total calories", "kcal", Agg.SUM, Dedup.SLOT),
    BASAL_KCAL("basalKcal", "Resting calories", "kcal/day", Agg.LAST, Dedup.LATEST),
    FLOORS("floors", "Floors", "floors", Agg.SUM, Dedup.SLOT),
    ELEVATION("elevation", "Climb", "m", Agg.SUM, Dedup.SLOT),
    SPEED("speed", "Speed", "m/s", Agg.AVG, Dedup.SLOT),
    HEART_RATE("hr", "Heart rate", "bpm", Agg.AVG, Dedup.SLOT),
    RESTING_HR("rhr", "Resting heart rate", "bpm", Agg.MEDIAN, Dedup.DAY),
    HRV("hrv", "HRV", "ms", Agg.MEDIAN, Dedup.DAY),
    SPO2("spo2", "Blood oxygen", "%", Agg.MEDIAN, Dedup.DAY),
    RESPIRATORY("resp", "Breathing rate", "/min", Agg.MEDIAN, Dedup.DAY),
    SLEEP("sleep", "Sleep", "min", Agg.SUM, Dedup.NIGHT),
    SKIN_TEMP("skin", "Skin temperature", "°C", Agg.MEDIAN, Dedup.DAY),
    BODY_TEMP("btemp", "Body temperature", "°C", Agg.MEDIAN, Dedup.DAY),
    BLOOD_PRESSURE("bp", "Blood pressure", "mmHg", Agg.MEDIAN, Dedup.DAY),
    GLUCOSE("glucose", "Blood glucose", "mmol/L", Agg.MEDIAN, Dedup.DAY),
    VO2_MAX("vo2", "VO₂max", "ml/kg/min", Agg.MEDIAN, Dedup.DAY),
    WEIGHT("weight", "Weight", "kg", Agg.LAST, Dedup.LATEST),
    BODY_FAT("bodyFat", "Body fat", "%", Agg.LAST, Dedup.LATEST),
    HEIGHT("height", "Height", "m", Agg.LAST, Dedup.LATEST),
    HYDRATION("water", "Water", "ml", Agg.SUM, Dedup.DAY),
    NUTRITION("food", "Food", "kcal", Agg.SUM, Dedup.DAY),
    EXERCISE("exercise", "Workouts", "min", Agg.SUM, Dedup.WORKOUT),
    STEP_CADENCE("cadence", "Step cadence", "/min", Agg.AVG, Dedup.SLOT),
    PEDAL_CADENCE("pedal", "Pedalling cadence", "rpm", Agg.AVG, Dedup.SLOT),
    POWER("power", "Power", "W", Agg.AVG, Dedup.SLOT);

    companion object { private val by = entries.associateBy { it.key }; @JvmStatic fun of(key: String): Metric? = by[key] }
}

/**
 * One reading from any source, in the metric's own unit. Times are UTC milliseconds; the offsets are the time zone the
 * source recorded it in. [data] holds what one number can't: samples ("ms from start,value;…"), sleep stages
 * ("ms from start,ms long,stage;…") or a workout's details (JSON).
 */
data class HealthRecord(
    val metric: Metric, val pkg: String, val id: String, val start: Long, val end: Long, val value: Double,
    val value2: Double? = null, val startOffset: Int? = null, val endOffset: Int? = null,
    /** Health Connect's device type: 1 watch, 2 phone, 3 scale, 4 ring, 5 head-mounted, 6 band, 7 chest strap; 0 unknown. */
    val device: Int = 0, val modified: Long = 0, val data: String? = null,
) {
    /** {time, value} of each sample; the reading itself when it has none. */
    fun samples(): List<Pair<Long, Double>> {
        val d = data ?: return listOf(start to value); val out = ArrayList<Pair<Long, Double>>()
        for (x in d.split(';')) { val c = x.indexOf(','); if (c > 0) out.add(start + x.substring(0, c).toLong() to x.substring(c + 1).toDouble()) }
        return out
    }
    /** {start, end, stage}. */
    fun stages(): List<LongArray> = (data ?: "").split(';').mapNotNull { x -> val p = x.split(','); if (p.size != 3) null else { val s = start + p[0].toLong(); longArrayOf(s, s + p[1].toLong(), p[2].toLong()) } }
}

/** The order sources are trusted in, for each kind of measure. Yours (Sources page) comes first, then these defaults. */
class SourceOrder(private val chosen: List<String>) {
    fun rank(pkg: String): Int { val i = chosen.indexOf(pkg); return if (i >= 0) i else 1000 + tier(pkg) }
    companion object {
        const val PHONE = "phone.sensor"; const val ZEPP = "com.huami.watch.hmwatchmanager"; const val VIVO = "com.vivo.exhealth"
        const val FIT = "com.google.android.apps.fitness"; const val SELF = "com.stride.run"
        /** Companion apps of watches and bands: what they write was measured on the wrist. */
        val WATCH = setOf(ZEPP, "com.fitbit.FitbitMobile", "com.garmin.android.apps.connectmobile", "com.noisefit", "com.realme.link", "com.mi.health",
            "com.xiaomi.wearable", "com.xiaomi.hm.health", "com.huawei.health", "com.boat.crest", "com.fireboltt", "com.crrepa.band.dafit", "com.google.android.apps.wear.companion",
            "com.ouraring.oura", "fi.polar.polarflow", "com.coros.coros", "com.suunto.connectivity", "com.withings.wiscale2")
        /** Defaults: watch apps, then phone makers' health apps, other apps, this phone's sensor, and Google Fit (a copy of the others) last. */
        fun tier(pkg: String): Int = when {
            pkg == SELF -> 0; pkg in WATCH || pkg.startsWith("com.huami") || pkg.startsWith("com.zepp") -> 1
            pkg == "com.sec.android.app.shealth" -> 2; pkg == VIVO || pkg == "com.vivo.health" || pkg == "com.heytap.health" || pkg == "com.oplus.healthservice" -> 3
            pkg == FIT -> 9; pkg == PHONE -> 6; pkg.startsWith("com.android.healthconnect.phone") -> 7; else -> 5
        }
    }
}
