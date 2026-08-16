package com.orbitara.astrology.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Density
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.AccentPurple
import com.orbitara.astrology.theme.GradientDarkBottom
import com.orbitara.astrology.theme.GradientDarkTop
import com.orbitara.astrology.theme.StardustGold
import com.orbitara.astrology.utils.DeviceCapabilityTier
import com.orbitara.astrology.utils.rememberEffectiveTier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The app's ambient ground: a star field with a slow planetary system moving through it.
 *
 * ## Why this replaces two components rather than joining them
 *
 * Home previously stacked `StarfieldBackground` on top of `CosmicAura`, both full-screen, both
 * running their own `rememberInfiniteTransition`. That is two independent animation clocks,
 * two composition scopes invalidating every frame, and two full-screen layers for the
 * compositor to allocate and blend — roughly 210 animated primitives on a 1080p surface,
 * behind content that then scrolls over them. It is the single most expensive thing the app
 * drew, and it was drawn behind the screen users open first.
 *
 * Everything here is **one node, one clock, one draw pass**. The star field, the orbital
 * hairlines, the bodies and their glow are all primitives in a single [drawWithCache] block
 * sharing one phase value. Merging them is not a micro-optimisation: it removes an entire
 * offscreen buffer per frame, which is what makes the 2021 mid-range devices this app targets
 * hold 60 fps while scrolling over it.
 *
 * ## Why it is drawn rather than composed
 *
 * No child composables, no `Modifier.blur`, no nested `Box`es with gradient backgrounds. A
 * glow is a stack of three translucent circles; a blur pass to achieve the same look would
 * cost an offscreen render target the size of the screen. At the sizes these bodies are drawn
 * (3-9dp) the two are visually indistinguishable, and one of them is free.
 *
 * ## Tier behaviour
 *
 * Read from [rememberEffectiveTier], which already folds in the user's reduce-motion
 * preference, so there is one thing to check rather than two.
 *
 * - [DeviceCapabilityTier.High] — 5 bodies with motion trails, 110 stars, gyroscope parallax.
 * - [DeviceCapabilityTier.Medium] — 3 bodies, no trails, 60 stars, no sensor.
 * - [DeviceCapabilityTier.Low] — the same composition, frozen. No clock is ever created.
 *
 * The layout is identical at every tier. Only motion and body count change, so no reader is
 * missing anything they could name — see [DeviceCapabilityTier] for why that constraint is
 * what makes tiering safe to ship.
 *
 * @param intensity global alpha multiplier, 0..1. Lets a screen dim the ground under dense
 *   content without needing a scrim on top of it, which would cost another layer.
 * @param scrollOffset current scroll position in pixels, as a lambda. **Must** be a lambda:
 *   passing the value would make every scroll frame recompose this composable, whereas
 *   reading it inside the draw block invalidates only the draw. That distinction is the
 *   difference between smooth parallax and a stuttering scroll.
 * @param showGround false when the caller already painted a background and only wants the
 *   celestial layer over it.
 */
@Composable
fun CelestialOrbitSystem(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    scrollOffset: () -> Float = { 0f },
    showGround: Boolean = true,
) {
    val tier = rememberEffectiveTier()

    // @Preview and screenshot tests must produce the same still frame every run.
    val animate = tier.allowAmbientMotion && !LocalInspectionMode.current

    // Seeded, so the field is identical on every launch and every device. An unseeded field
    // would re-roll on process death and users would notice the sky changing between sessions
    // — the one thing a sky must not do.
    val stars = remember(tier) { buildStarField(tier.starCount) }
    val bodies = remember(tier) { OrbitBodies.take(tier.orbitBodyCount) }

    val tilt = rememberTiltOffset(enabled = tier.allowSensorParallax)

    // Created only when it will be used. An infinite transition that exists is a transition
    // that invalidates its scope every frame forever, whether or not anything reads its
    // value — so a Low-tier device must never construct one, not merely ignore it.
    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "celestial")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(
                // Two minutes for a full revolution. Slow enough that the eye does not track
                // it — which is the whole point. Motion the user can follow is an animation
                // they are waiting for; motion below that threshold reads as the screen being
                // alive. Anything under ~40s here starts to look like a loading spinner.
                animation = tween(ORBIT_PERIOD_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "phase",
        ).value
    } else {
        // A deliberately chosen rest phase, not zero. At zero every body sits at angle 0 and
        // the system lines up in a row, which reads as a bug rather than as a still frame.
        REST_PHASE
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                // ── Built once per size change, not per frame ──
                //
                // These two are genuine gradients because they are large: a stack of solid
                // circles at this radius would band visibly. Everything small enough for the
                // banding to be invisible is drawn as stacked circles below, with no
                // allocation at all.
                val groundBrush = Brush.verticalGradient(
                    0f to GradientDarkTop,
                    1f to GradientDarkBottom,
                )

                val coreRadius = size.minDimension * 0.62f
                val coreCentre = Offset(size.width * 0.5f, size.height * 0.30f)
                val coreGlow = Brush.radialGradient(
                    // Four stops. A two-stop radial gradient meets the ground at a visible
                    // edge, which on a near-black background reads as a grey disc rather
                    // than as light.
                    0f to AccentPurple.copy(alpha = 0.16f),
                    0.4f to AccentPurple.copy(alpha = 0.07f),
                    0.72f to AccentBlue.copy(alpha = 0.03f),
                    1f to Color.Transparent,
                    center = coreCentre,
                    radius = coreRadius,
                )

                val orbitCentre = Offset(size.width * 0.5f, size.height * 0.34f)
                val orbitUnit = size.minDimension

                onDrawBehind {
                    // Every state read that changes per frame happens here, inside the draw
                    // scope, so it invalidates the draw and nothing else.
                    val scrolled = scrollOffset()
                    val a = intensity.coerceIn(0f, 1f)
                    if (a <= 0f) return@onDrawBehind

                    if (showGround) drawRect(brush = groundBrush)
                    drawRect(brush = coreGlow, alpha = a)

                    // Parallax. The star layer lags the content, the orbit layer lags it
                    // further — depth cues, in the only order that reads correctly: things
                    // further away move less.
                    val starDrift = if (tier.allowScrollParallax) -scrolled * STAR_SCROLL_FACTOR else 0f
                    val orbitDrift = if (tier.allowScrollParallax) -scrolled * ORBIT_SCROLL_FACTOR else 0f

                    drawStarField(stars, phase, tilt, starDrift, a)

                    translate(top = orbitDrift) {
                        drawOrbitPaths(bodies, orbitCentre, orbitUnit, a)
                        drawOrbitBodies(bodies, orbitCentre, orbitUnit, phase, a, tier.allowOrbitTrails)
                    }
                }
            }
    )
}

// ═══════════════════════════════════════════════════════════
//  Timing and geometry constants
// ═══════════════════════════════════════════════════════════

private const val TWO_PI = (2.0 * PI).toFloat()

/** One full revolution of the slowest body. See the note in [CelestialOrbitSystem]. */
private const val ORBIT_PERIOD_MS = 120_000

/** The still-frame phase. Chosen so the bodies are spread rather than aligned. */
private const val REST_PHASE = 0.9f

/**
 * How far orbits are squashed vertically, as a fraction of their horizontal radius.
 *
 * 0.34 rather than 1.0 (a circle) because a circle drawn on a screen reads as a circle, not as
 * an orbit. Foreshortening it is what makes the plane read as receding into the screen, which
 * is the entire illusion — and it costs nothing, being one multiply.
 */
private const val ORBIT_TILT = 0.34f

/** Scroll parallax factors. Stars lag content; orbits lag stars. */
private const val STAR_SCROLL_FACTOR = 0.06f
private const val ORBIT_SCROLL_FACTOR = 0.13f

/** Trail geometry. Short, and behind the body — a long trail reads as a comet. */
private const val TRAIL_SEGMENTS = 5
private const val TRAIL_ARC_RADIANS = 0.30f

// ═══════════════════════════════════════════════════════════
//  Star field
// ═══════════════════════════════════════════════════════════

/**
 * One star. Positions are fractions of the canvas so the field is resolution-independent.
 *
 * `depth` drives both the parallax multiplier and, implicitly, the visual hierarchy: nearer
 * stars are drawn larger and brighter by construction, so the field has structure rather than
 * being uniform noise.
 */
private class FieldStar(
    val x: Float,
    val y: Float,
    val radiusPx: Float,
    val baseAlpha: Float,
    val twinkleRate: Float,
    val twinklePhase: Float,
    val depth: Float,
)

private const val STAR_SEED = 0x5EED_5A1L

/**
 * Build the field from a fixed seed.
 *
 * The seed is the important part. A `Random()` with no seed produces a different sky every
 * process start, and because the field persists across the whole session users do register
 * that it changed — it is the same instinct that notices furniture moved. Seeding also makes
 * the layout reproducible in screenshot tests.
 */
private fun buildStarField(count: Int): List<FieldStar> {
    val random = Random(STAR_SEED)
    return List(count) {
        val depth = random.nextFloat() * 2f + 0.2f
        FieldStar(
            x = random.nextFloat(),
            y = random.nextFloat(),
            // Radius tracks depth so near stars are bigger. Drawn in raw pixels rather than
            // dp: a star is a point of light, not a UI element, and scaling it with density
            // makes the field look coarse on a high-DPI screen instead of finer.
            radiusPx = 0.5f + depth * 0.7f,
            baseAlpha = 0.12f + random.nextFloat() * 0.26f,
            // Rate, not period. Stored pre-inverted so the draw loop multiplies instead of
            // dividing — 110 divisions per frame is measurable, and the value never changes.
            twinkleRate = 0.6f + random.nextFloat() * 2.4f,
            twinklePhase = random.nextFloat() * TWO_PI,
            depth = depth,
        )
    }
}

/**
 * Draw the field, with twinkle and parallax.
 *
 * The twinkle is a sine on each star's own rate and phase, so no two stars pulse together.
 * Amplitude is deliberately small (±35% of base alpha): a star that fades to nothing and back
 * reads as a rendering fault, and a screen full of them reads as static.
 */
private fun DrawScope.drawStarField(
    stars: List<FieldStar>,
    phase: Float,
    tilt: Offset,
    scrollDrift: Float,
    intensity: Float,
) {
    val w = size.width
    val h = size.height

    stars.forEach { star ->
        val twinkle = sin(phase * star.twinkleRate + star.twinklePhase)
        val alpha = (star.baseAlpha * (1f + 0.35f * twinkle) * intensity).coerceIn(0f, 0.62f)
        if (alpha <= 0.01f) return@forEach

        drawCircle(
            color = StarColor.copy(alpha = alpha),
            radius = star.radiusPx,
            center = Offset(
                x = star.x * w + tilt.x * star.depth,
                y = star.y * h + tilt.y * star.depth + scrollDrift * star.depth,
            ),
        )
    }
}

/**
 * Star colour: warm off-white, not pure white.
 *
 * Matches `LabelPrimary`. Pure white points on a warm-cast ground read as blown-out pixels
 * rather than as distant light, and against the ivory accent they look blue by contrast.
 */
private val StarColor = Color(0xFFF5F3EF)

// ═══════════════════════════════════════════════════════════
//  Orbital system
// ═══════════════════════════════════════════════════════════

/**
 * One orbiting body.
 *
 * @param radiusFraction orbit radius as a fraction of the canvas's smaller dimension.
 * @param speed angular rate relative to the shared phase. Values are irrational-ish multiples
 *   of each other on purpose: with commensurable speeds the system returns to its starting
 *   arrangement on a visible cycle, and a repeating arrangement is what makes ambient motion
 *   start to look like a loop.
 * @param bodyRadiusDp drawn size. Not scaled by orbit radius, because in a real system the
 *   outer bodies are not systematically larger and pretending otherwise looks diagrammatic.
 */
private class OrbitBody(
    val radiusFraction: Float,
    val speed: Float,
    val phase: Float,
    val bodyRadiusDp: Float,
    val color: Color,
    val pathAlpha: Float,
)

/**
 * The five bodies, ordered so that truncating the list for a lower tier still looks composed.
 *
 * That ordering is the only reason this is a hand-written list rather than generated: the first
 * three have to read as a system on their own, because [DeviceCapabilityTier.Medium] and
 * [DeviceCapabilityTier.Low] take exactly those three. So the three kept span the full radius
 * range and all three accent hues, and the two dropped are the ones that add density rather
 * than structure.
 */
private val OrbitBodies = listOf(
    OrbitBody(radiusFraction = 0.20f, speed = 1.00f, phase = 0.0f, bodyRadiusDp = 2.4f, color = AccentIvory, pathAlpha = 0.055f),
    OrbitBody(radiusFraction = 0.37f, speed = 0.61f, phase = 2.3f, bodyRadiusDp = 3.4f, color = AccentBlue, pathAlpha = 0.045f),
    OrbitBody(radiusFraction = 0.58f, speed = 0.37f, phase = 4.1f, bodyRadiusDp = 2.8f, color = AccentPurple, pathAlpha = 0.038f),
    OrbitBody(radiusFraction = 0.29f, speed = 0.79f, phase = 5.2f, bodyRadiusDp = 1.9f, color = StardustGold, pathAlpha = 0.030f),
    OrbitBody(radiusFraction = 0.72f, speed = 0.23f, phase = 1.1f, bodyRadiusDp = 2.2f, color = AccentIvory, pathAlpha = 0.028f),
)

/**
 * The hairline ellipses the bodies travel along.
 *
 * Static — they do not rotate, because the bodies moving along them already carries the
 * motion and a rotating path would double it into something the eye tracks.
 *
 * Alpha is very low (under 6%) and that is the intended weight: the paths should be findable
 * if looked for and invisible otherwise. Drawn as an oval stroke rather than an arc so there
 * is no seam.
 */
private fun DrawScope.drawOrbitPaths(
    bodies: List<OrbitBody>,
    centre: Offset,
    unit: Float,
    intensity: Float,
) {
    val stroke = Stroke(width = 1f)
    bodies.forEach { body ->
        val rx = unit * body.radiusFraction
        val ry = rx * ORBIT_TILT
        drawOval(
            color = body.color.copy(alpha = body.pathAlpha * intensity),
            topLeft = Offset(centre.x - rx, centre.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = stroke,
        )
    }
}

/**
 * The bodies themselves, with their glow and optional trail.
 *
 * ## Why the glow is three circles and not a gradient
 *
 * A `Brush.radialGradient` has to be constructed with its centre, and the centre moves every
 * frame — so it cannot be cached and becomes an allocation per body per frame (300/second at
 * five bodies). Three concentric `drawCircle` calls at decreasing alpha produce a soft falloff
 * with zero allocation. At the 2-4dp scale these bodies are drawn, the banding that would make
 * a gradient worthwhile is smaller than a pixel.
 *
 * ## Depth
 *
 * Bodies on the far half of the ellipse (travelling behind the centre) are dimmed. Without it
 * the ellipse reads as a flat ring seen edge-on; with it the same path reads as a plane the
 * body passes around. It is one `sin` already computed for the position.
 */
private fun DrawScope.drawOrbitBodies(
    bodies: List<OrbitBody>,
    centre: Offset,
    unit: Float,
    phase: Float,
    intensity: Float,
    withTrails: Boolean,
) {
    bodies.forEach { body ->
        val rx = unit * body.radiusFraction
        val ry = rx * ORBIT_TILT
        val angle = phase * body.speed + body.phase

        // sin drives the vertical position, so its sign already tells us which half of the
        // ellipse the body is on. Reused rather than recomputed.
        val sinA = sin(angle)
        val behind = sinA < 0f
        val depthFade = if (behind) 0.45f else 1f

        val radiusPx = body.bodyRadiusDp * density
        val cx = centre.x + rx * cos(angle)
        val cy = centre.y + ry * sinA

        if (withTrails) {
            drawTrail(body, centre, rx, ry, angle, radiusPx, intensity * depthFade)
        }

        val a = intensity * depthFade
        val at = Offset(cx, cy)

        // Outer halo, mid glow, then the body. Ordered outward-in so each layer composites
        // over the last rather than being occluded by it.
        drawCircle(color = body.color.copy(alpha = 0.07f * a), radius = radiusPx * 4.5f, center = at)
        drawCircle(color = body.color.copy(alpha = 0.16f * a), radius = radiusPx * 2.2f, center = at)
        drawCircle(color = body.color.copy(alpha = 0.92f * a), radius = radiusPx, center = at)
    }
}

/**
 * A short fading trail along the path the body just came from.
 *
 * [DeviceCapabilityTier.High] only, and the gate is not arbitrary: this multiplies the
 * per-body draw cost by [TRAIL_SEGMENTS], making it comfortably the most expensive thing in
 * this file. It is also the least missed — the trail is a few pixels of dim colour behind a
 * body that is itself ambient decoration.
 *
 * Segments are placed *backwards* along the ellipse from the body's current angle, which is
 * why the sign of [TRAIL_ARC_RADIANS] matters: a trail ahead of the body reads as the body
 * being dragged rather than as motion.
 */
private fun DrawScope.drawTrail(
    body: OrbitBody,
    centre: Offset,
    rx: Float,
    ry: Float,
    angle: Float,
    radiusPx: Float,
    intensity: Float,
) {
    for (i in 1..TRAIL_SEGMENTS) {
        val t = i.toFloat() / TRAIL_SEGMENTS
        val a = angle - TRAIL_ARC_RADIANS * t
        // Quadratic falloff in both alpha and size. Linear falloff leaves a visible blunt end
        // on the trail; squaring it makes the tail vanish into the ground.
        val fade = (1f - t) * (1f - t)
        drawCircle(
            color = body.color.copy(alpha = 0.30f * fade * intensity),
            radius = radiusPx * (0.85f - 0.5f * t),
            center = Offset(centre.x + rx * cos(a), centre.y + ry * sin(a)),
        )
    }
}

// ═══════════════════════════════════════════════════════════
//  Device tilt
// ═══════════════════════════════════════════════════════════

/**
 * Smoothed parallax offset from the device's orientation, or [Offset.Zero] when disabled.
 *
 * ## Why this is gated so tightly
 *
 * The arithmetic is trivial; the cost is the subscription. A listener at `SENSOR_DELAY_UI`
 * delivers roughly 60 events a second and each one writes state that invalidates the layer, so
 * the background never reaches an idle frame even on a screen nobody is touching. On a
 * mid-range device that is a measurable battery draw to shift a star field by a few pixels —
 * which is why it is [DeviceCapabilityTier.High] only.
 *
 * ## Why the listener is registered inside the effect and not remembered
 *
 * `DisposableEffect(enabled)` keyed on the flag means flipping it off actually unregisters.
 * The previous implementation registered unconditionally in an effect keyed on `Unit`, so the
 * sensor stayed live for the lifetime of the composition regardless of any preference.
 */
@Composable
private fun rememberTiltOffset(enabled: Boolean): Offset {
    if (!enabled) return Offset.Zero

    val context = LocalContext.current
    var raw by remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(context, enabled) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (manager == null || sensor == null) {
            // No usable sensor is a normal condition, not a failure — plenty of budget
            // hardware ships without a rotation vector. Leave the offset at zero.
            return@DisposableEffect onDispose { }
        }

        // Allocated once and reused. These were being allocated per sensor event, which at
        // 60 Hz is 120 short-lived float arrays a second feeding the GC for no reason.
        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val values = event?.values ?: return
                raw = when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, values)
                        SensorManager.getOrientation(rotationMatrix, orientation)
                        // orientation[1] is pitch, orientation[2] is roll, both radians.
                        Offset(
                            x = (orientation[2] * MAX_TILT_PX).coerceIn(-MAX_TILT_PX, MAX_TILT_PX),
                            y = (-orientation[1] * MAX_TILT_PX).coerceIn(-MAX_TILT_PX, MAX_TILT_PX),
                        )
                    }

                    Sensor.TYPE_ACCELEROMETER -> {
                        // Gravity vector, normalised by g. Coarser than the rotation vector
                        // but the effect is subtle enough that the difference does not show.
                        Offset(
                            x = (values[0] / 9.81f * MAX_TILT_PX).coerceIn(-MAX_TILT_PX, MAX_TILT_PX),
                            y = (values[1] / 9.81f * MAX_TILT_PX).coerceIn(-MAX_TILT_PX, MAX_TILT_PX),
                        )
                    }

                    else -> raw
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
    }

    // Raw sensor output is jittery enough that stars visibly shiver when the phone is held
    // still. Animating toward the target low-passes it into drift.
    val x by animateFloatAsState(raw.x, tween(220, easing = LinearEasing), label = "tilt_x")
    val y by animateFloatAsState(raw.y, tween(220, easing = LinearEasing), label = "tilt_y")
    return Offset(x, y)
}

/**
 * Maximum parallax excursion, in pixels.
 *
 * Was 250px, which moved near stars by a quarter of the screen and turned a depth cue into a
 * effect the user plays with. 34px is enough to be felt while tilting and not enough to be
 * noticed as a feature, which is the correct amount for something behind text.
 */
private const val MAX_TILT_PX = 34f

/** `Density.density` as a plain float, for the dp-to-px conversions in the draw helpers. */
private val DrawScope.density: Float get() = (this as Density).density
