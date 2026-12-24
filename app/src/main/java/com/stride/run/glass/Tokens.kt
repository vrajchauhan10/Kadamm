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
    /** How much of a card's metric colour shows in its border; 0 gives the calm, neutral edge. */
    val edgeTint: Float = .45f,
    /** The floating capsule, ring and bead behind the page. */
    val decor: Boolean = true,
    /** A delete button's own solid red, with white text; null draws it as red text on [pill]. */
    val dangerFill: Color? = null,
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
/**
 * The calm styles: glass is kept for what floats (dock, menu, sheets); cards are quiet surfaces with a fine neutral edge,
 * no coloured glow or shadow, and no shapes behind the page. Colour is kept for the data.
 */
object Abyss {
    private val ink = Color(0xFF060D14); private val aqua = Color(0xFF45E3D0)
    /** Near-black navy with one bioluminescent aqua. */
    val Dark = Palette(
        dark = true, background = listOf(ink, Color(0xFF0B1D2C), Color(0xFF0F2A3B)), glows = listOf(Color(0xFF14B8A6), Color(0xFF1E6FA8)), glowAlpha = .20f,
        text = Color(0xFFF1F5F8), textMuted = Color(0xFFF1F5F8).copy(alpha = .70f),
        cardScrim = Color(0xFF0B1621).copy(alpha = .30f), cardTop = Color.White.copy(alpha = .10f), cardBottom = Color.White.copy(alpha = .04f),
        borderTop = Color.White.copy(alpha = .22f), borderBottom = Color.White.copy(alpha = .06f), highlight = Color.White.copy(alpha = .30f), tintAlpha = 0f, shadowAlpha = 0f,
        well = Color(0xFF050B11).copy(alpha = .60f), track = Color.White.copy(alpha = .12f),
        blurTint = ink.copy(alpha = .42f), blurFallback = Color(0xF50B1621), overlayScrim = Color.Black.copy(alpha = .55f),
        pill = aqua, onPill = Color(0xFF03161A), pillIcon = listOf(Color(0xFF0B3B40), Color(0xFF064E3B)),
        bar = Color.White.copy(alpha = .82f), barSelected = listOf(aqua, Color(0xFF6EE7A8)), shimmer = Color.White.copy(alpha = .10f),
        good = Color(0xFF6EE7A8), warning = Color(0xFFFFC266), bad = Color(0xFFFF7A8A),
        metrics = mapOf(Tone.Steps to aqua, Tone.Goals to Color(0xFF6EE7A8), Tone.Calories to Color(0xFFFF8A65), Tone.Water to Color(0xFF5AB8FF),
            Tone.Heart to Color(0xFFFF6B81), Tone.Sleep to Color(0xFF7AA7FF), Tone.Distance to Color(0xFF2CC5B4), Tone.Neutral to Color(0xFFC9D6DF)),
        edgeTint = 0f, decor = false, dangerFill = Color(0xFFC81E3A))
    /** Cool paper white with ink text and a deep teal. */
    val Light = Palette(
        dark = false, background = listOf(Color(0xFFF2F7F9), Color(0xFFE3EEF2), Color(0xFFD3E5EC)), glows = listOf(Color(0xFF14B8A6), Color(0xFF38BDF8)), glowAlpha = .24f,
        text = Color(0xFF0A1620), textMuted = Color(0xFF0A1620).copy(alpha = .68f),
        cardScrim = Color.White.copy(alpha = .18f), cardTop = Color.White.copy(alpha = .62f), cardBottom = Color.White.copy(alpha = .34f),
        borderTop = Color.White, borderBottom = Color(0xFF0A1620).copy(alpha = .10f), highlight = Color.White, tintAlpha = 0f, shadowAlpha = 0f,
        well = Color.White.copy(alpha = .70f), track = Color(0xFF0A1620).copy(alpha = .09f),
        blurTint = Color.White.copy(alpha = .48f), blurFallback = Color(0xF8FBFCFD), overlayScrim = Color(0xFF0A1620).copy(alpha = .30f),
        pill = Color(0xFF0A1620), onPill = Color.White, pillIcon = listOf(aqua, Color(0xFF6EE7A8)),
        bar = Color(0xFF0A1620).copy(alpha = .50f), barSelected = listOf(Color(0xFF0F766E), Color(0xFF047857)), shimmer = Color.White.copy(alpha = .8f),
        good = Color(0xFF047857), warning = Color(0xFF92400E), bad = Color(0xFF9F1239),
        metrics = mapOf(Tone.Steps to Color(0xFF0F766E), Tone.Goals to Color(0xFF047857), Tone.Calories to Color(0xFFC2410C), Tone.Water to Color(0xFF0369A1),
            Tone.Heart to Color(0xFFBE123C), Tone.Sleep to Color(0xFF1D4ED8), Tone.Distance to Color(0xFF0E7490), Tone.Neutral to Color(0xFF3A4C58)),
        edgeTint = 0f, decor = false, dangerFill = Color(0xFFC81E3A))
}

object Tide {
    private val slate = Color(0xFF0F1A2A); private val coral = Color(0xFFFF8A66)
    /** Slate blue with a warm coral. */
    val Dark = Palette(
        dark = true, background = listOf(slate, Color(0xFF15263F), Color(0xFF1C3252)), glows = listOf(Color(0xFF3B82F6), Color(0xFFFF8A66)), glowAlpha = .16f,
        text = Color(0xFFF3F5F9), textMuted = Color(0xFFF3F5F9).copy(alpha = .72f),
        cardScrim = Color(0xFF15233A).copy(alpha = .32f), cardTop = Color.White.copy(alpha = .11f), cardBottom = Color.White.copy(alpha = .04f),
        borderTop = Color.White.copy(alpha = .22f), borderBottom = Color.White.copy(alpha = .06f), highlight = Color.White.copy(alpha = .30f), tintAlpha = 0f, shadowAlpha = 0f,
        well = Color(0xFF0B1422).copy(alpha = .60f), track = Color.White.copy(alpha = .12f),
        blurTint = slate.copy(alpha = .42f), blurFallback = Color(0xF515233A), overlayScrim = Color.Black.copy(alpha = .50f),
        pill = coral, onPill = Color(0xFF2A0E05), pillIcon = listOf(Color(0xFF5A1D0B), Color(0xFF3D1A0A)),
        bar = Color.White.copy(alpha = .82f), barSelected = listOf(coral, Color(0xFFFFC15E)), shimmer = Color.White.copy(alpha = .10f),
        good = Color(0xFF5EE0A0), warning = Color(0xFFFFC15E), bad = Color(0xFFFF6B7D),
        metrics = mapOf(Tone.Steps to coral, Tone.Goals to Color(0xFF5EE0A0), Tone.Calories to Color(0xFFFFC15E), Tone.Water to Color(0xFF5CC8FF),
            Tone.Heart to Color(0xFFFF5D73), Tone.Sleep to Color(0xFF8AB4FF), Tone.Distance to Color(0xFF4FD1C5), Tone.Neutral to Color(0xFFCBD5E1)),
        edgeTint = 0f, decor = false, dangerFill = Color(0xFFC81E3A))
    /** Warm paper with slate text and a burnt coral. */
    val Light = Palette(
        dark = false, background = listOf(Color(0xFFF8F5F1), Color(0xFFF0E9E2), Color(0xFFE6DDD3)), glows = listOf(Color(0xFFFF8A66), Color(0xFF60A5FA)), glowAlpha = .20f,
        text = Color(0xFF14213A), textMuted = Color(0xFF14213A).copy(alpha = .68f),
        cardScrim = Color.White.copy(alpha = .18f), cardTop = Color.White.copy(alpha = .62f), cardBottom = Color.White.copy(alpha = .34f),
        borderTop = Color.White, borderBottom = Color(0xFF14213A).copy(alpha = .10f), highlight = Color.White, tintAlpha = 0f, shadowAlpha = 0f,
        well = Color.White.copy(alpha = .70f), track = Color(0xFF14213A).copy(alpha = .09f),
        blurTint = Color.White.copy(alpha = .50f), blurFallback = Color(0xF8FCFBFA), overlayScrim = Color(0xFF14213A).copy(alpha = .30f),
        pill = Color(0xFF14213A), onPill = Color.White, pillIcon = listOf(coral, Color(0xFFFFC15E)),
        bar = Color(0xFF14213A).copy(alpha = .50f), barSelected = listOf(Color(0xFFC2410C), Color(0xFF047857)), shimmer = Color.White.copy(alpha = .8f),
        good = Color(0xFF047857), warning = Color(0xFF92400E), bad = Color(0xFFBE123C),
        metrics = mapOf(Tone.Steps to Color(0xFFC2410C), Tone.Goals to Color(0xFF047857), Tone.Calories to Color(0xFFB45309), Tone.Water to Color(0xFF0369A1),
            Tone.Heart to Color(0xFFBE123C), Tone.Sleep to Color(0xFF1D4ED8), Tone.Distance to Color(0xFF0F766E), Tone.Neutral to Color(0xFF3F4A5C)),
        edgeTint = 0f, decor = false, dangerFill = Color(0xFFC81E3A))
}

/** The styles to choose from in Settings › Look; the first is the default. */
enum class Style(val title: String, val dark: Palette, val light: Palette) {
    Ocean("Deep Ocean", DeepOcean.Dark, DeepOcean.Light), Abyss("Abyss", com.stride.run.glass.Abyss.Dark, com.stride.run.glass.Abyss.Light), Tide("Tide", com.stride.run.glass.Tide.Dark, com.stride.run.glass.Tide.Light)
}
fun paletteFor(dark: Boolean): Palette { val s = Look.style; return if (dark) s.dark else s.light }

object Space { val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 20.dp; val xxl = 28.dp; /** The smallest thing a finger should have to hit. */ val touch = 48.dp }
object Radius { val card = 26.dp; val tile = 22.dp; val row = 28.dp; val sheet = 32.dp }
