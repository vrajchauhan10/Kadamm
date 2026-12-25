package com.stride.run.glass

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stride.run.R

/** One row of Profile's list. [key] is what [ProfileActions.link] gets, and the name the "new" dots go by. */
class ProfileLink(val key: String, @DrawableRes val icon: Int, val title: String, val sub: String, val tone: Tone, val fresh: Boolean = false, val alert: Boolean = false)
class ProfileGroup(val title: String, val links: List<ProfileLink>)

/** Who you are and your lifetime figures. Null [email]: a guest. [photo] null shows the initials. */
class ProfileData(
    val name: String, val email: String?, val memberSince: String?, val photo: Bitmap?, val initials: String, val signUp: String,
    val backup: String, val backupOk: Boolean,
    val streak: Int, val badges: Int, val exploredKm: Double,
    val steps: Long, val daysCounted: Int, val sessions: Int, val km: Double, val movingMs: Long,
)

interface ProfileActions { fun photo(); fun name(); fun backup(); fun signIn(); fun link(key: String) }

/**
 * Profile: [top] (you and your lifetime figures) and [links] (everything else, grouped), two views because the
 * watch, fitness and records cards (still Android views) go between them.
 */
class ProfilePage(activity: ComponentActivity, private val actions: ProfileActions) {
    var dark by mutableStateOf(true); var data by mutableStateOf<ProfileData?>(null); var groups by mutableStateOf<List<ProfileGroup>>(emptyList())
    val top = activity.glassView({ dark }) { data?.let { Top(it) } }
    val links = activity.glassView({ dark }) { Links(groups) }

    @Composable private fun Top(d: ProfileData) = Column(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.s), Arrangement.spacedBy(Space.m)) {
        val p = LocalPalette.current
        GlassCardCheap(Modifier.fillMaxWidth(), Tone.Steps, padding = Space.xl) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(d)
                Spacer(Modifier.height(Space.m))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassText(d.name, Modifier.weight(1f, fill = false), Type.title, align = TextAlign.Center, maxLines = 2)
                    if (d.email != null) Box(Modifier.size(Space.touch).glassClick("Edit name", radius = Radius.row) { actions.name() }, Alignment.Center) {
                        Image(painterResource(R.drawable.ic_edit), null, Modifier.size(18.dp), colorFilter = ColorFilter.tint(p.textMuted)) }
                }
                GlassText(d.email ?: "Guest · sign in to put your name on your activity", style = Type.label, color = p.textMuted, align = TextAlign.Center)
                if (d.memberSince != null) GlassText(d.memberSince, style = Type.small, color = p.textMuted, align = TextAlign.Center)
                Spacer(Modifier.height(Space.m))
                // The backup, as a capsule: green with a tick when everything is in Google, amber when it isn't.
                val tint = if (d.backupOk) p.good else p.warning
                Box(Modifier.heightIn(min = Space.touch).semantics(mergeDescendants = true) { contentDescription = "${d.backup}. Open Storage and backup" }.glassClick(radius = Radius.row) { actions.backup() }, Alignment.Center) {
                    Row(Modifier.background(tint.copy(alpha = if (p.dark) .16f else .12f), CircleShape).border(1.dp, tint.copy(alpha = .45f), CircleShape).padding(horizontal = Space.m, vertical = 7.dp).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(if (d.backupOk) R.drawable.ic_check else R.drawable.ic_storage), null, Modifier.size(16.dp), colorFilter = ColorFilter.tint(tint))
                        Spacer(Modifier.width(6.dp)); GlassText(d.backup, style = Type.small, color = tint, maxLines = 1) } }
                Spacer(Modifier.height(Space.m))
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(Space.s)) {
                    Badge(R.drawable.ic_flame, Tone.Calories, d.streak.toString(), "day streak", Modifier.weight(1f)) { actions.link("Streak") }
                    Badge(R.drawable.ic_trophy, Tone.Goals, d.badges.toString(), if (d.badges == 1) "badge" else "badges", Modifier.weight(1f)) { actions.link("Achievements") }
                    Badge(R.drawable.ic_place, Tone.Distance, "%.1f".format(d.exploredKm), "km explored", Modifier.weight(1f)) { actions.link("Places") }
                }
                if (d.email == null) { Spacer(Modifier.height(Space.l)); GlassButton(d.signUp, Modifier.fillMaxWidth()) { actions.signIn() } }
            }
        }
        SectionTitle("All time")
        GlassCardCheap(Modifier.fillMaxWidth(), Tone.Water, padding = Space.l) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                Figure(R.drawable.ic_walk, Tone.Steps, "Steps", if (d.steps >= 100_000) "%.0fk".format(d.steps / 1000.0) else "%,d".format(d.steps), if (d.daysCounted == 1) "1 day counted" else "${d.daysCounted} days counted", Modifier.weight(1f))
                Divider(); Figure(R.drawable.ic_run, Tone.Heart, "Sessions", d.sessions.toString(), "recorded", Modifier.weight(1f))
            }
            Box(Modifier.fillMaxWidth().padding(vertical = Space.m).height(1.dp).background(p.track))
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                Figure(R.drawable.ic_place, Tone.Distance, "Distance", "%.1f".format(d.km), "km in sessions", Modifier.weight(1f))
                Divider(); Figure(R.drawable.ic_timer, Tone.Goals, "Moving time", "%d:%02d".format(d.movingMs / 3_600_000, (d.movingMs / 60_000) % 60), "hours in sessions", Modifier.weight(1f))
            }
        }
    }

    /** The photo (or initials) inside a ring in the style's colours, with a camera badge to change it. */
    @Composable private fun Avatar(d: ProfileData) { val p = LocalPalette.current
        Box(Modifier.size(112.dp)) {
            Box(Modifier.fillMaxSize().background(Brush.sweepGradient(listOf(p.metric(Tone.Steps), p.metric(Tone.Water), p.metric(Tone.Distance), p.metric(Tone.Steps))), CircleShape).padding(4.dp)
                .background(p.well, CircleShape).padding(3.dp).clip(CircleShape)
                .then(if (d.email != null) Modifier.glassClick("Change profile photo", radius = 56.dp) { actions.photo() } else Modifier), Alignment.Center) {
                if (d.photo != null) Image(d.photo.asImageBitmap(), "Profile photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Box(Modifier.fillMaxSize().background(Brush.linearGradient(p.pillIcon), CircleShape), Alignment.Center) { GlassText(d.initials, style = Type.title, color = androidx.compose.ui.graphics.Color.White) }
            }
            if (d.email != null) Box(Modifier.align(Alignment.BottomEnd).offset(2.dp, 2.dp).size(36.dp).background(p.pill, CircleShape).border(3.dp, p.well, CircleShape).clearAndSetSemantics {}, Alignment.Center) {
                Image(painterResource(R.drawable.ic_camera), null, Modifier.size(17.dp), colorFilter = ColorFilter.tint(p.onPill)) }
        }
    }

    @Composable private fun Badge(@DrawableRes icon: Int, tone: Tone, value: String, label: String, modifier: Modifier, go: () -> Unit) { val p = LocalPalette.current
        Column(modifier.fillMaxHeight().semantics(mergeDescendants = true) { contentDescription = "$value $label" }.glassClick(radius = Radius.tile, onClick = go).background(p.well.copy(alpha = if (p.dark) .55f else .7f), androidx.compose.foundation.shape.RoundedCornerShape(Radius.tile))
            .border(1.dp, p.metric(tone).copy(alpha = .30f), androidx.compose.foundation.shape.RoundedCornerShape(Radius.tile)).padding(vertical = Space.m, horizontal = Space.s), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(icon), null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(p.metric(tone)))
            Spacer(Modifier.height(Space.xs)); GlassText(value, style = Type.heading, maxLines = 1); GlassText(label, style = Type.small, color = p.textMuted, align = TextAlign.Center, maxLines = 2)
        }
    }

    @Composable private fun Figure(@DrawableRes icon: Int, tone: Tone, label: String, value: String, note: String, modifier: Modifier) { val p = LocalPalette.current
        Column(modifier.semantics(mergeDescendants = true) {}.padding(horizontal = Space.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Image(painterResource(icon), null, Modifier.size(16.dp), colorFilter = ColorFilter.tint(p.metric(tone))); Spacer(Modifier.width(6.dp)); GlassText(label, style = Type.small, color = p.textMuted, maxLines = 1) }
            GlassText(value, style = Type.figure, maxLines = 1); GlassText(note, style = Type.small, color = p.textMuted, maxLines = 1)
        }
    }
    @Composable private fun Divider() = Box(Modifier.width(1.dp).fillMaxHeight().background(LocalPalette.current.track))

    @Composable private fun Links(gs: List<ProfileGroup>) = Column(Modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.s), Arrangement.spacedBy(Space.s)) {
        val p = LocalPalette.current
        gs.forEach { g ->
            Spacer(Modifier.height(Space.xs)); SectionTitle(g.title)
            g.links.forEach { l ->
                Box {
                    GlassSettingsRow(l.icon, l.title, Modifier, l.sub, l.tone, { actions.link(l.key) }) {
                        if (l.alert) { GlassText("!", style = Type.heading, color = p.warning); Spacer(Modifier.width(Space.s)) }
                        Chevron(-90f) }
                    if (l.fresh) FreshDot(Modifier.align(Alignment.TopStart).offset(4.dp, 4.dp))
                }
            }
        }
    }
}
