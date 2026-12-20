package com.stride.run.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class SyncLook(val label: String) { Hidden(""), Pulling("Pull to sync"), Ready("Let go to sync"), Running("Syncing…"), Done("Up to date"), Failed("The sync didn't finish") }

/** Drops in under the clock while a sync runs: its circle fills with the pull, spins until the sync ends, then shows how it went. */
@Composable fun SyncCapsule(look: SyncLook, pulled: () -> Float, modifier: Modifier = Modifier) {
    val p = LocalPalette.current; val show = look != SyncLook.Hidden; val at by animateFloatAsState(if (show) 1f else 0f, motion(Springs.lively()), label = "capsule")
    var last by remember { mutableStateOf(SyncLook.Pulling) }; if (show) last = look   // keeps its words while it leaves
    val gone by remember { derivedStateOf { at < .01f } }; if (!show && gone) return
    Row(modifier.padding(top = Space.m).graphicsLayer { alpha = at.coerceIn(0f, 1f); translationY = (at - 1f) * 46.dp.toPx(); val s = .88f + .12f * at; scaleX = s; scaleY = s }
        .background(p.blurFallback, CircleShape).border(1.dp, Brush.verticalGradient(listOf(p.borderTop, p.borderBottom)), CircleShape).padding(start = 12.dp, end = 18.dp, top = 9.dp, bottom = 9.dp).semantics { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(Space.m), Alignment.CenterVertically) {
        if (last == SyncLook.Running) Spinner() else Canvas(Modifier.size(24.dp)) { when (last) { SyncLook.Done -> tick(p.good); SyncLook.Failed -> bang(p.bad); else -> arc(p, pulled() * 320f) } }
        GlassText(last.label, style = Type.label)
    }
}

/** Turns even with reduced motion: it's the only sign that work is going on. A spin is the one movement that has to be even, not springy. */
@Composable private fun Spinner() {
    val p = LocalPalette.current; val turn by rememberInfiniteTransition(label = "sync").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "turn")
    Canvas(Modifier.size(24.dp).graphicsLayer { rotationZ = turn }) { arc(p, 270f) }
}
private fun DrawScope.arc(p: Palette, sweep: Float) {
    val w = 3.2.dp.toPx(); val box = Size(size.width - w, size.height - w); val at = Offset(w / 2, w / 2)
    drawArc(p.track, 0f, 360f, false, at, box, style = Stroke(w))
    rotate(-90f) { drawArc(Brush.sweepGradient(listOf(p.barSelected[1], p.barSelected[0])), 8f, sweep, false, at, box, style = Stroke(w, cap = StrokeCap.Round)) }
}
private fun DrawScope.ring(c: Color) { val w = 2.4.dp.toPx(); drawCircle(c, size.minDimension / 2 - w / 2, style = Stroke(w)) }
private fun DrawScope.tick(c: Color) { ring(c); val w = 2.6.dp.toPx(); val s = size.width; drawLine(c, Offset(s * .30f, s * .52f), Offset(s * .45f, s * .66f), w, StrokeCap.Round); drawLine(c, Offset(s * .45f, s * .66f), Offset(s * .71f, s * .37f), w, StrokeCap.Round) }
private fun DrawScope.bang(c: Color) { ring(c); val w = 2.6.dp.toPx(); val s = size.width; drawLine(c, Offset(s / 2, s * .28f), Offset(s / 2, s * .54f), w, StrokeCap.Round); drawCircle(c, w * .6f, Offset(s / 2, s * .71f)) }
