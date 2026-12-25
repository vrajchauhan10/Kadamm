package com.stride.run.glass

import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.SolidColor
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.derivedStateOf
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Tier A glass: really blurs what's behind it, which costs far more than [cheapGlass]. Only for the dock, sheets and
 * dialogs. [haze]: the state given to the content behind (Modifier.hazeSource).
 */
@OptIn(ExperimentalHazeApi::class) @Composable private fun Modifier.blurGlass(haze: HazeState, shape: Shape, clear: Boolean = false): Modifier {
    // [clear]: the dock, almost untinted with a lighter blur, so the page shows through it like iOS's tab bar.
    val p = LocalPalette.current; val tint = if (clear) Color.White.copy(alpha = if (p.dark) .05f else .22f) else p.blurTint
    val base = if (LocalBlur.current) Modifier.clip(shape).hazeEffect(haze, HazeStyle(backgroundColor = p.background.last(), tints = listOf(HazeTint(tint)), blurRadius = if (clear) 14.dp else 22.dp, noiseFactor = 0f, fallbackTint = HazeTint(p.blurFallback))) { inputScale = HazeInputScale.Auto } else Modifier.clip(shape).background(p.blurFallback)
    return this.then(base).border(1.dp, Brush.verticalGradient(listOf(p.borderTop, p.borderBottom)), shape)
}

/** [GlassDockBlur] with this as selected shows three equal circles: the page isn't one of the tabs. */
const val NO_TAB = -1
class DockTab(val label: String, @DrawableRes val icon: Int)

/**
 * The floating dock. One pill slides between the tabs and stretches with its speed; the selected tab's label opens
 * inside it and its icon bounces. Each tab's whole area is its button, and tapping the current one calls [onSelect] too.
 */
/** The selected tab: a clear lens of glass, lighter than the dock, with a bright rim, like iOS's tab bar; never a solid colour. */
private fun Modifier.glassLens(p: Palette): Modifier = drawWithCache {
    val r = CornerRadius(size.height / 2); val one = 1.dp.toPx()
    val fill = Brush.verticalGradient(if (p.dark) listOf(Color.White.copy(alpha = .20f), Color.White.copy(alpha = .08f)) else listOf(Color.White.copy(alpha = .75f), Color.White.copy(alpha = .40f)))
    val rim = Brush.verticalGradient(if (p.dark) listOf(Color.White.copy(alpha = .50f), Color.White.copy(alpha = .10f)) else listOf(Color.White, p.text.copy(alpha = .10f)))
    onDrawBehind { drawRoundRect(fill, cornerRadius = r); drawRoundRect(rim, Offset(one / 2, one / 2), Size(size.width - one, size.height - one), CornerRadius(r.x - one / 2), style = Stroke(one)) }
}

@Composable fun GlassDockBlur(tabs: List<DockTab>, selected: Int, haze: HazeState, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    BoxWithConstraints(modifier.navigationBarsPadding().padding(horizontal = Space.xl, vertical = Space.m).widthIn(max = 460.dp).fillMaxWidth().height(68.dp).blurGlass(haze, CircleShape, clear = true).padding(7.dp)) {
        // The selected tab gets the room for its label; the others share the rest.
        val small = maxOf(54.dp, maxWidth * (.78f / tabs.size)); val wide = maxWidth - small * (tabs.size - 1); val at = remember { Animatable(selected.coerceAtLeast(0).toFloat()) }; val spec = motion<Float>(Springs.lively())
        val none by animateFloatAsState(if (selected == NO_TAB) 1f else 0f, motion(Springs.settle()), label = "no tab"); val even = maxWidth / tabs.size
        LaunchedEffect(selected) { if (selected != NO_TAB) { if (none > .9f) at.snapTo(selected.toFloat()) else at.animateTo(selected.toFloat(), spec) } }
        Box(Modifier.size(wide, 54.dp).graphicsLayer { alpha = 1f - none; translationX = small.toPx() * at.value; scaleX = 1f + (abs(at.velocity) * .018f).coerceAtMost(.16f); scaleY = 1f - (abs(at.velocity) * .006f).coerceAtMost(.06f) }.glassLens(p))
        Row(Modifier.fillMaxSize().selectableGroup()) { tabs.forEachIndexed { i, t -> val on = i == selected
            val open by animateFloatAsState(if (on) 1f else 0f, motion(Springs.settle()), label = "tab"); val bounce = remember { Animatable(1f) }; val bounceSpec = motion<Float>(Springs.press())
            LaunchedEffect(on) { if (on && at.value != i.toFloat()) { bounce.snapTo(.72f); bounce.animateTo(1f, bounceSpec) } }
            val own = small + (wide - small) * open; Box(Modifier.height(54.dp).width(own + (even - own) * none).semantics(mergeDescendants = true) { contentDescription = t.label; this.selected = on }.glassClick(role = Role.Tab, radius = Radius.row) { onSelect(i) }, Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (open > .3f) GlassText(t.label, Modifier.padding(start = Space.l).graphicsLayer { alpha = ((open - .3f) / .7f).coerceIn(0f, 1f) }.clearAndSetSemantics {}, Type.label, p.text, maxLines = 1)
                    Box(Modifier.size(44.dp).then(if (open < .5f) Modifier.border(1.dp, p.borderTop, CircleShape) else Modifier), Alignment.Center) {
                        if (!on && (if (t.label == "History") Fresh.isNew("History") else if (t.label == "Profile") Fresh.anyNew(Fresh.PROFILE) else false)) FreshDot(Modifier.align(Alignment.TopEnd))
                        Image(painterResource(t.icon), null, Modifier.size(23.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value; compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithCache { val g = SolidColor(p.metric(Tone.Steps)); onDrawWithContent { drawContent(); if (open > .5f) drawRect(g, blendMode = BlendMode.SrcIn) } }, colorFilter = ColorFilter.tint(p.text)) }
                }
            }
        } }
    }
}

/**
 * A sheet from the bottom edge, inside the page: a separate window can't blur the app behind it. Place it last in a
 * full-size Box, over the content that has hazeSource. Closes by dragging down, tapping beside it, or Back.
 */
@Composable fun BoxScope.GlassSheet(visible: Boolean, title: String, haze: HazeState, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Overlay(visible, "Close $title", onClose)
    AnimatedVisibility(visible, Modifier.align(Alignment.BottomCenter), enter = slideInVertically(motion(Springs.settle())) { it } + fadeIn(motion(Springs.settle())), exit = slideOutVertically(motion(Springs.settle())) { it } + fadeOut(motion(Springs.settle()))) {
        val p = LocalPalette.current; val drag = remember { Animatable(0f) }; val scope = rememberCoroutineScope(); val back = motion<Float>(Springs.lively()); val unit = LocalDensity.current.density
        Column(Modifier.fillMaxWidth().widthIn(max = 640.dp).graphicsLayer { translationY = drag.value }.semantics { paneTitle = title }.pointerInput(Unit) { detectTapGestures { } }
            .draggable(rememberDraggableState { d -> scope.launch { drag.snapTo((drag.value + d).coerceAtLeast(0f)) } }, Orientation.Vertical, onDragStopped = { v -> if (drag.value > 120 * unit || v > 900 * unit) onClose() else drag.animateTo(0f, back) })
            .blurGlass(haze, RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet)).navigationBarsPadding().padding(horizontal = Space.xl, vertical = Space.m)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(40.dp, 5.dp).background(p.textMuted, CircleShape)); Spacer(Modifier.height(Space.l)); GlassText(title, style = Type.heading); Spacer(Modifier.height(Space.m)); content()
        }
    }
}

/** A question with one or two answers. [danger]: the main answer deletes something. */
@Composable fun BoxScope.GlassDialog(visible: Boolean, title: String, text: String, confirm: String, haze: HazeState, dismiss: String? = "Cancel", danger: Boolean = false, onConfirm: () -> Unit, onClose: () -> Unit) {
    Overlay(visible, "Close", onClose)
    AnimatedVisibility(visible, Modifier.align(Alignment.Center), enter = scaleIn(motion(Springs.lively()), .9f) + fadeIn(motion(Springs.settle())), exit = scaleOut(motion(Springs.settle()), .95f) + fadeOut(motion(Springs.settle()))) {
        Column(Modifier.padding(Space.xxl).widthIn(max = 420.dp).fillMaxWidth().semantics { paneTitle = title }.pointerInput(Unit) { detectTapGestures { } }.blurGlass(haze, RoundedCornerShape(Radius.sheet)).padding(Space.xl)) {
            GlassText(title, style = Type.heading); Spacer(Modifier.height(Space.s)); GlassText(text); Spacer(Modifier.height(Space.xl))
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.m)) { if (dismiss != null) GlassButton(dismiss, Modifier.weight(1f), main = false, onClick = onClose); GlassButton(confirm, Modifier.weight(1f), danger = danger, onClick = onConfirm) }
        }
    }
}

@Composable private fun BoxScope.Overlay(visible: Boolean, closeLabel: String, onClose: () -> Unit) {
    BackHandler(visible, onClose)
    AnimatedVisibility(visible, Modifier.matchParentSize(), enter = fadeIn(motion(Springs.settle())), exit = fadeOut(motion(Springs.settle()))) {
        Box(Modifier.fillMaxSize().background(LocalPalette.current.overlayScrim).semantics { contentDescription = closeLabel; onClick { onClose(); true } }.pointerInput(Unit) { detectTapGestures { onClose() } }) }
}

@Composable fun GlassButton(text: String, modifier: Modifier = Modifier, main: Boolean = true, danger: Boolean = false, @DrawableRes icon: Int = 0, onClick: () -> Unit) {
    val p = LocalPalette.current; val fill = if (danger && p.dangerFill != null) p.dangerFill else p.pill; val ink = if (!main) p.text else if (danger) (if (p.dangerFill != null) Color.White else (if (p.dark) DeepOcean.Light else DeepOcean.Dark).bad) else p.onPill
    Box(modifier.heightIn(min = 50.dp).glassClick(radius = Radius.row, onClick = onClick).then(if (main) Modifier.background(fill, CircleShape) else Modifier.background(p.well, CircleShape).border(1.dp, p.borderTop.copy(alpha = .3f), CircleShape)).padding(horizontal = Space.l, vertical = Space.m), Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) { if (icon != 0) { Image(painterResource(icon), null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(ink)); Spacer(Modifier.width(Space.s)) }; GlassText(text, style = Type.label, color = ink, maxLines = 1) } }
}

/** The side menu: a blurred sheet of glass that slides in from the left over the dimmed page. Tapping beside it or dragging it left closes it. */
@Composable fun BoxScope.GlassMenu(open: Boolean, haze: HazeState, onClose: () -> Unit, content: @Composable () -> Unit) {
    val p = LocalPalette.current; val at by animateFloatAsState(if (open) 1f else 0f, motion(Springs.settle()), label = "menu"); val showing by remember { derivedStateOf { at > .004f } }
    if (!open && !showing) return
    val shape = RoundedCornerShape(topEnd = Radius.sheet, bottomEnd = Radius.sheet); val close by rememberUpdatedState(onClose)
    Box(Modifier.matchParentSize().graphicsLayer { alpha = at.coerceIn(0f, 1f) }.background(p.background[0].copy(alpha = if (p.dark) .45f else .28f)).then(if (open) Modifier.pointerInput(Unit) { detectTapGestures { close() } } else Modifier))
    Box(Modifier.fillMaxHeight().padding(end = 48.dp).widthIn(max = 340.dp).fillMaxWidth().offset { IntOffset((-(1f - at.coerceIn(0f, 1f)) * 340.dp.toPx()).roundToInt(), 0) }
        .pointerInput(Unit) { var moved = 0f; detectHorizontalDragGestures(onDragStart = { moved = 0f }, onDragEnd = { if (moved < -48.dp.toPx()) close() }) { _, d -> moved += d } }.blurGlass(haze, shape)) { content() }
}
