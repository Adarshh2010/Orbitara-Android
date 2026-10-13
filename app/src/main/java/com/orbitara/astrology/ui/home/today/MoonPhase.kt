package com.orbitara.astrology.ui.home.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.utils.HapticFeedbackType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.utils.LocalMotionPreferences
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs
import kotlin.math.roundToInt
import com.orbitara.astrology.ui.components.DataInfoButton
import com.orbitara.astrology.ui.components.DataInfos
import com.orbitara.astrology.ui.components.OrbitaraIcons

private const val SYNODIC_MONTH_DAYS = 29.530588853
private val ShadowColor = Color(0xFF040406)
private val EaseSettle = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * The Moon as it actually looks tonight.
 *
 * A real lunar photograph (res/drawable/real_moon_hd, alpha-masked to the disc) with the
 * unlit part drawn over it from the computed illuminated fraction. The shadow is not solid:
 * at 90% it leaves the maria faintly visible, which is earthshine, and is what a thin
 * crescent really looks like to the eye.
 *
 * Geometry: the terminator is the half-ellipse whose horizontal semi-axis is r·|1 − 2k| for
 * illuminated fraction k. Drawn for a waxing moon (lit on the right, as seen from the
 * northern hemisphere) and mirrored for a waning one.
 *
 * On first appearance the phase sweeps in from new to tonight's value — the only motion on
 * the disc besides a slow halo. Reduce Motion shows tonight's phase immediately.
 */
@Composable
fun MoonPhaseDisc(
    illuminatedFraction: Float,
    isWaxing: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val moon: ImageBitmap = ImageBitmap.imageResource(R.drawable.real_moon_hd)
    val target = illuminatedFraction.coerceIn(0f, 1f)

    val fraction = remember { Animatable(if (motion.reduceMotion) target else 0f) }
    LaunchedEffect(target, motion.reduceMotion) {
        if (motion.reduceMotion) fraction.snapTo(target)
        else fraction.animateTo(target, tween(1700, easing = EaseSettle))
    }

    // A faint halo: the scattered light a bright Moon really has, shimmering slowly the way
    // moonlight does through moving air. The disc itself never moves.
    val halo: State<Float> = if (motion.allowAmbientMotion) {
        androidx.compose.animation.core.rememberInfiniteTransition(label = "moon_halo").animateFloat(
            initialValue = 0.45f,
            targetValue = 0.8f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.tween(9_000, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "moon_halo_phase",
        )
    } else {
        remember { mutableFloatStateOf(0.6f) }
    }

    Canvas(modifier = modifier.size(size).clearAndSetSemantics { }) {
        val r = this.size.minDimension / 2f
        val center = this.center

        val haloR = r * 1.6f
        val haloAlpha = (if (c.isDark) 0.17f else 0.13f) * halo.value * (0.35f + 0.65f * fraction.value)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFF4EFE2).copy(alpha = haloAlpha), Color.Transparent),
                center,
                haloR,
            ),
            radius = haloR,
            center = center,
        )

        val disc = Path().apply { addOval(Rect(center, r)) }
        clipPath(disc) {
            drawImage(
                image = moon,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(moon.width, moon.height),
                dstOffset = IntOffset((center.x - r).roundToInt(), (center.y - r).roundToInt()),
                dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()),
            )
            // Limb darkening: the edge of a sphere reflects less light toward the viewer.
            drawCircle(
                brush = Brush.radialGradient(
                    0.60f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.34f),
                    center = center,
                    radius = r,
                ),
                radius = r,
                center = center,
            )
            if (isWaxing) {
                drawPhaseShadow(center, r, fraction.value)
            } else {
                withTransform({ scale(-1f, 1f, pivot = center) }) {
                    drawPhaseShadow(center, r, fraction.value)
                }
            }
        }
    }
}

private fun DrawScope.drawPhaseShadow(center: Offset, r: Float, fraction: Float) {
    val path = phaseShadowPath(center, r, fraction)
    drawPath(path, ShadowColor.copy(alpha = 0.9f))
    // A soft band across the terminator. Real terminators are not razor edges: the Sun is a
    // disc, not a point, and the lunar surface is rough.
    drawPath(path, ShadowColor.copy(alpha = 0.32f), style = Stroke(width = r * 0.09f, cap = StrokeCap.Round))
}

/** The unlit region of a waxing moon with illuminated fraction [fraction]. */
private fun phaseShadowPath(center: Offset, r: Float, fraction: Float): Path {
    val path = Path()
    val circle = Rect(center, r)
    val ex = r * abs(1f - 2f * fraction)
    val ellipse = Rect(center.x - ex, center.y - r, center.x + ex, center.y + r)
    path.moveTo(center.x, center.y - r)
    // Unlit limb: top → left → bottom.
    path.arcTo(circle, -90f, -180f, false)
    // Terminator back to the top: through the right while a crescent, through the left once
    // gibbous.
    if (fraction < 0.5f) path.arcTo(ellipse, 90f, -180f, false)
    else path.arcTo(ellipse, 90f, 180f, false)
    path.close()
    return path
}

/**
 * The Moon as an almanac engraving, for the light theme: a fine ink circle, the lit part left
 * as bare paper, and the unlit part shaded with parallel hatching, the way a printed plate
 * would show it. Same geometry and the same one-time phase sweep as [MoonPhaseDisc]; nothing
 * moves once it has settled.
 */
@Composable
fun EngravedMoonDisc(
    illuminatedFraction: Float,
    isWaxing: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val target = illuminatedFraction.coerceIn(0f, 1f)
    val fraction = remember { Animatable(if (motion.reduceMotion) target else 0f) }
    LaunchedEffect(target, motion.reduceMotion) {
        if (motion.reduceMotion) fraction.snapTo(target)
        else fraction.animateTo(target, tween(1700, easing = EaseSettle))
    }
    Canvas(modifier = modifier.size(size).clearAndSetSemantics { }) {
        val r = this.size.minDimension / 2f - 6.dp.toPx()
        val center = this.center
        val shadow = phaseShadowPath(center, r, fraction.value)
        val gap = 3.2.dp.toPx()
        val hatch = 0.8.dp.toPx()
        withTransform({ if (!isWaxing) scale(-1f, 1f, pivot = center) }) {
            clipPath(shadow) {
                // Diagonal hatching across the disc's bounding box, clipped to the shadow.
                var t = -2f * r
                while (t <= 2f * r) {
                    drawLine(
                        color = c.ink.copy(alpha = 0.55f),
                        start = Offset(center.x + t - r, center.y + r),
                        end = Offset(center.x + t + r, center.y - r),
                        strokeWidth = hatch,
                    )
                    t += gap
                }
            }
            // The terminator, drawn as a soft ink edge.
            drawPath(shadow, color = c.ink.copy(alpha = 0.18f), style = Stroke(width = 1.dp.toPx()))
        }
        drawCircle(c.ink.copy(alpha = 0.8f), radius = r, center = center, style = Stroke(width = 1.1.dp.toPx()))
        // A second, fainter ring: the printer's rule around the plate.
        drawCircle(c.gold.copy(alpha = 0.55f), radius = r + 4.dp.toPx(), center = center, style = Stroke(width = 0.7.dp.toPx()))
    }
}

/**
 * Tonight's Moon, read from the sky above the user rather than from a table.
 *
 * [sky] is null while it is being computed; [hasLocalHorizon] is false when no real location
 * is known, in which case rise and set times are hidden rather than shown for somewhere else.
 */
@Composable
fun MoonCard(
    sky: LocalMoonSky?,
    hasLocalHorizon: Boolean,
    modifier: Modifier = Modifier,
    onOpenHistory: () -> Unit = {},
    onAskImpact: (String) -> Unit = {},
) {
    val c = rememberTodayColors()
    // Open on the canvas like the reading above it; the whole section is still one tap target.
    Column(
        modifier = modifier.fillMaxWidth().then(
            if (sky != null) {
                Modifier.pressable(
                    scaleTo = 0.985f,
                    haptic = HapticFeedbackType.Light,
                    role = Role.Button,
                    onClick = onOpenHistory,
                )
            } else {
                Modifier
            },
        ),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TodayEyebrow("Tonight's moon")
            DataInfoButton(DataInfos.moonPhase)
            Spacer(Modifier.weight(1f))
            if (sky != null) {
                Text("Last 7 nights", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted)
                Icon(
                    imageVector = OrbitaraIcons.ChevronRight,
                    contentDescription = null,
                    tint = c.inkMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Spacer(Modifier.height(18.dp))

        if (sky == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(c.inkMuted.copy(alpha = 0.14f)),
                )
                Spacer(Modifier.width(20.dp))
                SkeletonLines(lines = 3, modifier = Modifier.weight(1f))
            }
            return@Column
        }

        val waxing = if (sky.isWaxing) "growing" else "shrinking"
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = "Tonight's moon: ${sky.phaseName}, ${sky.illuminatedPercent} percent lit and $waxing" +
                    if (sky.moonSignWestern.isNotBlank()) ", in ${sky.moonSignWestern}" else ""
            },
        ) {
            MoonWindow(sky)
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = sky.phaseName,
                    style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 35.sp),
                    color = c.ink,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${sky.illuminatedPercent}% lit · $waxing · day ${lunarDay(sky.ageDays)}",
                    style = TodayCaption.copy(fontSize = 14.sp),
                    color = c.inkSecondary,
                )
                if (sky.moonSignWestern.isNotBlank()) {
                    Text(
                        text = "Moon in ${sky.moonSignWestern}",
                        style = TodayCaption.copy(fontSize = 14.sp),
                        color = c.inkSecondary,
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        LunarCycleTrack(ageDays = sky.ageDays)

        Spacer(Modifier.height(20.dp))
        MoonInRealLife(sky)

        Spacer(Modifier.height(20.dp))
        TodaySecondaryPill(
            text = "How does this Moon affect me?",
            onClick = { onAskImpact(moonImpactQuestion(sky)) },
        )

        if (hasLocalHorizon && (sky.moonrise != null || sky.moonset != null)) {
            Spacer(Modifier.height(18.dp))
            TodayHairline()
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                RiseSetCell("Moonrise", sky.moonrise, Modifier.weight(1f))
                RiseSetCell("Moonset", sky.moonset, Modifier.weight(1f))
            }
        }
    }
}

/**
 * In dark mode the real photographed Moon sits directly on the night canvas. In light mode a
 * pale photo on parchment has no contrast, so the Moon is drawn instead, as an engraving.
 */
@Composable
private fun MoonWindow(sky: LocalMoonSky) {
    val fraction = sky.illuminatedFraction.toFloat()
    MoonPhaseDisc(illuminatedFraction = fraction, isWaxing = sky.isWaxing, size = 104.dp)
}

/** Where tonight falls in the 29.5-day cycle: new → full → new. */
@Composable
private fun LunarCycleTrack(ageDays: Double, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val canvasColor = com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas
    val position = (ageDays / SYNODIC_MONTH_DAYS).toFloat().coerceIn(0f, 1f)
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
        ) {
            val y = size.height / 2f
            val stroke = 1.2.dp.toPx()
            drawLine(c.inkMuted.copy(alpha = 0.28f), Offset(0f, y), Offset(size.width, y), stroke, StrokeCap.Round)
            drawLine(c.gold.copy(alpha = 0.75f), Offset(0f, y), Offset(size.width * position, y), stroke, StrokeCap.Round)
            // Quarter ticks, like a ruler; the full moon's is a little taller.
            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { f ->
                val half = if (f == 0.5f) 5.dp.toPx() else 3.dp.toPx()
                val x = (size.width * f).coerceIn(stroke / 2f, size.width - stroke / 2f)
                drawLine(
                    color = if (f <= position) c.gold else c.inkMuted.copy(alpha = 0.5f),
                    start = Offset(x, y - half),
                    end = Offset(x, y + half),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            // Tonight: an open ring on the line, cut out of the canvas behind it.
            val here = Offset(size.width * position, y)
            drawCircle(canvasColor, radius = 5.dp.toPx(), center = here)
            drawCircle(c.gold, radius = 4.5.dp.toPx(), center = here, style = Stroke(width = 1.4.dp.toPx()))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("New", style = TodayCaption.copy(fontSize = 11.sp), color = c.inkMuted)
            Text("Full", style = TodayCaption.copy(fontSize = 11.sp), color = c.inkMuted)
            Text("New", style = TodayCaption.copy(fontSize = 11.sp), color = c.inkMuted)
        }
    }
}

@Composable
private fun RiseSetCell(label: String, time: LocalTime?, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val formatted = remember(time) {
        time?.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)) ?: "—"
    }
    Column(modifier) {
        Text(label.uppercase(), style = TodayCaption.copy(fontSize = 10.sp, letterSpacing = 1.4.sp), color = c.inkMuted)
        Spacer(Modifier.height(4.dp))
        Text(formatted, style = TodayBody.copy(fontWeight = FontWeight.Medium), color = c.ink)
    }
}

/** The question sent to the astrologer, in the words a person would use. */
fun moonImpactQuestion(sky: LocalMoonSky): String = buildString {
    append("Tonight's Moon is ${sky.phaseName.lowercase()}")
    if (sky.moonSignWestern.isNotBlank()) append(" in ${sky.moonSignWestern}")
    append(". How does it affect me, and what should I do with it?")
}

/** 1-based day of the lunar cycle, as people count it ("day 1" is the new moon). */
private fun lunarDay(ageDays: Double): Int = (ageDays.coerceAtLeast(0.0) + 1).toInt().coerceIn(1, 30)
