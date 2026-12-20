package com.stride.run

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/** Health Connect consent and manual refresh. The sync itself lives in [HealthSync]. */
class HealthConnectActivity : ComponentActivity() {
    private lateinit var statusText: TextView
    private lateinit var theme: KadammTheme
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

    private fun action(label: String, primary: Boolean, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 15f
        gravity = Gravity.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(if (primary) theme.accentOn else theme.text)
        background = GradientDrawable().apply {
            setColor(if (primary) theme.accent else theme.surfaceRaised)
            cornerRadius = dp(12f).toFloat()
            setStroke(dp(1f), theme.border)
        }
        isFocusable = true
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(-1, dp(50f)).apply { topMargin = dp(10f) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        theme = KadammTheme.resolve(this, getSharedPreferences("kadamm_settings", MODE_PRIVATE).getString("themeMode", "system"))
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(theme.background))
        window.statusBarColor = theme.background
        window.navigationBarColor = theme.background
        intent.getStringExtra("route")?.let { if (savedInstanceState == null) routeLauncher.launch(it); return }
        window.decorView.systemUiVisibility =
            if (theme.dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22f), dp(28f), dp(22f), dp(28f))
        }
        layout.addView(TextView(this).apply {
            text = "HEALTH CONNECT"
            textSize = 10f
            letterSpacing = .14f
            setTextColor(theme.accent)
        })
        layout.addView(TextView(this).apply {
            text = "Bring in your health data"
            textSize = 26f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.text)
            setPadding(0, dp(8f), 0, dp(14f))
        })
        statusText = TextView(this).apply {
            textSize = 15f
            setTextColor(theme.text)
            setPadding(dp(16f), dp(16f), dp(16f), dp(16f))
            background = GradientDrawable().apply {
                setColor(theme.surface)
                cornerRadius = dp(16f).toFloat()
                setStroke(dp(1f), theme.border)
            }
        }
        layout.addView(statusText)
        layout.addView(action("Allow access and sync", true) { connect() })
        layout.addView(TextView(this).apply {
            text = "Health Connect is Android's shared health store. Your watch's app and apps like Google Fit save data there, and Kadamm reads it. Nothing leaves this phone."
            textSize = 13f
            setTextColor(theme.textMuted)
            setPadding(0, dp(18f), 0, dp(6f))
        })
        // The health apps on this phone, so you can switch on their sharing to Health Connect.
        val apps = listOf(
            "com.huami.watch.hmwatchmanager" to "Zepp", "com.vivo.exhealth" to "Vivo Health", "com.vivo.health" to "Vivo Health", "com.sec.android.app.shealth" to "Samsung Health", "com.fitbit.FitbitMobile" to "Fitbit",
            "com.garmin.android.apps.connectmobile" to "Garmin Connect", "com.google.android.apps.fitness" to "Google Fit", "com.mi.health" to "Mi Fitness",
            "com.xiaomi.wearable" to "Mi Fitness", "com.huawei.health" to "Huawei Health", "com.ouraring.oura" to "Oura", "com.withings.wiscale2" to "Withings",
            "fi.polar.polarflow" to "Polar Flow", "com.oplus.healthservice" to "OPPO Health", "com.heytap.health" to "HeyTap Health"
        ).filter { packageManager.getLaunchIntentForPackage(it.first) != null }.distinctBy { it.second }
        if (apps.isNotEmpty()) {
            layout.addView(TextView(this).apply {
                text = "In each app, turn on sharing to Health Connect:"
                textSize = 13f
                setTextColor(theme.text)
                setPadding(0, dp(10f), 0, 0)
            })
            for ((pkg, name) in apps) layout.addView(action("Open $name", false) {
                packageManager.getLaunchIntentForPackage(pkg)?.let { refreshOnReturn = true; startActivity(it) }
            })
        }
        layout.addView(action("Health Connect settings", false) {
            try { startActivity(android.content.Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)); refreshOnReturn = true }
            catch (_: Exception) { showStatus("Health Connect settings couldn't be opened on this phone.") }
        })
        layout.addView(action("Done", false) { finish() })
        val scroll = ScrollView(this).apply {
            setBackgroundColor(theme.background)
            isFillViewport = true
            fitsSystemWindows = true
            addView(layout)
        }
        setContentView(scroll)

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
        showStatus("Bringing in your health data…")
        lifecycleScope.launch {
            try {
                SyncManager.request(applicationContext).await()
                statusText.text = getSharedPreferences("kadamm_health", MODE_PRIVATE).getString("healthStatus", "")
                setResult(RESULT_OK)
            } catch (error: Exception) {
                showStatus("Sync failed. Check Health Connect permissions and try again. ${error.message ?: ""}")
            }
        }
    }

    private fun showStatus(message: String) {
        if (::statusText.isInitialized) statusText.text = message
        getSharedPreferences("kadamm_health", MODE_PRIVATE).edit().putString("healthStatus", message).apply()
    }
}
