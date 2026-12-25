package com.stride.run.glass

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.stride.run.R
import kotlinx.coroutines.delay

@OptIn(ExperimentalTextApi::class)
private fun outfit(w: Int) = Font(R.font.outfit, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Outfit = FontFamily(outfit(400), outfit(500), outfit(600), outfit(700))

/** Sizes are in sp, so they follow the phone's text size. Figures use equal-width digits and don't jitter while counting. */
object Type {
    private fun of(size: Int, weight: Int, line: Int, tabular: Boolean = false, spacing: Float = 0f) =
        TextStyle(fontFamily = Outfit, fontSize = size.sp, fontWeight = FontWeight(weight), lineHeight = line.sp, letterSpacing = spacing.sp, fontFeatureSettings = if (tabular) "tnum" else null)
    val hero = of(56, 600, 60, true, .5f); val title = of(28, 600, 34); val heading = of(18, 600, 24); val figure = of(26, 600, 30, true)
    val body = of(15, 400, 21); val label = of(14, 500, 19); val small = of(12, 500, 16, true)
}

val LocalPalette = staticCompositionLocalOf { DeepOcean.Dark }
/** Reduced: the phone's "remove animations". Things then change at once, and nothing drifts. */
val LocalReducedMotion = staticCompositionLocalOf { false }
/** False on Android 11 and older, or with the "Reduce blur" setting: blurred surfaces become nearly solid. */
val LocalBlur = staticCompositionLocalOf { true }

/** All movement uses these, so it feels the same everywhere. */
object Springs {
    fun <T> settle(): SpringSpec<T> = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow)
    fun <T> lively(): SpringSpec<T> = spring(.68f, 420f)
    fun <T> press(): SpringSpec<T> = spring(.6f, Spring.StiffnessMedium)
    /** Figures and rings: never past the real value. */
    fun <T> reveal(): SpringSpec<T> = spring(Spring.DampingRatioNoBouncy, 70f)
}
/** [spec], or an instant change with reduced motion. */
@Composable fun <T> motion(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> = if (LocalReducedMotion.current) snap() else spec

const val SETTINGS = "kadamm_settings"
const val REDUCE_BLUR = "reduceBlur"
/** The "Reduce blur" setting; every blurred surface follows a change at once. */
/** The chosen [Style], kept in settings ("glassStyle"); read while drawing, so a change redraws every glass page. */
object Look {
    var style by mutableStateOf(Style.Ocean); private set
    @JvmStatic fun load(c: Context) { style = Style.entries.firstOrNull { it.name == c.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE).getString("glassStyle", null) } ?: Style.Ocean }
    @JvmStatic fun set(c: Context, i: Int) { val s = Style.entries[i]; c.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE).edit().putString("glassStyle", s.name).apply(); style = s }
    @JvmStatic fun index() = style.ordinal
    @JvmStatic fun titles(): Array<String> = Style.entries.map { it.title }.toTypedArray()
    /** The logo badge in the chosen style's colours. */
    @JvmStatic fun logo(dark: Boolean): Int = when (style) {
        Style.Abyss -> if (dark) com.stride.run.R.drawable.ic_kadamm_logo_abyss_dark else com.stride.run.R.drawable.ic_kadamm_logo_abyss
        Style.Tide -> if (dark) com.stride.run.R.drawable.ic_kadamm_logo_tide_dark else com.stride.run.R.drawable.ic_kadamm_logo_tide
        Style.Ocean -> if (dark) com.stride.run.R.drawable.ic_kadamm_logo_dark else com.stride.run.R.drawable.ic_kadamm_logo
    }
}

object ReduceBlur {
    internal var on by mutableStateOf<Boolean?>(null)
    @JvmStatic fun get(c: Context) = c.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE).getBoolean(REDUCE_BLUR, false)
    @JvmStatic fun set(c: Context, v: Boolean) { c.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE).edit().putBoolean(REDUCE_BLUR, v).apply(); on = v }
    /** After a backup was restored. */
    @JvmStatic fun reread(c: Context) { on = get(c) }
}

@Composable fun GlassTheme(dark: Boolean? = null, blur: Boolean? = null, content: @Composable () -> Unit) {
    val context = LocalContext.current; val system = isSystemInDarkTheme(); val settings = remember { context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE) }
    val isDark = dark ?: when (settings.getString("themeMode", "system")) { "dark" -> true; "light" -> false; else -> system }
    val blurOn = android.os.Build.VERSION.SDK_INT >= 31 && (blur ?: !(ReduceBlur.on ?: settings.getBoolean(REDUCE_BLUR, false)))
    CompositionLocalProvider(LocalPalette provides paletteFor(isDark), LocalReducedMotion provides rememberReducedMotion(), LocalBlur provides blurOn, content = content)
}

@Composable private fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun read() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) <= 0f
    var reduced by remember { mutableStateOf(read()) }
    DisposableEffect(resolver) {
        val o = object : ContentObserver(Handler(Looper.getMainLooper())) { override fun onChange(self: Boolean) { reduced = read() } }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, o); onDispose { resolver.unregisterContentObserver(o) }
    }
    return reduced
}

/**
 * Seconds of idle movement. Stops while the app isn't in front, in battery saver, with reduced motion and when [paused]
 * (a recording). 15 steps a second are plenty for a slow drift and cost a quarter of drawing at 120.
 * Read it only inside graphicsLayer or draw blocks, so a step never recomposes anything.
 */
@Composable fun rememberIdleTime(paused: Boolean = false): FloatState {
    val time = remember { mutableFloatStateOf(0f) }; val owner = LocalLifecycleOwner.current; val off = paused || LocalReducedMotion.current; val power = LocalContext.current.getSystemService(PowerManager::class.java)
    LaunchedEffect(owner, off) { if (!off) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { while (true) { if (power?.isPowerSaveMode == true) delay(5000) else { delay(66); time.floatValue += .066f } } } }
    return time
}

@Composable fun GlassText(text: String, modifier: Modifier = Modifier, style: TextStyle = Type.body, color: Color = LocalPalette.current.text, align: TextAlign = TextAlign.Unspecified, maxLines: Int = Int.MAX_VALUE) =
    BasicText(text, modifier, style.copy(color = color, textAlign = align), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
