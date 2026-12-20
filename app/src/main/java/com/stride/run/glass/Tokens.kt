package com.stride.run.glass

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Every colour and size of the glass design. To change the palette, change [DeepOcean] (or add another [Palette] and
 * return it from [paletteFor]); components never name a colour themselves. GlassContrastTest checks each palette.
 */
data class Palette(
    val dark: Boolean,
    /** Screen gradient, top to bottom. */
    val background: List<Color>,
    /** Slow glows behind everything; [glowAlpha] is their strongest point. */
    val glows: List<Color>, val glowAlpha: Float,
    val text: Color, val textMuted: Color,
    /** Tier B glass: a scrim that keeps text readable wherever the card is, then a lit fill from top to bottom. */
    val cardScrim: Color, val cardTop: Color, val cardBottom: Color, val borderTop: Color, val borderBottom: Color, val highlight: Color,
    /** How much of a card's metric colour shows in its glass and in its shadow. */
    val tintAlpha: Float, val shadowAlpha: Float,
    /** Behind icons and rings, so a metric colour always has enough contrast. */
    val well: Color, val track: Color,
    /** Tier A glass: the tint over the blur, and the surface used instead when there's no blur. */
    val blurTint: Color, val blurFallback: Color, val overlayScrim: Color,
    /** The selected tab and main buttons: the only solid surface. */
    val pill: Color, val onPill: Color, val pillIcon: List<Color>,
    val bar: Color, val barSelected: List<Color>, val shimmer: Color,
    val good: Color, val warning: Color, val bad: Color,
    val metrics: Map<Tone, Color>,
) {
    fun metric(t: Tone): Color = metrics.getValue(t)
    val backgroundBrush: Brush get() = Brush.verticalGradient(background)
}

/** What a figure is about. Never shown by colour alone: there is always an icon or a label too. */
enum class Tone { Steps, Goals, Calories, Water, Heart, Sleep, Distance, Neutral }

object DeepOcean {
    private val navy = Color(0xFF041B2D)
    val Dark = Palette(
        dark = true, background = listOf(navy, Color(0xFF0A3A4F), Color(0xFF0B5563)), glows = listOf(Color(0xFF14B8A6), Color(0xFF22D3EE)), glowAlpha = .11f,
        text = Color.White.copy(alpha = .95f), textMuted = Color.White.copy(alpha = .74f),   // 65% falls short of AA over a glow at the bottom
        cardScrim = navy.copy(alpha = .76f), cardTop = Color.White.copy(alpha = .14f), cardBottom = Color.White.copy(alpha = .05f),
        borderTop = Color.White.copy(alpha = .34f), borderBottom = Color.White.copy(alpha = .06f), highlight = Color.White.copy(alpha = .55f), tintAlpha = .07f, shadowAlpha = .10f,
        well = navy.copy(alpha = .80f), track = Color.White.copy(alpha = .14f),
        blurTint = navy.copy(alpha = .62f), blurFallback = Color(0xF20A2C3F), overlayScrim = Color.Black.copy(alpha = .45f),
        pill = Color.White, onPill = navy, pillIcon = listOf(Color(0xFF0E7490), Color(0xFF047857)),
        bar = Color.White.copy(alpha = .90f), barSelected = listOf(Color(0xFF22D3EE), Color(0xFF34D399)), shimmer = Color.White.copy(alpha = .16f),
        good = Color(0xFF34D399), warning = Color(0xFFFBBF24), bad = Color(0xFFFB7185),
        metrics = mapOf(Tone.Steps to Color(0xFF22D3EE), Tone.Goals to Color(0xFF34D399), Tone.Calories to Color(0xFFFB7185), Tone.Water to Color(0xFF38BDF8),
            Tone.Heart to Color(0xFFF43F5E), Tone.Sleep to Color(0xFF60A5FA), Tone.Distance to Color(0xFF14B8A6), Tone.Neutral to Color(0xFFCFE8EE)))

    /** The same colours, deeper: on pale aqua the bright ones are too faint to read. */
    val Light = Palette(
        dark = false, background = listOf(Color(0xFFE8F7F9), Color(0xFFCFEDF3), Color(0xFFAEE0E9)), glows = listOf(Color(0xFF14B8A6), Color(0xFF22D3EE)), glowAlpha = .28f,
        text = navy, textMuted = navy.copy(alpha = .72f),
        cardScrim = Color.White.copy(alpha = .22f), cardTop = Color.White.copy(alpha = .78f), cardBottom = Color.White.copy(alpha = .36f),
        borderTop = Color.White, borderBottom = Color(0xFF0E7490).copy(alpha = .26f), highlight = Color.White, tintAlpha = .06f, shadowAlpha = .13f,
        well = Color.White.copy(alpha = .85f), track = navy.copy(alpha = .10f),
        blurTint = Color.White.copy(alpha = .56f), blurFallback = Color(0xF5F4FBFC), overlayScrim = navy.copy(alpha = .30f),
        pill = navy, onPill = Color.White, pillIcon = listOf(Color(0xFF22D3EE), Color(0xFF34D399)),
        bar = navy.copy(alpha = .55f), barSelected = listOf(Color(0xFF0E7490), Color(0xFF047857)), shimmer = Color.White.copy(alpha = .75f),
        good = Color(0xFF047857), warning = Color(0xFF92400E), bad = Color(0xFFBE123C),
        metrics = mapOf(Tone.Steps to Color(0xFF0E7490), Tone.Goals to Color(0xFF047857), Tone.Calories to Color(0xFFBE123C), Tone.Water to Color(0xFF0369A1),
            Tone.Heart to Color(0xFF9F1239), Tone.Sleep to Color(0xFF1D4ED8), Tone.Distance to Color(0xFF0F766E), Tone.Neutral to Color(0xFF334E5C)))
}
fun paletteFor(dark: Boolean): Palette = if (dark) DeepOcean.Dark else DeepOcean.Light

object Space { val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 20.dp; val xxl = 28.dp; /** The smallest thing a finger should have to hit. */ val touch = 48.dp }
object Radius { val card = 26.dp; val tile = 22.dp; val row = 28.dp; val sheet = 32.dp }
