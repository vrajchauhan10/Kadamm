package com.stride.run.glass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG AA for every palette, at the worst place each thing can be: anywhere on the gradient, under a glow. */
class GlassContrastTest {
    private fun ratio(a: Color, b: Color): Float { val x = a.luminance(); val y = b.luminance(); return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f) }
    private fun check(what: String, front: Color, back: Color, least: Float) { val r = ratio(front.compositeOver(back), back); assertTrue("$what: %.2f, needs %.1f".format(r, least), r >= least) }
    private fun behind(p: Palette) = p.background.flatMap { b -> listOf(b) + p.glows.map { it.copy(alpha = p.glowAlpha).compositeOver(b) } }
    /** A card's surface, at its top and bottom, with its metric's wash and glow. */
    private fun cards(p: Palette) = behind(p).flatMap { b -> Tone.entries.flatMap { t -> listOf(p.cardTop to 2, p.cardBottom to 1).map { (fill, washes) ->
        var c = fill.compositeOver(p.cardScrim.compositeOver(b)); repeat(washes) { c = p.metric(t).copy(alpha = p.tintAlpha).compositeOver(c) }; c } } }
    private fun each(f: (String, Palette) -> Unit) { for (s in Style.entries) { f("${s.title} dark", s.dark); f("${s.title} light", s.light) } }
    private fun opposite(p: Palette) = Style.entries.first { it.dark == p || it.light == p }.let { if (p.dark) it.light else it.dark }

    @Test fun textOnCards() = each { n, p -> for (c in cards(p)) { check("$n text", p.text, c, 4.5f); check("$n muted", p.textMuted, c, 4.5f) } }
    @Test fun textOnTheBackground() = each { n, p -> for (c in behind(p)) { check("$n text", p.text, c, 4.5f); check("$n muted", p.textMuted, c, 4.5f) } }
    @Test fun metricColoursOnTheirWells() = each { n, p -> for (c in cards(p)) { val w = p.well.compositeOver(c); for (t in Tone.entries) check("$n $t", p.metric(t), w, 3f); check("$n switch", p.good, w, 3f) } }
    @Test fun barsOnCards() = each { n, p -> for (c in cards(p)) { check("$n bar", p.bar, c, 3f); for (b in p.barSelected) check("$n selected bar", b, c, 3f) } }
    @Test fun pill() = each { n, p -> check("$n pill text", p.onPill, p.pill, 4.5f); for (i in p.pillIcon) check("$n pill icon", i, p.pill, 3f); p.dangerFill?.let { check("$n danger", Color.White, it, 4.5f) } ?: check("$n danger", opposite(p).bad, p.pill, 4.5f) }
    @Test fun textOnBlurAndItsFallback() = each { n, p -> for (c in cards(p) + behind(p) + p.bar.compositeOver(p.background.last())) for (s in listOf(p.blurFallback.compositeOver(c))) { check("$n text", p.text, s, 4.5f); check("$n muted", p.textMuted, s, 4.5f) }
        for (c in cards(p) + behind(p)) check("$n on blur", p.text, p.blurTint.compositeOver(c), 4.5f) }
    @Test fun noPurple() = each { n, p -> for (c in p.metrics.values + p.background + p.glows + p.barSelected + p.pillIcon) { val hsv = hue(c); assertTrue("$n has purple: $hsv", hsv !in 250f..320f) } }
    private fun hue(c: Color): Float { val mx = maxOf(c.red, c.green, c.blue); val d = mx - minOf(c.red, c.green, c.blue); if (d == 0f) return 0f
        val h = when (mx) { c.red -> (c.green - c.blue) / d; c.green -> 2 + (c.blue - c.red) / d; else -> 4 + (c.red - c.green) / d } * 60; return (h + 360) % 360 }
}
