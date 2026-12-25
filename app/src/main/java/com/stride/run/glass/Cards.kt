package com.stride.run.glass

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

/**
 * Tier B glass, drawn with gradients only: no blur and no elevation, so a page full of cards costs little to scroll.
 * From the back: coloured soft shadow, scrim, fill with the metric's tint, inner glow, border, bright top edge.
 */
fun Modifier.cheapGlass(p: Palette, tint: Color, radius: Dp): Modifier = drawWithCache {
    val r = minOf(radius.toPx(), size.minDimension / 2); val corner = CornerRadius(r); val one = 1.dp.toPx(); val drop = 5.dp.toPx(); val step = 1.5.dp.toPx()
    val outline = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), corner)) }
    val fill = Brush.verticalGradient(listOf(p.cardTop, p.cardBottom)); val wash = Brush.verticalGradient(listOf(tint.copy(alpha = p.tintAlpha), tint.copy(alpha = p.tintAlpha * .35f)))
    val glow = Brush.radialGradient(listOf(tint.copy(alpha = p.tintAlpha), Color.Transparent), Offset(size.width * .12f, 0f), maxOf(1f, size.width * .7f))
    val border = Brush.linearGradient(listOf(p.borderTop, p.borderBottom, tint.copy(alpha = p.edgeTint)), Offset.Zero, Offset(size.width, size.height)); val top = Brush.horizontalGradient(listOf(Color.Transparent, p.highlight, p.highlight.copy(alpha = p.highlight.alpha * .4f), Color.Transparent))
    val shade = tint.copy(alpha = p.shadowAlpha * .30f)
    onDrawBehind {
        // Wider and fainter rings make a soft edge; clipped so the shadow doesn't show through the glass.
        if (p.shadowAlpha > 0f) clipPath(outline, ClipOp.Difference) { for (i in 0 until 9) { val g = (i - 2) * step; drawRoundRect(shade, Offset(-g, drop - g), Size(size.width + 2 * g, size.height + 2 * g), CornerRadius(r + g)) } }
        drawRoundRect(p.cardScrim, cornerRadius = corner); drawRoundRect(fill, cornerRadius = corner); drawRoundRect(wash, cornerRadius = corner); drawRoundRect(glow, cornerRadius = corner)
        drawRoundRect(border, Offset(one / 2, one / 2), Size(size.width - one, size.height - one), CornerRadius(r - one / 2), style = Stroke(one))
        drawLine(top, Offset(r * .8f, one), Offset(size.width - r * .8f, one), 1.5f * one)
    }
}

/** A press: a small spring down and a haptic tick. Keyboard focus shows as a ring. */
fun Modifier.glassClick(label: String? = null, role: Role = Role.Button, enabled: Boolean = true, radius: Dp = Radius.card, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }; val pressed by source.collectIsPressedAsState(); val focused by source.collectIsFocusedAsState(); val haptics = LocalHapticFeedback.current; val p = LocalPalette.current
    val scale by animateFloatAsState(if (pressed) .965f else 1f, motion(Springs.press()), label = "press")
    this.graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (focused) Modifier.border(2.dp, p.metric(Tone.Steps), androidx.compose.foundation.shape.RoundedCornerShape(radius)) else Modifier)
        .clickable(source, null, enabled, label, role) { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() }
}

@Composable fun GlassCardCheap(modifier: Modifier = Modifier, tone: Tone = Tone.Neutral, radius: Dp = Radius.card, padding: Dp = Space.xl, onClick: (() -> Unit)? = null, clickLabel: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(modifier.then(if (onClick != null) Modifier.glassClick(clickLabel, radius = radius, onClick = onClick) else Modifier).cheapGlass(p, p.metric(tone), radius).padding(padding), content = content)
}

/** A metric's icon on its dark (or, in light mode, white) disc, where its colour is always readable. */
@Composable fun MetricIcon(@DrawableRes icon: Int, tone: Tone, size: Dp = 40.dp) { val p = LocalPalette.current
    Box(Modifier.size(size).background(p.well, CircleShape).border(1.dp, if (p.edgeTint > 0f) p.metric(tone).copy(alpha = .35f) else p.track, CircleShape), Alignment.Center) { Image(painterResource(icon), null, Modifier.size(size * .5f), colorFilter = ColorFilter.tint(p.metric(tone))) } }

/** One figure with its icon. A null [value] means there's no data: it shows [missing], never a zero. [note]: what the figure covers, such as "est. from steps". [text]: shown instead of a number, such as "7:01". */
@Composable fun StatTile(@DrawableRes icon: Int, label: String, value: Float?, unit: String, tone: Tone, modifier: Modifier = Modifier, decimals: Int = 0, missing: String = "No data yet", note: String = "", text: String? = null, onClick: (() -> Unit)? = null) {
    val p = LocalPalette.current
    GlassCardCheap(modifier.semantics(mergeDescendants = true) {}, tone, Radius.tile, Space.l, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) { MetricIcon(icon, tone, 36.dp); Spacer(Modifier.width(10.dp)); GlassText(label, style = Type.label, color = p.textMuted, maxLines = 2) }
        Spacer(Modifier.heightIn(min = Space.s))
        if (text != null) { GlassText(text, style = Type.figure, maxLines = 1); GlassText(note, style = Type.small, color = p.textMuted, maxLines = 2) }
        else if (value == null) GlassText(missing, style = Type.label) else {
            Row { AnimatedCounter(value, Modifier.alignByBaseline(), Type.figure, decimals); GlassText(unit, Modifier.alignByBaseline().padding(start = 5.dp), Type.label, maxLines = 1) }
            if (note.isNotEmpty()) GlassText(note, style = Type.small, color = p.textMuted, maxLines = 2)
        }
    }
}

/** A small capsule button with an icon. */
@Composable fun Chip(@DrawableRes icon: Int, text: String, label: String, onClick: () -> Unit) { val p = LocalPalette.current
    Box(Modifier.heightIn(min = Space.touch).semantics(mergeDescendants = true) { contentDescription = "$label: $text" }.glassClick(radius = Radius.row, onClick = onClick), Alignment.Center) {
        Row(Modifier.background(p.well, CircleShape).border(1.dp, p.borderTop.copy(alpha = .3f), CircleShape).padding(horizontal = Space.m, vertical = 7.dp).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(icon), null, Modifier.size(16.dp), colorFilter = ColorFilter.tint(p.metric(Tone.Steps))); Spacer(Modifier.width(6.dp)); GlassText(text, style = Type.small, maxLines = 1) } } }

/** A settings capsule. The whole row is the button; [trailing] shows its state (a [UnitChip], a [GlassSwitch], a value). */
@Composable fun GlassSettingsRow(@DrawableRes icon: Int, title: String, modifier: Modifier = Modifier, subtitle: String? = null, tone: Tone = Tone.Neutral, onClick: (() -> Unit)? = null, role: Role = Role.Button, trailing: @Composable () -> Unit = {}) {
    val p = LocalPalette.current
    Row(modifier.fillMaxWidth().then(if (onClick != null) Modifier.glassClick(role = role, radius = Radius.row, onClick = onClick) else Modifier).cheapGlass(p, p.metric(tone), Radius.row).heightIn(min = 60.dp).padding(horizontal = Space.m, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
        MetricIcon(icon, tone); Column(Modifier.weight(1f).padding(horizontal = Space.m)) { GlassText(title, style = Type.label); if (subtitle != null) GlassText(subtitle, style = Type.small, color = p.textMuted) }; trailing()
    }
}

/** For use inside a clickable row, which does the toggling and is what screen readers announce. */
@Composable fun GlassSwitch(on: Boolean) {
    val p = LocalPalette.current; val x by animateFloatAsState(if (on) 1f else 0f, motion(Springs.lively()), label = "switch")
    // On: the whole track fills with the style's accent (the colour of its chips) and the knob turns light, so on and off differ at a glance.
    val track by animateColorAsState(if (on) p.pill else p.well, motion(Springs.settle()), label = "track")
    Box(Modifier.semantics { stateDescription = if (on) "On" else "Off" }.size(50.dp, 30.dp).background(track, CircleShape).border(1.5.dp, if (on) p.pill else p.textMuted, CircleShape)) {
        Box(Modifier.padding(5.dp).size(20.dp).graphicsLayer { translationX = 20.dp.toPx() * x }.background(if (on) p.onPill else p.textMuted, CircleShape)) }
}

/** A value that opens its choices right below itself. */
@Composable fun UnitChip(label: String, options: List<String>, selected: String, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    val p = LocalPalette.current; var open by remember { mutableStateOf(false) }; val turn by animateFloatAsState(if (open) 180f else 0f, motion(Springs.lively()), label = "arrow")
    Column(modifier, horizontalAlignment = Alignment.End) {
        Row(Modifier.heightIn(min = Space.touch).semantics(mergeDescendants = true) { contentDescription = "$label: $selected"; stateDescription = if (open) "Choices shown" else "Choices hidden" }.glassClick(radius = Radius.row) { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.background(p.pill, CircleShape).padding(horizontal = Space.m, vertical = Space.s).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
                GlassText(selected, style = Type.label, color = p.pillIcon[0]); Spacer(Modifier.width(6.dp)); Box(Modifier.size(9.dp, 6.dp).graphicsLayer { rotationZ = turn }.drawWithCache { val t = Path().apply { lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }; onDrawBehind { drawPath(t, p.pillIcon[0]) } }) }
        }
        AnimatedVisibility(open, enter = expandVertically(motion(Springs.settle())) + fadeIn(motion(Springs.settle())), exit = shrinkVertically(motion(Springs.settle())) + fadeOut(motion(Springs.settle()))) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (o in options) { val on = o == selected
                Box(Modifier.heightIn(min = Space.touch).semantics { stateDescription = if (on) "Selected" else "Not selected" }.glassClick(role = Role.RadioButton, radius = Radius.row) { open = false; onSelect(o) }, Alignment.Center) {
                    GlassText(o, Modifier.background(if (on) p.pill else p.well, CircleShape).padding(horizontal = Space.l, vertical = Space.s), Type.label, if (on) p.onPill else p.text) } } }
        }
    }
}

/** Stands in for a figure while it's being read. The sweep stops when the app is hidden; with reduced motion it's a plain block. */
@Composable fun ShimmerPlaceholder(modifier: Modifier = Modifier, radius: Dp = Space.m) {
    val p = LocalPalette.current; val sweep = remember { Animatable(0f) }; val owner = LocalLifecycleOwner.current; val still = LocalReducedMotion.current
    LaunchedEffect(still) { if (!still) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { while (true) { sweep.snapTo(0f); sweep.animateTo(1f, Springs.reveal()); delay(250) } } }
    Box(modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(radius)).background(p.track).semantics { contentDescription = "Loading" }.drawWithCache {
        val w = size.width * .6f; val b = Brush.horizontalGradient(listOf(Color.Transparent, p.shimmer, Color.Transparent), 0f, w)
        onDrawBehind { if (!still) { val x = -w + (size.width + w) * sweep.value; drawContext.transform.translate(x, 0f); drawRect(b, size = Size(w, size.height)); drawContext.transform.translate(-x, 0f) } }
    })
}
