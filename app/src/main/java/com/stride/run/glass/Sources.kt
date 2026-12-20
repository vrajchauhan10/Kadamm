package com.stride.run.glass

import androidx.activity.ComponentActivity
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.stride.run.R
import kotlin.math.roundToInt

enum class SourceLevel { Good, Warn, Off }
/** One app or sensor that gives data. [details]: what it sent and what it can't, shown when the card is opened. */
class SourceItem(val pkg: String, val name: String, @DrawableRes val icon: Int, val level: SourceLevel, val state: String, val details: List<String>, val fix: String?, val go: Runnable?)
/** A label with its value, and a line of explanation under it. */
class SourceFact(val label: String, val value: String, val note: String)
class SourcesData(val title: String, val text: List<String>, val failed: Boolean, val sources: List<SourceItem>, /** Package and name, the one that counts first on top. */ val order: List<Pair<String, String>>, val ownOrder: Boolean,
                  val otherSteps: Boolean, val more: List<SourceFact>, val cursors: List<SourceFact>, /** Text, and whether it's an error. */ val log: List<Pair<String, Boolean>>)
interface SourcesActions { fun sync(); fun order(packages: List<String>); fun resetOrder(); fun otherSteps(on: Boolean); fun healthConnect() }

/** Where the figures come from: each source and its fix, the order they count in (dragged by the handle), and what the last syncs did. */
class SourcesPage(activity: ComponentActivity, private val actions: SourcesActions) {
    var dark by mutableStateOf(true); var syncing by mutableStateOf(false); private var data by mutableStateOf<SourcesData?>(null)
    fun show(d: SourcesData) { data = d }
    val view = activity.glassView({ dark }) { Column(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.xs), Arrangement.spacedBy(10.dp)) {
        data?.let { Loaded(it) } ?: run { for (h in listOf(150, 90, 90, 90)) ShimmerPlaceholder(Modifier.fillMaxWidth().height(h.dp), Radius.card) } } }
    @Composable private fun Loaded(d: SourcesData) { val p = LocalPalette.current
        GlassCardCheap(Modifier.fillMaxWidth(), Tone.Steps) {
            GlassText(d.title, style = Type.heading, color = if (d.failed) p.warning else p.text); for (t in d.text) GlassText(t, Modifier.padding(top = Space.xs), Type.label, p.textMuted)
            Spacer(Modifier.height(Space.m)); GlassButton(if (syncing) "Syncing…" else "Sync now", Modifier.fillMaxWidth()) { if (!syncing) actions.sync() }
        }
        SectionTitle("Your sources", "Touch one to see what it shares.")
        for (s in d.sources) key(s.pkg) { SourceCard(s) }
        SectionTitle("Which counts first", "When two sources report the same time, the higher one is used. Lower ones fill the times it has nothing for. By default a watch comes first, and Google Fit, which repeats other apps, last.")
        OrderCard(d.order) { actions.order(it) }
        if (d.ownOrder) GlassButton("Back to the default order", Modifier.fillMaxWidth(), main = false) { actions.resetOrder() }
        GlassSettingsRow(R.drawable.ic_walk, "Steps from other apps", Modifier.semantics { stateDescription = if (d.otherSteps) "On" else "Off" }, if (d.otherSteps) "Watch and health apps count too, in the order above" else "Only this phone's sensor counts steps", Tone.Steps, { actions.otherSteps(!d.otherSteps) }, androidx.compose.ui.semantics.Role.Switch) { GlassSwitch(d.otherSteps) }
        SectionTitle("Help")
        Fold("Turn on sharing", R.drawable.ic_heart, Tone.Heart) {
            for ((a, t) in listOf("Amazfit" to "In Zepp, open Profile › 3rd-party account linking (or Add accounts) › Health Connect and allow everything you want here. Open Zepp near the watch so it syncs.",
                "Vivo Health" to "In Health Connect, open App permissions › Vivo Health (shown as Origin Health on some phones) and choose Allow all.", "Google Fit" to "Not needed: it repeats what these apps already share.")) { GlassText(a, Modifier.padding(top = Space.s), Type.label); GlassText(t, style = Type.label, color = p.textMuted) }
            Spacer(Modifier.height(Space.m)); GlassButton("Open Health Connect", Modifier.fillMaxWidth(), main = false) { actions.healthConnect() }
        }
        if (d.more.isNotEmpty()) Fold("Also recorded", R.drawable.ic_layers, Tone.Water) { for (f in d.more) FactLine(f) }
        Fold("Sync details", R.drawable.ic_storage, Tone.Neutral) {
            for (f in d.cursors) FactLine(f)
            if (d.log.isNotEmpty()) GlassText("Log", Modifier.padding(top = Space.l), Type.label); for ((t, bad) in d.log) GlassText(t, Modifier.padding(top = Space.xs), Type.small, if (bad) p.warning else p.textMuted)
        }
    }
    companion object { /** A finger holds an order handle: the page must neither scroll nor sync. */ @JvmField var dragging = false }
}

@Composable private fun FactLine(f: SourceFact) { val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(top = Space.s).semantics(mergeDescendants = true) {}) { Row { GlassText(f.label, Modifier.weight(1f), Type.label); GlassText(f.value, Modifier.padding(start = Space.s), Type.label, p.textMuted) }; if (f.note.isNotEmpty()) GlassText(f.note, style = Type.small, color = p.textMuted) } }

@Composable private fun Fold(title: String, @DrawableRes icon: Int, tone: Tone, content: @Composable () -> Unit) {
    var open by remember { mutableStateOf(false) }; val turn by animateFloatAsState(if (open) 180f else 0f, motion(Springs.lively()), label = "fold"); val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().cheapGlass(p, p.metric(tone), Radius.row)) {
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { stateDescription = if (open) "Open" else "Closed" }.glassClick(radius = Radius.row) { open = !open }.heightIn(min = 60.dp).padding(horizontal = Space.m, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
            MetricIcon(icon, tone); GlassText(title, Modifier.weight(1f).padding(horizontal = Space.m), Type.label); Chevron(turn); Spacer(Modifier.width(Space.s)) }
        Unfold(open) { Column(Modifier.fillMaxWidth().padding(start = Space.xl, end = Space.xl, bottom = Space.l)) { content() } }
    }
}

@Composable private fun SourceCard(s: SourceItem) {
    val p = LocalPalette.current; var open by remember { mutableStateOf(false) }; val turn by animateFloatAsState(if (open) 180f else 0f, motion(Springs.lively()), label = "source"); val more = s.details.isNotEmpty()
    val c = when (s.level) { SourceLevel.Good -> p.good; SourceLevel.Warn -> p.warning; SourceLevel.Off -> p.textMuted }; val tone = if (s.level == SourceLevel.Good) Tone.Goals else Tone.Neutral
    Column(Modifier.fillMaxWidth().cheapGlass(p, p.metric(tone), Radius.row)) {
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { if (more) stateDescription = if (open) "Open" else "Closed" }.then(if (more) Modifier.glassClick(radius = Radius.row) { open = !open } else Modifier).heightIn(min = 64.dp).padding(horizontal = Space.m, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
            MetricIcon(s.icon, tone)
            Column(Modifier.weight(1f).padding(horizontal = Space.m)) { GlassText(s.name, style = Type.label)
                Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(8.dp).then(if (s.level == SourceLevel.Off) Modifier.border(1.5.dp, c, CircleShape) else Modifier.background(c, CircleShape))); GlassText(s.state, Modifier.padding(start = 6.dp), Type.small, c) } }
            if (more) { Chevron(turn); Spacer(Modifier.width(Space.s)) }
        }
        Unfold(open && more) { Column(Modifier.padding(start = Space.xl, end = Space.xl, bottom = Space.m)) { for (t in s.details) GlassText(t, Modifier.padding(top = Space.xs), Type.small, p.textMuted) } }
        if (s.fix != null && s.go != null) GlassButton(s.fix, Modifier.fillMaxWidth().padding(start = Space.m, end = Space.m, bottom = Space.m), main = s.level == SourceLevel.Warn) { s.go.run() }
    }
}

/** The list can be reordered by dragging a handle; screen readers get "Move up" and "Move down" instead. */
@Composable private fun OrderCard(items: List<Pair<String, String>>, onOrder: (List<String>) -> Unit) {
    val p = LocalPalette.current; val rowH = 56.dp; val haptics = LocalHapticFeedback.current; val send by rememberUpdatedState(onOrder)
    // The order as you see it: yours straight away, and the saved one once the page is read again.
    val saved by rememberUpdatedState(items); var list by remember { mutableStateOf(items) }; var held by remember { mutableStateOf<String?>(null) }; val by = remember { mutableFloatStateOf(0f) }; val root = LocalView.current
    LaunchedEffect(items.map { it.first }) { if (held == null) list = items }
    fun move(from: Int, to: Int) { list = list.toMutableList().apply { add(to, removeAt(from)) } }
    GlassCardCheap(Modifier.fillMaxWidth(), Tone.Water, padding = Space.s) {
        Box(Modifier.fillMaxWidth().height(rowH * list.size)) { for ((pkg, name) in items) if (list.any { it.first == pkg }) key(pkg) {
            val at = list.indexOfFirst { it.first == pkg }; val mine = held == pkg
            val y by animateDpAsState(rowH * at, if (mine) androidx.compose.animation.core.snap() else motion(Springs.lively()), label = "order"); val lift by animateFloatAsState(if (mine) 1f else 0f, motion(Springs.lively()), label = "lift")
            Row(Modifier.zIndex(if (mine) 1f else 0f).offset { IntOffset(0, (y.toPx() + if (mine) by.floatValue else 0f).roundToInt()) }.fillMaxWidth().height(rowH)
                .graphicsLayer { scaleX = 1f + .02f * lift; scaleY = scaleX }.drawBehind { if (lift > 0f) drawRoundRect(if (p.dark) p.background[2] else p.background[0], Offset(0f, 3.dp.toPx()), Size(size.width, size.height - 6.dp.toPx()), CornerRadius(Radius.tile.toPx()), alpha = lift) }
                .semantics(mergeDescendants = true) { stateDescription = "${at + 1} of ${list.size}"; customActions = listOfNotNull(
                    if (at > 0) CustomAccessibilityAction("Move up") { move(at, at - 1); send(list.map { it.first }); true } else null,
                    if (at < list.lastIndex) CustomAccessibilityAction("Move down") { move(at, at + 1); send(list.map { it.first }); true } else null) }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.padding(start = Space.s).size(30.dp).background(if (at == 0) p.pill else p.well, CircleShape), Alignment.Center) { GlassText("${at + 1}", style = Type.label, color = if (at == 0) p.onPill else p.text) }
                GlassText(name, Modifier.weight(1f).padding(horizontal = Space.m), Type.label)
                Box(Modifier.size(Space.touch).semantics { contentDescription = "Drag $name to change its place" }.pointerInput(pkg) {
                    awaitEachGesture {
                        val down = awaitFirstDown(); down.consume(); root.parent?.requestDisallowInterceptTouchEvent(true); SourcesPage.dragging = true; held = pkg; by.floatValue = 0f; haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        var done = false
                        try { done = drag(down.id) { change ->
                            by.floatValue += change.positionChange().y; change.consume(); val h = rowH.toPx(); val i = list.indexOfFirst { it.first == pkg }; val to = (i + (by.floatValue / h).roundToInt()).coerceIn(0, list.lastIndex)
                            if (i >= 0 && to != i) { move(i, to); by.floatValue -= (to - i) * h; haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        } } finally { held = null; SourcesPage.dragging = false; if (done && list.map { it.first } != saved.map { it.first }) send(list.map { it.first }) else list = saved }
                    }
                }, Alignment.Center) { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { repeat(3) { Box(Modifier.size(20.dp, 2.5.dp).background(p.textMuted, RoundedCornerShape(2.dp))) } } }
            }
        } }
    }
}
