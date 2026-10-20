package com.orbitara.astrology.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PalmLineTrace
import com.orbitara.astrology.data.PalmMetric
import com.orbitara.astrology.data.PalmReadingResult
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.home.today.*
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.delay

/** One readable area of the palm: its line id, label, the trait tradition reads in it, and its ink. */
internal data class PalmArea(val id: String, val label: String, val trait: String, val day: Color, val night: Color) {
    fun color(dark: Boolean) = if (dark) night else day
}

internal val PalmAreas = listOf(
    PalmArea("heart", "Heart line", "Emotional depth", Color(0xFFA8514F), Color(0xFFF0A9A3)),
    PalmArea("head", "Head line", "Focus and reasoning", Color(0xFF3F6A93), Color(0xFF9EC2E8)),
    PalmArea("life", "Life line", "Vitality and resilience", Color(0xFF9C7224), Color(0xFFF0CB7E)),
    PalmArea("mounts", "Mounts", "Ambition and confidence", Color(0xFF6A5D98), Color(0xFFC3B7EC)),
)

/**
 * The finished palm reading.
 *
 * Every number on this page comes from the reader's `metrics` for this photo; nothing is
 * defaulted or derived from the text. When the reader returned none (an older server), the
 * score panel is left out rather than filled with zeros. The traced lines are the reader's
 * own approximate annotations, smoothed through their points but never moved.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PalmLineReport(
    result: PalmReadingResult,
    photo: Bitmap?,
    modifier: Modifier = Modifier,
    /** Everyone sees the scorecard. Heart and head chapters are free; life and mounts are Pro. */
    isPro: Boolean = true,
    onUnlock: () -> Unit = {},
) {
    val c = rememberTodayColors()
    val reducedMotion = LocalMotionPreferences.current.reduceMotion
    // -1 shows every line together; otherwise the index into PalmAreas.
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    var showLines by rememberSaveable { mutableStateOf(true) }
    val tracesById = remember(result.traces) { result.traces.associateBy { it.id } }

    Column(modifier.fillMaxWidth().background(OrbitaraTheme.colors.canvas), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        TodayEyebrow("Your palm, traced")
        if (photo != null) {
            PalmPhotoWithTraces(photo, tracesById, selected, showLines, reducedMotion, c.isDark)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PalmAreas.filter { it.id in tracesById }.forEach { area ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(area.color(c.isDark)))
                        Spacer(Modifier.width(5.dp))
                        Text(area.label.removeSuffix(" line"), style = TodayCaption, color = c.inkSecondary)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (result.traces.isNotEmpty()) {
                    Text(if (showLines) "Original" else "Show lines", style = TodayCaption.copy(fontWeight = FontWeight.SemiBold),
                        color = c.gold, modifier = Modifier.clip(RoundedCornerShape(50))
                            .selectable(!showLines, role = Role.Switch, onClick = { showLines = !showLines })
                            .padding(horizontal = 10.dp, vertical = 8.dp))
                }
            }
        }

        if (result.metrics.isNotEmpty()) PalmSignatureCard(result.metrics, reducedMotion, onSelect = { selected = it })

        FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf(-1) + PalmAreas.indices).forEach { index ->
                val active = selected == index
                val label = if (index < 0) "All lines" else PalmAreas[index].label
                val dot = if (index < 0) c.gold else PalmAreas[index].color(c.isDark)
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (active) c.ink else c.ink.copy(alpha = .06f))
                        .selectable(active, role = Role.Tab, onClick = {
                            selected = index
                        })
                        .heightIn(min = 44.dp).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
                    Spacer(Modifier.width(7.dp))
                    Text(label, style = TodayCaption, color = if (active) OrbitaraTheme.colors.canvas else c.ink)
                    if (!isPro && index >= 0 && !com.orbitara.astrology.data.PalmReadingAccess.canRead(PalmAreas[index].id, isPro)) {
                        Spacer(Modifier.width(6.dp))
                        Text("PRO", style = TodayCaption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = c.gold)
                    }
                }
            }
        }

        val texts = listOf(result.heartLine, result.headLine, result.lifeLine, result.mounts)
        if (selected < 0) {
            PalmAreas.forEachIndexed { index, area ->
                if (!com.orbitara.astrology.data.PalmReadingAccess.canRead(area.id, isPro)) PalmLockedArea(area, onUnlock)
                else PalmAreaText(area, texts[index], result.metrics[area.id])
            }
        } else {
            val area = PalmAreas[selected]
            if (com.orbitara.astrology.data.PalmReadingAccess.canRead(area.id, isPro)) PalmAreaText(area, texts[selected], result.metrics[area.id])
            else PalmLockedArea(area, onUnlock)
        }
        Text(if (result.traces.isNotEmpty()) "Traced from your photo and read in the tradition of Cheiro, the palmist who read the hands of Mark Twain and Oscar Wilde."
            else "Read from your photo in the tradition of Cheiro, the palmist who read the hands of Mark Twain and Oscar Wilde.",
            style = TodayCaption, color = c.inkSecondary)
        TodayHairline()
        OrbitaraLockup(iconSize = 14.dp, textColor = c.inkMuted, markColor = c.gold)
    }
}

@Composable
private fun PalmAreaText(area: PalmArea, text: String, metric: PalmMetric?) {
    val c = rememberTodayColors()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(area.color(c.isDark)))
            Spacer(Modifier.width(10.dp))
            Text(area.label, style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 30.sp), color = c.ink, modifier = Modifier.weight(1f))
            metric?.length?.let { Text(it.replaceFirstChar(Char::uppercase), style = TodayCaption, color = c.inkSecondary,
                modifier = Modifier.border(1.dp, c.hairline, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp)) }
        }
        Text(when (area.id) {
            "heart" -> "The way you let someone in"
            "head" -> "The conversations inside your head"
            "life" -> "How you find your feet again"
            else -> "What you reach for"
        }, style = TodayCaption, color = c.gold)
        text.split(Regex("\\n\\s*\\n")).filter { it.isNotBlank() }.forEach { paragraph ->
            Text(paragraph.trim(), style = TodayBody.copy(fontSize = 18.sp, lineHeight = 29.sp), color = c.ink,
                modifier = Modifier.padding(top = 8.dp))
        }
        PALM_LORE[area.id]?.let { fact ->
            Spacer(Modifier.height(12.dp))
            TodayHairline()
            Spacer(Modifier.height(10.dp))
            Text("WORTH KNOWING", style = TodayCaption.copy(fontSize = 11.sp, letterSpacing = 1.4.sp), color = c.gold)
            Text(fact, style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 17.sp, lineHeight = 24.sp), color = c.inkSecondary)
        }
    }
}

/** One true thing about each part of the hand, from the history of palmistry. */
private val PALM_LORE = mapOf(
    "heart" to "The creases in your palm formed before you were born, around the third month in the womb. " +
        "Palmists read the heart line from the edge under your little finger, travelling towards the index finger.",
    "head" to "In most hands the head line begins joined to the life line. Classical palmists read the point " +
        "where the two part as the moment you started trusting your own judgement.",
    "life" to "The life line curves around the mount of Venus, the fleshy pad at the base of your thumb. " +
        "Traditional palmists read it for vitality, appetite for life and the big changes of direction.",
    "mounts" to "The seven mounts are named after the seven planets the ancients could see: Venus at the thumb, " +
        "Jupiter under the index finger, Saturn under the middle, the Sun under the ring finger, Mercury under the " +
        "little finger, the Moon on the outer edge, and Mars across the centre.",
)

/** The photo, untouched, with each traced line drawing itself on in turn. */
@Composable
private fun PalmPhotoWithTraces(
    photo: Bitmap,
    traces: Map<String, PalmLineTrace>,
    selected: Int,
    showLines: Boolean,
    reducedMotion: Boolean,
    dark: Boolean,
) {
    val ordered = remember(traces) { PalmAreas.mapNotNull { area -> traces[area.id]?.let { area to it } } }
    // 0..n: line i is drawn while the value passes from i to i + 1.
    val draw = remember(traces) { Animatable(if (reducedMotion) ordered.size.toFloat() else 0f) }
    LaunchedEffect(traces, showLines) {
        if (!showLines || reducedMotion) { draw.snapTo(ordered.size.toFloat()); return@LaunchedEffect }
        draw.snapTo(0f)
        delay(250)
        draw.animateTo(ordered.size.toFloat(), tween(1100 * ordered.size.coerceAtLeast(1), easing = LinearEasing))
    }
    // No travelling highlight on the drawn lines: a glint reads as decoration, not a reading.
    val shimmer: androidx.compose.runtime.State<Float>? = null
    val selectedId = PalmAreas.getOrNull(selected)?.id
    val focus by animateFloatAsState(if (selectedId == null) 0f else 1f, tween(350), label = "palm_focus")

    Box(Modifier.fillMaxWidth().aspectRatio(photo.width.toFloat() / photo.height).clip(RoundedCornerShape(24.dp))
        .semantics { contentDescription = "Your palm photograph with ${ordered.size} traced lines" }) {
        Image(photo.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        if (showLines && ordered.isNotEmpty()) {
            Canvas(Modifier.matchParentSize()) {
                // A light veil makes the lines legible on any skin tone and lighting.
                drawRect(Color.Black.copy(alpha = 0.22f))
                ordered.forEachIndexed { index, (area, trace) ->
                    val progress = (draw.value - index).coerceIn(0f, 1f)
                    if (progress <= 0f) return@forEachIndexed
                    val dim = if (selectedId == null || selectedId == area.id) 1f else 1f - 0.7f * focus
                    val emphasis = if (selectedId == area.id) 1f + 0.35f * focus else 1f
                    drawGlowingTrace(trace, area.color(true), FastOutSlowInEasing.transform(progress), dim, emphasis, shimmer?.value)
                }
            }
        }
    }
}

private fun DrawScope.drawGlowingTrace(trace: PalmLineTrace, color: Color, progress: Float, alpha: Float, emphasis: Float, shimmer: Float?) {
    val path = smoothPath(trace.points, size)
    val measure = PathMeasure().apply { setPath(path, false) }
    val length = measure.length
    if (length <= 0f) return
    val visible = Path()
    measure.getSegment(0f, length * progress, visible, true)
    val w = 2.6.dp.toPx() * emphasis
    // Soft outer glow, a dark keyline for contrast, then the bright core.
    drawPath(visible, color.copy(alpha = 0.22f * alpha), style = Stroke(w * 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(visible, Color.Black.copy(alpha = 0.45f * alpha), style = Stroke(w * 2.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(visible, color.copy(alpha = alpha), style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    if (progress < 1f) {
        // The pen tip while the line is being drawn.
        val tip = measure.getPosition(length * progress)
        drawCircle(color.copy(alpha = 0.35f * alpha), w * 4f, tip)
        drawCircle(Color.White.copy(alpha = alpha), w * 1.1f, tip)
    }
}

/** Catmull-Rom through the reader's points: a smooth stroke that still passes through every one. */
private fun smoothPath(points: List<List<Float>>, size: Size): Path {
    val pts = points.map { Offset(it[0] * size.width, it[1] * size.height) }
    return Path().apply {
        if (pts.isEmpty()) return@apply
        moveTo(pts[0].x, pts[0].y)
        for (i in 0 until pts.lastIndex) {
            val p0 = pts[(i - 1).coerceAtLeast(0)]
            val p1 = pts[i]
            val p2 = pts[i + 1]
            val p3 = pts[(i + 2).coerceAtMost(pts.lastIndex)]
            cubicTo(
                p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f,
                p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f,
                p2.x, p2.y,
            )
        }
    }
}

/** The headline numbers: a four-arc ring, then one counting bar per area. */
@Composable
private fun PalmSignatureCard(metrics: Map<String, PalmMetric>, reducedMotion: Boolean, onSelect: (Int) -> Unit) {
    val c = rememberTodayColors()
    val scored = PalmAreas.mapNotNull { area -> metrics[area.id]?.strength?.let { area to it } }
    val average = if (scored.isEmpty()) null else scored.sumOf { it.second } / scored.size
    val progress = remember(metrics) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(metrics) { if (!reducedMotion) progress.animateTo(1f, tween(1500, easing = FastOutSlowInEasing)) }
    val p = progress.value

    TodayCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        TodayEyebrow("Palm signature", modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(14.dp))
        if (average != null) {
            Box(Modifier.size(176.dp).align(Alignment.CenterHorizontally).semantics { contentDescription = "Palm signature $average percent" }, contentAlignment = Alignment.Center) {
                val track = c.ink.copy(alpha = 0.08f)
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 11.dp.toPx()
                    val gap = 10f
                    val sweepEach = 90f - gap
                    PalmAreas.forEachIndexed { index, area ->
                        val start = -90f + index * 90f + gap / 2f
                        val inset = stroke / 2f + 2.dp.toPx()
                        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                        val topLeft = Offset(inset, inset)
                        drawArc(track, start, sweepEach, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                        val value = metrics[area.id]?.strength ?: return@forEachIndexed
                        drawArc(area.color(c.isDark), start, sweepEach * value / 100f * p, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${(average * p).toInt()}%", style = TextStyle(fontFamily = OrbitaraSansFamily, fontWeight = FontWeight.Bold, fontSize = 42.sp, lineHeight = 44.sp, letterSpacing = (-1.2).sp), color = c.ink)
                    Text("average of ${scored.size} areas", style = TodayCaption, color = c.inkSecondary)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
        PalmAreas.forEachIndexed { index, area ->
            val metric = metrics[area.id]
            PalmMetricRow(area, metric, p, onClick = { onSelect(index) })
            if (index < PalmAreas.lastIndex) Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun PalmMetricRow(area: PalmArea, metric: PalmMetric?, progress: Float, onClick: () -> Unit) {
    val c = rememberTodayColors()
    val color = area.color(c.isDark)
    val strength = metric?.strength
    val ink by animateColorAsState(if (strength == null) c.inkMuted else c.ink, label = "metric_ink")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).selectable(false, role = Role.Button, onClick = onClick).padding(vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(area.trait, style = TodayBody.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = ink)
                Text(area.label, style = TodayCaption, color = c.inkSecondary)
            }
            Text(if (strength != null) "${(strength * progress).toInt()}%" else "—",
                style = TextStyle(fontFamily = OrbitaraSansFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, fontFeatureSettings = "tnum"), color = if (strength != null) color else c.inkMuted)
        }
        Spacer(Modifier.height(7.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(c.ink.copy(alpha = 0.08f))) {
            if (strength != null) Box(Modifier.fillMaxHeight().fillMaxWidth(strength / 100f * progress).clip(RoundedCornerShape(50))
                .background(color))
        }
        Spacer(Modifier.height(5.dp))
        Text(
            when {
                metric == null -> "Not assessed in this photo"
                strength == null -> "Too faint in this photo to score · clarity ${metric.clarity}%"
                else -> "Seen in your photo with ${metric.clarity}% clarity"
            },
            style = TodayCaption.copy(fontSize = 11.sp), color = c.inkMuted,
        )
    }
}

/** Preview the next chapter without exposing its paid reading. */
@Composable
private fun PalmLockedArea(area: PalmArea, onUnlock: () -> Unit) {
    val c = rememberTodayColors()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).selectable(false, role = Role.Button, onClick = onUnlock)
            .border(1.dp, c.gold.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(area.color(c.isDark)))
            Spacer(Modifier.width(10.dp))
            Text(area.label, style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 30.sp), color = c.ink, modifier = Modifier.weight(1f))
            Text("PRO", style = TodayCaption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = c.gold)
        }
        Text(if (area.id == "life") "You’ve read about your heart and mind. Next comes the way you meet change, find your pace, and begin again."
            else "Some wishes are easy to say out loud. Others show up in what you keep working toward. Explore the mounts of your palm in the next chapter.",
            style = TodayBody.copy(fontSize = 15.sp, lineHeight = 22.sp), color = c.inkSecondary)
        Text("Open with Pro", style = TodayCaption.copy(fontWeight = FontWeight.SemiBold), color = c.gold)
    }
}
