package com.stride.run.glass

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.stride.run.R

/** Everything on Home that changes through the day. Null: not known, which shows as a dash and never as 0. */
data class HomeNow(
    val steps: Long? = null, val goal: Int = 10000, val source: String = "", val kcal: Long? = null, val km: Double? = null, val kmEstimated: Boolean = false,
    val brisk: Int = 0, val briskGoal: Int = 30, val kmGoal: Double = 5.0, val running: Boolean = false, val canAllow: Boolean = false)
/** One day of the week row or chart. [steps] null: nothing counted that day. */
data class WeekDay(val key: String, val letter: String, val name: String, val steps: Long?, val today: Boolean, val future: Boolean)
/** A tile of "Today at a glance". */
data class HomeStat @JvmOverloads constructor(@DrawableRes val icon: Int, val label: String, val value: Float?, val unit: String, val decimals: Int, val note: String, val tone: Tone, /** Shown instead of a number. */ val text: String? = null, /** The page a tap opens. */ val page: String? = null)

interface HomeActions { fun menu(); fun start(); fun share(); fun allowSteps(); fun day(key: String); fun open(page: String) }

/**
 * The top of Home. Three views, because setup cards (Android views) go between them and [hero] is what gets shared.
 * They're made once and kept, so a redraw of the page moves figures on from where they were.
 */
class HomeTop(private val activity: ComponentActivity, private val actions: HomeActions) {
    var dark by mutableStateOf(true)
    var now by mutableStateOf(HomeNow())
    var week by mutableStateOf<List<WeekDay>>(emptyList())
    var stats by mutableStateOf<List<HomeStat>>(emptyList())
    var greeting by mutableStateOf(""); var name by mutableStateOf(""); var date by mutableStateOf("")
    /** The profile picture with its backup mark, drawn by the old page code. */
    var avatar by mutableStateOf<View?>(null)
    var logo by mutableStateOf(R.drawable.ic_kadamm_logo_dark)
    /** The app version, as on every other page's header; touching it checks for updates. */
    var version by mutableStateOf("")

    val header = view { Header() }; val hero = view { Hero() }; val cards = view { Cards() }; val glance = view { Glance() }
    private fun view(content: @Composable () -> Unit) = activity.glassView({ dark }, content)

    @Composable private fun Header() = Row(Modifier.fillMaxWidth().padding(horizontal = Space.xl), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(Space.touch).semantics { contentDescription = "Kadamm menu" }.glassClick(radius = Space.l) { actions.menu() }, Alignment.Center) { Image(painterResource(logo), null, Modifier.size(42.dp)); if (Fresh.anyNew(Fresh.MENU)) FreshDot(Modifier.align(Alignment.TopEnd)) }
        Column(Modifier.weight(1f).padding(horizontal = Space.m)) {
            if (name.isEmpty()) GlassText(greeting, style = Type.title, maxLines = 1)
            else { GlassText(greeting, style = Type.label, color = LocalPalette.current.textMuted, maxLines = 1); GlassText(name, style = Type.title, maxLines = 1) }
        }
        if (version.isNotEmpty()) { val p = LocalPalette.current
            Box(Modifier.padding(end = Space.s).heightIn(min = Space.touch).semantics { contentDescription = "Version $version: check for updates" }.glassClick(radius = Space.l) { actions.open("Updates") }, Alignment.Center) {
                GlassText("v$version", Modifier.background(p.pill.copy(alpha = if (p.dark) .22f else .14f), CircleShape).padding(horizontal = 8.dp, vertical = 3.dp), Type.small, if (p.dark) p.pill else p.text, maxLines = 1) } }
        avatar?.let { a -> key(a) { AndroidView({ (a.parent as? ViewGroup)?.removeView(a); a }, Modifier.size(Space.touch)) } }
    }

    @Composable private fun Hero() {
        val p = LocalPalette.current; val n = now; val steps = n.steps; val done = steps != null && steps >= n.goal
        // Very large text would push the figure out of the ring.
        val shrink = minOf(1f, 1.15f / LocalDensity.current.fontScale); val figure = Type.hero.copy(fontSize = 56.sp * shrink, lineHeight = 60.sp * shrink)
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.l), horizontalAlignment = Alignment.CenterHorizontally) {
            GlassText(date, style = Type.label, color = p.textMuted); Spacer(Modifier.height(Space.l))
            GradientRing(steps?.let { it / n.goal.coerceAtLeast(1).toFloat() }, Modifier.size(248.dp), width = 15.dp) {
                Column(Modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.ic_walk), null, Modifier.size(26.dp), colorFilter = ColorFilter.tint(p.metric(Tone.Steps)))
                    AnimatedCounter(steps?.toFloat(), style = figure); GlassText("Steps today", style = Type.label); GlassText("of %,d".format(n.goal), style = Type.small, color = p.textMuted)
                }
            }
            Spacer(Modifier.height(Space.l)); GlassText(cheer(n), style = Type.heading, align = TextAlign.Center)
            GlassText(when { steps == null -> if (n.canAllow) "Kadamm can count with this phone's own sensor" else "Record a session or connect a step source"
                done -> if (steps!! > n.goal) "%,d beyond your goal".format(steps - n.goal) else "Today's goal is done"; else -> "%,d to go".format(n.goal - steps!!) }, style = Type.label, color = if (done) p.good else p.textMuted, align = TextAlign.Center)
        }
    }

    @Composable private fun Cards() {
        val p = LocalPalette.current; val n = now
        Column(Modifier.fillMaxWidth().padding(start = Space.xl, end = Space.xl, bottom = Space.l), Arrangement.spacedBy(Space.m)) {
            // Here and not under the ring, so it's never in the shared picture.
            if (n.canAllow) GlassButton("Allow step counting", Modifier.align(Alignment.CenterHorizontally), main = n.steps == null) { actions.allowSteps() }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                if (n.source.isNotEmpty()) Chip(R.drawable.ic_storage, n.source, "Step sources") { actions.open("Health") }
                if (n.steps != null) Chip(R.drawable.ic_share, "Share", "Share today") { actions.share() }
            }
            GlassCardCheap(Modifier.fillMaxWidth(), Tone.Steps, padding = Space.m) { Row(verticalAlignment = Alignment.CenterVertically) {
                week.forEachIndexed { i, d -> MiniRing(d.letter, if (d.today) n.steps else d.steps, n.goal, d.said(if (d.today) n.steps else d.steps), Modifier.weight(1f), d.today, d.future, i * 60L) { actions.day(d.key) } }
                Spacer(Modifier.width(Space.xs)); GoArrow("See the whole week") { actions.open("Week") }
            } }
            Pair2({ StatTile(R.drawable.ic_flame, "You burnt", n.kcal?.toFloat(), "kcal", Tone.Calories, it, note = "active only") }, { StatTile(R.drawable.ic_place, "Distance", n.km?.toFloat(), "km", Tone.Distance, it, 2, note = if (n.kmEstimated) "est. from steps" else "today") })
            val parts = listOf(Part(R.drawable.ic_walk, "Steps", Tone.Steps, (n.steps ?: 0) / n.goal.coerceAtLeast(1).toFloat(), "%,d left".format((n.goal - (n.steps ?: 0)).coerceAtLeast(0))),
                Part(R.drawable.ic_bolt, "Brisk walking", Tone.Calories, n.brisk / n.briskGoal.coerceAtLeast(1).toFloat(), "${n.brisk} of ${n.briskGoal} min"),
                Part(R.drawable.ic_place, "Distance", Tone.Distance, ((n.km ?: 0.0) / n.kmGoal.coerceAtLeast(.1)).toFloat(), "%.1f of %.1f km".format(n.km ?: 0.0, n.kmGoal)))
            val met = parts.count { it.share >= 1f }
            GlassCardCheap(Modifier.fillMaxWidth(), Tone.Goals, onClick = { actions.open("Goals") }, clickLabel = "Change your goals") {
                Row(verticalAlignment = Alignment.CenterVertically) { GlassText("Today's goals", Modifier.weight(1f), Type.heading); GlassText(if (met == 3) "All three met" else "$met of 3 met", style = Type.label, color = if (met > 0) p.good else p.textMuted) }
                Spacer(Modifier.height(Space.l))
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s)) { parts.forEachIndexed { i, g -> Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    val c = p.metric(if (g.share >= 1f) Tone.Goals else g.tone)
                    GradientRing(g.share, Modifier.size(68.dp), listOf(c, c), 6.dp, i * 90L) { Image(painterResource(if (g.share >= 1f) R.drawable.ic_check else g.icon), null, Modifier.size(26.dp), colorFilter = ColorFilter.tint(c)) }
                    GlassText(g.name, Modifier.padding(top = Space.s), Type.label, align = TextAlign.Center); GlassText(if (g.share >= 1f) "Done" else g.left, style = Type.small, color = p.textMuted, align = TextAlign.Center)
                } } }
            }
            GlassButton(if (n.running) "View live session" else "Start activity", Modifier.fillMaxWidth(), icon = if (n.running) R.drawable.ic_timer else R.drawable.ic_play) { actions.start() }
        }
    }
    private class Part(val icon: Int, val name: String, val tone: Tone, val share: Float, val left: String)

    @Composable private fun Glance() {
        if (stats.isEmpty()) return
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.l), Arrangement.spacedBy(Space.m)) {
            GlassText("Today at a glance", style = Type.heading)
            stats.chunked(2).forEach { r -> Pair2({ Stat(r[0], it) }, { if (r.size > 1) Stat(r[1], it) else Spacer(it) }) }
        }
    }
    @Composable private fun Stat(s: HomeStat, m: Modifier) = StatTile(s.icon, s.label, s.value, s.unit, s.tone, m, s.decimals, s.note, note = s.note, text = s.text, onClick = s.page?.let { { actions.open(it) } })

    companion object {
        /** One short line of praise or a nudge, only from what was really counted. */
        fun cheer(n: HomeNow): String { val s = n.steps ?: return "Let's get your steps counting"; val pct = s * 100 / n.goal.coerceAtLeast(1)
            return when { pct >= 150 -> "What a day!"; pct >= 100 -> "Well done!"; pct >= 80 -> "Nearly there!"; pct >= 50 -> "Over halfway!"; pct >= 10 -> "Good start!"; else -> "Every step counts" } }
    }
}

fun WeekDay.said(s: Long?) = "$name, " + if (future) "still to come" else if (s == null) "no steps counted" else "%,d steps".format(s)

/** Two tiles side by side, equally tall. */
@Composable fun Pair2(a: @Composable (Modifier) -> Unit, b: @Composable (Modifier) -> Unit) =
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(Space.m)) { a(Modifier.weight(1f).fillMaxHeight()); b(Modifier.weight(1f).fillMaxHeight()) }

/** Glass content for a page that's still an Android view. Kept alive while the page swaps its views, until the screen itself ends. */
fun ComponentActivity.glassView(dark: () -> Boolean, content: @Composable () -> Unit) = ComposeView(this).apply {
    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnLifecycleDestroyed(this@glassView)); setContent { GlassTheme(dark()) { content() } }
}
