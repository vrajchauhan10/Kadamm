package com.stride.run.glass

import android.app.Activity
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import com.stride.run.R
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.util.function.IntConsumer

/**
 * The palette for pages that still draw with Android views. Those blend colours and draw text straight onto them, so
 * see-through tokens are given as the solid colour they make on the middle of the background.
 */
object ViewColors {
    private fun solid(c: Color, p: Palette) = c.compositeOver(p.background[1]).toArgb()
    private fun card(p: Palette) = p.cardBottom.copy(alpha = (p.cardTop.alpha + p.cardBottom.alpha) / 2).compositeOver(p.cardScrim.compositeOver(p.background[1]))
    @JvmStatic fun background(dark: Boolean) = paletteFor(dark).background[0].toArgb()
    @JvmStatic fun backgroundEnd(dark: Boolean) = paletteFor(dark).background.last().toArgb()
    @JvmStatic fun surface(dark: Boolean) = card(paletteFor(dark)).toArgb()
    /** Tiles inside a card: see-through in the calm styles, so the glass shows through them too. */
    @JvmStatic fun raised(dark: Boolean): Int { val p = paletteFor(dark); if (!p.decor) return p.text.copy(alpha = if (dark) .07f else .05f).toArgb(); return p.text.copy(alpha = if (dark) .12f else .07f).compositeOver(card(p)).toArgb() }
    @JvmStatic fun text(dark: Boolean): Int { val p = paletteFor(dark); return p.text.compositeOver(card(p)).toArgb() }
    @JvmStatic fun muted(dark: Boolean): Int { val p = paletteFor(dark); return p.textMuted.compositeOver(card(p)).toArgb() }
    @JvmStatic fun border(dark: Boolean): Int { val p = paletteFor(dark); return p.track.compositeOver(card(p)).toArgb() }
    @JvmStatic fun accentOn(dark: Boolean): Int = if (dark) DeepOcean.Dark.onPill.toArgb() else Color.White.toArgb()
    @JvmStatic fun metric(dark: Boolean, tone: Tone) = paletteFor(dark).metric(tone).toArgb()
    @JvmStatic fun good(dark: Boolean) = paletteFor(dark).good.toArgb()
    @JvmStatic fun warning(dark: Boolean) = paletteFor(dark).warning.toArgb()
    @JvmStatic fun bad(dark: Boolean) = paletteFor(dark).bad.toArgb()
}

/**
 * [cheapGlass] as a drawable, without its shadow: a view can't draw outside its bounds. [Kind.Blurred] and [Kind.Solid]
 * are for pop-ups: over a blurred page, and over a sharp one.
 */
class GlassDrawable @JvmOverloads constructor(dark: Boolean, private val radius: Float, private val density: Float, tone: Tone = Tone.Neutral, private val kind: Kind = Kind.Card) : Drawable() {
    enum class Kind { Card, Blurred, Solid }
    private val p = paletteFor(dark); private val tint = p.metric(tone); private val paint = Paint(Paint.ANTI_ALIAS_FLAG); private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = density }
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * density }; private val box = RectF(); private val line = RectF()
    override fun onBoundsChange(b: Rect) {
        box.set(b); line.set(box); line.inset(density / 2, density / 2)
        // Scrim, fill and tint never change, so they're mixed once into a single gradient.
        fun mix(fill: Color, t: Float) = when (kind) {
            Kind.Card -> tint.copy(alpha = t).compositeOver(fill.compositeOver(p.cardScrim))
            Kind.Blurred -> tint.copy(alpha = t).compositeOver(p.blurTint)
            Kind.Solid -> tint.copy(alpha = t).compositeOver(p.blurFallback)
        }.toArgb()
        paint.shader = LinearGradient(0f, box.top, 0f, box.bottom, mix(p.cardTop, p.tintAlpha), mix(p.cardBottom, p.tintAlpha * .35f), Shader.TileMode.CLAMP)
        edge.shader = LinearGradient(box.left, box.top, box.right, box.bottom, intArrayOf(p.borderTop.toArgb(), p.borderBottom.toArgb(), tint.copy(alpha = p.edgeTint * .9f).toArgb()), null, Shader.TileMode.CLAMP)
        shine.shader = LinearGradient(box.left, 0f, box.right, 0f, intArrayOf(0x00FFFFFF, p.highlight.toArgb(), p.highlight.copy(alpha = p.highlight.alpha * .4f).toArgb(), 0x00FFFFFF), null, Shader.TileMode.CLAMP)
    }
    override fun draw(c: Canvas) {
        val r = minOf(radius, box.height() / 2)
        c.drawRoundRect(box, r, r, paint); c.drawRoundRect(line, r, r, edge); if (radius > 0) c.drawLine(box.left + r, box.top + density, box.right - r, box.top + density, shine)
    }
    override fun getOutline(o: android.graphics.Outline) { o.setRoundRect(bounds, minOf(radius, box.height() / 2)); o.alpha = 0f }
    override fun setAlpha(a: Int) { paint.alpha = a; edge.alpha = a; shine.alpha = a; invalidateSelf() }
    override fun setColorFilter(f: ColorFilter?) { paint.colorFilter = f }
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/**
 * The app's frame: moving background, the page ([page], Android views for now) and the dock above it. It's one Compose
 * tree with the page inside, because the dock can only blur what is drawn in the same tree.
 */
class GlassShell(private val activity: Activity, private val page: View, private val menu: View, private val onTab: IntConsumer) {
    private var tab by mutableIntStateOf(0); private val scroll = mutableFloatStateOf(0f)
    var dark by mutableStateOf(true)
    var sync by mutableStateOf(SyncLook.Hidden); private val pulled = mutableFloatStateOf(0f)
    /** The finger pulling a page down: [part] of the way to a sync, [far] enough to let go. */
    fun pull(part: Float, far: Boolean) { pulled.floatValue = part.coerceIn(0f, 1f); sync = if (far) SyncLook.Ready else SyncLook.Pulling }
    /** Only the moving background, without page or dock: the sign-in pages lie straight on it. */
    var bare by mutableStateOf(false)
    /** The side menu, with [menu] inside it. */
    var menuOpen by mutableStateOf(false)
    /** While recording, nothing moves by itself: the battery is for the walk. */
    var paused by mutableStateOf(false)
    val view = ComposeView(activity).apply { setContent { Frame() } }
    /** -1 on a page that isn't one of the tabs. */
    fun showTab(i: Int) { tab = i }
    fun setScroll(y: Int) { scroll.floatValue = y.toFloat() }

    @androidx.compose.runtime.Composable private fun Frame() = GlassTheme(dark) {
        val haze = remember { HazeState() }; val p = LocalPalette.current
        val tabs = remember { listOf(DockTab("Home", R.drawable.ic_home), DockTab("History", R.drawable.ic_calendar), DockTab("Profile", R.drawable.ic_person)) }
        Box(Modifier.fillMaxSize()) {
            // The background stays out of what the glass blurs: its drift would make every blur draw again, for a glow nobody sees through it.
            AnimatedBackground(paused = paused || menuOpen) { scroll.floatValue }
            AndroidView({ page }, Modifier.fillMaxSize().hazeSource(haze))
            // Pages scroll up behind the clock; this keeps the status icons readable.
            Box(Modifier.fillMaxWidth().height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp).background(Brush.verticalGradient(0f to p.background[0].copy(alpha = .94f), .7f to p.background[0].copy(alpha = .8f), 1f to p.background[0].copy(alpha = 0f))))
            if (!bare) GlassDockBlur(tabs, tab, haze, Modifier.align(Alignment.BottomCenter)) { onTab.accept(it) }
            SyncCapsule(sync, { pulled.floatValue }, Modifier.align(Alignment.TopCenter).statusBarsPadding())
            GlassMenu(menuOpen, haze, { menuOpen = false }) { AndroidView({ (menu.parent as? ViewGroup)?.removeView(menu); menu }, Modifier.fillMaxSize()) }
        }
    }
    companion object {
        /** Room the dock takes at the bottom, in dp, above the phone's own navigation bar. */
        const val DOCK_SPACE = 92
        /** Lets the app draw behind both system bars, with icons that suit what's under them. */
        @JvmStatic fun bars(a: Activity, darkBehind: Boolean) {
            WindowCompat.setDecorFitsSystemWindows(a.window, false); @Suppress("DEPRECATION") a.window.statusBarColor = 0; @Suppress("DEPRECATION") a.window.navigationBarColor = 0
            if (android.os.Build.VERSION.SDK_INT >= 29) a.window.isNavigationBarContrastEnforced = false
            WindowCompat.getInsetsController(a.window, a.window.decorView).apply { isAppearanceLightStatusBars = !darkBehind; isAppearanceLightNavigationBars = !darkBehind }
        }
    }
}
