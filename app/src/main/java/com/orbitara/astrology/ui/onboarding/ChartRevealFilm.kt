package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ChartMath
import com.orbitara.astrology.data.ChartReveal
import com.orbitara.astrology.data.ChartRevealFacts
import com.orbitara.astrology.data.NatalChartPhase
import com.orbitara.astrology.data.NatalChartResult
import com.orbitara.astrology.data.RevealPoint
import com.orbitara.astrology.data.ZodiacFrame
import com.orbitara.astrology.theme.CinzelFamily
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────── state machine

/**
 * The reveal as a state machine. Five stages play in order on one canvas; [Waiting] holds the
 * last stage's frame while real data is still on its way; [Reveal] hands the ring to the Big
 * Three; [Error] keeps the frame dimmed behind a recoverable message.
 */
internal sealed interface RevealScene {
    sealed interface Stage : RevealScene
    data object Coordinates : Stage
    data object Days : Stage
    data object Turn : Stage
    data object Horizon : Stage
    data object Resolve : Stage

    /** Holding [holding]'s final frame until the data [next] needs has arrived. */
    data class Waiting(val holding: Stage, val next: RevealScene) : RevealScene

    /** [continuous] when the film reached its end; false after Skip, which crossfades instead. */
    data class Reveal(val continuous: Boolean) : RevealScene

    data class Error(val result: NatalChartResult, val holding: Stage) : RevealScene

    companion object {
        val Stages: List<Stage> get() = listOf(Coordinates, Days, Turn, Horizon, Resolve)
    }
}

/** The presentation clock. Never tied to backend progress; never shortened by fast data. */
internal object RevealTiming {
    const val SkipVisibleAfterMs = 1500L
    const val HandoffMs = 1100
    const val ReducedCrossfadeMs = 250
    /** The globe draws in no earlier than this, once the birth place is resolved. */
    const val GlobeStartMs = 1800f
    const val GlobeMs = 1800
    /** Reassurance is added to the waiting line after this long. */
    const val SlowWaitMs = 8000L

    fun durationMs(stage: RevealScene.Stage, knownTime: Boolean): Int = when (stage) {
        RevealScene.Coordinates -> 4000
        RevealScene.Days -> 5000
        RevealScene.Turn -> if (knownTime) 5000 else 3200
        RevealScene.Horizon -> if (knownTime) 5500 else 4400
        RevealScene.Resolve -> 5500
    }

    fun totalMs(knownTime: Boolean): Int = RevealScene.Stages.sumOf { durationMs(it, knownTime) } + HandoffMs

    /** When the k-th 30° sector of the ring settles in the Resolve stage. */
    fun sectorTickMs(k: Int): Float = 700f + k * 180f
}

/** One timeline: the current scene and an Animatable clock per stage, played in sequence. */
@Stable
internal class RevealTimeline(val knownTime: Boolean, startSkipped: Boolean = false) {
    var scene: RevealScene by mutableStateOf(RevealScene.Coordinates)
    var lastStage: RevealScene.Stage by mutableStateOf(RevealScene.Coordinates)
    var skipped: Boolean by mutableStateOf(startSkipped)
    private val clocks: Map<RevealScene.Stage, Animatable<Float, AnimationVector1D>> =
        RevealScene.Stages.associateWith { Animatable(0f) }
    /** The globe's own line drawing, started only when the coordinates are real. */
    val globe = Animatable(0f)

    fun clock(stage: RevealScene.Stage): Animatable<Float, AnimationVector1D> = clocks.getValue(stage)
    fun ms(stage: RevealScene.Stage): Float = clock(stage).value * RevealTiming.durationMs(stage, knownTime)

    /** The stage whose frame is on screen. */
    val holding: RevealScene.Stage
        get() = when (val s = scene) {
            is RevealScene.Stage -> s
            is RevealScene.Waiting -> s.holding
            is RevealScene.Error -> s.holding
            is RevealScene.Reveal -> lastStage
        }
}

/** Measured positions, in root coordinates, so the canvas and the hand-off share one frame. */
@Stable
internal class RevealGeometry {
    var origin by mutableStateOf(Offset.Zero)
    var band by mutableStateOf(Rect.Zero)
    var rule by mutableStateOf(Rect.Zero)
    var instrument by mutableStateOf(Rect.Zero)
    fun local(r: Rect): Rect = r.translate(-origin)
}

// ─────────────────────────────────────────────────────────────── shared type

internal val TopBarHeight = 56.dp
internal val BandHeight = 40.dp
internal val RuleHeight = 12.dp
private val LedgerLineHeight = 22.sp
private val CopyLineHeight = 31.sp

@OptIn(ExperimentalTextApi::class)
internal val RevealTabular = TextStyle(
    fontFamily = OrbitaraSansFamily, fontSize = 13.sp, lineHeight = 20.sp, letterSpacing = .15.sp,
    fontFeatureSettings = "tnum, lnum", textMotion = TextMotion.Animated,
)

@OptIn(ExperimentalTextApi::class)
private val RevealCopy = TextStyle(
    fontFamily = OrbitaraSerifFamily, fontSize = 25.sp, lineHeight = CopyLineHeight,
    textAlign = TextAlign.Center, textMotion = TextMotion.Animated,
)

@Composable
internal fun RevealTopBar(modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().height(TopBarHeight).padding(start = 24.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text("ORBITARA", fontFamily = CinzelFamily, fontSize = 13.sp, letterSpacing = 3.5.sp,
            color = OrbitaraTheme.colors.accentGold, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** The gold rule the film begins on and the Big Three ends on. */
@Composable
internal fun RevealRule(modifier: Modifier = Modifier, alpha: () -> Float = { 1f }) {
    val gold = OrbitaraTheme.colors.accentGold
    Spacer(modifier.fillMaxWidth().padding(horizontal = 24.dp).height(RuleHeight).drawBehind {
        val a = alpha()
        if (a > 0f) drawLine(gold.copy(alpha = a), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.1f * density)
    })
}

/**
 * "14 Mar 1996 · 06:42 · 28.61°N 77.21°E". In the film the three values start stacked over
 * the instrument and collapse into this line; the Big Three draws the same layout at rest.
 * Animated values are read only in the placement block.
 */
@Composable
internal fun RevealInputsLine(
    facts: ChartRevealFacts,
    modifier: Modifier = Modifier,
    collapse: () -> Float = { 1f },
    swap: () -> Float = { 1f },
    alpha: () -> Float = { 1f },
    band: (() -> Rect)? = null,
    stackCenter: (() -> Offset)? = null,
) {
    val c = OrbitaraTheme.colors
    val style = RevealTabular.copy(color = c.textSecondary)
    val coords = facts.coordinatesLabel
    Layout(
        modifier = modifier.semantics(mergeDescendants = true) {},
        content = {
            Text(facts.dateLabel, style = style.copy(color = c.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(facts.timeLabel ?: "time unknown", style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(facts.placeShort, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(coords ?: facts.placeShort, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("·", style = style)
            Text("·", style = style)
        },
    ) { measurables, constraints ->
        val p = measurables.map { it.measure(Constraints()) }
        val w = constraints.maxWidth
        val h = if (constraints.hasBoundedHeight) constraints.maxHeight else p.maxOf { it.height }
        layout(w, h) {
            val b = band?.invoke()?.takeUnless { it.isEmpty } ?: Rect(0f, 0f, w.toFloat(), h.toFloat())
            val k = collapse().coerceIn(0f, 1f)
            val q = if (coords != null) swap().coerceIn(0f, 1f) else 0f
            val a = alpha().coerceIn(0f, 1f)
            val gap = 8.dp.toPx()
            val slot = p[2].width + (p[3].width - p[2].width) * q
            val total = p[0].width + p[1].width + slot + p[4].width + p[5].width + gap * 4
            val fit = min(1f, b.width / total)
            // Left to right: date, separator, time, separator, place (or coordinates).
            var x = b.center.x - total * fit / 2f
            fun advance(width: Float): Float { val cx = x + width * fit / 2f; x += (width + gap) * fit; return cx }
            val dateX = advance(p[0].width.toFloat())
            val sep1X = advance(p[4].width.toFloat())
            val timeX = advance(p[1].width.toFloat())
            val sep2X = advance(p[5].width.toFloat())
            val placeX = advance(slot)
            // Indexed by slot: 0 date, 1 time, 2 place, 3 first separator, 4 second separator.
            val inlineCenters = floatArrayOf(dateX, timeX, placeX, sep1X, sep2X)
            val sc = stackCenter?.invoke() ?: b.center
            val stackScale = 1.9f
            val spacing = p[0].height * stackScale * 1.15f
            fun place(i: Int, slotIndex: Int, row: Int, opacity: Float) {
                val stacked = Offset(sc.x, sc.y + (row - 1) * spacing)
                val inlineAt = Offset(inlineCenters[slotIndex], b.center.y)
                val cx = stacked.x + (inlineAt.x - stacked.x) * k
                val cy = stacked.y + (inlineAt.y - stacked.y) * k
                val s = stackScale + (fit - stackScale) * k
                p[i].placeWithLayer((cx - p[i].width / 2f).roundToInt(), (cy - p[i].height / 2f).roundToInt()) {
                    scaleX = s; scaleY = s; this.alpha = a * opacity
                }
            }
            place(0, 0, 0, 1f)
            place(1, 1, 1, 1f)
            place(2, 2, 2, 1f - q)
            place(3, 2, 2, q)
            val sep = ((k - .6f) / .4f).coerceIn(0f, 1f)
            p[4].placeWithLayer((inlineCenters[3] - p[4].width / 2f).roundToInt(), (b.center.y - p[4].height / 2f).roundToInt()) { scaleX = fit; scaleY = fit; this.alpha = a * sep }
            p[5].placeWithLayer((inlineCenters[4] - p[5].width / 2f).roundToInt(), (b.center.y - p[5].height / 2f).roundToInt()) { scaleX = fit; scaleY = fit; this.alpha = a * sep }
        }
    }
}

// ─────────────────────────────────────────────────────────────── ledgers

/** One line of working: an expression typed left to right, then its value. */
internal data class LedgerLine(
    val label: String,
    val value: String = "",
    val at: Float = 0f,
    val typeMs: Float = 380f,
    val rollFrom: String? = null,
    val rollMs: Float = 700f,
    val ruleAbove: Boolean = false,
    val emphasis: Boolean = false,
)

/**
 * Digits spin and settle left to right from [from] into [to], aligned on the decimal point.
 * Non-digits in [to] are fixed from the start, so signs and units never flicker.
 */
internal fun rollDigits(from: String, to: String, t: Float): String {
    if (t >= 1f) return to
    val (toInt, toFrac) = to.split('.', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
    val (fromInt, fromFrac) = from.split('.', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
    val aligned = fromInt.padStart(toInt.length, '0').takeLast(toInt.length) +
        (if (to.contains('.')) "." + fromFrac.padEnd(toFrac.length, '0').take(toFrac.length) else "")
    val n = to.length
    return buildString {
        to.forEachIndexed { i, ch ->
            val settleAt = .35f + .6f * i / (n - 1).coerceAtLeast(1)
            if (!ch.isDigit() || t >= settleAt) { append(ch); return@forEachIndexed }
            val base = aligned.getOrNull(i)?.takeIf { it.isDigit() }?.digitToInt() ?: 0
            append(((base + (t * 24).toInt() + i * 3) % 10).digitToChar())
        }
    }
}

private fun deg(value: Double, places: Int) = ChartMath.fixed(value, places) + "°"
private fun signed(value: Double, places: Int) = (if (value >= 0) "+" else "") + ChartMath.fixed(value, places)
private fun signed(value: Int) = if (value < 0) "−${-value}" else "+$value"

internal fun coordinatesLines(f: ChartRevealFacts): List<LedgerLine> = buildList {
    add(LedgerLine("Place", f.placeLabel.split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(2)
        .joinToString(", ").ifBlank { f.placeShort }, at = 400f))
    val offset = f.utcOffset ?: return@buildList
    add(LedgerLine("Clock offset on that date", "UTC $offset", at = 2200f))
    // Only a birth time the reader gave is ever written out.
    f.utc?.takeIf { f.knownTime }?.let { utc ->
        // Universal Time is written on the 24-hour clock everywhere, as astronomers write it.
        val sameDay = f.birthDate == utc.toLocalDate()
        val time = utc.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US)) + " UT" +
            if (sameDay) "" else ", " + ChartReveal.dateLabel(utc.toLocalDate(), Locale.getDefault())
        add(LedgerLine("Birth moment in UT", time, at = 2700f, emphasis = true))
    }
}

internal fun daysLines(f: ChartRevealFacts): List<LedgerLine> {
    val j = f.julian ?: return emptyList()
    val utc = f.utc
    val dateDigits = if (utc != null) String.format(Locale.US, "%04d%02d%02d.%s", utc.year, utc.monthValue, utc.dayOfMonth,
        ChartMath.fixed(j.day - utc.dayOfMonth, 5).substringAfter('.')) else null
    return listOf(
        LedgerLine(if (j.shifted) "Y, M   (Jan, Feb count as 13, 14)" else "Y, M", "${j.year}, ${j.month}", at = 900f),
        LedgerLine("D   day + fraction, UT", ChartMath.fixed(j.day, 5), at = 1350f),
        LedgerLine("⌊365.25 (Y + 4716)⌋", "${j.yearTerm}", at = 1800f, rollFrom = "0", rollMs = 500f),
        LedgerLine("⌊30.6001 (M + 1)⌋", "${j.monthTerm}", at = 2250f),
        LedgerLine("B = 2 − A + ⌊A ÷ 4⌋", signed(j.b), at = 2700f),
        LedgerLine("− 1524.5", "−1524.5", at = 3150f),
        LedgerLine("JD", ChartMath.fixed(j.jd, 5), at = 3600f, typeMs = 160f, rollFrom = dateDigits, rollMs = 900f, ruleAbove = true, emphasis = true),
    )
}

internal fun turnLines(f: ChartRevealFacts): List<LedgerLine> {
    val d = f.daysFromJ2000 ?: return emptyList()
    val gmst = f.gmst
    val lst = f.lst
    val lon = f.longitude
    if (!f.knownTime || gmst == null || lst == null || lon == null) return listOf(
        LedgerLine("D = JD − 2451545.0", ChartMath.fixed(d, 5), at = 500f),
        LedgerLine("The sky turns, per day", "360.98565°", at = 900f),
        LedgerLine("Hour of birth", "not given", at = 1500f),
    )
    return listOf(
        LedgerLine("D = JD − 2451545.0", ChartMath.fixed(d, 5), at = 500f),
        LedgerLine("GMST ≈ 280.4606 + 360.98565 · D", deg(gmst, 4), at = 900f, typeMs = 500f, rollFrom = "000.0000", rollMs = 1500f),
        LedgerLine(if (lon >= 0) "+ east longitude" else "+ longitude (west is −)", signed(lon, 4) + "°", at = 2600f),
        LedgerLine("θ = LST, local sidereal time", deg(lst, 4), at = 3600f, ruleAbove = true, emphasis = true),
    )
}

internal fun horizonLines(f: ChartRevealFacts): List<LedgerLine> {
    val eps = f.obliquity ?: return emptyList()
    val epsLine = LedgerLine("ε = 23.4393 − 0.0000004 · D", deg(eps, 4), at = 800f)
    val asc = f.ascendantTropical
    val lat = f.latitude
    if (!f.knownTime || asc == null || lat == null) return buildList {
        add(epsLine)
        f.sun?.let { add(LedgerLine("Sun sign across the birth date", it.sign, at = 3000f)) }
        f.moon?.let { add(LedgerLine("Moon sign across the birth date", it.sign, at = 3250f)) }
    }
    return buildList {
        add(epsLine)
        add(LedgerLine("φ, latitude", signed(lat, 4) + "°", at = 1600f))
        if (f.ascendantFormulaAgrees && f.ascendantComputed != null) {
            add(LedgerLine("ASC = atan2( cos θ,", "", at = 2400f, typeMs = 300f))
            add(LedgerLine("   −(sin θ·cos ε + tan φ·sin ε) )", deg(asc, 2), at = 2700f, rollFrom = "000.00", emphasis = true))
        } else {
            add(LedgerLine("ASC, from your cast chart", deg(asc, 2), at = 2700f, emphasis = true))
        }
        val ayanamsa = f.ayanamsa
        val rising = f.rising
        if (f.frame == ZodiacFrame.Vedic && ayanamsa != null && rising != null) {
            add(LedgerLine("− ayanamsa (Lahiri)", "−" + deg(ayanamsa, 2), at = 4200f))
            add(LedgerLine("Sidereal ASC", deg(rising.longitude, 2), at = 4700f, ruleAbove = true, emphasis = true))
        } else {
            f.sun?.let { add(LedgerLine("Sun", deg(f.drawLongitude(it), 2), at = 3000f)) }
            f.moon?.let { add(LedgerLine("Moon", deg(f.drawLongitude(it), 2), at = 3250f)) }
        }
    }
}

@Composable
internal fun Ledger(lines: List<LedgerLine>, ms: () -> Float, modifier: Modifier = Modifier, complete: Boolean = false) {
    val c = OrbitaraTheme.colors
    val clock by rememberUpdatedState(ms)
    // Typing and digit rolls advance in 40 ms steps: at most 25 recompositions a second.
    val tick by remember { derivedStateOf { (clock() / 40f).toInt() } }
    val now = if (complete) Float.MAX_VALUE else tick * 40f
    val style = RevealTabular.copy(lineHeight = LedgerLineHeight)
    Column(modifier.fillMaxWidth()) {
        lines.forEach { line ->
            val t = now - line.at
            if (line.ruleAbove) {
                Box(Modifier.padding(vertical = 3.dp).fillMaxWidth().height(.7.dp)
                    .background(c.separatorOpaque.copy(alpha = if (t >= 0f) 1f else 0f)))
            }
            val chars = if (complete) line.label.length else ((t / line.typeMs) * line.label.length).toInt().coerceIn(0, line.label.length)
            val vt = if (complete) 1f else ((t - line.typeMs) / line.rollMs).coerceIn(0f, 1f)
            val value = when {
                !complete && t < line.typeMs -> ""
                line.rollFrom != null && vt < 1f -> rollDigits(line.rollFrom, line.value, vt)
                else -> line.value
            }
            val active = !complete && t >= 0f && t < line.typeMs + line.rollMs + 450f
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(line.label.take(chars), style = style, color = if (active) c.accentGold else c.textSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(value, style = style, color = if (line.emphasis) c.textPrimary else c.textPrimary.copy(alpha = .86f),
                    textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Each number dissolving into its sign: "169.02° → ⌊169.02 ÷ 30⌋ = 5" becomes "Virgo 19° 01′". */
@Composable
internal fun ResolveLedger(facts: ChartRevealFacts, ms: () -> Float, modifier: Modifier = Modifier, complete: Boolean = false) {
    val c = OrbitaraTheme.colors
    val style = RevealTabular.copy(lineHeight = LedgerLineHeight)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RevealPoint.entries.forEachIndexed { i, point ->
            val p = facts.placement(point)
            val start = 2600f + i * 300f
            Row(Modifier.fillMaxWidth().graphicsLayer { alpha = if (complete) 1f else ease(window(ms(), start, 350f)) },
                verticalAlignment = Alignment.CenterVertically) {
                Text(point.label, style = style.copy(fontSize = 11.sp, letterSpacing = 1.2.sp), color = c.accentGold,
                    modifier = Modifier.width(64.dp))
                if (p == null) {
                    Text(if (point == RevealPoint.Rising && !facts.knownTime) "needs a birth time" else "not confirmed", style = style,
                        color = c.textSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                } else {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        if (facts.exactMoment && !complete) {
                            val lon = ChartMath.fixed(p.longitude, 2)
                            Text("$lon° → ⌊$lon ÷ 30⌋ = ${p.signIndex}", style = style, color = c.textSecondary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.graphicsLayer {
                                    alpha = 1f - ease(window(ms(), start + 900f, 500f))
                                })
                        }
                        Text(if (facts.exactMoment) "${p.sign}   ${p.degreeLabel}" else p.sign, style = style.copy(fontSize = 15.sp), color = c.textPrimary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.graphicsLayer {
                                alpha = if (complete) 1f else ease(window(ms(), start + 900f, 500f))
                                translationY = (1f - alpha) * 4.dp.toPx()
                            })
                    }
                }
            }
        }
    }
}

private fun copyFor(stage: RevealScene.Stage, f: ChartRevealFacts): List<Pair<String, Float>> = when (stage) {
    // The brand line opens the film once, quietly, then the film proves it with real numbers.
    RevealScene.Coordinates -> listOf("Where astrology meets mathematics." to 300f, "A moment has coordinates." to 1900f)
    RevealScene.Days -> listOf("First, your birth as a count of days." to 300f)
    RevealScene.Turn -> if (f.knownTime) listOf("Then, how far the sky had turned." to 300f)
        else listOf("Then, how far the sky had turned." to 300f, "Without a birth time, this angle stays open." to 1900f)
    RevealScene.Horizon -> if (f.knownTime && f.ascendantTropical != null) listOf(
        "Where your horizon met the Sun’s path." to 300f,
        // Western readers keep a tropical story; the precession beat belongs to the Vedic frame only.
        (if (f.frame == ZodiacFrame.Vedic) f.ayanamsa?.let { a -> "Adjusted for precession: −${ChartMath.fixed(a, 1)}°." }
            else "Counted from the March equinox, as Western astrology does.").orEmpty() to 4100f,
    ) else listOf("The Sun’s path across the sky." to 300f,
        "Rising needs a confirmed birth time and place." to 3000f)
    RevealScene.Resolve -> listOf(
        "The signs your birth details can establish." to 300f,
        (if (f.exactMoment) "The first impression is only part of your story." else "An exact birth time can complete this reading.") to 4300f,
    )
}

@Composable
private fun SceneCopy(lines: List<Pair<String, Float>>, ms: () -> Float) {
    Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally) {
        lines.filter { it.first.isNotBlank() }.forEachIndexed { i, (text, at) ->
            if (i > 0) Spacer(Modifier.height(8.dp))
            Text(text, style = if (i == 0) RevealCopy.copy(color = OrbitaraTheme.colors.textPrimary)
                else RevealCopy.copy(fontSize = 19.sp, lineHeight = 25.sp, color = OrbitaraTheme.colors.textSecondary),
                modifier = Modifier.graphicsLayer {
                    val a = ease(window(ms(), at, 700f))
                    alpha = a; translationY = (1f - a) * 6.dp.toPx()
                })
        }
    }
}

@Composable
private fun WaitingCopy(facts: ChartRevealFacts, phase: NatalChartPhase) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(RevealTiming.SlowWaitMs); slow = true }
    val c = OrbitaraTheme.colors
    val line = when {
        !facts.hasCoordinates && phase == NatalChartPhase.CheckingSaved -> "Checking for a chart already cast for these details."
        !facts.hasCoordinates -> "Finding ${facts.placeShort.ifBlank { "your birthplace" }} and the time zone in use on ${facts.dateLabel}."
        else -> "Calculating your chart from the birth details you entered."
    }
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(line, fontFamily = OrbitaraSansFamily, fontSize = 16.sp, lineHeight = 24.sp, color = c.textPrimary, textAlign = TextAlign.Center)
        if (slow) {
            Spacer(Modifier.height(6.dp))
            Text("This can take a little longer on a slow connection.", fontFamily = OrbitaraSansFamily, fontSize = 14.sp,
                lineHeight = 21.sp, color = c.textSecondary, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun RevealError(result: NatalChartResult, onRetry: () -> Unit, onContinue: () -> Unit) {
    val c = OrbitaraTheme.colors
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("We couldn’t finish your chart.", fontFamily = OrbitaraSerifFamily, fontSize = 27.sp, lineHeight = 32.sp,
            color = c.textPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(when (result) {
            NatalChartResult.IncompleteBirthData -> "A full birth date and place are needed. You can add them in Profile."
            NatalChartResult.UnresolvedBirthPlace -> "We couldn’t locate that birth place. Try again, or update it in Profile."
            else -> "The calculation couldn’t finish. Your details are saved, so you can try again."
        }, fontFamily = OrbitaraSansFamily, fontSize = 16.sp, lineHeight = 24.sp, color = c.textSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        TodayPrimaryPill("Try again", onRetry, Modifier.fillMaxWidth())
        TextButton(onClick = onContinue, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Continue for now", color = c.textSecondary, fontSize = 14.sp)
        }
    }
}

// ─────────────────────────────────────────────────────────────── the film

/**
 * The birth-chart reveal. Plays Coordinates → Days → Turn → Horizon → Resolve on one canvas,
 * computing every number from the real birth moment, then asks for the Big Three.
 *
 * It never finishes early because the chart arrived early, and never pretends to have data it
 * doesn't: a stage that needs coordinates or positions waits, visibly and calmly, for them.
 */
@Composable
internal fun ChartRevealFilm(
    facts: ChartRevealFacts,
    phase: NatalChartPhase,
    failure: NatalChartResult?,
    timeline: RevealTimeline,
    geometry: RevealGeometry,
    handoff: () -> Float,
    onReveal: (continuous: Boolean) -> Unit,
    onRetry: () -> Unit,
    onContinueWithoutChart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalMotionPreferences.current.reduceMotion) {
        ChartRevealStill(facts, phase, failure, { onReveal(false) }, onRetry, onContinueWithoutChart, modifier)
        return
    }
    val latestFacts = rememberUpdatedState(facts)
    val reveal by rememberUpdatedState(onReveal)
    val haptic = rememberHapticFeedback()

    // The single timeline driver: one Animatable per stage, played with sequential animateTo.
    LaunchedEffect(timeline, timeline.skipped, failure) {
        if (failure != null) {
            timeline.scene = RevealScene.Error(failure, timeline.lastStage)
            return@LaunchedEffect
        }
        suspend fun await(ready: (ChartRevealFacts) -> Boolean) {
            while (!ready(latestFacts.value)) {
                delay(32)
            }
        }
        if (timeline.skipped) {
            if (!latestFacts.value.castComplete) {
                timeline.scene = RevealScene.Waiting(timeline.lastStage, RevealScene.Reveal(false))
                await { it.castComplete }
            }
            timeline.scene = RevealScene.Reveal(continuous = false)
            reveal(false)
            return@LaunchedEffect
        }
        for (stage in RevealScene.Stages) {
            val clock = timeline.clock(stage)
            if (clock.value >= 1f) continue
            if (stage == RevealScene.Horizon && !latestFacts.value.castComplete) {
                timeline.scene = RevealScene.Waiting(timeline.lastStage, stage)
                await { it.castComplete }
            }
            timeline.scene = stage
            timeline.lastStage = stage
            coroutineScope {
                if (stage == RevealScene.Coordinates) launch {
                    await { it.hasCoordinates || it.castComplete }
                    if (!latestFacts.value.hasCoordinates) return@launch
                    // The place resolved after the scene's clock ran out: stop waiting, draw the globe.
                    if ((timeline.scene as? RevealScene.Waiting)?.holding == RevealScene.Coordinates) {
                        timeline.scene = RevealScene.Coordinates
                    }
                    snapshotFlow { timeline.ms(RevealScene.Coordinates) }.first { it >= RevealTiming.GlobeStartMs }
                    timeline.globe.animateTo(1f, tween(RevealTiming.GlobeMs, easing = LinearEasing))
                }
                if (stage == RevealScene.Resolve) launch {
                    for (k in 0 until 12) {
                        snapshotFlow { timeline.ms(RevealScene.Resolve) }.first { it >= RevealTiming.sectorTickMs(k) + 200f }
                        haptic.play(HapticFeedbackType.Light)
                    }
                }
                clock.animateTo(1f, tween(RevealTiming.durationMs(stage, timeline.knownTime), easing = LinearEasing))
                if (stage == RevealScene.Coordinates && !latestFacts.value.hasCoordinates) {
                    timeline.scene = RevealScene.Waiting(RevealScene.Coordinates, RevealScene.Days)
                }
            }
        }
        if (!latestFacts.value.castComplete) {
            timeline.scene = RevealScene.Waiting(RevealScene.Resolve, RevealScene.Reveal(true))
            await { it.castComplete }
        }
        timeline.scene = RevealScene.Reveal(continuous = true)
        reveal(true)
    }
    LaunchedEffect(timeline.scene) {
        (timeline.scene as? RevealScene.Reveal)?.let { reveal(it.continuous) }
    }

    var skipReady by remember(timeline) { mutableStateOf(false) }
    LaunchedEffect(timeline) { delay(RevealTiming.SkipVisibleAfterMs); skipReady = true }
    val scene = timeline.scene
    val showSkip = skipReady && !timeline.skipped && (scene is RevealScene.Stage || scene is RevealScene.Waiting)
    val skipAlpha by animateFloatAsState(if (showSkip) 1f else 0f, tween(300), label = "reveal_skip")

    val c = OrbitaraTheme.colors
    val ink = rememberRevealInk()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val textAlpha: () -> Float = { if (timeline.scene is RevealScene.Reveal) 1f - window(handoff(), 0f, .35f) else 1f }

    Box(modifier.fillMaxSize().background(c.canvas)) {
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding().onGloballyPositioned { geometry.origin = it.positionInRoot() }) {
            val workingsHeight = with(density) { (LedgerLineHeight * 8).toDp() } + 8.dp
            val copyHeight = with(density) { (CopyLineHeight * 3).toDp() } + 12.dp
            val chrome = TopBarHeight + BandHeight + RuleHeight + workingsHeight + copyHeight + 16.dp
            val side = (maxHeight - chrome).coerceIn(150.dp, (maxWidth - 40.dp).coerceIn(150.dp, 380.dp))
            val scrolls = maxHeight < chrome + side

            // The instrument. Paths are built once per size and birth place; every animated value
            // is read inside onDrawBehind, so the scenes play without recomposition.
            Spacer(Modifier.matchParentSize().clearAndSetSemantics {}
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = when (val s = timeline.scene) {
                        is RevealScene.Error -> .3f
                        // A flowing reveal hands the ring to ChartRevealHandoff on its first frame.
                        is RevealScene.Reveal -> if (s.continuous) (if (handoff() > 0f) 0f else 1f) else 1f - window(handoff(), 0f, .4f)
                        else -> 1f
                    }
                }
                .drawWithCache {
                    val f = latestFacts.value
                    val inst = geometry.local(geometry.instrument)
                    val rule = geometry.local(geometry.rule)
                    val painter = RevealScenePainter(f, ink, RevealPaths(inst.center, inst.width / 2f * RING_FACTOR, f),
                        RevealLabels(measurer, f), rule)
                    onDrawBehind {
                        if (inst.isEmpty) return@onDrawBehind
                        val stage = timeline.holding
                        val ms = timeline.ms(stage)
                        with(painter) {
                            when (stage) {
                                RevealScene.Coordinates -> drawCoordinates(ms, timeline.globe.value)
                                RevealScene.Days -> drawDays(ms)
                                RevealScene.Turn -> drawTurn(ms)
                                RevealScene.Horizon -> drawHorizon(ms)
                                RevealScene.Resolve -> drawResolve(ms)
                            }
                        }
                    }
                })

            Column(Modifier.fillMaxSize().then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .graphicsLayer { alpha = textAlpha() }) {
                RevealTopBar {
                    TextButton(onClick = { timeline.skipped = true }, enabled = showSkip,
                        modifier = Modifier.heightIn(min = 48.dp).graphicsLayer { alpha = skipAlpha }) {
                        Text("Skip", fontFamily = OrbitaraSansFamily, fontSize = 14.sp, color = c.textSecondary)
                    }
                }
                Spacer(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(BandHeight)
                    .onGloballyPositioned { geometry.band = it.boundsInRoot() })
                Spacer(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(RuleHeight)
                    .onGloballyPositioned { geometry.rule = it.boundsInRoot() })
                Box(Modifier.fillMaxWidth().height(side), contentAlignment = Alignment.Center) {
                    Spacer(Modifier.size(side).onGloballyPositioned { geometry.instrument = it.boundsInRoot() })
                }
                Spacer(Modifier.height(8.dp))
                val workingsKey: Any = (scene as? RevealScene.Error) ?: timeline.holding
                AnimatedContent(workingsKey, transitionSpec = { fadeIn(tween(450, delayMillis = 120)) togetherWith fadeOut(tween(300)) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).heightIn(min = workingsHeight),
                    label = "reveal_workings") { key ->
                    when (key) {
                        is RevealScene.Error -> RevealError(key.result, onRetry, onContinueWithoutChart)
                        RevealScene.Coordinates -> Ledger(coordinatesLines(facts), ms = {
                            val g = timeline.globe.value
                            if (g > 0f) RevealTiming.GlobeStartMs + g * RevealTiming.GlobeMs
                            else min(timeline.ms(RevealScene.Coordinates), RevealTiming.GlobeStartMs - 1f)
                        })
                        RevealScene.Days -> Ledger(daysLines(facts), ms = { timeline.ms(RevealScene.Days) })
                        RevealScene.Turn -> Ledger(turnLines(facts), ms = { timeline.ms(RevealScene.Turn) })
                        RevealScene.Horizon -> Ledger(horizonLines(facts), ms = { timeline.ms(RevealScene.Horizon) })
                        RevealScene.Resolve -> ResolveLedger(facts, ms = { timeline.ms(RevealScene.Resolve) })
                    }
                }
                Box(Modifier.fillMaxWidth().heightIn(min = copyHeight).padding(horizontal = 28.dp, vertical = 6.dp),
                    contentAlignment = Alignment.TopCenter) {
                    when {
                        scene is RevealScene.Error -> Unit
                        scene is RevealScene.Waiting -> WaitingCopy(facts, phase)
                        else -> AnimatedContent(timeline.holding, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(280)) },
                            label = "reveal_copy") { stage -> SceneCopy(copyFor(stage, facts)) { timeline.ms(stage) } }
                    }
                }
            }

            RevealInputsLine(
                facts = facts,
                modifier = Modifier.matchParentSize(),
                collapse = {
                    if (timeline.holding == RevealScene.Coordinates && !timeline.skipped) ease(window(timeline.ms(RevealScene.Coordinates), 1100f, 900f)) else 1f
                },
                swap = { if (latestFacts.value.hasCoordinates) ease((timeline.globe.value - .45f) / .30f) else 0f },
                alpha = {
                    val appear = if (timeline.holding == RevealScene.Coordinates) ease(window(timeline.ms(RevealScene.Coordinates), 0f, 400f)) else 1f
                    if (timeline.scene is RevealScene.Reveal) appear * (1f - window(handoff(), .6f, .4f)) else appear
                },
                band = { geometry.local(geometry.band) },
                stackCenter = { geometry.local(geometry.instrument).center },
            )
        }
    }
}

/**
 * The hand-off: the resolved ring flies from the instrument into the Big Three emblem while the
 * gold hairline peels off it and straightens back into the rule it began as.
 */
@Composable
internal fun ChartRevealHandoff(
    facts: ChartRevealFacts,
    geometry: RevealGeometry,
    anchors: BigThreeAnchors,
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val ink = rememberRevealInk()
    val measurer = rememberTextMeasurer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    Spacer(modifier.fillMaxSize().clearAndSetSemantics {}
        .onGloballyPositioned { origin = it.positionInRoot() }
        .drawWithCache {
            val labels = RevealLabels(measurer, facts)
            val hair = Hairline()
            val from = geometry.instrument.translate(-origin)
            val to = anchors.emblem.translate(-origin)
            val rule = anchors.rule.translate(-origin)
            onDrawBehind {
                val h = progress()
                // At 0 the film is still drawing this same frame; take over from the first step.
                if (from.isEmpty || to.isEmpty || h <= 0f) return@onDrawBehind
                val move = ease(window(h, 0f, .75f))
                val center = Offset(from.center.x + (to.center.x - from.center.x) * move, from.center.y + (to.center.y - from.center.y) * move)
                val r = (from.width + (to.width - from.width) * move) / 2f * RING_FACTOR
                hair.ring(hair.a, center, r, r, facts.ringRotation)
                hair.rule(hair.b, rule.left, rule.right, rule.center.y)
                with(hair) { drawMorph(ease(window(h, .35f, .65f)), ink.gold, 1.1f * density) }
                drawResolvedRing(center, r, facts, ink, labels = labels, labelAlpha = 1f - window(h, 0f, .3f),
                    markerRadius = (3.2f + (EmblemMarkerDp - 3.2f) * move) * density)
            }
        })
}

// ─────────────────────────────────────────────────────────────── reduced motion

/**
 * Remove Animations: the same workings, designed as one still card. State changes crossfade
 * in 250 ms; nothing moves.
 */
@Composable
private fun ChartRevealStill(
    facts: ChartRevealFacts,
    phase: NatalChartPhase,
    failure: NatalChartResult?,
    onContinue: () -> Unit,
    onRetry: () -> Unit,
    onContinueWithoutChart: () -> Unit,
    modifier: Modifier,
) {
    val c = OrbitaraTheme.colors
    val ink = rememberRevealInk()
    val state = when {
        failure != null -> 2
        facts.castComplete -> 1
        else -> 0
    }
    Column(modifier.fillMaxSize().background(c.canvas).systemBarsPadding()) {
        RevealTopBar()
        RevealInputsLine(facts, Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(BandHeight))
        RevealRule()
        AnimatedContent(state, transitionSpec = {
            fadeIn(tween(RevealTiming.ReducedCrossfadeMs)) togetherWith fadeOut(tween(RevealTiming.ReducedCrossfadeMs - 50))
        }, modifier = Modifier.fillMaxSize(), label = "reveal_still") { s ->
            when (s) {
                0 -> Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) { WaitingCopy(facts, phase) }
                2 -> Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                    RevealError(failure ?: NatalChartResult.ServiceUnavailable, onRetry, onContinueWithoutChart)
                }
                else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(12.dp))
                    Spacer(Modifier.size(132.dp).clearAndSetSemantics {}.drawBehind {
                        drawResolvedRing(center, size.minDimension / 2f * RING_FACTOR, facts, ink)
                    })
                    Spacer(Modifier.height(16.dp))
                    Column(Modifier.fillMaxWidth().background(c.card, RoundedCornerShape(20.dp))
                        .border(.7.dp, c.separator, RoundedCornerShape(20.dp)).padding(18.dp)) {
                        listOf(
                            "A MOMENT HAS COORDINATES" to coordinatesLines(facts),
                            "YOUR BIRTH AS A COUNT OF DAYS" to daysLines(facts),
                            "HOW FAR THE SKY HAD TURNED" to turnLines(facts),
                            "WHERE YOUR HORIZON MET THE SUN’S PATH" to horizonLines(facts),
                        ).forEach { (title, lines) ->
                            if (lines.isEmpty()) return@forEach
                            Text(title, fontFamily = OrbitaraSansFamily, fontSize = 10.sp, letterSpacing = 1.3.sp, color = c.accentGold)
                            Spacer(Modifier.height(4.dp))
                            Ledger(lines, ms = { 0f }, complete = true)
                            Spacer(Modifier.height(14.dp))
                        }
                        Text("TWELVE PARTS OF 30°", fontFamily = OrbitaraSansFamily, fontSize = 10.sp, letterSpacing = 1.3.sp, color = c.accentGold)
                        Spacer(Modifier.height(6.dp))
                        ResolveLedger(facts, ms = { 0f }, complete = true)
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(if (facts.exactMoment) "The first impression is only part of your story." else "An exact birth time can complete this reading.",
                        style = RevealCopy.copy(fontSize = 22.sp, lineHeight = 28.sp, color = c.textPrimary))
                    Spacer(Modifier.height(18.dp))
                    TodayPrimaryPill("Continue", onContinue, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}
