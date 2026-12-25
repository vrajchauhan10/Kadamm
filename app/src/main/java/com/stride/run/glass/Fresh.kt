package com.stride.run.glass

import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * "New" dots: what changed in recent updates, marked on the way to it (dock tab, menu, Profile row, the setting itself).
 * A change's dots go once its page has been opened and left. Someone who installs fresh sees none: [since] is the version
 * they started with, and only changes after it count. Kept in kadamm_settings, so a backup carries it.
 */
object Fresh {
    /** [page]: where it lives (opening it counts as seen); [row]: the setting on that page that gets its own dot. */
    class Change(@JvmField val key: String, @JvmField val version: String, @JvmField val title: String, @JvmField val points: List<String>, @JvmField val page: String?, @JvmField val row: String? = null)

    /** Newest first. Written for people, not developers. */
    @JvmField val CHANGES = listOf(
        Change("Profile", "13.4.0", "A new Profile", listOf(
            "Your photo, name and backup in one card, with your streak, badges and the ground you've explored.",
            "All-time steps, sessions, distance and moving time together.",
            "Every page listed once, in clear groups. The theme now lives in Settings › Look."), "Profile"),
        Change("Wraps2", "13.4.0", "Wraps as a story", listOf(
            "Play your month or year as a story: one figure per card, with motion, and every card can be shared.",
            "New designs: Headline (your total in huge type), Route (every walk you mapped) and Bib (your total as a race number).",
            "Every design has a fine print texture and map lines, in your style's colours, in dark and light.",
            "The Receipt and Stats card designs now match your style too.",
            "Swipe the card for another design without the page reloading."), "Wraps"),
        Change("Session", "13.4.0", "The session card stays", listOf(
            "Swiping away the card of a walk or run you're recording no longer hides it: it comes straight back, so you can always pause or finish."), null),
        Change("Updates", "13.3.1", "Easier updates", listOf(
            "The version is now at the top of Home too: touch it to check for an update.",
            "Before you update, every change is shown in full.",
            "New things are marked with a dot like this one until you've seen them."), null),
        Change("History", "13.2.0", "A new History page", listOf(
            "Your month at a glance: steps, goal days, daily average and distance.",
            "Every day as a bar against your goal.",
            "A calendar where each day is a ring of its progress, and goal days join into streaks.",
            "Touch a day to see its steps and sessions."), "History"),
        Change("Wraps", "13.2.0", "Wraps in your style", listOf(
            "Month and year wraps use the colours of the style you chose, in dark and light."), "Wraps"),
        Change("Style", "13.1.0", "Choose your look", listOf(
            "Three styles in Settings › Look: Deep Ocean, Abyss and Tide, each in light and dark.",
            "The Kadamm logo takes your style's colours.",
            "Switches fill with your style's colour when they're on.",
            "See-through glass cards, and a clear glass bar at the bottom."), "Settings", "Style"),
        Change("Recovery", "13.1.0", "Recovery from more than one measure", listOf(
            "Worked out from heart rate variability, resting heart rate, sleep, breathing, skin temperature and oxygen, against your own normal.",
            "Each measure shows how much it added or took away.",
            "Tonight's sleep need stays within what's recommended for your age."), "Body"),
    )

    /** Pages reached from the Profile tab, and from the side menu. */
    @JvmField val PROFILE = arrayOf("Profile", "Settings", "Wraps")
    @JvmField val MENU = arrayOf("History", "Settings", "Wraps", "Body")

    private const val SINCE = "freshSince"; private const val SEEN = "freshSeen"; private const val LIST = "freshList"
    private var since by mutableStateOf("99"); private var seen by mutableStateOf(emptySet<String>()); private var list by mutableStateOf("")
    private var current: String? = null

    /** Once at start. [current]: this app's version; [updated]: installed over an earlier version (not a fresh install). */
    @JvmStatic fun load(c: Context, currentVersion: String, updated: Boolean) {
        val s = c.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE)
        // Before this existed there was no record: someone updating gets the changes since 13.0, a fresh install none.
        if (!s.contains(SINCE)) s.edit().putString(SINCE, if (updated) "13.0.0" else currentVersion).apply()
        since = s.getString(SINCE, currentVersion)!!; seen = s.getString(SEEN, "")!!.split(',').filter { it.isNotEmpty() }.toSet(); list = s.getString(LIST, "")!!
    }

    private fun newer(a: String, b: String): Boolean {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }; val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) { val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }; if (d != 0) return d > 0 }
        return false
    }
    private fun unseen(ch: Change) = newer(ch.version, since) && ch.key !in seen

    /** Something on [page] is new. */
    @JvmStatic fun isNew(page: String) = CHANGES.any { it.page == page && unseen(it) }
    @JvmStatic fun anyNew(pages: Array<String>) = pages.any { isNew(it) }
    /** The setting called [title] on [page] is new. */
    @JvmStatic fun rowNew(page: String, title: String) = CHANGES.any { it.page == page && it.row == title && unseen(it) }
    /** A change, for the What's new list. */
    @JvmStatic fun isNew(ch: Change) = unseen(ch)
    /** The What's new list has something not read yet. */
    @JvmStatic fun listNew() = CHANGES.any { newer(it.version, since) } && CHANGES.any { newer(it.version, since) && (list.isEmpty() || newer(it.version, list)) }

    /** Every page shown goes through here; leaving a page marks what's on it as seen. */
    @JvmStatic fun visit(c: Context, page: String) {
        val was = current; current = page
        if (was == null || was == page) return
        val done = CHANGES.filter { it.page == was && unseen(it) }.map { it.key }
        if (done.isNotEmpty()) { android.util.Log.i("KadammFresh", "seen on leaving $was for $page: $done"); save(c, seen + done) }
    }
    @JvmStatic fun listRead(c: Context) { list = CHANGES.first().version; c.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE).edit().putString(LIST, list).apply() }
    /** Opening a change from the What's new list. */
    @JvmStatic fun read(c: Context, ch: Change) { if (ch.page == null && unseen(ch)) save(c, seen + ch.key) }
    private fun save(c: Context, s: Set<String>) { seen = s; c.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE).edit().putString(SEEN, s.joinToString(",")).apply() }

    /** Changes when any dot does, so a kept page is built again. */
    @JvmStatic fun stamp() = "${seen.size}|$list"
}

/** The "new" mark: a small dot in the style's accent with a soft halo that breathes (still with reduced motion). */
@Composable fun FreshDot(modifier: Modifier = Modifier) {
    val p = LocalPalette.current; val still = LocalReducedMotion.current; val c = p.metric(Tone.Steps)   // the style's own accent, never the dark button colour
    val t = rememberInfiniteTransition(label = "fresh"); val k by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "breathe")
    Box(modifier.size(18.dp).semantics { contentDescription = "New" }, Alignment.Center) {
        Box(Modifier.size(18.dp).graphicsLayer { val s = if (still) .8f else .55f + .45f * k; scaleX = s; scaleY = s; alpha = if (still) .3f else .65f * (1f - k) + .1f }.background(c, CircleShape))
        Box(Modifier.size(10.dp).background(c, CircleShape).border(2.dp, if (p.dark) Color(0xFF0A1018) else Color.White, CircleShape))
    }
}
