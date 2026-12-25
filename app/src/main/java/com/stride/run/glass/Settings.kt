package com.stride.run.glass

import androidx.compose.foundation.layout.offset

import androidx.activity.ComponentActivity
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import java.util.function.Consumer
import java.util.function.IntConsumer

/** What a settings page holds, in order. Built in Java with the methods below and shown by [SettingsPage]. */
class SettingsForm(val page: String) {
    internal sealed class Item(val id: String)
    internal class Section(val title: String, val note: String?) : Item("s:$title")
    internal class Go(val icon: Int, val tone: Tone, val title: String, val sub: String?, val value: String?, val alert: Boolean, val go: Runnable) : Item("g:$title")
    internal class Toggle(val icon: Int, val tone: Tone, val title: String, val sub: String?, val on: Boolean, val enabled: Boolean, val set: Consumer<Boolean>) : Item("t:$title")
    internal class Choice(val icon: Int, val tone: Tone, val title: String, val sub: String?, val options: List<String>, val selected: Int, val set: IntConsumer) : Item("c:$title")
    internal class Need(val icon: Int, val tone: Tone, val title: String, val why: String, val action: String, val go: Runnable) : Item("n:$title")
    internal class Fact(val icon: Int, val tone: Tone, val title: String, val sub: String, val value: String, val good: Boolean) : Item("f:$title")
    internal class Ring(val done: Int, val of: Int, val title: String, val sub: String) : Item("ring")
    internal class Note(val text: String, val warn: Boolean) : Item("x:$text")
    internal class Act(val text: String, val main: Boolean, val go: Runnable) : Item("b:$text")
    internal val items = ArrayList<Item>()
    private fun add(i: Item) = apply { items.add(i) }
    fun addAll(f: SettingsForm) = apply { items.addAll(f.items) }
    @JvmOverloads fun section(title: String, note: String? = null) = add(Section(title, note))
    /** Opens something. [value]: its state now; with [alert] it needs a look. */
    @JvmOverloads fun go(@DrawableRes icon: Int, tone: Tone, title: String, sub: String?, value: String?, go: Runnable, alert: Boolean = false) = add(Go(icon, tone, title, sub, value, alert, go))
    @JvmOverloads fun toggle(@DrawableRes icon: Int, tone: Tone, title: String, sub: String?, on: Boolean, set: Consumer<Boolean>, enabled: Boolean = true) = add(Toggle(icon, tone, title, sub, on, enabled, set))
    /** One of a few values. [selected] is -1 when the value now isn't one of them. */
    fun choice(@DrawableRes icon: Int, tone: Tone, title: String, sub: String?, options: Array<String>, selected: Int, set: IntConsumer) = add(Choice(icon, tone, title, sub, options.toList(), selected, set))
    /** Something missing, why it matters and the button that fixes it. */
    fun need(@DrawableRes icon: Int, tone: Tone, title: String, why: String, action: String, go: Runnable) = add(Need(icon, tone, title, why, action, go))
    fun fact(@DrawableRes icon: Int, tone: Tone, title: String, sub: String, value: String, good: Boolean) = add(Fact(icon, tone, title, sub, value, good))
    fun ring(done: Int, of: Int, title: String, sub: String) = add(Ring(done, of, title, sub))
    @JvmOverloads fun note(text: String, warn: Boolean = false) = add(Note(text, warn))
    @JvmOverloads fun button(text: String, go: Runnable, main: Boolean = false) = add(Act(text, main, go))
}

/** Any page made of settings. Showing the same page again only changes what's different, so it keeps its place. */
class SettingsPage(activity: ComponentActivity) {
    var dark by mutableStateOf(true); private var form by mutableStateOf<SettingsForm?>(null)
    fun show(f: SettingsForm) { form = f }
    val view = activity.glassView({ dark }) { form?.let { f -> key(f.page) { Column(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.xs), Arrangement.spacedBy(10.dp)) { for (i in f.items) key(i.id) { val t = (i as? SettingsForm.Choice)?.title ?: (i as? SettingsForm.Go)?.title ?: (i as? SettingsForm.Toggle)?.title
            if (t != null && Fresh.rowNew(f.page, t)) Box { Show(i); FreshDot(Modifier.align(Alignment.TopStart).offset(4.dp, 4.dp)) } else Show(i) } } } } }
}

@Composable private fun Show(i: SettingsForm.Item) { val p = LocalPalette.current
    when (i) {
        is SettingsForm.Section -> SectionTitle(i.title, i.note)
        is SettingsForm.Go -> GlassSettingsRow(i.icon, i.title, subtitle = i.sub, tone = i.tone, onClick = i.go::run) {
            if (i.value != null) GlassText(i.value, style = Type.label, color = if (i.alert) p.warning else p.textMuted, maxLines = 1); Spacer(Modifier.width(Space.s)); Chevron(-90f) }
        is SettingsForm.Toggle -> GlassSettingsRow(i.icon, i.title, Modifier.semantics { stateDescription = if (i.on) "On" else "Off" }.graphicsLayer { alpha = if (i.enabled) 1f else .6f }, i.sub, i.tone, if (i.enabled) ({ i.set.accept(!i.on) }) else null, Role.Switch) { GlassSwitch(i.on) }
        is SettingsForm.Choice -> GlassChoiceRow(i.icon, i.title, i.options, i.selected, i.sub, i.tone) { i.set.accept(it) }
        is SettingsForm.Need -> GlassCardCheap(Modifier.fillMaxWidth(), i.tone, Radius.row, Space.l) {
            Row(verticalAlignment = Alignment.CenterVertically) { MetricIcon(i.icon, i.tone); Column(Modifier.weight(1f).padding(start = Space.m)) { GlassText(i.title, style = Type.label); GlassText(i.why, style = Type.small, color = p.textMuted) } }
            Spacer(Modifier.height(Space.m)); GlassButton(i.action, Modifier.fillMaxWidth().semantics { contentDescription = if (i.action.contains(i.title)) i.action else "${i.action}: ${i.title}" }) { i.go.run() } }
        is SettingsForm.Fact -> GlassSettingsRow(i.icon, i.title, Modifier.semantics(mergeDescendants = true) {}, i.sub, i.tone) { GlassText(i.value, style = Type.label, color = if (i.good) p.good else p.textMuted) }
        is SettingsForm.Ring -> GlassCardCheap(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Tone.Goals, padding = Space.l) { Row(verticalAlignment = Alignment.CenterVertically) {
            GradientRing(i.done / i.of.coerceAtLeast(1).toFloat(), Modifier.size(76.dp), width = 7.dp) { GlassText("${i.done}/${i.of}", style = Type.heading) }
            Column(Modifier.weight(1f).padding(start = Space.l)) { GlassText(i.title, style = Type.heading); GlassText(i.sub, style = Type.label, color = p.textMuted) } } }
        is SettingsForm.Note -> GlassText(i.text, Modifier.padding(horizontal = Space.m), Type.small, if (i.warn) p.warning else p.textMuted)
        is SettingsForm.Act -> GlassButton(i.text, Modifier.fillMaxWidth(), main = i.main) { i.go.run() }
    }
}

@Composable fun SectionTitle(title: String, note: String? = null) { val p = LocalPalette.current
    Column(Modifier.padding(start = Space.m, end = Space.m, top = Space.m)) { GlassText(title, Modifier.semantics { heading() }, Type.heading); if (note != null) GlassText(note, style = Type.small, color = p.textMuted) } }

/** A small solid triangle: 0° points down, -90° to the side. */
@Composable fun Chevron(turn: Float) { val p = LocalPalette.current; val c = p.textMuted
    Box(Modifier.size(9.dp, 6.dp).graphicsLayer { rotationZ = turn }.drawWithCache { val t = Path().apply { lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }; onDrawBehind { drawPath(t, c) } }) }

/** Content that opens and closes in place. */
@Composable fun ColumnScope.Unfold(open: Boolean, content: @Composable ColumnScope.() -> Unit) =
    AnimatedVisibility(open, enter = expandVertically(motion(Springs.settle())) + fadeIn(motion(Springs.settle())), exit = shrinkVertically(motion(Springs.settle())) + fadeOut(motion(Springs.settle()))) { Column(content = content) }

/** A settings capsule whose value is a solid chip; touching the row opens its choices below, inside the same glass. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun GlassChoiceRow(@DrawableRes icon: Int, title: String, options: List<String>, selected: Int, subtitle: String? = null, tone: Tone = Tone.Neutral, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current; key(p) { // a theme change mid-animation would leave the arrow turned
    var open by remember { mutableStateOf(false) }; val turn by animateFloatAsState(if (open) 180f else 0f, motion(Springs.lively()), label = "arrow"); val now = options.getOrNull(selected) ?: "Choose"
    Column(Modifier.fillMaxWidth().cheapGlass(p, p.metric(tone), Radius.row)) {
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "$title: $now"; stateDescription = if (open) "Choices shown" else "Choices hidden" }.glassClick(radius = Radius.row) { open = !open }.heightIn(min = 60.dp).padding(horizontal = Space.m, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
            MetricIcon(icon, tone); Column(Modifier.weight(1f).padding(horizontal = Space.m)) { GlassText(title, style = Type.label); if (subtitle != null) GlassText(subtitle, style = Type.small, color = p.textMuted) }
            Row(Modifier.background(p.pill, CircleShape).padding(horizontal = Space.m, vertical = Space.s).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
                GlassText(now, style = Type.label, color = p.pillIcon[0], maxLines = 1); Spacer(Modifier.width(6.dp)); Box(Modifier.size(9.dp, 6.dp).graphicsLayer { rotationZ = turn }.drawWithCache { val t = Path().apply { lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }; onDrawBehind { drawPath(t, p.pillIcon[0]) } }) }
        }
        Unfold(open) { FlowRow(Modifier.padding(start = Space.m, end = Space.m, bottom = Space.s), Arrangement.spacedBy(6.dp)) { options.forEachIndexed { n, o -> val on = n == selected
            Box(Modifier.heightIn(min = Space.touch).semantics { stateDescription = if (on) "Selected" else "Not selected" }.glassClick(role = Role.RadioButton, radius = Radius.row) { open = false; if (!on) onSelect(n) }, Alignment.Center) {
                GlassText(o, Modifier.background(if (on) p.pill else p.well, CircleShape).padding(horizontal = Space.l, vertical = Space.s), Type.label, if (on) p.onPill else p.text) } } } }
    }}
}
