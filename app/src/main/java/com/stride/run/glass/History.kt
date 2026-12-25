package com.stride.run.glass

import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stride.run.R

/** One day of the month. [steps] is null without data; [future] days can't be chosen. */
class CalDay(val n: Int, val key: String, val steps: Long?, val sessions: Int, val future: Boolean, val today: Boolean, val said: String)
/** The chosen day's figures. [steps] null: no data. */
class ChosenDay(val key: String, val name: String, val steps: Long?, val km: Double, val active: String, val kcal: Long, val sessions: Int, val today: Boolean)
/** A month: totals, each day, and the chosen day. [offset]: the column (Monday 0) of the 1st. */
class MonthData(val title: String, val first: Boolean, val last: Boolean, val steps: Long, val goalDays: Int, val activeDays: Int, val km: Double, val days: List<CalDay>, val offset: Int, val goal: Int,
                val streak: Int, val best: Int, val chain: Int, val chosen: ChosenDay)
interface HistoryActions { /** [by]: -1 the month before, 1 the month after. */ fun move(by: Int); fun choose(key: String); fun share(); fun sessions(key: String) }

/** History: the month's totals, its days as bars and as a calendar where goal days link into streaks, and the chosen day. */
class HistoryPage(activity: ComponentActivity, private val actions: HistoryActions) {
    var dark by mutableStateOf(true); private var data by mutableStateOf<MonthData?>(null)
    fun show(m: MonthData) { data = m }
    val view = activity.glassView({ dark }) { data?.let { m -> Month(m) } }

    @Composable private fun Month(m: MonthData) { val p = LocalPalette.current
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.m), Arrangement.spacedBy(Space.m)) {
            GlassCardCheap(Modifier.fillMaxWidth(), Tone.Steps, padding = Space.l) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Arrow("‹", "Previous month", if (m.first) null else ({ actions.move(-1) })); GlassText(m.title, Modifier.weight(1f), Type.heading, align = TextAlign.Center, maxLines = 1); Arrow("›", "Next month", if (m.last) null else ({ actions.move(1) }))
                }
                Spacer(Modifier.height(Space.s))
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedCounter(if (m.activeDays == 0) null else m.steps.toFloat(), style = Type.hero)
                    GlassText(if (m.activeDays == 0) "No steps counted this month" else "steps this month", style = Type.label, color = p.textMuted)
                }
                Spacer(Modifier.height(Space.l))
                Row(Modifier.fillMaxWidth()) {
                    Figure("Goal days", if (m.activeDays == 0) "–" else "${m.goalDays} of ${m.activeDays}", Modifier.weight(1f))
                    Figure("Daily average", if (m.activeDays == 0) "–" else "%,d".format(m.steps / m.activeDays), Modifier.weight(1f))
                    Figure("Distance", if (m.km <= 0) "–" else "%.1f km".format(m.km), Modifier.weight(1f))
                }
                if (m.days.count { !it.future } >= 2) { Spacer(Modifier.height(Space.l)); MonthBars(m) }
            }
            GlassCardCheap(Modifier.fillMaxWidth(), Tone.Goals, padding = Space.l) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    GlassText("Calendar", Modifier.weight(1f), Type.heading)
                    Box(Modifier.size(Space.touch).semantics { contentDescription = "Share your month" }.glassClick(radius = Radius.row) { actions.share() }, Alignment.Center) {
                        Image(painterResource(R.drawable.ic_share), null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(p.text)) }
                }
                Row(Modifier.fillMaxWidth()) { for (d in listOf("M", "T", "W", "T", "F", "S", "S")) GlassText(d, Modifier.weight(1f).clearAndSetSemantics {}, Type.small, p.textMuted, align = TextAlign.Center) }
                Spacer(Modifier.height(Space.xs))
                val weeks = (m.offset + m.days.size + 6) / 7
                for (w in 0 until weeks) Row(Modifier.fillMaxWidth()) { for (c in 0 until 7) { val i = w * 7 + c - m.offset
                    if (i !in m.days.indices) Spacer(Modifier.weight(1f).height(52.dp))
                    else { val d = m.days[i]; val hit = (d.steps ?: 0) >= m.goal
                        val left = hit && c > 0 && i > 0 && (m.days[i - 1].steps ?: 0) >= m.goal; val right = hit && c < 6 && i < m.days.lastIndex && !m.days[i + 1].future && (m.days[i + 1].steps ?: 0) >= m.goal
                        DayCell(d, m.goal, d.key == m.chosen.key, left, right, Modifier.weight(1f)) }
                } }
                Spacer(Modifier.height(Space.s))
                GlassText(if (m.streak > 0) "Streak ${m.streak} ${if (m.streak == 1) "day" else "days"} · best ${m.best} · this month's longest ${m.chain}" else "Best streak ${m.best} · this month's longest ${m.chain}", style = Type.small, color = p.textMuted)
            }
            Chosen(m)
        }
    }

    @Composable private fun Figure(label: String, value: String, modifier: Modifier) { val p = LocalPalette.current
        Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
            GlassText(value, style = Type.label.copy(fontWeight = FontWeight.SemiBold), maxLines = 1); GlassText(label, style = Type.small, color = p.textMuted, maxLines = 1) }
    }

    /** The month's days as thin bars against the goal line; touching one chooses it. */
    @Composable private fun MonthBars(m: MonthData) { val p = LocalPalette.current; val shown = m.days.filter { !it.future }
        val top = maxOf(m.goal.toLong(), shown.maxOf { it.steps ?: 0 }).coerceAtLeast(1).toFloat(); val good = p.good; val accent = p.metric(Tone.Steps)
        Canvas(Modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = "Steps for each day of ${m.title}. Days above the line reached your goal." }
            .pointerInput(m) { detectTapGestures { at -> val slot = size.width / m.days.size.toFloat(); val i = (at.x / slot).toInt().coerceIn(0, m.days.lastIndex); if (!m.days[i].future) actions.choose(m.days[i].key) } }) {
            val slot = size.width / m.days.size; val w = (slot * .56f).coerceAtMost(10.dp.toPx()); val gy = size.height * (1 - m.goal / top)
            drawLine(p.textMuted, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
            m.days.forEachIndexed { i, d -> if (d.future) return@forEachIndexed; val x = i * slot + (slot - w) / 2; val v = (d.steps ?: 0).toFloat()
                if (d.steps == null) { drawCircle(p.track, w / 3, Offset(x + w / 2, size.height - w / 2)); return@forEachIndexed }
                val h = (size.height * v / top).coerceAtLeast(w); val on = d.key == m.chosen.key
                drawRoundRect(if (on) Brush.verticalGradient(p.barSelected) else Brush.verticalGradient(listOf(if (v >= m.goal) good else accent.copy(alpha = .55f), if (v >= m.goal) good.copy(alpha = .7f) else accent.copy(alpha = .35f))),
                    Offset(x, size.height - h), Size(w, h), CornerRadius(w / 2)) }
        }
    }

    /** A day: its number in a ring of its progress. Goal days are filled, and join their neighbours into a streak. */
    @Composable private fun DayCell(d: CalDay, goal: Int, chosen: Boolean, left: Boolean, right: Boolean, modifier: Modifier) { val p = LocalPalette.current
        val f = ((d.steps ?: 0).toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f); val hit = f >= 1f; val accent = p.metric(Tone.Steps); val good = p.good
        Box(modifier.height(52.dp).semantics(mergeDescendants = true) { contentDescription = d.said; selected = chosen }.glassClick(role = Role.Tab, enabled = !d.future, radius = Radius.row) { actions.choose(d.key) }, Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) { val r = minOf(size.width, size.height) / 2 - 5.dp.toPx(); val c = center; val chain = good.copy(alpha = if (p.dark) .22f else .18f)
                // One shape for the circle and its links, drawn once, so the see-through fill never doubles up where they meet.
                if (hit) { val band = Path().apply { addOval(Rect(c, r)); if (left) addRect(Rect(0f, c.y - r, c.x, c.y + r)); if (right) addRect(Rect(c.x, c.y - r, size.width, c.y + r)) }
                    val one = Path(); one.op(Path().apply { addOval(Rect(c, r)) }, band, PathOperation.Union); drawPath(one, chain) }
                else if (!d.future) { drawCircle(p.track, r, style = Stroke(2.5.dp.toPx()))
                    if (f > 0f) drawArc(accent, -90f, 360f * f, false, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)) }
                if (chosen) drawCircle(p.text, r + 3.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                if (d.sessions > 0) drawCircle(if (hit) good else accent, 2.dp.toPx(), Offset(c.x, c.y + r - 6.dp.toPx()))
            }
            GlassText("${d.n}", style = if (d.today) Type.label.copy(fontWeight = FontWeight.Bold) else Type.small, color = if (d.future) p.textMuted.copy(alpha = .5f) else if (d.today) accent else p.text)
        }
    }

    @Composable private fun Chosen(m: MonthData) { val p = LocalPalette.current; val d = m.chosen
        GlassCardCheap(Modifier.fillMaxWidth(), Tone.Steps) {
            Row(verticalAlignment = Alignment.CenterVertically) { GlassText(d.name, Modifier.weight(1f), Type.heading)
                if (d.today) GlassText("TODAY", Modifier.background(p.metric(Tone.Steps).copy(alpha = .18f), CircleShape).padding(horizontal = Space.s, vertical = 2.dp), Type.small, p.metric(Tone.Steps)) }
            Spacer(Modifier.height(Space.s))
            Row(verticalAlignment = Alignment.Bottom) { GlassText(d.steps?.let { "%,d".format(it) } ?: "–", style = Type.figure)
                GlassText(if (d.steps == null) "  no step data" else "  of %,d steps · %d%%".format(m.goal, d.steps * 100 / m.goal.coerceAtLeast(1)), Modifier.padding(bottom = 4.dp), Type.small, p.textMuted) }
            val f = ((d.steps ?: 0).toFloat() / m.goal.coerceAtLeast(1)).coerceIn(0f, 1f)
            Box(Modifier.padding(vertical = Space.m).fillMaxWidth().height(8.dp).background(p.track, RoundedCornerShape(4.dp))) {
                if (f > 0f) Box(Modifier.fillMaxWidth(f).height(8.dp).background(Brush.horizontalGradient(p.barSelected), RoundedCornerShape(4.dp))) }
            Row(Modifier.fillMaxWidth()) {
                Figure("Distance", if (d.km > 0) "%.2f km".format(d.km) else "–", Modifier.weight(1f)); Figure("Active", d.active, Modifier.weight(1f))
                Figure("Session kcal", if (d.kcal > 0) "${d.kcal}" else "–", Modifier.weight(1f)); Figure("Sessions", "${d.sessions}", Modifier.weight(1f))
            }
            if (d.sessions > 0) { Spacer(Modifier.height(Space.m)); GlassButton(if (d.sessions == 1) "See its session" else "See its ${d.sessions} sessions", Modifier.fillMaxWidth(), main = false) { actions.sessions(d.key) } }
        }
    }
}
