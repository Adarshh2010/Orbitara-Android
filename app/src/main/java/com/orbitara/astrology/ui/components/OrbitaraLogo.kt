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
 * Official Orbitara Brand Mark (Exact Monochrome Geometry).
 *
 * - Concentric outer and inner orbital rings.
 * - Axis diagonal through the inner ring, at 135deg / -45deg.
 * - Inner nodes at both axis endpoints, plus the core node at the centre.
 * - Outer orbiting nodes on the outer ring at 45deg / 225deg.
 *
 * The two diagonals are **perpendicular**: the axis runs upper-left to lower-right, the
 * orbit nodes sit upper-right and lower-left. This function previously placed the axis on
 * the same diagonal as the orbit nodes, which collapsed the mark into a single line and
 * did not match `ic_launcher_foreground.xml` — so the app icon and the in-app logo were
 * drawing two different marks. The launcher vector is the reference; the ratios below are
 * taken from it (stroke and node radius expressed against `outerRadius`, then rescaled
 * into fractions of the canvas) so the two can no longer disagree. Against the launcher's
 * 108pt viewport: outer ring 32.909, stroke 3.291, orbit node 4.091, axis node 3.825,
 * core 1.957. Keep this list in step with `ChartPrintRenderer.drawOrbitaraMark`.
 *
 * Every angle goes through [onCircle], which applies the screen-space y-flip once. Mixing
 * conventions inside one function is exactly how the original drift happened.
 *
 * **On the finish.** Every ratio here is still the launcher's, to the digit — what
 * [MarkFinish.Luminous] adds is optical, not geometric, so this mark and the icon and the
 * PDF remain diffable line by line. A single flat stroke of uniform alpha is what made the
 * mark read as a wireframe placeholder: real engraved and foiled marks vary in weight
 * around their circumference because a rim catches light on one side, and their nodes sit
 * in a faint bloom because ink and foil both spread. Both are cheap to draw and are the
 * whole difference between "vector clip-art" and "a brand".
 */
@Composable
fun OrbitaraMark(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    strokeColor: Color = Color.White,
    accentNodeColor: Color = strokeColor,
    strokeWidthFactor: Float = 0.044f,
    finish: MarkFinish = MarkFinish.Luminous,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val cx = w / 2f
        val cy = w / 2f
        val center = Offset(cx, cy)

        val outerRadius = w * 0.44f
        // 0.2681 = 0.44 x (19.5 / 32), the launcher vector's authored inner/outer ratio.
        val innerRadius = w * 0.2681f
        // Launcher ratios: stroke = 0.100 x outerRadius, node = 0.125 x outerRadius.
        // The pixel floors stop a hairline from antialiasing into grey at icon sizes.
        val mainStrokeWidth = (w * strokeWidthFactor).coerceAtLeast(1.6f)
        val nodeRadius = (w * 0.055f).coerceAtLeast(2.6f)
        // The launcher draws its inner axis nodes at 3.825/108 and its outer orbit nodes
        // at 4.091/108. The 7% difference is deliberate — the inner nodes are the accent
        // elements, siblings of the core, and should read lighter than the planets on the
        // outer ring. Collapsing them to one size is the drift the old code had; this is
        // the launcher's actual authored asymmetry.
        val innerNodeRadius = (nodeRadius * 0.935f).coerceAtLeast(2.4f)
        val coreRadius = (w * 0.026f).coerceAtLeast(1.4f)

        val luminous = finish == MarkFinish.Luminous

        /** Polar to screen: math-convention degrees, y negated once, here only. */
        fun onCircle(degrees: Double, radius: Float): Offset {
            val rad = Math.toRadians(degrees)
            return Offset(
                cx + (radius * cos(rad)).toFloat(),
                cy - (radius * sin(rad)).toFloat()
            )
        }

        // The rim light. Brightest at the upper left and recovering slightly at the lower
        // right, which is how a curved metal edge actually behaves under one light source
        // — a plain top-to-bottom fade would just look like the logo is being erased.
        // Alphas are scaled by the caller's own alpha so a deliberately faded mark stays
        // faded rather than being pushed back to full opacity by the gradient.
        val rim = Brush.linearGradient(
            colors = listOf(
                strokeColor,
                strokeColor.copy(alpha = strokeColor.alpha * 0.58f),
                strokeColor.copy(alpha = strokeColor.alpha * 0.88f),
            ),
            start = Offset(0f, 0f),
            end = Offset(w, w),
        )

        /** A soft falloff behind a node, so it reads as a light rather than a sticker. */
        fun bloom(at: Offset, radius: Float, colour: Color) {
            if (!luminous) return
            val reach = radius * 2.7f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colour.copy(alpha = colour.alpha * 0.38f),
                        Color.Transparent,
                    ),
                    center = at,
                    radius = reach,
                ),
                radius = reach,
                center = at,
            )
        }

        // 1. Outer Ring
        if (luminous) {
            drawCircle(
                brush = rim,
                radius = outerRadius,
                center = center,
                style = Stroke(width = mainStrokeWidth),
            )
        } else {
            drawCircle(
                color = strokeColor,
                radius = outerRadius,
                center = center,
                style = Stroke(width = mainStrokeWidth),
            )
        }

        // 2. Inner Ring
        if (luminous) {
            drawCircle(
                brush = rim,
                radius = innerRadius,
                center = center,
                style = Stroke(width = mainStrokeWidth),
            )
        } else {
            drawCircle(
                color = strokeColor,
                radius = innerRadius,
                center = center,
                style = Stroke(width = mainStrokeWidth),
            )
        }

        // 3. Diagonal Axis Line (135 deg / -45 deg)
        val p1 = onCircle(135.0, innerRadius)
        val p2 = onCircle(-45.0, innerRadius)

        drawLine(
            color = strokeColor,
            start = p1,
            end = p2,
            strokeWidth = mainStrokeWidth
        )

        // 4. Inner Axis Nodes
        bloom(p1, innerNodeRadius, accentNodeColor)
        bloom(p2, innerNodeRadius, accentNodeColor)
        drawCircle(color = accentNodeColor, radius = innerNodeRadius, center = p1)
        drawCircle(color = accentNodeColor, radius = innerNodeRadius, center = p2)

        // 5. Core Node — the centre of the system. Roughly half the radius of the axis
        // nodes, so it reads as the point being orbited rather than a third waypoint. Its
        // bloom is given the axis nodes' radius rather than its own: the focal point of
        // the mark should carry the most light, and at the core's true radius the falloff
        // is too small to survive antialiasing.
        bloom(center, nodeRadius, accentNodeColor)
        drawCircle(color = accentNodeColor, radius = coreRadius, center = center)

        // 6. Outer Orbit Nodes (45 deg / 225 deg) — the opposite diagonal.
        val orbitA = onCircle(45.0, outerRadius)
        val orbitB = onCircle(225.0, outerRadius)
        bloom(orbitA, nodeRadius, strokeColor)
        bloom(orbitB, nodeRadius, strokeColor)
        drawCircle(color = strokeColor, radius = nodeRadius, center = orbitA)
        drawCircle(color = strokeColor, radius = nodeRadius, center = orbitB)
    }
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
        // The mark, tinted, plus the wordmark as live text.
        //
        // This was the cream icon artwork pasted in as a bitmap, clipped to a rounded rect.
        // Three things were wrong with that. It rendered an opaque cream card on this app's
        // dark surfaces. It ignored both `markColor` and `textColor`, so every caller that
        // passed a colour got the same navy-on-cream regardless. And it contradicted the
        // reasoning written three composables further down this same file, which explains that
        // a raster logo "would need a separate asset per density and would still soften on a
        // tablet at 120dp".
        //
        // The vector is the same geometry as the launcher icon (see tools/generate_icons.py),
        // so the identity is drawn once and only arranged differently here.
        Image(
            painter = painterResource(id = R.drawable.ic_splash_mark),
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
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            StardustGold.copy(alpha = 0.55f),
                            Color.Transparent,
                        )
                    ),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = size.height,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "NAVIGATE YOUR COSMIC PATH",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                letterSpacing = 2.sp,
                fontSize = 9.sp
            )
        }
    }
}

/**
 * Horizontal lockup (mark beside wordmark), for headers and bars where vertical space is
 * the constraint. Same geometry as [OrbitaraMark] — the identity never gets a second
 * drawing, only a second arrangement, so the two can never drift apart.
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
        // Mark beside wordmark, which is what this composable claims to be and previously was
        // not: it contained only the cream logo bitmap and no wordmark at all, so a "horizontal
        // lockup" rendered as a single square card. Both colour parameters were ignored too.
        //
        // This variant is printed small onto the shareable report cards and then re-compressed
        // by whatever messaging app carries them, which is why the weight is a notch heavier
        // than the stacked header above — Light does not survive that round trip.
        Image(
            painter = painterResource(id = R.drawable.ic_splash_mark),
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
 * shipped. [ringSweepColors] runs the gold around the ring so the halo reads as light
 * catching a rim rather than as a flat printed circle.
 *
 * The bezel's twelve ticks are the signs, and the four long ones are the cardinal points.
 * They are the detail that makes this read as an instrument rather than a decoration —
 * which is the whole argument the two paywalls behind it are making. When [animated], the
 * gilded light travels the rim and the halo breathes; both are slow enough to register as
 * quality rather than as something demanding attention. Pass `false` anywhere the emblem
 * will be captured into a bitmap, where a frozen mid-animation frame is not what you want.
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
    // Branched rather than computed-then-ignored: an InfiniteTransition keeps requesting
    // frames for as long as it is composed, whether or not anything reads it. A static
    // emblem must not quietly hold the display at its animation rate.
    val sweepAngle: Float
    val haloAlpha: Float
    if (animated) {
        val transition = rememberInfiniteTransition(label = "emblem")
        val spin by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 11000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "emblem_spin",
        )
        val breath by transition.animateFloat(
            initialValue = 0.04f,
            targetValue = 0.11f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "emblem_breath",
        )
        sweepAngle = spin
        haloAlpha = breath
    } else {
        sweepAngle = 0f
        haloAlpha = 0.05f
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val center = Offset(w / 2f, w / 2f)

            // Halo, then the ring itself. The halo is a wide, faint stroke rather than a
            // blur: real blur would cost a render-node layer on every frame this appears,
            // and Modifier.blur is a no-op below API 31 anyway, so half the install base
            // would see a different emblem from the other half.
            drawCircle(
                color = StardustGold.copy(alpha = haloAlpha),
                radius = w * 0.485f,
                center = center,
                style = Stroke(width = w * 0.055f)
            )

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

            // Rotating the sweep rather than re-authoring its stops each frame: the brush
            // is a constant, and the transform is what moves the highlight around the rim.
            rotate(degrees = sweepAngle, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(colors = ringSweepColors, center = center),
                    radius = w * 0.478f,
                    center = center,
                    style = Stroke(width = w * 0.012f)
                )
            }
        }
        // 0.60 keeps the mark's own outer ring clear of the gilded one; any larger and
        // the two circles crowd into a single thick band at small sizes.
        OrbitaraMark(size = size * 0.60f, strokeColor = markColor)
    }
}
