package com.stride.run.glass

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stride.run.R
import kotlinx.coroutines.launch
import kotlin.math.abs

/** A year in "Your wraps": its own wrap and its months, as (label, period) pairs. */
class WrapYear(val year: String, val months: List<Pair<String, String>>)
class WrapsData(val period: String, val title: String, val styles: List<String>, val style: Int, val dark: Boolean, val years: List<WrapYear>)
interface WrapsActions { fun story(); fun style(i: Int); fun dark(on: Boolean); fun period(p: String); fun share(); fun save() }

/** Wraps: the card as it will be shared (swipe it for another design), its design and light or dark, and every period with a wrap. */
class WrapsPage(activity: ComponentActivity, private val actions: WrapsActions) {
    var dark by mutableStateOf(true); var data by mutableStateOf<WrapsData?>(null)
    /** The drawn card; null while it's drawn. [empty]: nothing recorded in the period. */
    var picture by mutableStateOf<Bitmap?>(null); var empty by mutableStateOf(false)
    val view = activity.glassView({ dark }) { data?.let { Page(it) } }

    @Composable private fun Page(d: WrapsData) = Column(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.s), Arrangement.spacedBy(Space.m)) {
        val p = LocalPalette.current
        Column { GlassText(d.title, style = Type.title); GlassText("A new design each ${if (d.period.length == 4) "year" else "month"}. Swipe the card or pick one below.", style = Type.label, color = p.textMuted) }
        GlassButton("Play your ${if (d.period.length == 4) "year" else "month"} as a story", Modifier.fillMaxWidth(), icon = R.drawable.ic_play) { actions.story() }
        Preview(d)
        // Which design, with arrows either side.
        Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
            Arrow("‹", "Previous design") { actions.style(d.style - 1) }
            Row(Modifier.weight(1f), Arrangement.Center, Alignment.CenterVertically) { d.styles.indices.forEach { i ->
                Box(Modifier.padding(horizontal = 3.dp).size(if (i == d.style) 20.dp else 7.dp, 7.dp).background(if (i == d.style) p.metric(Tone.Steps) else p.track, CircleShape)) } }
            Arrow("›", "Next design") { actions.style(d.style + 1) }
        }
        Styles(d)
        Segmented(listOf("Light", "Dark"), if (d.dark) 1 else 0) { actions.dark(it == 1) }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s)) {
            GlassButton("Share", Modifier.weight(1f), icon = R.drawable.ic_share) { if (picture != null) actions.share() }
            GlassButton("Save to Photos", Modifier.weight(1f), main = false, icon = R.drawable.ic_download) { if (picture != null) actions.save() }
        }
        Spacer(Modifier.height(Space.s)); SectionTitle("Your wraps")
        d.years.forEach { y -> Year(y, d.period) }
    }

    /** The card at story shape. A sideways drag moves it with the finger; far enough, and the next design comes in from that side. */
    @Composable private fun Preview(d: WrapsData) { val p = LocalPalette.current; val shift = remember { Animatable(0f) }; val scope = rememberCoroutineScope(); val far = with(LocalDensity.current) { 64.dp.toPx() }; val settle = motion<Float>(Springs.settle()); val lively = motion<Float>(Springs.lively())
        LaunchedEffect(picture) { if (picture != null && shift.value != 0f) { shift.snapTo(-shift.value.coerceIn(-1f, 1f) * far); shift.animateTo(0f, settle) } }
        Box(Modifier.fillMaxWidth().aspectRatio(9f / 16f).shadow(18.dp, RoundedCornerShape(Radius.card), ambientColor = p.metric(Tone.Steps), spotColor = p.metric(Tone.Steps)).clip(RoundedCornerShape(Radius.card))
            .background(p.well).border(1.dp, p.borderTop.copy(alpha = .35f), RoundedCornerShape(Radius.card))
            .semantics { contentDescription = "Your wrap, ${d.styles[d.style]} design. Swipe sideways for another" }
            .pointerInput(d.style) { detectHorizontalDragGestures(
                onDragEnd = { val x = shift.value; if (abs(x) > far) actions.style(d.style + if (x < 0) 1 else -1) else scope.launch { shift.animateTo(0f, lively) } },
                onDragCancel = { scope.launch { shift.animateTo(0f) } }) { ch, dx -> ch.consume(); scope.launch { shift.snapTo(shift.value + dx * .6f) } } }, Alignment.Center) {
            Crossfade(picture, label = "wrap") { b ->
                if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize().graphicsLayer { translationX = shift.value }, contentScale = ContentScale.Fit)
                else if (empty) GlassText("Nothing recorded in this period yet.", Modifier.padding(Space.xl), Type.body, p.textMuted, TextAlign.Center)
                else Box(Modifier.fillMaxSize()) { ShimmerPlaceholder(Modifier.fillMaxSize(), Radius.card); GlassText("Drawing your wrap…", Modifier.align(Alignment.Center), Type.label, p.textMuted) }
            }
        }
    }

    @Composable private fun Arrow(sign: String, label: String, go: () -> Unit) { val p = LocalPalette.current
        Box(Modifier.size(Space.touch).glassClick(label, radius = Radius.row, onClick = go), Alignment.Center) {
            Box(Modifier.size(36.dp).background(p.well, CircleShape).border(1.dp, p.borderTop.copy(alpha = .3f), CircleShape), Alignment.Center) { GlassText(sign, style = Type.heading) } } }

    @Composable private fun Styles(d: WrapsData) { val p = LocalPalette.current; val list = rememberLazyListState()
        LaunchedEffect(d.style) { list.animateScrollToItem((d.style - 1).coerceAtLeast(0)) }
        LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(Space.s)) { itemsIndexed(d.styles) { i, s -> val on = i == d.style
            Box(Modifier.heightIn(min = Space.touch).semantics { stateDescription = if (on) "Selected" else "Not selected" }.glassClick(role = Role.RadioButton, radius = Radius.row) { if (!on) actions.style(i) }, Alignment.Center) {
                GlassText(s, Modifier.background(if (on) p.pill else p.well, CircleShape).border(1.dp, if (on) p.pill else p.borderTop.copy(alpha = .25f), CircleShape).padding(horizontal = Space.l, vertical = 10.dp), Type.label, if (on) p.onPill else p.text, maxLines = 1) } } }
    }

    /** Two or more choices in one track; the chosen one is the solid pill. */
    @Composable private fun Segmented(options: List<String>, selected: Int, pick: (Int) -> Unit) { val p = LocalPalette.current
        Row(Modifier.fillMaxWidth().background(p.well, CircleShape).border(1.dp, p.borderTop.copy(alpha = .25f), CircleShape).padding(4.dp)) { options.forEachIndexed { i, o -> val on = i == selected
            Box(Modifier.weight(1f).heightIn(min = 44.dp).semantics { stateDescription = if (on) "Selected" else "Not selected" }.glassClick(role = Role.RadioButton, radius = Radius.row) { if (!on) pick(i) }
                .background(if (on) p.pill else androidx.compose.ui.graphics.Color.Transparent, CircleShape), Alignment.Center) { GlassText(o, style = Type.label, color = if (on) p.onPill else p.text) } } }
    }

    @Composable private fun Year(y: WrapYear, period: String) { val p = LocalPalette.current
        GlassCardCheap(Modifier.fillMaxWidth(), Tone.Calories, padding = Space.l) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassText(y.year, Modifier.weight(1f), Type.figure)
                Pill(if (y.year == period) "Year wrap ✓" else "Year wrap", y.year == period) { actions.period(y.year) }
            }
            y.months.chunked(4).forEach { row -> Spacer(Modifier.height(Space.s))
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s)) { row.forEach { (label, key) -> Pill(label, key == period, Modifier.weight(1f)) { actions.period(key) } }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) } } }
        }
    }
    @Composable private fun Pill(text: String, on: Boolean, modifier: Modifier = Modifier, go: () -> Unit) { val p = LocalPalette.current
        Box(modifier.heightIn(min = 42.dp).semantics { stateDescription = if (on) "Selected" else "Not selected" }.glassClick(role = Role.RadioButton, radius = Radius.row, onClick = go)
            .background(if (on) p.pill else p.well, CircleShape).border(1.dp, if (on) p.pill else p.borderTop.copy(alpha = .22f), CircleShape).padding(horizontal = Space.m), Alignment.Center) {
            GlassText(text, style = Type.label, color = if (on) p.onPill else p.text, maxLines = 1) }
    }
}
