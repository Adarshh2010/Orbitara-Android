package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.orbitara.astrology.theme.OrbitaraSansFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.StardustGold
import kotlin.math.cos
import kotlin.math.sin

/**
 * How the mark is rendered — not what it is.
 *
 * The geometry is fixed and shared with the launcher vector; this only decides the finish
 * laid over it. [Flat] is the original pure-monochrome rendering, kept because a mark
 * printed, watermarked, or placed on a light surface wants hard edges and no bloom — a
 * halo on off-white reads as a smudge, not as light.
 */
enum class MarkFinish {
    /** Rim sheen and node bloom. The default, for the app's dark surfaces. */
    Luminous,

    /** Uniform stroke, hard-edged nodes. For print, watermarks and light backgrounds. */
    Flat,
}

/**
 * The Orbitara mark: the real logo (drawable-nodpi/orbitara_logo_white.png, cut from the
 * approved logo file), tinted [strokeColor]. Earlier versions redrew the mark in code; the
 * image is the logo itself, so the app shows exactly what is on the icon and the store.
 * [accentNodeColor], [strokeWidthFactor] and [finish] are kept for the call sites.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun OrbitaraMark(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    strokeColor: Color = Color.White,
    accentNodeColor: Color = strokeColor,
    strokeWidthFactor: Float = 0.044f,
    finish: MarkFinish = MarkFinish.Luminous,
) {
    Image(
        painter = painterResource(id = R.drawable.orbitara_logo_white),
        contentDescription = null,
        modifier = modifier.size(size),
        contentScale = ContentScale.Fit,
        colorFilter = ColorFilter.tint(strokeColor),
    )
}

/**
 * Official Orbitara Brand Header (Icon + Wordmark).
 *
 * The wordmark is set in Medium rather than Bold. At this size a heavy weight fighting
 * wide tracking is what makes a logotype look like a default — luxury wordmarks are
 * consistently lighter and more open than feels right until you see them side by side.
 */
@Composable
fun OrbitaraBrandHeader(
    modifier: Modifier = Modifier,
    iconSize: Dp = 48.dp,
    showTagline: Boolean = false,
    textColor: Color = LabelPrimary,
    markColor: Color = textColor
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // The real logo: the white mark cut from the approved logo file
        // (drawable-nodpi/orbitara_logo_white.png), tinted, plus the wordmark as live text.
        // White on the night page; tint it ink on the day page.
        Image(
            painter = painterResource(id = R.drawable.orbitara_logo_white),
            contentDescription = null,
            modifier = Modifier.size(iconSize * 1.6f),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(markColor),
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "ORBITARA",
            style = MaterialTheme.typography.titleMedium,
            fontFamily = OrbitaraSansFamily,
            fontWeight = FontWeight.Light,
            letterSpacing = 6.sp,
            color = textColor,
            modifier = Modifier.semantics { contentDescription = "Orbitara" },
        )

        if (showTagline) {
            Spacer(modifier = Modifier.height(8.dp))
            Canvas(modifier = Modifier.width(iconSize * 1.6f).height(1.dp)) {
                drawLine(
                    color = StardustGold.copy(alpha = 0.55f),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = size.height,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "ASTROLOGY, MADE PERSONAL",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                letterSpacing = 2.sp,
                fontSize = 12.sp
            )
        }
    }
}

/**
 * Horizontal lockup (the real logo beside the wordmark), for headers and bars where vertical
 * space is the constraint.
 *
 * Kept a notch heavier than [OrbitaraBrandHeader]: this one is printed small onto the
 * shareable report cards, which are PNG-compressed and then re-compressed by whatever
 * messaging app the user sends them through, and Medium does not survive that.
 */
@Composable
fun OrbitaraLockup(
    modifier: Modifier = Modifier,
    iconSize: Dp = 28.dp,
    textColor: Color = LabelPrimary,
    markColor: Color = textColor
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // The real logo beside the wordmark. Printed small onto shareable report cards, which
        // is why the wordmark is a notch heavier than the stacked header's.
        Image(
            painter = painterResource(id = R.drawable.orbitara_logo_white),
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(markColor),
        )

        Text(
            text = "ORBITARA",
            style = MaterialTheme.typography.titleMedium,
            fontFamily = OrbitaraSansFamily,
            fontWeight = FontWeight.Normal,
            letterSpacing = 4.sp,
            color = textColor,
            modifier = Modifier.semantics { contentDescription = "Orbitara" },
        )
    }
}

/**
 * The mark inside a gilded orbital ring — the ceremonial variant, reserved for the
 * moments worth marking: the chart unlock, and the chart being unsealed.
 *
 * Drawn rather than imported. A raster logo would need a separate asset per density and
 * would still soften on a tablet at 120dp; this is resolution-independent by
 * construction, so it is exactly as crisp at 200dp as at 24dp on any screen ever
 * shipped. Printed, not lit: one gold ring, no halo and no light running round it.
 * [animated] and [ringSweepColors] are kept for the call sites and no longer used.
 *
 * The bezel's twelve ticks are the signs, and the four long ones are the cardinal points.
 * They are the detail that makes this read as an instrument rather than a decoration —
 * which is the whole argument the two paywalls behind it are making.
 */
@Composable
fun OrbitaraEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    markColor: Color = Color.White,
    animated: Boolean = true,
    ringSweepColors: List<Color> = listOf(
        StardustGold.copy(alpha = 0.10f),
        StardustGold.copy(alpha = 0.85f),
        StardustGold.copy(alpha = 0.18f),
        StardustGold.copy(alpha = 0.85f),
        StardustGold.copy(alpha = 0.10f)
    )
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val center = Offset(w / 2f, w / 2f)

            // The bezel: twelve signs, four cardinal points. Drawn inside the gilded ring
            // so the ring stays the outermost edge and the emblem keeps a clean silhouette
            // against whatever sits behind it.
            val tickOuter = w * 0.452f
            for (index in 0 until 12) {
                val cardinal = index % 3 == 0
                val radians = Math.toRadians(index * 30.0)
                val tickInner = tickOuter - w * (if (cardinal) 0.052f else 0.030f)
                val dx = cos(radians).toFloat()
                val dy = -sin(radians).toFloat()
                drawLine(
                    color = StardustGold.copy(alpha = if (cardinal) 0.55f else 0.26f),
                    start = Offset(center.x + dx * tickInner, center.y + dy * tickInner),
                    end = Offset(center.x + dx * tickOuter, center.y + dy * tickOuter),
                    strokeWidth = w * (if (cardinal) 0.011f else 0.007f),
                    cap = StrokeCap.Round,
                )
            }

            // The rim, printed once in gold: no highlight travelling round it.
            drawCircle(
                color = StardustGold.copy(alpha = 0.45f),
                radius = w * 0.478f,
                center = center,
                style = Stroke(width = w * 0.012f)
            )
        }
        // 0.60 keeps the mark's own outer ring clear of the gilded one; any larger and
        // the two circles crowd into a single thick band at small sizes.
        OrbitaraMark(size = size * 0.60f, strokeColor = markColor)
    }
}
