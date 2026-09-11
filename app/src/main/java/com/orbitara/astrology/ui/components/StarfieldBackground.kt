package com.orbitara.astrology.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.DeviceCapabilityTier
import com.orbitara.astrology.utils.rememberEffectiveTier
import kotlin.math.*
import kotlin.random.Random

@Immutable
data class Star(
    val initialX: Float,
    val initialY: Float,
    val speedX: Float,
    val speedY: Float,
    val radius: Float,
    val baseAlpha: Float,
    val freq1: Float,
    val freq2: Float,
    val freq3: Float,
    val phase1: Float,
    val phase2: Float,
    val zDepth: Float,
    val color: Color = Color.White,
    val isProminent: Boolean = false,
)

/**
 * $1M Premium Living Starfield Background
 *
 * Implements luxury astronomical aesthetics inspired by modern space visualisations:
 * - 3-Plane 3D Parallax: Deep cosmic stardust embers, mid-field spectral stars, and foreground alpha jewels.
 * - Multi-harmonic atmospheric scintillation (stars breathe organically at independent frequencies).
 * - 4-Point micro diamond diffraction spikes on prominent alpha stars.
 * - Spontaneous high-velocity shooting stars (meteors) with incandescent head and fading gold trail.
 * - Living ethereal breathing nebula dust clouds.
 * - Reactive gyroscope & device-tilt parallax steering.
 */
@Composable
fun StarfieldBackground(
    modifier: Modifier = Modifier,
    showBackgroundGradient: Boolean = false,
    starCount: Int = 95,
    showNebula: Boolean = true,
    showMeteors: Boolean = true,
) {
    val tier = rememberEffectiveTier()
    val context = LocalContext.current

    val actualStarCount = remember(tier, starCount) {
        when (tier) {
            DeviceCapabilityTier.High -> minOf(starCount, 120)
            DeviceCapabilityTier.Medium -> minOf(starCount, 90)
            DeviceCapabilityTier.Low -> minOf(starCount, 60)
        }
    }

    // Gyroscope / Tilt State for real-time 3D star steering
    var rawTiltX by remember { mutableFloatStateOf(0f) }
    var rawTiltY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context, tier) {
        if (tier != DeviceCapabilityTier.High || !tier.allowSensorParallax) {
            return@DisposableEffect onDispose {}
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val rotationMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)

        val sensorEventListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null) return
                val maxOffset = 180f
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        val pitch = -orientationAngles[1]
                        val roll = orientationAngles[2]
                        val newX = (roll * maxOffset).coerceIn(-maxOffset, maxOffset)
                        val newY = (pitch * maxOffset).coerceIn(-maxOffset, maxOffset)
                        if (kotlin.math.abs(newX - rawTiltX) > 2f) rawTiltX = newX
                        if (kotlin.math.abs(newY - rawTiltY) > 2f) rawTiltY = newY
                    }
                    Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                        val roll = (-event.values[0] / 9.81f)
                        val pitch = (event.values[1] / 9.81f)
                        val newX = (roll * maxOffset).coerceIn(-maxOffset, maxOffset)
                        val newY = (pitch * maxOffset).coerceIn(-maxOffset, maxOffset)
                        if (kotlin.math.abs(newX - rawTiltX) > 2f) rawTiltX = newX
                        if (kotlin.math.abs(newY - rawTiltY) > 2f) rawTiltY = newY
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        rotationSensor?.let {
            sensorManager?.registerListener(sensorEventListener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }

        onDispose {
            sensorManager?.unregisterListener(sensorEventListener)
        }
    }

    val animatedTiltX by animateFloatAsState(
        targetValue = rawTiltX,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.85f),
        label = "tiltX"
    )
    val animatedTiltY by animateFloatAsState(
        targetValue = rawTiltY,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.85f),
        label = "tiltY"
    )

    val stars = remember(actualStarCount) {
        val random = Random(42L)
        List(actualStarCount) { index ->
            // Distribute stars across 3 parallax depth layers:
            // 0..15%: Foreground Alpha Jewels (prominent, cross diffraction glints)
            // 16..65%: Mid-field Spectral Stars (colored, vibrant)
            // 66..100%: Deep Cosmic Dust (faint, pinpoints, slow drift)
            val isProminent = index < maxOf(4, actualStarCount / 14)
            val isDeepDust = index > actualStarCount * 0.65f

            val depth = when {
                isProminent -> random.nextFloat() * 0.6f + 1.4f  // 1.4 .. 2.0x parallax
                isDeepDust -> random.nextFloat() * 0.3f + 0.3f   // 0.3 .. 0.6x parallax
                else -> random.nextFloat() * 0.5f + 0.75f        // 0.75 .. 1.25x parallax
            }

            val angle = random.nextFloat() * 2f * PI.toFloat()
            val speed = (random.nextFloat() * 0.005f + 0.0015f) * depth

            val radius = when {
                isProminent -> random.nextFloat() * 0.8f + 1.8f  // 1.8 .. 2.6 dp
                isDeepDust -> random.nextFloat() * 0.35f + 0.45f // 0.45 .. 0.8 dp
                else -> random.nextFloat() * 0.6f + 0.9f         // 0.9 .. 1.5 dp
            }

            val baseAlpha = when {
                isProminent -> random.nextFloat() * 0.25f + 0.70f
                isDeepDust -> random.nextFloat() * 0.20f + 0.25f
                else -> random.nextFloat() * 0.30f + 0.45f
            }

            // Real astronomical spectral class colors
            val colorRoll = random.nextFloat()
            val starColor = when {
                isProminent -> when {
                    colorRoll < 0.40f -> Color(0xFFFFFFFF) // Pure Diamond White
                    colorRoll < 0.70f -> Color(0xFFFFE8A3) // Capella Warm Gold
                    else -> Color(0xFFBAE6FD)              // Rigel Sirius Cyan
                }
                colorRoll < 0.55f -> Color(0xFFF8FAFC) // Vega White
                colorRoll < 0.75f -> Color(0xFFFEF08A) // Champagne Gold
                colorRoll < 0.88f -> Color(0xFFBAE6FD) // Ice Cyan
                else -> Color(0xFFFECDD3)              // Betelgeuse Rose Coral
            }

            Star(
                initialX = random.nextFloat(),
                initialY = random.nextFloat(),
                speedX = cos(angle) * speed,
                speedY = sin(angle) * speed,
                radius = radius,
                baseAlpha = baseAlpha,
                freq1 = random.nextFloat() * 1.8f + 0.8f,
                freq2 = random.nextFloat() * 2.5f + 1.2f,
                freq3 = random.nextFloat() * 3.2f + 1.8f,
                phase1 = random.nextFloat() * 2f * PI.toFloat(),
                phase2 = random.nextFloat() * 2f * PI.toFloat(),
                zDepth = depth,
                color = starColor,
                isProminent = isProminent,
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "starfield_motion")

    // Slow ambient cosmic drift
    val ambientDrift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(32000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ambient_drift",
    )

    // Multi-harmonic atmospheric scintillation timer
    val twinkleTime by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "twinkle",
    )

    // Cosmic nebula breathing pulse (14-second organic respiration)
    val nebulaBreathing by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "nebula_breathing",
    )

    // Spontaneous shooting stars (meteors) occurring every ~15 seconds
    val meteorProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "meteor_motion",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        if (showBackgroundGradient) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        GradientDarkTop,
                        GradientDarkBottom,
                    ),
                ),
            )
        }

        // ── 1. Ethereal Living Nebula Clouds ──
        if (showNebula) {
            // Upper right: Royal Indigo-Violet aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF7C4DFF).copy(alpha = 0.12f * nebulaBreathing),
                        Color(0xFF4A148C).copy(alpha = 0.05f * nebulaBreathing),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.80f, h * 0.22f),
                    radius = w * 0.90f,
                ),
                radius = w * 0.90f,
                center = Offset(w * 0.80f, h * 0.22f),
            )

            // Lower left: Stardust Celestial Azure aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0284C7).copy(alpha = 0.10f * nebulaBreathing),
                        Color(0xFF0369A1).copy(alpha = 0.04f * nebulaBreathing),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.20f, h * 0.78f),
                    radius = w * 0.85f,
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.20f, h * 0.78f),
            )
        }

        // ── 2. Living Starfield with Scintillation & Parallax ──
        stars.forEach { star ->
            // Multi-harmonic atmospheric shimmer: no artificial linear blinking
            val shimmer = 0.50f * sin(twinkleTime * star.freq1 + star.phase1) +
                          0.35f * cos(twinkleTime * star.freq2 + star.phase2) +
                          0.15f * sin(twinkleTime * star.freq3)

            val alpha = (star.baseAlpha * (0.62f + 0.38f * shimmer)).coerceIn(0.12f, 0.98f)

            // 3D Parallax Steering via Device Gyroscope
            val gyroOffsetX = (animatedTiltX / w) * star.zDepth
            val gyroOffsetY = (animatedTiltY / h) * star.zDepth

            // Smooth cosmic float
            val driftFactor = ambientDrift * 7.5f
            val rawNormX = (star.initialX + (star.speedX * driftFactor) + gyroOffsetX).mod(1f)
            val rawNormY = (star.initialY + (star.speedY * driftFactor) + gyroOffsetY).mod(1f)

            val normX = if (rawNormX < 0f) rawNormX + 1f else rawNormX
            val normY = if (rawNormY < 0f) rawNormY + 1f else rawNormY

            val px = normX * w
            val py = normY * h

            // ── 3. Foreground Major Jewels: 4-Point Micro Diamond Diffraction Glints ──
            if (star.isProminent) {
                val spikeLength = star.radius * (4.2f + 2.2f * shimmer)
                val spikeAlpha = (alpha * 0.48f).coerceIn(0f, 0.75f)

                // Horizontal diffraction ray
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, star.color.copy(alpha = spikeAlpha), Color.Transparent),
                        startX = px - spikeLength,
                        endX = px + spikeLength,
                    ),
                    start = Offset(px - spikeLength, py),
                    end = Offset(px + spikeLength, py),
                    strokeWidth = 1.0f,
                )

                // Vertical diffraction ray
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, star.color.copy(alpha = spikeAlpha), Color.Transparent),
                        startY = py - spikeLength,
                        endY = py + spikeLength,
                    ),
                    start = Offset(px, py - spikeLength),
                    end = Offset(px, py + spikeLength),
                    strokeWidth = 1.0f,
                )

                // Soft outer luminous aura
                drawCircle(
                    color = star.color,
                    alpha = alpha * 0.24f,
                    radius = star.radius * 3.2f,
                    center = Offset(px, py),
                )
            } else if (star.radius > 1.2f) {
                // Subtle glow on medium bright stars
                drawCircle(
                    color = star.color,
                    alpha = alpha * 0.16f,
                    radius = star.radius * 2.0f,
                    center = Offset(px, py),
                )
            }

            // Star Core Point
            drawCircle(
                color = star.color,
                alpha = alpha,
                radius = star.radius,
                center = Offset(px, py),
            )
        }

        // ── 4. Spontaneous Shooting Star (Meteor Streak) ──
        if (showMeteors) {
            // Active during the first 1.1 seconds of the 15-second loop (progress in 0.00 .. 0.075)
            val meteorWindow = 0.075f
            if (meteorProgress in 0.001f..meteorWindow) {
                val mNorm = (meteorProgress / meteorWindow).coerceIn(0f, 1f)

                // Trajectory: top-right to lower-center
                val startX = w * 0.88f
                val startY = h * 0.06f
                val travelX = -w * 0.58f
                val travelY = h * 0.32f

                val headX = startX + travelX * mNorm
                val headY = startY + travelY * mNorm

                // Luminous tapered tail
                val tailLength = 130f
                val hyp = sqrt(travelX * travelX + travelY * travelY).takeIf { it > 0f } ?: 1f
                val dirX = travelX / hyp
                val dirY = travelY / hyp
                val tailX = headX - dirX * tailLength
                val tailY = headY - dirY * tailLength

                // Atmospheric incandescent intensity curve (bright flash, smooth decay)
                val meteorAlpha = sin(mNorm * PI.toFloat()).pow(1.6f).coerceIn(0f, 1f)

                // Streak trail
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            StardustGold.copy(alpha = 0.40f * meteorAlpha),
                            Color.White.copy(alpha = 0.95f * meteorAlpha),
                        ),
                        start = Offset(tailX, tailY),
                        end = Offset(headX, headY),
                    ),
                    start = Offset(tailX, tailY),
                    end = Offset(headX, headY),
                    strokeWidth = 2.0f,
                )

                // Incandescent meteor head core
                drawCircle(
                    color = Color.White,
                    alpha = meteorAlpha,
                    radius = 2.4f,
                    center = Offset(headX, headY),
                )

                // Outer golden flare
                drawCircle(
                    color = StardustGold,
                    alpha = 0.35f * meteorAlpha,
                    radius = 5.6f,
                    center = Offset(headX, headY),
                )
            }
        }
    }
}
