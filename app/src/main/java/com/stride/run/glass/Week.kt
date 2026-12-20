package com.stride.run.glass

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.stride.run.R

/** One Monday-to-Sunday week. [km] holds each day's distance, null where there's none. */
class WeekData(val title: String, val days: List<WeekDay>, val km: List<Double?>, /** How many sessions each day has. */ val sessions: List<Int>, val goal: Int, val first: Boolean, val last: Boolean) {
    val counted = days.mapNotNull { it.steps }; val total = counted.sum()
    /** Finished days only: today is still counting. */
    val average = days.filter { !it.today && it.steps != null }.map { it.steps!! }.let { if (it.isEmpty()) null else it.sum() / it.size }
    val met = counted.count { goal > 0 && it >= goal }
}
interface WeekActions { /** [by]: -1 the week before, 1 the week after. */ fun move(by: Int); fun day(key: String) }

/** The steps of a week as a chart with arrows, the week's figures, and the chosen day. */
class WeekPage(activity: ComponentActivity, actions: WeekActions) {
    var dark by mutableStateOf(true); private var data by mutableStateOf<WeekData?>(null); private var chosen by mutableIntStateOf(0)
    /** [day]: the day to choose, or null to keep the chosen one (today, or the last day with steps, in another week). */
    fun show(w: WeekData, day: String?) { val at = w.days.indexOfFirst { it.key == day }; if (at >= 0) chosen = at else if (w.days[0].key != data?.days?.get(0)?.key) chosen = w.days.indexOfFirst { it.today }.takeIf { it >= 0 } ?: w.days.indexOfLast { it.steps != null }.coerceAtLeast(0); data = w }
    val view = activity.glassView({ dark }) { data?.let { w -> val d = w.days[chosen]
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.m), Arrangement.spacedBy(Space.m)) {
            GlassCardCheap(Modifier.fillMaxWidth(), Tone.Steps, padding = Space.m) {
                RoundedBarChart(w.title, w.days.map { Bar(it.letter, it.steps?.toFloat(), it.said(it.steps)) }, chosen, onBefore = if (w.first) null else ({ actions.move(-1) }), onAfter = if (w.last) null else ({ actions.move(1) })) { if (!w.days[it].future) chosen = it }
            }
            GlassCardCheap(Modifier.fillMaxWidth(), Tone.Goals) {
                val p = LocalPalette.current; val done = d.steps != null && d.steps >= w.goal
                GlassText(d.name, style = Type.heading)
                GlassText(if (d.steps == null) "No steps counted" else "%,d steps".format(d.steps) + (w.km[chosen]?.let { " · %.2f km".format(it) } ?: ""), style = Type.body)
                if (d.steps != null) GlassText(if (done) "Goal reached" else "%d%% of your %,d goal".format(d.steps * 100 / w.goal.coerceAtLeast(1), w.goal), style = Type.label, color = if (done) p.good else p.textMuted)
                if (w.sessions[chosen] > 0) { Spacer(Modifier.height(Space.m)); GlassButton(if (w.sessions[chosen] == 1) "See its session" else "See its ${w.sessions[chosen]} sessions", Modifier.fillMaxWidth(), main = false) { actions.day(d.key) } }
            }
            Pair2({ StatTile(R.drawable.ic_walk, "Total", if (w.counted.isEmpty()) null else w.total.toFloat(), "steps", Tone.Steps, it, note = "this week") }, { StatTile(R.drawable.ic_chart, "Daily average", w.average?.toFloat(), "steps", Tone.Water, it, note = "finished days") })
            Pair2({ StatTile(R.drawable.ic_flag, "Goals reached", if (w.counted.isEmpty()) null else w.met.toFloat(), "of 7 days", Tone.Goals, it) }, { StatTile(R.drawable.ic_place, "Distance", w.km.filterNotNull().takeIf { k -> k.isNotEmpty() }?.sum()?.toFloat(), "km", Tone.Distance, it, 1, note = "partly est. from steps") })
        }
    } }
}
