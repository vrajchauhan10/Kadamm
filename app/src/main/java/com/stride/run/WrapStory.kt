package com.stride.run

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stride.run.glass.GlassButton
import com.stride.run.glass.GlassText
import com.stride.run.glass.GlassTheme
import com.stride.run.glass.LocalPalette
import com.stride.run.glass.LocalReducedMotion
import com.stride.run.glass.Look
import com.stride.run.glass.Palette
import com.stride.run.glass.Space
import com.stride.run.glass.Tone
import com.stride.run.glass.Type
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A period's wrap as a story: full screen, one figure per card, each card animating in (numbers count up, dots fill,
 * bars grow, your streets draw themselves, the bib flips in). Tap the right side for the next card, the left for the
 * one before, hold to pause. Every card can be shared as a picture. Every figure is Kadamm's own; nothing is made up.
 */
class WrapStory : ComponentActivity() {
    companion object {
        /** [period]: "yyyy-MM" or "yyyy". */
        @JvmStatic fun open(c: Context, period: String, dark: Boolean) = c.startActivity(Intent(c, WrapStory::class.java).putExtra("period", period).putExtra("dark", dark))
    }
    private var data by mutableStateOf<Wrap.Data?>(null)
    override fun onCreate(state: Bundle?) {
        super.onCreate(state); Fonts.load(this); Look.load(this)
        val dark = intent.getBooleanExtra("dark", true); val clear = android.graphics.Color.TRANSPARENT; val bars = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear); enableEdgeToEdge(bars, bars)
        val period = intent.getStringExtra("period") ?: run { finish(); return }
        Thread({ val d = Wrap.of(this, period); runOnUiThread { if (d.empty()) finish() else data = d } }, "KadammStory").start()
        setContent { GlassTheme(dark) { data?.let { Story(it) { finish() } } ?: Backdrop(0f) } }
    }
}

private const val CARD_MS = 6500L

/** The cards a period has: the map only with GPS walks, the best-day card only with a best day. */
private fun cards(d: Wrap.Data): List<String> = buildList { add("intro"); add("total"); add("days"); if (d.bestSteps > 0) add("best"); if (d.shapes.isNotEmpty()) add("route"); add("bib"); add("summary") }

@Composable private fun Story(d: Wrap.Data, close: () -> Unit) {
    val list = remember(d) { cards(d) }; var at by remember { mutableIntStateOf(0) }; var paused by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }; val still = LocalReducedMotion.current; val scope = rememberCoroutineScope(); val context = LocalContext.current
    val layer = rememberGraphicsLayer()
    // The bar of the card on screen fills over its time; a held finger stops it, and the last card waits.
    LaunchedEffect(at, paused) { if (paused) { progress.stop(); return@LaunchedEffect }
        val left = ((1f - progress.value) * CARD_MS).toInt().coerceAtLeast(1)
        progress.animateTo(1f, tween(left, easing = LinearEasing)); if (at < list.lastIndex) { progress.snapTo(0f); at++ } }
    fun go(by: Int) { val to = (at + by).coerceIn(0, list.lastIndex); scope.launch { progress.snapTo(0f); at = to } }
    Box(Modifier.fillMaxSize()) {
        // The card itself (recorded, so it can be shared as a picture), under the bars and buttons.
        Box(Modifier.fillMaxSize().drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) }) {
            Backdrop(at.toFloat())
            AnimatedContent(at, transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                if (still) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                else (fadeIn(tween(380)) + scaleIn(spring(.8f, 300f), .9f) + slideInHorizontally(spring(.85f, 260f)) { it / 5 * dir }) togetherWith (fadeOut(tween(220)) + scaleOut(tween(260), 1.06f))
            }, label = "card") { i ->
                Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 44.dp, bottom = 84.dp, start = Space.xl, end = Space.xl)) {
                    when (list[i]) { "intro" -> Intro(d); "total" -> Total(d); "days" -> Days(d); "best" -> Best(d); "route" -> Route(d); "bib" -> Bib(d); else -> Summary(d) }
                }
            }
        }
        // Taps and holds over the whole card.
        Box(Modifier.fillMaxSize().pointerInput(list.size) { detectTapGestures(onPress = { paused = true; tryAwaitRelease(); paused = false }) { o -> go(if (o.x < size.width / 3f) -1 else 1) } }
            .semantics { contentDescription = "Your ${d.shortLabel} story, card ${at + 1} of ${list.size}. Tap the right side for the next card, the left for the one before" })
        // Progress bars and close.
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Space.m, vertical = Space.s)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) { list.indices.forEach { i -> val p = LocalPalette.current
                Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(p.text.copy(alpha = .22f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(if (i < at) 1f else if (i == at) progress.value else 0f).background(p.text.copy(alpha = .92f))) } } }
            Row(Modifier.fillMaxWidth().padding(top = Space.s), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(Look.logo(LocalPalette.current.dark)), null, Modifier.size(26.dp)); Spacer(Modifier.width(Space.s))
                GlassText("Kadamm · ${if (d.year) d.label else d.shortLabel}", Modifier.weight(1f), Type.label, maxLines = 1)
                Box(Modifier.size(Space.touch).clip(CircleShape).pointerInput(Unit) { detectTapGestures { close() } }.semantics { contentDescription = "Close the story" }, Alignment.Center) { GlassText("✕", style = Type.heading) }
            }
        }
        // Share this card, at the bottom.
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = Space.xl, vertical = Space.m), Arrangement.spacedBy(Space.s)) {
            GlassButton("Share this card", Modifier.weight(1f), icon = R.drawable.ic_share) { scope.launch { share(context, layer.toImageBitmap().asAndroidBitmap(), "My ${if (d.year) d.label else d.shortLabel} on Kadamm") } }
            if (at == list.lastIndex) GlassButton("Watch again", Modifier.weight(1f), main = false, icon = R.drawable.ic_play) { scope.launch { progress.snapTo(0f); at = 0 } }
        }
    }
}

private fun share(c: Context, bmp: android.graphics.Bitmap, caption: String) {
    try { val dir = java.io.File(c.cacheDir, "share"); dir.mkdirs(); val f = java.io.File(dir, "kadamm-story.png"); java.io.FileOutputStream(f).use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(c, c.packageName + ".files", f)
        c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, caption).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share this card"))
    } catch (e: Exception) { android.widget.Toast.makeText(c, "Couldn't prepare the picture", android.widget.Toast.LENGTH_SHORT).show() }
}

// ---- Motion helpers ----

/** 0 → 1 after [delayMs], on a lively spring; at once with reduced motion. Restarts for each card. */
@Composable private fun reveal(delayMs: Long, stiff: Float = 220f, damping: Float = .72f): Float {
    val a = remember { Animatable(0f) }; val still = LocalReducedMotion.current
    LaunchedEffect(Unit) { if (still) a.snapTo(1f) else { delay(delayMs); a.animateTo(1f, spring(damping, stiff)) } }
    return a.value
}
/** 0 → 1 over [ms] with an ease, after [delayMs]. */
@Composable private fun sweep(delayMs: Long, ms: Int): Float {
    val a = remember { Animatable(0f) }; val still = LocalReducedMotion.current
    LaunchedEffect(Unit) { if (still) a.snapTo(1f) else { delay(delayMs); a.animateTo(1f, tween(ms, easing = FastOutSlowInEasing)) } }
    return a.value
}
/** Rises into place and fades in as [k] goes 0 → 1. */
private fun Modifier.rise(k: Float, by: Float = 40f) = graphicsLayer { alpha = k.coerceIn(0f, 1f); translationY = (1f - k) * by * density }
private fun Modifier.pop(k: Float) = graphicsLayer { alpha = k.coerceIn(0f, 1f); scaleX = .6f + .4f * k; scaleY = .6f + .4f * k }

private fun accent(p: Palette) = p.metric(Tone.Steps)
private fun shade(p: Palette) = lerp(accent(p), if (p.dark) Color.White else Color.Black, if (p.dark) .38f else .3f)
private fun lerp(a: Color, b: Color, t: Float) = Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, 1f)
private fun big(n: Long) = if (n >= 1_000_000) String.format(Locale.US, "%.2fM", n / 1e6) else String.format(Locale.US, "%,d", n)
private fun km(v: Double) = if (v >= 100) String.format(Locale.US, "%,d km", Math.round(v)) else String.format(Locale.US, "%.1f km", v)

/** The style's screen gradient with two slow glows and height lines that turn gently, a little differently on each card. */
@Composable private fun Backdrop(seed: Float) { val p = LocalPalette.current; val still = LocalReducedMotion.current
    val t = rememberInfiniteTransition(label = "drift"); val k by t.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "k")
    val turn by remember(seed) { mutableFloatStateOf(seed * 23f) }
    Canvas(Modifier.fillMaxSize()) {
        val m = if (still) .5f else k
        drawRect(Brush.verticalGradient(p.background))
        drawCircle(Brush.radialGradient(listOf(accent(p).copy(alpha = if (p.dark) .30f else .20f), Color.Transparent), Offset(size.width * (.85f - .25f * m), size.height * (.12f + .06f * m)), size.width * .8f), size.width * .8f, Offset(size.width * (.85f - .25f * m), size.height * (.12f + .06f * m)))
        drawCircle(Brush.radialGradient(listOf(p.metric(Tone.Water).copy(alpha = if (p.dark) .22f else .14f), Color.Transparent), Offset(size.width * (.1f + .2f * m), size.height * .8f), size.width * .9f), size.width * .9f, Offset(size.width * (.1f + .2f * m), size.height * .8f))
        rotate(turn + m * 12f, Offset(size.width * .8f, size.height * .25f)) {
            val c = Offset(size.width * .8f, size.height * .25f); val line = p.text.copy(alpha = if (p.dark) .07f else .06f)
            for (ring in 1..12) { val path = Path(); val base = ring * size.width * .07f
                for (i in 0..72) { val a = i * Math.PI * 2 / 72; val r = base * (1 + .09f * sin(3 * a + ring * .7).toFloat() + .05f * sin(5 * a - ring * .4).toFloat())
                    val x = c.x + r * cos(a).toFloat(); val y = c.y + r * .82f * sin(a).toFloat(); if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                path.close(); drawPath(path, line, style = Stroke(1.dp.toPx())) }
        }
    }
}

/** Big text in the style's own accent, shading lighter (dark) or deeper (light). */
@Composable private fun Hero(text: String, size: Int, modifier: Modifier = Modifier) { val p = LocalPalette.current
    androidx.compose.foundation.text.BasicText(text, modifier, style = Type.hero.copy(fontSize = size.sp, lineHeight = (size * 1.0).sp, fontWeight = FontWeight(700), letterSpacing = (-1.5).sp, brush = Brush.verticalGradient(listOf(accent(p), shade(p)))), maxLines = 1)
}
@Composable private fun Kicker(text: String, modifier: Modifier = Modifier) = GlassText(text.uppercase(Locale.getDefault()), modifier, Type.small.copy(letterSpacing = 2.sp), LocalPalette.current.textMuted)

// ---- The cards ----

@Composable private fun Intro(d: Wrap.Data) { val p = LocalPalette.current
    val a = reveal(100); val b = reveal(350); val c = reveal(700); val e = sweep(200, 1400)
    Column(Modifier.fillMaxSize(), Arrangement.Center) {
        Kicker(if (d.year) "Your year in steps" else "Your month in steps", Modifier.rise(a))
        Spacer(Modifier.height(Space.s))
        val word = if (d.year) d.label else d.shortLabel
        // The name of the period, letter by letter.
        BoxWithConstraints { val fit = (maxWidth.value / (word.length * .56f)).toInt().coerceIn(40, 96)
            Row { word.forEachIndexed { i, ch -> val k = reveal(250L + i * 70L, 260f, .6f); Hero(ch.toString(), fit, Modifier.rise(k, 70f)) } } }
        if (!d.year) GlassText(d.label.substring(d.label.lastIndexOf(' ') + 1), Modifier.rise(b), Type.title, p.textMuted)
        Spacer(Modifier.height(Space.xxl))
        Box(Modifier.width(220.dp * e).height(3.dp).background(Brush.horizontalGradient(listOf(accent(p), Color.Transparent)), CircleShape))
        Spacer(Modifier.height(Space.l))
        GlassText(if (d.name.isNullOrBlank()) "Let's look back at it." else "${d.name!!.trim().split(" ")[0]}, let's look back at it.", Modifier.rise(c), Type.heading)
        GlassText("Tap to go on, hold to pause.", Modifier.rise(c), Type.label, p.textMuted)
    }
}

@Composable private fun Total(d: Wrap.Data) { val p = LocalPalette.current
    val a = reveal(80); val n = sweep(250, 1800); val chips = listOf(reveal(1700), reveal(1900), reveal(2100))
    Column(Modifier.fillMaxSize(), Arrangement.Center) {
        Kicker(if (d.year) "This year you took" else "This month you took", Modifier.rise(a))
        BoxWithConstraints { val shown = (d.steps * n).toLong(); val text = if (d.steps >= 1_000_000) String.format(Locale.US, "%.2fM", shown / 1e6) else String.format(Locale.US, "%,d", shown); val fit = (maxWidth.value / (big(d.steps).length * .62f)).toInt().coerceIn(40, 110)
            Hero(text, fit, Modifier.semantics { contentDescription = "${big(d.steps)} steps" }) }
        GlassText("steps", Modifier.rise(a), Type.title, p.textMuted)
        Spacer(Modifier.height(Space.xxl))
        val facts = buildList {
            if (d.km >= 1) add(km(d.km) + " in your sessions")
            val pct = d.changePct(); if (pct != Int.MIN_VALUE) add((if (pct >= 0) "▲ $pct%" else "▼ ${-pct}%") + " " + d.vsLabel)
            if (d.comparison.isNotEmpty()) add(d.comparison) else if (d.activeDays > 0) add("${d.activeDays} active days of 5,000+")
        }
        facts.forEachIndexed { i, f -> val tilt = listOf(-3f, 2.5f, -1.5f)[i % 3]
            Box(Modifier.padding(start = (i * 26).dp, bottom = Space.s).pop(chips[i % 3]).graphicsLayer { rotationZ = tilt }.background(listOf(accent(p), p.metric(Tone.Goals), p.metric(Tone.Calories))[i % 3], RoundedCornerShape(50)).padding(horizontal = Space.l, vertical = Space.s)) {
                GlassText(f, style = Type.label, color = if (p.dark) Color(0xFF0A1018) else Color.White, maxLines = 2) } }
    }
}

@Composable private fun Days(d: Wrap.Data) { val p = LocalPalette.current
    val a = reveal(80); val count = d.series.size; val max = (d.series.maxOrNull() ?: 1L).coerceAtLeast(1L)
    val filled = sweep(400, 160 * count.coerceAtMost(31) + 200)
    Column(Modifier.fillMaxSize(), Arrangement.Center) {
        Kicker(if (d.year) "Month by month" else "Day by day", Modifier.rise(a))
        GlassText(if (d.year) "${d.goalDays} goal days this year" else "${d.goalDays} of ${d.days} days on goal", Modifier.rise(a), Type.title)
        Spacer(Modifier.height(Space.xl))
        val cols = if (d.year) 4 else 7
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { (0 until count).chunked(cols).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { i ->
            val v = d.series[i]; val met = if (d.year) i == d.bestGroup else d.goal > 0 && v >= d.goal
            val k = ((filled * count - i) ).coerceIn(0f, 1f); val r = if (v <= 0) .3f else .5f + .5f * sqrt(v / max.toFloat())
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(if (d.year) 64.dp else 38.dp), Alignment.Center) {
                    Box(Modifier.fillMaxSize(r).pop(k).then(if (met) Modifier.background(Brush.verticalGradient(listOf(accent(p), shade(p))), CircleShape) else Modifier.border(2.dp, if (v > 0) p.metric(Tone.Water) else p.track, CircleShape))) }
                if (d.year) GlassText(d.seriesLabels[i], style = Type.small, color = p.textMuted)
            } } } } }
        Spacer(Modifier.height(Space.l))
        GlassText(if (d.year) "Filled: your best month." else "Filled on goal days. Bigger with more steps.", Modifier.rise(reveal(900)), Type.label, p.textMuted)
    }
}

@Composable private fun Best(d: Wrap.Data) { val p = LocalPalette.current
    val a = reveal(80); val n = sweep(300, 1500); val bars = sweep(500, 1300); val s = reveal(1600)
    val best = if (d.year) d.bestGroup else d.bestIndex
    Column(Modifier.fillMaxSize(), Arrangement.Center) {
        Kicker(if (d.year) "Your biggest month" else "Your best day", Modifier.rise(a))
        Hero(if (d.year && best >= 0) d.seriesLabels[best] else big((d.bestSteps * n).toLong()), 76)
        GlassText(if (d.year && best >= 0) big(d.series[best]) + " steps" else "steps on ${d.bestText}", Modifier.rise(a), Type.heading, p.textMuted)
        Spacer(Modifier.height(Space.xl))
        val max = (d.series.maxOrNull() ?: 1L).coerceAtLeast(1L)
        Row(Modifier.fillMaxWidth().height(150.dp), Arrangement.spacedBy(3.dp), Alignment.Bottom) { d.series.forEachIndexed { i, v ->
            val grow = ((bars * d.series.size * 1.4f) - i).coerceIn(0f, 1f)
            Box(Modifier.weight(1f).fillMaxHeight((v / max.toFloat()).coerceAtLeast(.02f) * grow).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                .background(if (i == best) Brush.verticalGradient(listOf(accent(p), shade(p))) else Brush.verticalGradient(listOf(p.text.copy(alpha = .35f), p.text.copy(alpha = .15f))))) } }
        Spacer(Modifier.height(Space.xxl))
        if (d.streak >= 2) Row(Modifier.pop(s), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).background(p.metric(Tone.Calories).copy(alpha = .2f), CircleShape), Alignment.Center) { Image(painterResource(R.drawable.ic_flame), null, Modifier.size(28.dp), colorFilter = ColorFilter.tint(p.metric(Tone.Calories))) }
            Spacer(Modifier.width(Space.m)); Column { GlassText("${d.streak} days in a row on goal", style = Type.heading); GlassText("Your longest streak · ${d.streakDates()}", style = Type.label, color = p.textMuted) } }
    }
}

/** Your streets, drawn as you walked them: every route traced in turn, the newest last. */
@Composable private fun Route(d: Wrap.Data) { val p = LocalPalette.current
    val a = reveal(80); val draw = sweep(300, 2600); val f = reveal(2700)
    val paths = remember(d) { d.shapes.map { s -> Path().apply { var i = 0; while (i < s.size) { if (i == 0) moveTo(s[i], s[i + 1]) else lineTo(s[i], s[i + 1]); i += 2 } } } }
    Column(Modifier.fillMaxSize(), Arrangement.Center) {
        Kicker("Where you walked", Modifier.rise(a)); GlassText("Your streets", Modifier.rise(a), Type.title)
        Spacer(Modifier.height(Space.l))
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
            val w = size.minDimension; val glow = accent(p).copy(alpha = .30f); val line = if (p.dark) Color.White.copy(alpha = .92f) else shade(p)
            val alpha = (3f / paths.size).coerceIn(.35f, 1f)
            paths.forEachIndexed { i, src -> val k = ((draw * paths.size) - i).coerceIn(0f, 1f); if (k <= 0f) return@forEachIndexed
                val scaled = Path().apply { addPath(src) }; scaled.transform(androidx.compose.ui.graphics.Matrix().apply { scale(w, w) })
                val m = PathMeasure(); m.setPath(scaled, false); val part = Path(); m.getSegment(0f, m.length * k, part, true)
                drawPath(part, glow.copy(alpha = glow.alpha * alpha), style = Stroke(10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(part, line.copy(alpha = (alpha + .15f).coerceAtMost(1f)), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)) }
        }
        Spacer(Modifier.height(Space.l))
        Row(Modifier.rise(f), Arrangement.spacedBy(Space.xxl)) {
            Column { GlassText(d.routeWalks.toString(), style = Type.figure, color = accent(p)); GlassText(if (d.routeWalks == 1) "walk mapped" else "walks mapped", style = Type.label, color = p.textMuted) }
            Column { GlassText(km(d.routeKm), style = Type.figure); GlassText("on the map", style = Type.label, color = p.textMuted) }
        }
    }
}

/** The race bib: flips in like a card turned over, then settles at a slight angle. */
@Composable private fun Bib(d: Wrap.Data) { val p = LocalPalette.current
    val flip = reveal(150, 120f, .62f); val a = reveal(900)
    val face = if (p.dark) lerp(accent(p), Color.White, .08f) else accent(p); val lum = .299f * face.red + .587f * face.green + .114f * face.blue
    val ink = if (!p.dark || lum < .5f) Color.White else Color(0xFF0A1018)
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        Kicker("Your race number", Modifier.rise(a)); Spacer(Modifier.height(Space.l))
        Box(Modifier.fillMaxWidth().aspectRatio(.82f).graphicsLayer { rotationY = (1f - flip) * 90f; rotationZ = -3f * flip; cameraDistance = 14f * density; alpha = if (flip < .02f) 0f else 1f }
            .background(face, RoundedCornerShape(18.dp)).padding(Space.l)) {
            // Pin holes
            listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.BottomStart, Alignment.BottomEnd).forEach { al -> Box(Modifier.align(al).size(14.dp).background(p.background.first(), CircleShape).border(2.dp, Color.White.copy(alpha = .5f), CircleShape)) }
            Column(Modifier.fillMaxSize().padding(horizontal = Space.s), horizontalAlignment = Alignment.CenterHorizontally) {
                GlassText("KADAMM WALK · ${d.label}", style = Type.small.copy(letterSpacing = 2.5.sp, fontWeight = FontWeight(700)), color = ink, maxLines = 1)
                Box(Modifier.padding(top = Space.s).fillMaxWidth().height(1.dp).background(ink.copy(alpha = .35f)))
                Spacer(Modifier.weight(1f))
                val num = if (d.steps >= 1_000_000) String.format(Locale.US, "%.1fM", d.steps / 1e6) else d.steps.toString()
                BoxWithConstraints { val fit = (maxWidth.value / (num.length * .6f)).toInt().coerceIn(40, 110)
                    androidx.compose.foundation.text.BasicText(num, style = Type.hero.copy(fontSize = fit.sp, lineHeight = fit.sp, fontWeight = FontWeight(800), letterSpacing = (-2).sp, color = ink), maxLines = 1) }
                GlassText("STEPS", style = Type.label.copy(letterSpacing = 4.sp), color = ink.copy(alpha = .8f))
                Spacer(Modifier.height(Space.s))
                GlassText((d.name?.takeIf { it.isNotBlank() } ?: "Kadamm athlete").uppercase(Locale.getDefault()), style = Type.heading, color = ink, maxLines = 1)
                Spacer(Modifier.weight(1f))
                Canvas(Modifier.fillMaxWidth().height(1.dp)) { drawLine(ink.copy(alpha = .5f), Offset.Zero, Offset(size.width, 0f), 1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 8f))) }
                Row(Modifier.fillMaxWidth().padding(top = Space.s), Arrangement.SpaceEvenly) {
                    listOf(km(d.km) to "DISTANCE", d.goalDays.toString() to "GOAL DAYS", (if (d.streak == 1) "1 day" else "${d.streak} days") to "BEST STREAK").forEach { (v, k) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) { GlassText(v, style = Type.heading, color = ink, maxLines = 1); GlassText(k, style = Type.small.copy(letterSpacing = 1.sp), color = ink.copy(alpha = .75f)) } } }
            }
        }
    }
}

@Composable private fun Summary(d: Wrap.Data) { val p = LocalPalette.current
    val a = reveal(80); val tiles = listOf(reveal(250), reveal(380), reveal(510), reveal(640)); val t = reveal(900)
    Column(Modifier.fillMaxSize(), Arrangement.Center) {
        Kicker(if (d.year) "Your year, wrapped" else "Your month, wrapped", Modifier.rise(a)); GlassText(if (d.year) d.label else d.shortLabel, Modifier.rise(a), Type.title)
        Spacer(Modifier.height(Space.l))
        val items = listOf(Triple(big(d.steps), "steps", Tone.Steps), Triple(km(d.km), "in sessions", Tone.Distance), Triple("${d.goalDays} of ${d.days}", "days on goal", Tone.Goals), Triple("${d.streak} days", "best streak", Tone.Calories))
        items.chunked(2).forEachIndexed { r, row -> Row(Modifier.fillMaxWidth().padding(bottom = Space.s), Arrangement.spacedBy(Space.s)) { row.forEachIndexed { c, (v, k, tone) ->
            Column(Modifier.weight(1f).pop(tiles[r * 2 + c]).background(p.well.copy(alpha = .7f), RoundedCornerShape(22.dp)).border(1.dp, p.metric(tone).copy(alpha = .4f), RoundedCornerShape(22.dp)).padding(Space.l)) {
                GlassText(v, style = Type.figure, color = p.metric(tone), maxLines = 1); GlassText(k, style = Type.label, color = p.textMuted) } } } }
        Spacer(Modifier.height(Space.l))
        GlassText(d.thought ?: "", Modifier.rise(t), Type.heading)
    }
}
