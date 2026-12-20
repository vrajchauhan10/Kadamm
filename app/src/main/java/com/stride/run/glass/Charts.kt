package com.stride.run.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale

/** Counts to [value] and stops exactly there. Null shows a dash. Screen readers hear only the real figure. */
@Composable fun AnimatedCounter(value: Float?, modifier: Modifier = Modifier, style: TextStyle = Type.hero, decimals: Int = 0, color: Color = LocalPalette.current.text) {
    fun text(v: Float) = String.format(Locale.getDefault(), "%,.${decimals}f", v)
    if (value == null) { GlassText("–", modifier.semantics { contentDescription = "No data" }, style, LocalPalette.current.textMuted); return }
    val shown = remember { Animatable(0f) }; val spec = motion<Float>(Springs.reveal()); LaunchedEffect(value) { shown.animateTo(value, spec) }
    val label by remember(decimals, value) { derivedStateOf { text(if (shown.isRunning || shown.value != value) shown.value else value) } }
    GlassText(label, modifier.clearAndSetSemantics { contentDescription = text(value) }, style, color, maxLines = 1)
}

private fun DrawScope.ring(progress: Float, width: Float, track: Color, colors: List<Color>, dashed: Boolean) {
    val r = Offset(width / 2, width / 2); val box = Size(size.width - width, size.height - width)
    if (dashed) { val t = 1.5.dp.toPx(); drawCircle(track.copy(alpha = track.alpha * 2.6f), size.minDimension / 2 - width / 2, style = Stroke(t, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(t, t * 2.6f)))); return }
    drawArc(track, 0f, 360f, false, r, box, style = Stroke(width))
    if (progress > 0f) drawArc(Brush.linearGradient(colors, Offset(size.width, 0f), Offset(0f, size.height)), -90f, 360f * progress.coerceAtMost(1f), false, r, box, style = Stroke(width, cap = StrokeCap.Round))
}

/** A ring that sweeps to [progress] (1 = the goal). Null: a dashed outline, so "no data" never looks like 0%. */
@Composable fun GradientRing(progress: Float?, modifier: Modifier = Modifier, colors: List<Color> = LocalPalette.current.barSelected, width: Dp = 14.dp, wait: Long = 0, content: @Composable () -> Unit = {}) {
    val p = LocalPalette.current; val sweep = remember { Animatable(0f) }; val spec = motion<Float>(Springs.reveal()); val still = LocalReducedMotion.current
    LaunchedEffect(progress) { if (!still && wait > 0 && sweep.value == 0f) delay(wait); sweep.animateTo(progress ?: 0f, spec) }
    Box(modifier, Alignment.Center) { Canvas(Modifier.fillMaxSize()) { val w = width.toPx(); if (progress != null) drawCircle(p.well); ring(sweep.value, w, p.track, colors, progress == null) }; content() }
}

/** A day in the week row: its letter, ring and steps. The whole column is the button. */
@Composable fun MiniRing(letter: String, steps: Long?, goal: Int, description: String, modifier: Modifier = Modifier, selected: Boolean = false, future: Boolean = false, wait: Long = 0, onClick: () -> Unit) {
    val p = LocalPalette.current; val done = steps != null && goal > 0 && steps >= goal
    Column(modifier.alpha(if (future) .55f else 1f).semantics(mergeDescendants = true) { contentDescription = description; this.selected = selected }.glassClick(enabled = !future, radius = Space.l, onClick = onClick).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        GradientRing(if (steps == null || goal <= 0) null else steps / goal.toFloat(), Modifier.padding(horizontal = 3.dp).widthIn(max = 42.dp).fillMaxWidth().aspectRatio(1f), if (done) listOf(p.metric(Tone.Goals), p.metric(Tone.Goals)) else p.barSelected, 4.dp, wait) { GlassText(letter, Modifier.clearAndSetSemantics {}, Type.small, if (selected) p.text else p.textMuted) }
        GlassText(when { future || steps == null -> "–"; steps >= 1000 -> String.format(Locale.getDefault(), "%.1fk", steps / 1000f); else -> steps.toString() }, Modifier.padding(top = 5.dp).clearAndSetSemantics {}, Type.small, if (selected) p.text else p.textMuted, maxLines = 1)
    }
}

/** [value] null: no data that day. [description]: what a screen reader says, such as "Monday, 8,200 steps". */
class Bar(val label: String, val value: Float?, val description: String)

/** Rounded bars that grow in one after another; the selected one is coloured, with its value above. [onBefore]/[onAfter]: the week arrows, null when there's nowhere to go. */
@Composable fun RoundedBarChart(title: String, bars: List<Bar>, selected: Int, modifier: Modifier = Modifier, height: Dp = 170.dp, format: (Float) -> String = { String.format(Locale.getDefault(), "%,.0f", it) }, onBefore: (() -> Unit)? = null, onAfter: (() -> Unit)? = null, arrows: Boolean = true, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current; val top = (bars.maxOfOrNull { it.value ?: 0f } ?: 0f).coerceAtLeast(1f); val still = LocalReducedMotion.current
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { if (arrows) Arrow("‹", "Previous week", onBefore); GlassText(title, Modifier.weight(1f), Type.heading, align = TextAlign.Center, maxLines = 1); if (arrows) Arrow("›", "Next week", onAfter) }
        Spacer(Modifier.height(Space.m))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp)) { bars.forEachIndexed { i, b ->
            val grow = remember { Animatable(0f) }; val spec = motion<Float>(Springs.lively()); val on = i == selected
            LaunchedEffect(b.value, top) { if (!still && grow.value == 0f) delay(i * 45L); grow.animateTo((b.value ?: 0f) / top, spec) }
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = b.description; this.selected = on }.glassClick(role = Role.Tab, radius = Space.l) { onSelect(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                // Wider than its column, so a long figure isn't cut.
                Box(Modifier.height(24.dp).fillMaxWidth().graphicsLayer { translationY = height.toPx() * (1f - grow.value.coerceIn(0f, 1f)) }.clearAndSetSemantics {}, Alignment.Center) { if (on) GlassText(b.value?.let(format) ?: "–", Modifier.wide(), Type.label, maxLines = 1) }
                Canvas(Modifier.fillMaxWidth().height(height)) {
                    val w = minOf(size.width * .5f, 18.dp.toPx()); val x = (size.width - w) / 2
                    drawLine(p.track, Offset(-1.dp.toPx(), size.height), Offset(size.width + 1.dp.toPx(), size.height), 1.5.dp.toPx())
                    if (b.value == null) drawLine(p.textMuted, Offset(x, size.height - 2.dp.toPx()), Offset(x + w, size.height - 2.dp.toPx()), 2.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(6f, 10f)))
                    else { val h = (size.height * grow.value).coerceIn(minOf(w, size.height) * .35f, size.height); val at = Offset(x, size.height - h); val r = CornerRadius(minOf(w, h) / 2)
                        if (on) drawRoundRect(Brush.verticalGradient(p.barSelected, at.y, size.height), at, Size(w, h), r) else drawRoundRect(p.bar, at, Size(w, h), r) }
                }
                GlassText(b.label, Modifier.padding(top = Space.s, bottom = Space.xs).clearAndSetSemantics {}, Type.small, if (on) p.text else p.textMuted, maxLines = 1)
            }
        } }
    }
}
private fun Modifier.wide() = wrapContentWidth(unbounded = true)

@Composable fun Arrow(sign: String, label: String, go: (() -> Unit)?) { val p = LocalPalette.current
    Box(Modifier.size(Space.touch).alpha(if (go == null) .35f else 1f).semantics { contentDescription = label }.glassClick(enabled = go != null, radius = Radius.row) { go?.invoke() }, Alignment.Center) {
        Canvas(Modifier.size(8.dp, 14.dp)) { val w = 2.dp.toPx(); val tip = if (sign == "‹") 0f else size.width; val end = size.width - tip; drawLine(p.text, Offset(end, 0f), Offset(tip, size.height / 2), w, StrokeCap.Round); drawLine(p.text, Offset(tip, size.height / 2), Offset(end, size.height), w, StrokeCap.Round) } } }

/** The solid round arrow at the end of a row: "see all of it". */
@Composable fun GoArrow(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) { val p = LocalPalette.current
    Box(modifier.size(Space.touch).semantics { contentDescription = label }.glassClick(radius = Radius.row, onClick = onClick).padding(3.dp).background(p.pill, CircleShape), Alignment.Center) {
        Canvas(Modifier.size(16.dp)) { val w = 2.2.dp.toPx(); val y = size.height / 2; val c = p.pillIcon[0]; drawLine(c, Offset(0f, y), Offset(size.width, y), w, StrokeCap.Round); drawLine(c, Offset(size.width * .58f, y - size.height * .38f), Offset(size.width, y), w, StrokeCap.Round); drawLine(c, Offset(size.width * .58f, y + size.height * .38f), Offset(size.width, y), w, StrokeCap.Round) } } }
