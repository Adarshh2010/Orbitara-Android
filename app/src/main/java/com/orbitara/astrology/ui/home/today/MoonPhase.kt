package com.orbitara.astrology.ui.home.today

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import com.orbitara.astrology.theme.pressable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.asImageBitmap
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
import com.orbitara.astrology.utils.rememberOnScreen
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs
import kotlin.math.roundToInt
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
 * the disc. Reduce Motion shows tonight's phase immediately.
 */
@Composable
fun MoonPhaseDisc(
    illuminatedFraction: Float,
    isWaxing: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    /** Lets a row of nights fill one after another, left to right. */
    delayMillis: Int = 0,
) {
    val motion = LocalMotionPreferences.current
    val moon = rememberMoonPhoto(size)
    val target = illuminatedFraction.coerceIn(0f, 1f)

    // The sweep waits for the disc to be on screen: on Today it sits below the fold, and it
    // used to play out before anyone had scrolled down to it.
    val onScreen = rememberOnScreen()
    val fraction = remember { Animatable(if (motion.reduceMotion || onScreen.seen) target else 0f) }
    LaunchedEffect(target, motion.reduceMotion, onScreen.seen) {
        if (motion.reduceMotion) fraction.snapTo(target)
        else if (onScreen.seen) fraction.animateTo(target, tween(1700, delayMillis, EaseSettle))
    }

    Canvas(modifier = modifier.size(size).then(onScreen.modifier).clearAndSetSemantics { }) {
        val r = this.size.minDimension / 2f
        val center = this.center

        // No halo around the disc: a glow reads as generated. The photographed Moon, its
        // darkened limb and the true phase shadow are the whole picture.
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

/** The Moon's photograph, decoded once per sharpness: seven small discs share one small bitmap. */
@Composable
private fun rememberMoonPhoto(size: Dp): ImageBitmap {
    val resources = LocalContext.current.resources
    val px = with(LocalDensity.current) { size.roundToPx() }
    return remember(px) {
        var sample = 1
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false }
        BitmapFactory.decodeResource(resources, R.drawable.real_moon_hd, bounds)
        while (bounds.outWidth / (sample * 2) >= px) sample *= 2
        moonPhotos.getOrPut(sample) {
            BitmapFactory.decodeResource(
                resources, R.drawable.real_moon_hd,
                BitmapFactory.Options().apply { inSampleSize = sample; inScaled = false },
            ).asImageBitmap()
        }
    }
}

private val moonPhotos = HashMap<Int, ImageBitmap>()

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
 * Tonight's Moon, read from the sky above the user rather than from a table.
 *
 * [sky] is null while it is being computed; [hasLocalHorizon] is false when no real location
 * is known, in which case rise and set times are hidden rather than shown for somewhere else.
 */
@Composable
fun MoonCard(
    sky: LocalMoonSky?,
    modifier: Modifier = Modifier,
    onOpenHistory: () -> Unit = {},
    onAskImpact: (String) -> Unit = {},
    /** The last seven nights, newest first; drawn as a row of small Moons. */
    nights: List<LocalMoonSky> = emptyList(),
    /** The minute the Moon leaves its sign; null leaves the line as phase, sign and rise. */
    stay: com.orbitara.astrology.data.SkyToday.MoonStay? = null,
) {
    val c = rememberTodayColors()
    Column(modifier.fillMaxWidth()) {
        if (sky == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(112.dp)
                        .clip(CircleShape)
                        .background(c.inkMuted.copy(alpha = 0.14f)),
                )
                Spacer(Modifier.width(20.dp))
                SkeletonLines(lines = 3, modifier = Modifier.weight(1f))
            }
            return@Column
        }

        // One idea, said once: tonight's Moon, then two places to go from it. The facts sit on
        // one line under the name of the phase, separated by dots, with no notes beneath.
        val timeFormat = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
        val rises = sky.moonrise?.takeIf { sky.placeLabel.isNotBlank() }?.format(timeFormat)
        val phase = sky.phaseName.lowercase().replaceFirstChar { it.uppercase() }
        // "in Capricorn until 4:12 PM tomorrow": the sign with the minute it ends.
        val inSign = sky.moonSignWestern.takeIf { it.isNotBlank() }?.let { moonSign ->
            "In $moonSign" + (stay?.takeIf { it.sign == moonSign }
                ?.let { " " + com.orbitara.astrology.data.SkyToday.untilPhrase(it.leaves) } ?: "")
        }
        val facts = listOfNotNull("${sky.illuminatedPercent}% lit", rises?.let { "rises $it" })
            .joinToString("  ·  ")
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = "Tonight's moon: $phase, ${sky.illuminatedPercent} percent lit" +
                    (inSign?.let { ". $it" } ?: "") + (rises?.let { ". Rises at $it" } ?: "")
            },
        ) {
            MoonPhaseDisc(sky.illuminatedFraction.toFloat(), sky.isWaxing, size = 112.dp)
            Spacer(Modifier.width(22.dp))
            Column(Modifier.weight(1f)) {
                TodayEyebrow("Tonight")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = phase,
                    style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 34.sp),
                    color = c.ink,
                )
                if (inSign != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = inSign,
                        style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 24.sp),
                        color = c.ink,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = facts,
                    style = TodayCaption.copy(fontSize = 15.sp, lineHeight = 21.sp, fontFeatureSettings = "lnum, tnum"),
                    color = c.inkSecondary,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        MoonLinkRow("What tonight means for you") { onAskImpact(moonImpactQuestion(sky)) }
        if (nights.size > 1) MoonWeek(nights, onOpenHistory) else MoonLinkRow("The last seven nights", onClick = onOpenHistory)
    }
}

/** One way on from the Moon: its name and a chevron, between hairlines. */
@Composable
private fun MoonLinkRow(title: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TodayHairline()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .pressable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { MoonLinkLabel(title) }
}

@Composable
private fun RowScope.MoonLinkLabel(title: String) {
    val c = rememberTodayColors()
    Text(
        title,
        style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 27.sp),
        color = c.ink,
        modifier = Modifier.weight(1f),
    )
    Spacer(Modifier.width(12.dp))
    Icon(OrbitaraIcons.ChevronRight, contentDescription = null, tint = c.gold, modifier = Modifier.size(18.dp))
}

/**
 * The week as the sky drew it: seven small Moons, oldest first, each with the light it really had.
 * They fill one after another when the row scrolls into view, ending on tonight in its gold ring.
 */
@Composable
private fun MoonWeek(nights: List<LocalMoonSky>, onClick: () -> Unit) {
    val c = rememberTodayColors()
    val locale = LocalConfiguration.current.locales[0]
    val week = nights.asReversed()
    TodayHairline()
    Column(
        Modifier
            .fillMaxWidth()
            .pressable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(top = 18.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) { MoonLinkLabel("The last seven nights") }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.SpaceBetween) {
            week.forEachIndexed { index, night ->
                val isTonight = index == week.lastIndex
                Column(Modifier.width(38.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .then(if (isTonight) Modifier.border(1.dp, c.gold, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        MoonPhaseDisc(
                            illuminatedFraction = night.illuminatedFraction.toFloat(),
                            isWaxing = night.isWaxing,
                            size = 28.dp,
                            delayMillis = index * 110,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        night.localDate.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW_STANDALONE, locale),
                        style = TodayCaption.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        color = if (isTonight) c.gold else c.inkMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** The question sent to the astrologer, in the words a person would use. */
fun moonImpactQuestion(sky: LocalMoonSky): String = buildString {
    append("Tonight's Moon is ${sky.phaseName.lowercase()}")
    if (sky.moonSignWestern.isNotBlank()) append(" in ${sky.moonSignWestern}")
    append(". How does it affect me, and what should I do with it?")
}
