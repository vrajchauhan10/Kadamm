package com.stride.run.glass

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stride.run.R
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.HazeState

/**
 * Developer check, opened only from adb: every glass component, with sample figures that are labelled as such.
 * adb shell am start -n com.stride.run/.glass.GalleryActivity --ez dark true --ez blur true --es show sheet|dialog
 */
class GalleryActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state); val dark = intent.getBooleanExtra("dark", true); val clear = android.graphics.Color.TRANSPARENT; val bars = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear); enableEdgeToEdge(bars, bars)
        setContent { GlassTheme(dark, intent.getBooleanExtra("blur", true)) {
            val haze = remember { HazeState() }; val scroll = rememberScrollState(); var tab by remember { mutableIntStateOf(0) }; var day by remember { mutableIntStateOf(2) }; var unit by remember { mutableStateOf("km") }; var on by remember { mutableStateOf(true) }
            var open by remember { mutableStateOf(intent.getStringExtra("show") ?: "") }; val p = LocalPalette.current; val week = listOf(8200L, 10400L, 6100L, null, 12050L, 900L, null); val names = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().hazeSource(haze)) {
                    AnimatedBackground { scroll.value.toFloat() }
                    Column(Modifier.fillMaxSize().verticalScroll(scroll).statusBarsPadding().padding(Space.xl).padding(bottom = 110.dp), Arrangement.spacedBy(Space.l)) {
                        GlassText("SAMPLE FIGURES", style = Type.small, color = p.textMuted); Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { AnimatedCounter(6100f); GlassText("Steps today", color = p.textMuted); GlassText("Well on your way", style = Type.heading) }
                        GlassCardCheap(Modifier.fillMaxWidth(), Tone.Steps, padding = Space.m) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { week.forEachIndexed { i, s -> MiniRing(names[i].take(1), s, 10000, "${names[i]}, ${s ?: "no"} steps", Modifier.weight(1f), i == day, i == 6, i * 60L) { day = i } }; GoArrow("See the whole week") {} } }
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) { StatTile(R.drawable.ic_flame, "Calories", 312f, "kcal", Tone.Calories, Modifier.weight(1f)) {}; StatTile(R.drawable.ic_place, "Distance", 4.2f, "km", Tone.Distance, Modifier.weight(1f), 1) {} }
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) { StatTile(R.drawable.ic_heart, "Heart rate", 64f, "bpm", Tone.Heart, Modifier.weight(1f)); StatTile(R.drawable.ic_timer, "Sleep", null, "h", Tone.Sleep, Modifier.weight(1f)) }
                        GlassCardCheap(Modifier.fillMaxWidth(), Tone.Goals) { RoundedBarChart("This week", week.mapIndexed { i, s -> Bar(names[i].take(1), s?.toFloat(), "${names[i]}, ${s ?: "no"} steps") }, day, onBefore = {}) { day = it } }
                        GlassCardCheap(Modifier.fillMaxWidth(), Tone.Goals) { Row(verticalAlignment = Alignment.CenterVertically) { GradientRing(.61f, Modifier.size(120.dp)) { GlassText("61%", style = Type.figure) }; Spacer(Modifier.size(Space.xl)); GradientRing(null, Modifier.size(80.dp), width = 9.dp) { GlassText("–") } } }
                        GlassSettingsRow(R.drawable.ic_ruler, "Distance", subtitle = "Used on every screen", tone = Tone.Distance) { UnitChip("Distance unit", listOf("km", "mi"), unit) { unit = it } }
                        GlassSettingsRow(R.drawable.ic_bell, "Reminders", tone = Tone.Water, onClick = { on = !on }) { GlassSwitch(on) }
                        GlassCardCheap(Modifier.fillMaxWidth()) { ShimmerPlaceholder(Modifier.size(120.dp, 18.dp)); Spacer(Modifier.height(Space.m)); ShimmerPlaceholder(Modifier.fillMaxWidth().height(44.dp)) }
                        GlassButton("Open sheet", Modifier.fillMaxWidth()) { open = "sheet" }; GlassButton("Open dialog", Modifier.fillMaxWidth(), main = false) { open = "dialog" }
                    }
                }
                GlassDockBlur(listOf(DockTab("Home", R.drawable.ic_home), DockTab("History", R.drawable.ic_calendar), DockTab("Profile", R.drawable.ic_person)), tab, haze, Modifier.align(Alignment.BottomCenter)) { tab = it }
                GlassSheet(open == "sheet", "Sample sheet", haze, { open = "" }) { GlassText("The page behind is really blurred.", color = p.textMuted); Spacer(Modifier.height(Space.l)); GlassButton("Done", Modifier.fillMaxWidth()) { open = "" } }
                GlassDialog(open == "dialog", "Delete this sample?", "Nothing is deleted: this page only shows the design.", "Delete", haze, danger = true, onConfirm = { open = "" }) { open = "" }
            }
        } }
    }
}
