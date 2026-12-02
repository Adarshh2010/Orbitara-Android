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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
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
import com.orbitara.astrology.theme.ReadingTypography
import com.orbitara.astrology.ui.home.today.*
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.delay

/** One readable area of the palm: its line id, label, and the trait tradition reads in it. */
internal data class PalmArea(val id: String, val label: String, val trait: String)

internal val PalmAreas = listOf(
    PalmArea("heart", "Heart line", "Emotional depth"),
    PalmArea("head", "Head line", "Focus and reasoning"),
    PalmArea("life", "Life line", "Vitality and resilience"),
    PalmArea("mounts", "Mounts", "Ambition and confidence"),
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

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        TodayEyebrow("Your palm, traced")
        Text("A closer look at the lines that make your hand your own", style = ReadingTypography.Heading.copy(fontSize = 30.sp, lineHeight = 36.sp), color = c.ink)
        if (photo != null) {
            PalmPhotoWithTraces(photo, tracesById, selected, showLines, reducedMotion, c.isDark)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (result.traces.isNotEmpty()) {
                    Text(if (showLines) "See the photo" else "See the lines", style = TodayCaption.copy(fontWeight = FontWeight.SemiBold),
                        color = c.gold, modifier = Modifier.clip(RoundedCornerShape(50))
                            .selectable(!showLines, role = Role.Switch, onClick = { showLines = !showLines })
                            .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 8.dp))
                }
            }
        }

        // No scores: a palmist reads shapes, not percentages. Each line's length stays beside its name.

        // Words with a short gold rule under the chosen one, as in the Library and Journal;
        // a row of filled pills was the last stock chip rail in the app.
        FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(22.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            (listOf(-1) + PalmAreas.indices).forEach { index ->
                val active = selected == index
                val label = if (index < 0) "All lines" else PalmAreas[index].label
                Row(
                    Modifier
                        .selectable(active, role = Role.Tab, onClick = {
                            selected = index
                        })
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(label, style = TodayCaption.copy(fontSize = 15.sp), color = if (active) c.ink else c.inkSecondary)
                        Spacer(Modifier.height(7.dp))
                        Box(Modifier.width(24.dp).height(1.dp).background(if (active) c.gold else androidx.compose.ui.graphics.Color.Transparent))
                    }
                    if (!isPro && index >= 0 && !com.orbitara.astrology.data.PalmReadingAccess.canRead(PalmAreas[index].id, isPro)) {
                        Spacer(Modifier.width(6.dp))
                        Text("PRO", style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold), color = c.gold,
                            modifier = Modifier.padding(bottom = 8.dp))
                    }
                }
            }
        }

        val texts = listOf(result.heartLine, result.headLine, result.lifeLine, result.mounts)
        if (selected < 0) {
            PalmAreas.forEachIndexed { index, area ->
                if (!com.orbitara.astrology.data.PalmReadingAccess.canRead(area.id, isPro)) PalmLockedArea(area, texts[index], onUnlock)
                else PalmAreaText(area, texts[index], result.metrics[area.id])
            }
        } else {
            val area = PalmAreas[selected]
            if (com.orbitara.astrology.data.PalmReadingAccess.canRead(area.id, isPro)) PalmAreaText(area, texts[selected], result.metrics[area.id])
            else PalmLockedArea(area, texts[selected], onUnlock)
        }
        if (!isPro) PalmProClose(onUnlock)
        TodayHairline()
        OrbitaraLockup(iconSize = 14.dp, textColor = c.inkMuted, markColor = c.gold)
    }
}

@Composable
private fun PalmAreaText(area: PalmArea, text: String, metric: PalmMetric?) {
    val c = rememberTodayColors()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(area.label, style = ReadingTypography.Heading, color = c.ink, modifier = Modifier.weight(1f))
            // The line's length as a plain word beside its name, not a bordered tag.
            metric?.length?.let { Text(it.replaceFirstChar(Char::uppercase), style = TodayCaption, color = c.inkSecondary) }
        }
        com.orbitara.astrology.theme.readingParagraphs(text).forEach { paragraph ->
            Text(paragraph, style = ReadingTypography.forText(paragraph), color = c.ink,
                modifier = Modifier.padding(top = 12.dp))
        }
        PALM_LORE[area.id]?.let { fact ->
            var expanded by rememberSaveable(area.id) { mutableStateOf(false) }
            androidx.compose.material3.TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Close the tradition note" else "About the tradition", style = TodayCaption, color = c.gold)
            }
            if (expanded) Text(fact, style = ReadingTypography.forText(fact, ReadingTypography.Body.copy(fontSize = 16.sp, lineHeight = 26.sp)), color = c.inkSecondary)
        }
    }
}

/** One true thing about each part of the hand, from the history of palmistry. */
private val PALM_LORE = mapOf(
    "heart" to "Classical palmists follow the upper crease from beneath the little finger towards the index finger. Its curve and ending belong to their symbolic language of affection and emotional expression.",
    "head" to "The head line crosses the middle of the palm. Classical readings compare its direction and its relationship to the life line when discussing practical thought, imagination and independence.",
    "life" to "The life line surrounds the thumb’s fleshy base, traditionally called the mount of Venus. Here it is a reflection on pace and change, never a measure of how long you will live.",
    "mounts" to "The raised areas of the palm take names from classical mythology. Jupiter sits beneath the index finger, Apollo beneath the ring finger, Venus at the thumb and Luna along the outer palm.",
)

/** Their own palm in the plate's ink and paper, each line drawn on in gold; the photo itself is one tap away. */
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
    val selectedId = PalmAreas.getOrNull(selected)?.id
    val focus by animateFloatAsState(if (selectedId == null) 0f else 1f, tween(350), label = "palm_focus")

    Box(Modifier.fillMaxWidth().aspectRatio(photo.width.toFloat() / photo.height).clip(RoundedCornerShape(24.dp))
        .semantics { contentDescription = "Your palm photograph with ${ordered.size} traced lines" }) {
        val toned by animateFloatAsState(if (showLines) 1f else 0f, tween(if (reducedMotion) 0 else 900), label = "palm_tone")
        val image = remember(photo) { photo.asImageBitmap() }
        Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        Image(image, null, Modifier.fillMaxSize().graphicsLayer { alpha = toned }, contentScale = ContentScale.Fit, colorFilter = PlateTone)
        if (showLines && ordered.isNotEmpty()) {
            Canvas(Modifier.matchParentSize()) {
                ordered.forEachIndexed { index, (area, trace) ->
                    val progress = (draw.value - index).coerceIn(0f, 1f)
                    if (progress <= 0f) return@forEachIndexed
                    val dim = if (selectedId == null || selectedId == area.id) 1f else 1f - 0.7f * focus
                    val emphasis = if (selectedId == area.id) 1f + 0.35f * focus else 1f
                    drawTrace(trace, FastOutSlowInEasing.transform(progress), dim, emphasis)
                }
            }
        }
    }
}

/** A photograph printed as the old plate is: ink for the shadows, paper for the light. */
internal val PlateTone = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
    androidx.compose.ui.graphics.ColorMatrix(
        floatArrayOf(
            0.331f, 0.653f, 0.122f, 0f, -14f,
            0.327f, 0.643f, 0.120f, 0f, -17f,
            0.312f, 0.614f, 0.115f, 0f, -19f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** The gold of the engraving's own lines, on the same paper by day and by night. */
private val PlateGold = Color(0xFF9A7220)
private val PlatePaper = Color(0xFFF5EFE3)

private fun DrawScope.drawTrace(trace: PalmLineTrace, progress: Float, alpha: Float, emphasis: Float) {
    val path = smoothPath(trace.points, size)
    val measure = PathMeasure().apply { setPath(path, false) }
    val length = measure.length
    if (length <= 0f) return
    val visible = Path()
    measure.getSegment(0f, length * progress, visible, true)
    val w = 2.6.dp.toPx() * emphasis
    // A hair of paper either side keeps the gold clear of the shadows it crosses.
    drawPath(visible, PlatePaper.copy(alpha = 0.75f * alpha), style = Stroke(w * 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(visible, PlateGold.copy(alpha = alpha), style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // The pen, while the line is being drawn.
    if (progress < 1f) drawCircle(PlateGold.copy(alpha = alpha), w * 1.5f, measure.getPosition(length * progress))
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

/**
 * A Pro chapter, opened a line's worth: its name, the first sentence of the reader's own
 * reading of that line fading out, and the way in. The words are theirs, from their photo;
 * the rest waits behind Pro.
 */
@Composable
private fun PalmLockedArea(area: PalmArea, text: String, onUnlock: () -> Unit) {
    val c = rememberTodayColors()
    val opening = remember(text) {
        com.orbitara.astrology.theme.readingParagraphs(text).firstOrNull()
            ?.let { p -> Regex("^.+?[.!?](\\s|$)").find(p)?.value?.trim() ?: p }
            ?.takeIf { it.isNotBlank() }
    }
    Column(
        Modifier.fillMaxWidth().selectable(false, role = Role.Button, onClick = onUnlock),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(area.label, style = ReadingTypography.Heading, color = c.ink, modifier = Modifier.weight(1f))
            Text("PRO", style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold), color = c.gold)
        }
        if (opening != null) {
            Text(
                opening,
                style = ReadingTypography.forText(opening),
                color = c.ink,
                maxLines = 3,
                modifier = Modifier
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        // The sentence fades as it goes, the way a page turns under your thumb.
                        drawRect(
                            brush = androidx.compose.ui.graphics.Brush.verticalGradient(0.35f to Color.Black, 1f to Color.Transparent),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                        )
                    },
            )
        }
        Text(
            if (area.id == "life") "Read your life line with Pro" else "Read your mounts with Pro",
            style = TodayCaption.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = c.gold,
            modifier = Modifier.heightIn(min = 44.dp).wrapContentHeight(),
        )
    }
}

/** For free readers, after the chapters: what the rest of their hand holds, and one way in. */
@Composable
private fun PalmProClose(onUnlock: () -> Unit) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TodayHairline()
        Text("Your whole hand, read", style = ReadingTypography.Heading.copy(fontSize = 24.sp, lineHeight = 32.sp), color = c.ink)
        Text(
            "Pro reads your life line and every mount from this same photo, and gives you ten questions a day to ask about what your palm shows.",
            style = TodayBody.copy(fontSize = 16.sp, lineHeight = 24.sp),
            color = c.inkSecondary,
        )
        com.orbitara.astrology.ui.home.today.TodayPrimaryPill("Open with Pro", onClick = onUnlock, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    }
}
