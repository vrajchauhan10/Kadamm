package com.stride.run.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

enum class SyncLook(val label: String) { Hidden(""), Pulling("Pull to sync"), Ready("Let go to sync"), Running("Syncing…"), Done("Updated"), Failed("The sync didn't finish") }

/** "Updated" in one stroke that starts at the bottom of the circle (centre 16,26, radius 13), in dp. Drawn by hand for Kadamm. The t's bar comes last. */
private const val WORD = "M16,39 C25,39 35.5,37.5 40,33 C43.48,30.00 45.92,21.00 47.72,16.00 C46.20,23.00 44.00,33.00 49.00,33.00 C53.00,33.00 55.94,24.00 57.72,16.00 C55.88,25.00 54.50,33.00 58.00,33.00 C60.66,32.00 62.46,27.00 63.60,23.00 C62.64,29.00 61.68,35.00 60.72,41.00 C61.68,35.00 62.94,24.00 68.10,23.00 C73.18,22.50 72.00,33.00 66.50,33.00 C64.80,33.00 63.40,32.40 62.69,31.20 C63.90,33.60 67.87,33.80 71.08,32.50 C72.79,31.80 73.82,30.40 74.42,28.50 C75.48,25.00 77.90,23.00 80.20,23.00 C81.80,23.00 82.97,23.80 83.45,25.20 C82.97,23.80 81.80,23.00 80.20,23.00 C77.90,23.00 75.48,25.00 74.42,28.50 C73.43,32.20 75.00,33.00 76.80,33.00 C79.50,33.00 82.08,30.00 83.42,26.00 C84.04,24.00 85.08,20.00 85.88,15.00 C84.60,23.00 82.40,33.00 86.50,33.00 C87.59,31.80 88.62,30.40 89.22,28.50 C90.28,25.00 92.70,23.00 95.00,23.00 C96.60,23.00 97.77,23.80 98.25,25.20 C97.77,23.80 96.60,23.00 95.00,23.00 C92.70,23.00 90.28,25.00 89.22,28.50 C88.23,32.20 89.80,33.00 91.60,33.00 C94.30,33.00 96.88,30.00 98.22,26.00 C98.48,25.00 98.84,24.00 99.10,23.00 C98.00,28.00 97.20,33.00 101.00,33.00 C103.66,32.00 106.60,23.00 108.06,17.00 C106.54,24.00 104.50,33.00 108.50,33.00 C111.50,33.00 118.64,29.00 118.70,25.50 C118.76,22.00 113.68,22.50 112.80,28.00 C111.76,34.50 117.37,33.80 121.13,32.20 C122.39,31.80 123.42,30.40 124.02,28.50 C125.08,25.00 127.50,23.00 129.80,23.00 C131.40,23.00 132.57,23.80 133.05,25.20 C132.57,23.80 131.40,23.00 129.80,23.00 C127.50,23.00 125.08,25.00 124.02,28.50 C123.03,32.20 124.60,33.00 126.40,33.00 C129.10,33.00 131.68,30.00 133.02,26.00 C133.64,24.00 134.68,20.00 135.48,15.00 C134.20,23.00 132.00,33.00 136.00,33.00 C138.00,33.00 139.66,32.00 141.40,30.50"
private const val BAR = "M103.5,22.5 L111.7,22.5"
private const val SIZE = .74f   // of the drawing below
private const val BEAD = 52f; private const val SHIFT = 10f   // the circle's centre is 16 in the drawing and 26 in the bead

/**
 * A bead of glass that falls in from the top and bounces while a sync runs: its circle fills with the pull and spins
 * until the sync ends. When it went well the circle closes, gets its tick, and its line runs on to write "Updated".
 */
@Composable fun SyncCapsule(look: SyncLook, pulled: () -> Float, modifier: Modifier = Modifier) {
    val p = LocalPalette.current; val show = look != SyncLook.Hidden; val still = LocalReducedMotion.current; val density = LocalDensity.current.density * SIZE
    var last by remember { mutableStateOf(SyncLook.Pulling) }; if (show) last = look   // keeps its picture while it leaves
    val fall = remember { Animatable(-1f) }; val pen = remember { Animatable(0f) }; val close = remember { Animatable(0f) }
    LaunchedEffect(show) { when { still -> fall.snapTo(if (show) 0f else -1f); show -> fall.animateTo(0f, spring(.38f, 260f)); else -> fall.animateTo(-1f, Springs.settle()) } }
    // A little hop when the pull is let go.
    LaunchedEffect(look) { if (look == SyncLook.Running && !still && fall.value > -.2f) fall.animateTo(0f, spring(.34f, 320f), initialVelocity = 5f) }
    LaunchedEffect(last) { if (last != SyncLook.Done) { pen.snapTo(0f); close.snapTo(0f) } else if (still) { close.snapTo(1f); pen.snapTo(1f) } else { close.animateTo(1f, spring(1f, 700f)); pen.animateTo(1f, spring(1f, 70f, .004f)) } }
    val gone by remember { derivedStateOf { fall.value < -.99f } }; if (!show && gone) return
    val word = remember(density) { Writing(density) }; val spin = if (last == SyncLook.Running || last == SyncLook.Done && close.value < 1f) rememberSpin() else null
    Box(modifier.padding(top = Space.m).graphicsLayer { translationY = fall.value * 110.dp.toPx(); val v = (fall.velocity * .05f).coerceIn(-.22f, .22f).let { if (it < 0) -it else it }; scaleY = 1f + v; scaleX = 1f - v * .7f }
        .layout { m, c -> val w = if (last == SyncLook.Done) (word.reach(pen.value) * density).roundToInt() else c.minWidth; val r = m.measure(c.copy(minWidth = maxOf(w, (BEAD * density).roundToInt()))); layout(r.width, r.height) { r.place(0, 0) } }
        .background(p.blurFallback, CircleShape).border(1.dp, Brush.verticalGradient(listOf(p.borderTop, p.borderBottom)), CircleShape).semantics { liveRegion = LiveRegionMode.Polite; contentDescription = last.label }) {
        Canvas(Modifier.size((BEAD * SIZE).dp)) {
            val w = 2.8f * density; val r = 13f * density; val at = Offset(center.x - r, center.y - r); val box = Size(2 * r, 2 * r); val line = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (last) {
                SyncLook.Failed -> { drawCircle(p.bad, r, style = line); drawLine(p.bad, Offset(center.x, center.y - 6f * density), Offset(center.x, center.y + 1f * density), w, StrokeCap.Round); drawCircle(p.bad, w * .6f, Offset(center.x, center.y + 6f * density)) }
                SyncLook.Done -> { val c = close.value
                    if (c < 1f) { drawCircle(p.track, r, style = Stroke(w)); rotate(spin?.value ?: 0f) { drawArc(p.good, 0f, 250f + 110f * c, false, at, box, style = line) } } else drawCircle(p.good, r, style = line)
                    translate(SHIFT * density, 0f) { drawPath(word.tick(c), p.good, style = line); word.draw(pen.value) { drawPath(it, p.good, style = line) } } }
                else -> { drawCircle(p.track, r, style = Stroke(w)); val run = last == SyncLook.Running
                    rotate(if (run) spin?.value ?: 0f else -90f) { drawArc(Brush.sweepGradient(listOf(p.barSelected[1], p.barSelected[0])), 4f, if (run) 250f else pulled() * 340f, false, at, box, style = line) } }
            }
        }
        if (last == SyncLook.Failed) GlassText(last.label, Modifier.align(Alignment.CenterStart).padding(start = (BEAD * SIZE).dp, end = Space.xl).clearAndSetSemantics {}, Type.label)
    }
}

/** Turns even with reduced motion: it's the only sign that work is going on. A spin is the one movement that has to be even, not springy. */
@Composable private fun rememberSpin() = rememberInfiniteTransition(label = "sync").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "turn")

/** The written word, up to where the pen is. */
private class Writing(private val density: Float) {
    private fun path(d: String) = PathParser().parsePathString(d).toPath().apply { transform(Matrix().apply { scale(density, density) }) }
    private val word = PathMeasure().apply { setPath(path(WORD), false) }; private val bar = PathMeasure().apply { setPath(path(BAR), false) }; private val mark = PathMeasure().apply { setPath(path("M10,26 l4.5,4.5 l7.5,-8.5"), false) }
    private val shown = Path(); private val ticked = Path(); private val top = Path()
    private val share = word.length / (word.length + bar.length * 2)
    fun tick(part: Float): Path { ticked.reset(); mark.getSegment(0f, mark.length * part, ticked, true); return ticked }
    fun draw(part: Float, put: (Path) -> Unit) {
        if (part <= 0f) return; shown.reset(); word.getSegment(0f, word.length * (part / share).coerceAtMost(1f), shown, true); put(shown)
        if (part > share) { top.reset(); bar.getSegment(0f, bar.length * ((part - share) / (1 - share)).coerceAtMost(1f), top, true); put(top) }
    }
    /** How wide the glass has to be for the pen, in dp. It runs a little ahead of the line and never back with it. */
    fun reach(part: Float): Float { val x = word.getPosition(word.length * (part / share).coerceIn(0f, 1f)).x / density; return (BEAD + (x - 16f) / 125.4f * 117f + 26f * ((x - 16f) / 30f).coerceIn(0f, 1f) * (1f - ((x - 16f) / 125.4f).coerceIn(0f, 1f))).coerceIn(BEAD, 169f) }
}
