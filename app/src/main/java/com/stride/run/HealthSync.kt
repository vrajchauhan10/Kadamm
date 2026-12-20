package com.stride.run

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord

/** Health Connect permissions and app names. Reading is done by [SyncManager]. */
object HealthSync {
    val readSteps = setOf(HealthPermission.getReadPermission(StepsRecord::class))
    /** Steps are required to count as connected; the rest are optional extras. */
    val allPermissions: Set<String> get() = HealthConnectSource.permissions + WatchHealth.writePermissions + HealthImport.wanted()
    @JvmStatic fun isRunning() = SyncManager.running()
    /** Lets Kadamm read while closed, so the widget and reminders stay current. Only offered where Health Connect supports it. */
    const val BACKGROUND = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND
    @JvmStatic fun backgroundSupported(context: Context): Boolean = try {
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE &&
            HealthConnectClient.getOrCreate(context).features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
    } catch (_: Throwable) { false }
    /** Skin temperature is only asked for where this phone's Health Connect supports it. */
    @JvmStatic fun requested(context: Context): Set<String> {
        val base = if (WatchHealth.skinSupported(context)) allPermissions else allPermissions - (WatchHealth.permissionFor("skin") ?: "")
        return if (backgroundSupported(context)) base + BACKGROUND else base
    }
    @JvmStatic fun backgroundGranted(context: Context) = context.getSharedPreferences("kadamm_health", Context.MODE_PRIVATE).getBoolean("hcBackground", false)
    private const val SAMSUNG = "com.sec.android.app.shealth"
    /** Whether Android lets Kadamm read while closed, asked fresh: it can change in Health Connect at any time. */
    suspend fun backgroundNow(context: Context): Boolean = try { backgroundSupported(context) && BACKGROUND in HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions() } catch (_: Exception) { false }
    @JvmStatic fun label(pkg: String) = when {
        pkg == SourceOrder.PHONE -> "This phone's sensor"
        pkg == SAMSUNG -> "Samsung Health"
        pkg.startsWith("com.android.healthconnect.phone") -> "Phone (Health Connect)"
        pkg == "com.google.android.apps.fitness" -> "Google Fit"
        pkg == "com.huami.watch.hmwatchmanager" || pkg.startsWith("com.huami") || pkg.startsWith("com.zepp") -> "Zepp"
        pkg == "com.fitbit.FitbitMobile" -> "Fitbit"
        pkg == "com.garmin.android.apps.connectmobile" -> "Garmin Connect"
        pkg == "com.strava" -> "Strava"
        pkg == "com.stride.run" -> "You (Kadamm)"
        pkg == "com.vivo.exhealth" || pkg == "com.vivo.health" -> "Vivo Health"
        pkg == "com.noisefit" -> "NoiseFit"
        pkg == "com.realme.link" -> "realme Link"
        pkg == "com.huawei.health" -> "Huawei Health"
        pkg == "com.mi.health" || pkg == "com.xiaomi.wearable" -> "Mi Fitness"
        pkg == "com.sec.android.app.shealth" -> "Samsung Health"
        pkg == "com.heytap.health" || pkg == "com.oplus.healthservice" -> "HeyTap Health"
        pkg == "com.boat.crest" -> "boAt Crest"
        pkg == "com.fireboltt" -> "Fire-Boltt"
        pkg == "com.crrepa.band.dafit" -> "Da Fit"
        pkg == "com.google.android.apps.wear.companion" -> "Pixel Watch"
        pkg == "com.ouraring.oura" -> "Oura"
        pkg == "fi.polar.polarflow" -> "Polar Flow"
        pkg == "com.coros.coros" -> "COROS"
        pkg == "com.suunto.connectivity" -> "Suunto"
        pkg == "com.withings.wiscale2" -> "Withings"
        pkg.isEmpty() -> "Health Connect"
        else -> pkg.substringAfterLast('.')
    }
    /** Syncs when there's something to sync, then calls back on the main thread. Never opens a permission screen. */
    @JvmStatic fun refresh(context: Context, done: Runnable?) = SyncManager.refresh(context, done)
}
