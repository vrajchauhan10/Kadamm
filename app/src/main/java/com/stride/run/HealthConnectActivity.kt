package com.stride.run

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.stride.run.glass.*
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/** Health Connect consent and manual refresh. The sync itself lives in [HealthSync]. */
class HealthConnectActivity : ComponentActivity() {
    private var status by mutableStateOf("")
    private var working by mutableStateOf(false)
    private var connected by mutableStateOf(false)
    private var client: HealthConnectClient? = null
    private var refreshOnReturn = false
    private var askedExtras = false

    private val permissionLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted: Set<String> ->
        if (granted.containsAll(HealthSync.readSteps)) syncSteps()
        else showStatus("Permission not granted. Kadamm keeps counting with your phone's step sensor, and you can connect later.")
    }

    /** Android asks for each workout's route separately (extra "route": the workout's id, "session": Kadamm's). */
    private val routeLauncher = registerForActivityResult(androidx.health.connect.client.contracts.ExerciseRouteRequestContract()) { route ->
        val id = intent.getLongExtra("session", 0)
        if (route != null && route.route.isNotEmpty()) {
            val s = Sessions.find(this, id); if (s != null) Snapshot.patchSessions(this, mapOf(id to org.json.JSONObject().put("route", HealthConnectSource.route(route, s.optLong("startTimeMs"), "Run" == s.optString("type")).toString()).put("askRoute", false)))
            setResult(RESULT_OK)
        }
        finish()
    }

    private fun dp(value: Float) = (value * resources.displayMetrics.density + .5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = KadammTheme.resolve(this, getSharedPreferences("kadamm_settings", MODE_PRIVATE).getString("themeMode", "system")).dark
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(ViewColors.background(dark)))
        GlassShell.bars(this, dark)
        intent.getStringExtra("route")?.let { if (savedInstanceState == null) routeLauncher.launch(it); return }
        // The health apps on this phone, so you can switch on their sharing to Health Connect.
        val apps = listOf(
            "com.huami.watch.hmwatchmanager" to "Zepp", "com.vivo.exhealth" to "Vivo Health", "com.vivo.health" to "Vivo Health", "com.sec.android.app.shealth" to "Samsung Health", "com.fitbit.FitbitMobile" to "Fitbit",
            "com.garmin.android.apps.connectmobile" to "Garmin Connect", "com.google.android.apps.fitness" to "Google Fit", "com.mi.health" to "Mi Fitness",
            "com.xiaomi.wearable" to "Mi Fitness", "com.huawei.health" to "Huawei Health", "com.ouraring.oura" to "Oura", "com.withings.wiscale2" to "Withings",
            "fi.polar.polarflow" to "Polar Flow", "com.oplus.healthservice" to "OPPO Health", "com.heytap.health" to "HeyTap Health"
        ).filter { packageManager.getLaunchIntentForPackage(it.first) != null }.distinctBy { it.second }
        setContent { GlassTheme(dark) { Page(apps) } }

        when (HealthConnectClient.getSdkStatus(this)) {
            HealthConnectClient.SDK_AVAILABLE -> {
                client = HealthConnectClient.getOrCreate(this)
                lifecycleScope.launch {
                    if (client!!.permissionController.getGrantedPermissions().containsAll(HealthSync.readSteps)) syncSteps()
                    else showStatus("Health Connect is ready. Tap Allow access to bring in your watch and health apps' data.")
                }
            }
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> showStatus("Health Connect needs to be installed or updated from Google Play. Then come back and tap Allow access.")
            else -> showStatus("Health Connect is unavailable on this device. Kadamm keeps counting with your phone's step sensor.")
        }
    }

    @Composable private fun Page(apps: List<Pair<String, String>>) { val p = LocalPalette.current; val scroll = rememberScrollState()
        Box(Modifier.fillMaxSize()) { AnimatedBackground { scroll.value.toFloat() }
            Column(Modifier.fillMaxSize().verticalScroll(scroll).safeDrawingPadding().padding(Space.xl), Arrangement.spacedBy(10.dp)) {
                MetricIcon(R.drawable.ic_heart, Tone.Heart, 64.dp); Spacer(Modifier.height(Space.xs))
                GlassText("Bring in your health data", Modifier.semantics { heading() }, Type.title)
                GlassText("Health Connect is Android's shared health store. Your watch's app and apps like Google Fit save data there, and Kadamm reads it.", color = p.textMuted)
                GlassCardCheap(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, if (connected) Tone.Goals else Tone.Steps) {
                    GlassText(if (working) "Bringing in your health data…" else if (connected) "Connected" else "Not connected yet", style = Type.heading, color = if (connected && !working) p.good else p.text)
                    if (status.isNotEmpty() && !working) GlassText(status, Modifier.padding(top = Space.xs), Type.label, p.textMuted)
                    Spacer(Modifier.height(Space.l)); GlassButton(if (connected) "Sync again" else "Allow access and sync", Modifier.fillMaxWidth()) { if (!working) connect() }
                }
                if (apps.isNotEmpty()) { SectionTitle("Your health apps", "In each one, turn on sharing to Health Connect.")
                    for ((pkg, name) in apps) GlassSettingsRow(R.drawable.ic_heart, name, tone = Tone.Heart, onClick = { packageManager.getLaunchIntentForPackage(pkg)?.let { refreshOnReturn = true; startActivity(it) } }) { GlassText("Open", style = Type.label, color = p.textMuted) } }
                SectionTitle("More")
                GlassSettingsRow(R.drawable.ic_settings, "Health Connect settings", subtitle = "See and change what each app may share", onClick = {
                    try { startActivity(android.content.Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)); refreshOnReturn = true }
                    catch (_: Exception) { showStatus("Health Connect settings couldn't be opened on this phone.") } }) { Chevron(-90f) }
                Spacer(Modifier.height(Space.xs)); GlassButton("Done", Modifier.fillMaxWidth(), main = false) { finish() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (refreshOnReturn) {
            refreshOnReturn = false
            connect()
        }
    }

    private fun connect() {
        val hc = client
        if (hc == null) {
            if (HealthConnectClient.getSdkStatus(this) == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED) {
                showStatus("Install or update Health Connect from Google Play, then try again.")
            } else showStatus("Health Connect is not available on this device.")
            return
        }
        lifecycleScope.launch {
            val granted = hc.permissionController.getGrantedPermissions()
            // Already connected for steps: one more tap offers the optional metrics, then refreshes.
            val wanted = HealthSync.requested(this@HealthConnectActivity)
            if (granted.containsAll(HealthSync.readSteps) && (granted.containsAll(wanted) || askedExtras)) syncSteps()
            else { askedExtras = true; permissionLauncher.launch(wanted) }
        }
    }

    private fun syncSteps() {
        val hc = client ?: return
        connected = true; working = true
        lifecycleScope.launch {
            try {
                SyncManager.request(applicationContext).await()
                status = getSharedPreferences("kadamm_health", MODE_PRIVATE).getString("healthStatus", "") ?: ""
                setResult(RESULT_OK)
            } catch (error: Exception) {
                showStatus("Sync failed. Check Health Connect permissions and try again. ${error.message ?: ""}")
            } finally { working = false }
        }
    }

    private fun showStatus(message: String) {
        status = message
        getSharedPreferences("kadamm_health", MODE_PRIVATE).edit().putString("healthStatus", message).apply()
    }
}
