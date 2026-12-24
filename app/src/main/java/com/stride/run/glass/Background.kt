package com.stride.run.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** Kadamm's own forms: its track capsule, a bead and a lap ring. */
enum class Form { Capsule, Bead, Lap }

/**
 * The three layers behind every screen: gradient, drifting glows, floating shapes. Each follows the scroll at its own
 * speed. Glows and shapes are drawn once; afterwards only their layers move.
 * [scroll]: pixels scrolled, read while drawing.
 */
@Composable fun AnimatedBackground(modifier: Modifier = Modifier, paused: Boolean = false, shapes: Boolean = true, scroll: () -> Float = { 0f }) {
    val p = LocalPalette.current; val time = rememberIdleTime(paused)
    BoxWithConstraints(modifier.fillMaxSize().background(p.backgroundBrush).clipToBounds()) {
        val w = maxWidth; val h = maxHeight
        Glow(p.glows[0], p.glowAlpha, w * 1.3f, w * -.5f, h * .02f, time, 0f, .04f, scroll)
        Glow(p.glows[1], p.glowAlpha, w * 1.2f, w * .4f, h * .48f, time, 2.1f, .07f, scroll)
        if (shapes && p.decor) {
            FloatingShape(Form.Capsule, 150.dp, w - 96.dp, h * .12f, time, .5f, -24f, .14f, scroll)
            FloatingShape(Form.Lap, 92.dp, (-34).dp, h * .40f, time, 1.9f, 18f, .20f, scroll)
            FloatingShape(Form.Bead, 46.dp, w - 70.dp, h * .62f, time, 3.3f, 0f, .28f, scroll)
        }
    }
}

@Composable private fun Glow(color: Color, alpha: Float, size: Dp, x: Dp, y: Dp, time: FloatState, phase: Float, depth: Float, scroll: () -> Float) {
    Box(Modifier.offset(x, y).size(size).graphicsLayer { val t = time.floatValue * .12f + phase; translationX = 26.dp.toPx() * sin(t); translationY = 34.dp.toPx() * cos(t * .8f) - scroll() * depth }
        .drawWithCache { val b = Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * .45f), Color.Transparent)); onDrawBehind { drawRect(b) } })
}

/** A glassy shape that floats, turns a little and slides with the scroll. Decoration only, so screen readers skip it. */
@Composable fun BoxScope.FloatingShape(form: Form, size: Dp, x: Dp, y: Dp, time: FloatState, phase: Float, tilt: Float, depth: Float, scroll: () -> Float = { 0f }) {
    val p = LocalPalette.current; val light = if (p.dark) .30f else .85f; val glow = p.glows[if (form == Form.Lap) 0 else 1]
    Box(Modifier.offset(x, y).size(size).graphicsLayer {
        val t = time.floatValue * .35f + phase; translationY = 9.dp.toPx() * sin(t) - scroll() * depth; translationX = 5.dp.toPx() * cos(t * .7f); rotationZ = tilt + 5f * sin(t * .6f)
    }.drawWithCache {
        // Faded in the colours, not with a see-through layer, which would need a drawing pass of its own.
        val see = if (p.dark) .75f else .9f
        val s = this.size; val fill = Brush.linearGradient(listOf(Color.White.copy(alpha = (light) * see), glow.copy(alpha = (.46f) * see), glow.copy(alpha = (.14f) * see)), Offset.Zero, Offset(s.width, s.height))
        val edge = Brush.linearGradient(listOf(Color.White.copy(alpha = (.55f) * see), Color.White.copy(alpha = (.04f) * see)), Offset.Zero, Offset(s.width, s.height)); val line = 1.dp.toPx()
        onDrawBehind {
            when (form) {
                Form.Bead -> { drawCircle(fill); drawCircle(edge, style = Stroke(line), radius = s.minDimension / 2 - line); drawCircle(Color.White.copy(alpha = light * see), s.minDimension * .09f, Offset(s.width * .34f, s.height * .30f)) }
                Form.Lap -> { val t = s.minDimension * .2f; drawCircle(fill, s.minDimension / 2 - t / 2, style = Stroke(t)); drawCircle(edge, s.minDimension / 2 - line, style = Stroke(line)) }
                Form.Capsule -> { val t = s.width * .15f; val box = Size(s.width - t, s.width * .5f - t); val at = Offset(t / 2, t / 2); val r = CornerRadius(box.height / 2)
                    drawRoundRect(fill, at, box, r, style = Stroke(t)); drawRoundRect(edge, Offset(line, line), Size(s.width - 2 * line, s.width * .5f - 2 * line), CornerRadius(s.width * .25f), style = Stroke(line)) }
            }
        }
    })
}
