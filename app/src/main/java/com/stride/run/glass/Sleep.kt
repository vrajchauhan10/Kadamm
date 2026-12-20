package com.stride.run.glass

import androidx.activity.ComponentActivity
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stride.run.R
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Sleep stages, top to bottom as the chart shows them. [typical]: the usual share of an adult's night, in percent. */
enum class Stage(val label: String, val tone: Tone, val typical: IntRange?) { Awake("Awake", Tone.Calories, null), Rem("REM", Tone.Steps, 20..25), Light("Light", Tone.Sleep, 50..60), Deep("Deep", Tone.Distance, 13..23);
    companion object { /** From Health Connect's stage numbers. */ @JvmStatic fun of(type: Int) = when (type) { 1, 3, 7 -> Awake; 6 -> Rem; 5 -> Deep; else -> Light } } }
/** A stretch of one stage, in minutes from bedtime. */
class StageSpan(val from: Int, val minutes: Int, val stage: Stage)
class ScoreLine(val name: String, val points: Int, val why: String)
/** One night. [spans] is empty when its source measured no stages. [estimate]: worked out from the phone, not measured. */
class SleepNight(val score: Int, val word: String, val lines: List<ScoreLine>, val start: Long, val end: Long, val asleep: Int, val inBed: Int, val need: Int, val source: String, val estimate: Boolean, val mine: Boolean,
    val spans: List<StageSpan>, val minutes: Map<Stage, Int>, val adviceKind: String, val advice: String)
/** The page for one day. [night] null: nothing recorded. [week]: the seven nights up to the one shown, in minutes asleep. */
class SleepDay(val key: String, val title: String, val night: SleepNight?, val today: Boolean, val first: Boolean, val week: List<WeekDay>, val tonight: String, val tonightWhy: String, val regular: String, val canEstimate: Boolean)
interface SleepActions { fun move(by: Int); fun pick(); fun go(key: String); fun edit(); fun estimate(); fun rate(kind: String, good: Boolean) }

fun hm(min: Int) = "%d:%02d".format(min / 60, min % 60)
private fun said(min: Int) = if (min < 60) "$min min" else "${min / 60} h ${min % 60} min"

/** A night's sleep: day arrows, the score in a ring, one piece of advice, the stages through the night, and the week. */
class SleepPage(activity: ComponentActivity, private val actions: SleepActions) {
    var dark by mutableStateOf(true); var day by mutableStateOf<SleepDay?>(null); private var rated by mutableStateOf<Pair<String, Boolean>?>(null); private var wide by mutableStateOf(false)
    val view = activity.glassView({ dark }) { day?.let { Page(it) } }

    @Composable private fun Page(d: SleepDay) = Column(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.s), Arrangement.spacedBy(Space.m)) {
        val p = LocalPalette.current; val n = d.night
        Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
            Arrow("‹", "The night before", if (d.first) null else ({ actions.move(-1) }))
            Row(Modifier.heightIn(min = Space.touch).semantics(mergeDescendants = true) { contentDescription = "${d.title}. Choose a day" }.glassClick(radius = Radius.row) { actions.pick() }.cheapGlass(p, p.metric(Tone.Sleep), Radius.row).padding(horizontal = Space.xl), verticalAlignment = Alignment.CenterVertically) {
                GlassText(d.title, Modifier.clearAndSetSemantics {}, Type.label, maxLines = 1); Spacer(Modifier.width(Space.s)); Image(painterResource(R.drawable.ic_calendar), null, Modifier.size(18.dp), colorFilter = ColorFilter.tint(p.text)) }
            Arrow("›", "The night after", if (d.today) null else ({ actions.move(1) }))
        }
        Ring(n)
        if (n == null) Missing(d) else { Advice(n); Duration(n); if (n.minutes.isNotEmpty()) Stages(n); Why(n) }
        Week(d)
        GlassCardCheap(Modifier.fillMaxWidth(), Tone.Sleep) { GlassText("Tonight you need", style = Type.label, color = p.textMuted); GlassText(d.tonight, style = Type.figure); GlassText(d.tonightWhy, style = Type.label, color = p.textMuted); Spacer(Modifier.height(Space.m)); GlassText(d.regular, style = Type.label) }
    }

    @Composable private fun Ring(n: SleepNight?) {
        val p = LocalPalette.current; val tone = p.metric(Tone.Sleep); val shrink = minOf(1f, 1.15f / LocalDensity.current.fontScale)
        Box(Modifier.fillMaxWidth().padding(vertical = Space.m), Alignment.Center) {
            GradientRing(n?.let { it.score / 100f }, Modifier.size(228.dp), listOf(p.metric(Tone.Steps), tone), 15.dp) {
                Column(Modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.ic_moon), null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(tone))
                    AnimatedCounter(n?.score?.toFloat(), style = Type.hero.copy(fontSize = 60.sp * shrink, lineHeight = 64.sp * shrink))
                    GlassText(n?.word ?: "No sleep recorded", style = Type.heading, align = TextAlign.Center)
                    if (n != null && n.estimate) GlassText("from estimated times", style = Type.small, color = p.textMuted)
                }
            }
        }
    }

    @Composable private fun Missing(d: SleepDay) = GlassCardCheap(Modifier.fillMaxWidth(), Tone.Sleep) {
        GlassText("Nothing for this night", style = Type.heading)
        GlassText("Wear a watch that shares its sleep, or add the times yourself." + if (d.canEstimate) " Your phone can also estimate them from when its screen was off." else "", color = LocalPalette.current.textMuted)
        Spacer(Modifier.height(Space.l)); GlassButton("Add this night", Modifier.fillMaxWidth()) { actions.edit() }
        if (d.canEstimate) { Spacer(Modifier.height(Space.s)); GlassButton("Estimate from phone", Modifier.fillMaxWidth(), main = false) { actions.estimate() } }
    }

    @Composable private fun Advice(n: SleepNight) = GlassCardCheap(Modifier.fillMaxWidth(), Tone.Goals) {
        val p = LocalPalette.current; val mine = rated?.takeIf { it.first == day?.key + n.adviceKind }?.second
        GlassText("Daily sleep insight", style = Type.heading); Spacer(Modifier.height(Space.s)); GlassText(n.advice, color = p.text)
        Spacer(Modifier.height(Space.s))
        Row(verticalAlignment = Alignment.CenterVertically) {
            for (good in listOf(false, true)) { val on = mine == good
                Box(Modifier.size(Space.touch).semantics { contentDescription = if (good) "Helpful" else "Not helpful"; selected = on }.glassClick(radius = Radius.row) { rated = day?.key + n.adviceKind to good; actions.rate(n.adviceKind, good) }, Alignment.Center) {
                    Box(Modifier.size(38.dp).background(if (on) p.pill else p.well, CircleShape).border(1.dp, p.borderTop.copy(alpha = .3f), CircleShape), Alignment.Center) { Image(painterResource(R.drawable.ic_thumb), null, Modifier.size(18.dp).graphicsLayer { rotationZ = if (good) 0f else 180f }, colorFilter = ColorFilter.tint(if (on) p.onPill else p.text)) } } }
            if (mine != null) GlassText(if (mine) "Thanks" else "You won't see this kind of tip for 30 days", Modifier.padding(start = Space.s), Type.small, p.textMuted)
        }
    }

    @Composable private fun Duration(n: SleepNight) = GlassCardCheap(Modifier.fillMaxWidth(), Tone.Sleep) {
        val p = LocalPalette.current; val clock = remember { SimpleDateFormat.getTimeInstance(DateFormat.SHORT) }
        Row(verticalAlignment = Alignment.CenterVertically) { GlassText("Sleep duration", Modifier.weight(1f), Type.heading); Icon(R.drawable.ic_edit, if (n.mine) "Change your times" else "Add your own times") { actions.edit() }; if (n.spans.isNotEmpty()) Icon(R.drawable.ic_expand, if (wide) "Smaller chart" else "Larger chart") { wide = !wide } }
        GlassText(hm(n.asleep), Modifier.semantics { contentDescription = said(n.asleep) }, Type.hero.copy(fontSize = 44.sp, lineHeight = 48.sp))
        GlassText("${clock.format(Date(n.start))} to ${clock.format(Date(n.end))}" + (if (n.inBed > n.asleep) " · ${said(n.inBed)} in bed" else ""), style = Type.label, color = p.textMuted)
        Spacer(Modifier.height(Space.m))
        if (n.spans.isNotEmpty()) Hypnogram(n, wide, clock) else GlassText(if (n.mine) "Times you entered. Stages need a watch." else if (n.estimate) "Times only: a phone can't measure stages." else "${n.source} shared this night without stages.", style = Type.label, color = p.textMuted)
        Spacer(Modifier.height(Space.s)); GlassText((if (n.mine) "Added by you" else "From ${n.source}") + if (n.estimate) " · estimate" else "", style = Type.small, color = p.textMuted)
    }

    /** Stages as blocks in four lanes. A finger on it reads the stage and time under it. */
    @Composable private fun Hypnogram(n: SleepNight, wide: Boolean, clock: DateFormat) {
        val p = LocalPalette.current; val still = LocalReducedMotion.current; val total = maxOf(1, n.spans.maxOf { it.from + it.minutes }); val height by animateDpAsState(if (wide) 260.dp else 148.dp, motion(Springs.settle()), label = "chart")
        val grow = remember(n) { Animatable(if (still) 1f else 0f) }; LaunchedEffect(n) { grow.animateTo(1f, Springs.reveal()) }; var at by remember(n) { mutableStateOf<Int?>(null) }
        val here = at?.let { m -> n.spans.firstOrNull { m >= it.from && m < it.from + it.minutes } }
        GlassText(if (here == null) "Touch the chart to read a moment" else "${here.stage.label} · ${clock.format(Date(n.start + here.from * 60000L))} to ${clock.format(Date(n.start + (here.from + here.minutes) * 60000L))} · ${here.minutes} min", style = Type.small, color = if (here == null) p.textMuted else p.text)
        Spacer(Modifier.height(Space.s))
        Row(Modifier.fillMaxWidth().height(height).semantics { contentDescription = "Sleep stages through the night: " + n.minutes.entries.joinToString { "${it.key.label} ${said(it.value)}" } }) {
            Column(Modifier.width(52.dp).fillMaxHeight().clearAndSetSemantics {}) { Stage.entries.forEach { Box(Modifier.weight(1f), Alignment.CenterStart) { GlassText(it.label, style = Type.small, color = p.textMuted, maxLines = 1) } } }
            Canvas(Modifier.weight(1f).fillMaxHeight()
                .pointerInput(n) { detectTapGestures { at = (it.x / size.width * total).roundToInt().coerceIn(0, total - 1) } }
                .pointerInput(n) { detectHorizontalDragGestures { c, _ -> c.consume(); at = (c.position.x / size.width * total).roundToInt().coerceIn(0, total - 1) } }) {
                val lane = size.height / 4; val gap = 4.dp.toPx(); val thin = 1.dp.toPx()
                for (i in 1..4) drawLine(p.track, Offset(0f, lane * i), Offset(size.width, lane * i), thin)
                var before: StageSpan? = null
                for (s in n.spans) { val x = size.width * s.from / total; val w = size.width * s.minutes / total; val edge = size.width * grow.value; if (x > edge) break
                    val y = lane * s.stage.ordinal; val c = p.metric(s.stage.tone); val b = before
                    // A thin line joins each stage to the next, so the order is easy to follow.
                    if (b != null && b.stage != s.stage) drawLine(p.textMuted.copy(alpha = .35f), Offset(x, lane * minOf(b.stage.ordinal, s.stage.ordinal) + lane / 2), Offset(x, lane * maxOf(b.stage.ordinal, s.stage.ordinal) + lane / 2), thin)
                    drawRoundRect(if (here == null || s === here) c else c.copy(alpha = .45f), Offset(x, y + gap), Size(minOf(w, edge - x).coerceAtLeast(1.5.dp.toPx()), lane - 2 * gap), CornerRadius(minOf(w / 2, 5.dp.toPx()))); before = s }
                at?.let { val x = size.width * it / total; drawLine(p.text, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx()) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 52.dp, top = Space.xs).clearAndSetSemantics {}, Arrangement.SpaceBetween) { for (i in 0..2) GlassText(clock.format(Date(n.start + total * 60000L * i / 2)), style = Type.small, color = p.textMuted) }
    }

    @Composable private fun Stages(n: SleepNight) = GlassCardCheap(Modifier.fillMaxWidth(), Tone.Steps) {
        val p = LocalPalette.current; val slept = n.minutes.filterKeys { it != Stage.Awake }.values.sum().coerceAtLeast(1)
        GlassText("Stages", style = Type.heading); GlassText("The outlined part of each bar is a typical night", style = Type.small, color = p.textMuted)
        for (s in listOf(Stage.Deep, Stage.Rem, Stage.Light, Stage.Awake)) { val m = n.minutes[s] ?: 0; val pct = m * 100f / slept
            Column(Modifier.padding(top = Space.m).semantics(mergeDescendants = true) { contentDescription = "${s.label}: ${said(m)}" + (s.typical?.let { ", ${pct.roundToInt()} percent, typical ${it.first} to ${it.last}" } ?: "") }) {
                Row(Modifier.clearAndSetSemantics {}) { GlassText(s.label, Modifier.weight(1f), Type.label); GlassText(said(m) + if (s.typical != null) "  ·  ${pct.roundToInt()}%" else "", style = Type.label, color = p.textMuted) }
                Canvas(Modifier.fillMaxWidth().padding(top = 6.dp).height(12.dp)) { val r = CornerRadius(size.height / 2); drawRoundRect(p.well, cornerRadius = r); if (m > 0) drawRoundRect(p.metric(s.tone), size = Size((size.width * pct / 100f).coerceIn(size.height, size.width), size.height), cornerRadius = r)
                    s.typical?.let { drawRoundRect(p.text.copy(alpha = .7f), Offset(size.width * it.first / 100f, 0f), Size(size.width * (it.last - it.first) / 100f, size.height), r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx())) } }
            } }
    }

    @Composable private fun Why(n: SleepNight) = GlassCardCheap(Modifier.fillMaxWidth(), Tone.Goals) {
        val p = LocalPalette.current; GlassText("What made the score", style = Type.heading)
        for (l in n.lines) Row(Modifier.fillMaxWidth().padding(top = Space.m).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = Space.m)) { GlassText(l.name, style = Type.label); GlassText(l.why, style = Type.small, color = p.textMuted) }; GlassText("${l.points}", style = Type.heading); GlassText(" / 100", style = Type.small, color = p.textMuted) }
        GlassText("Only what was measured counts. This is Kadamm's own score, not your watch's and not medical advice.", Modifier.padding(top = Space.m), Type.small, p.textMuted)
    }

    @Composable private fun Week(d: SleepDay) { if (d.week.count { it.steps != null } < 2) return
        GlassCardCheap(Modifier.fillMaxWidth(), Tone.Sleep, padding = Space.m) {
            val had = d.week.mapNotNull { it.steps }
            RoundedBarChart("Seven nights", d.week.map { Bar(it.letter, it.steps?.toFloat(), it.name + ", " + (it.steps?.let { m -> said(m.toInt()) } ?: "no sleep recorded")) }, d.week.indexOfFirst { it.key == d.key }, height = 130.dp, format = { hm(it.roundToInt()) }, arrows = false) { actions.go(d.week[it].key) }
            GlassText("Average ${said((had.sum() / had.size).toInt())} over ${had.size} nights", Modifier.fillMaxWidth(), Type.small, LocalPalette.current.textMuted, TextAlign.Center) } }

    @Composable private fun Icon(@DrawableRes icon: Int, label: String, go: () -> Unit) = Box(Modifier.size(Space.touch).semantics { contentDescription = label }.glassClick(radius = Radius.row, onClick = go), Alignment.Center) { Image(painterResource(icon), null, Modifier.size(20.dp).alpha(.9f), colorFilter = ColorFilter.tint(LocalPalette.current.text)) }
}
