package com.orbitara.astrology.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.orbitara.astrology.theme.OrbitaraTheme
import kotlin.math.sin

@Immutable
data class CosmicStar(
    val relX: Float,
    val relY: Float,
    val radius: Float,
    val baseAlpha: Float,
    val zDepth: Float,
    val color: Color
)

/**
 * Curated, perfectly aligned celestial stars.
 * 42 stars with varying depth layers (0.4x to 1.5x) for true optical parallax.
 */
private val curatedStars = listOf(
    CosmicStar(0.12f, 0.08f, 1.4f, 0.85f, 1.2f, Color(0xFFFFF8E7)),
    CosmicStar(0.28f, 0.14f, 1.0f, 0.65f, 0.7f, Color(0xFFFFECC8)),
    CosmicStar(0.45f, 0.06f, 1.8f, 0.90f, 1.4f, Color(0xFFFFFFFF)),
    CosmicStar(0.68f, 0.12f, 1.1f, 0.70f, 0.9f, Color(0xFFFFE082)),
    CosmicStar(0.84f, 0.09f, 1.5f, 0.80f, 1.1f, Color(0xFFFFF8E7)),
    CosmicStar(0.92f, 0.18f, 0.9f, 0.55f, 0.5f, Color(0xFFFFFFFF)),
    CosmicStar(0.06f, 0.22f, 1.2f, 0.75f, 1.0f, Color(0xFFFFD54F)),
    CosmicStar(0.22f, 0.28f, 1.6f, 0.85f, 1.3f, Color(0xFFFFFFFF)),
    CosmicStar(0.38f, 0.24f, 0.8f, 0.50f, 0.6f, Color(0xFFFFECC8)),
    CosmicStar(0.55f, 0.29f, 1.3f, 0.80f, 1.1f, Color(0xFFFFF8E7)),
    CosmicStar(0.74f, 0.25f, 1.7f, 0.90f, 1.5f, Color(0xFFFFFFFF)),
    CosmicStar(0.88f, 0.32f, 1.0f, 0.60f, 0.8f, Color(0xFFFFE082)),
    CosmicStar(0.15f, 0.38f, 1.1f, 0.70f, 0.9f, Color(0xFFFFFFFF)),
    CosmicStar(0.32f, 0.42f, 1.9f, 0.95f, 1.5f, Color(0xFFFFD54F)),
    CosmicStar(0.48f, 0.36f, 0.9f, 0.55f, 0.6f, Color(0xFFFFF8E7)),
    CosmicStar(0.64f, 0.44f, 1.4f, 0.80f, 1.2f, Color(0xFFFFFFFF)),
    CosmicStar(0.81f, 0.40f, 1.2f, 0.75f, 1.0f, Color(0xFFFFECC8)),
    CosmicStar(0.95f, 0.46f, 0.8f, 0.50f, 0.5f, Color(0xFFFFFFFF)),
    CosmicStar(0.08f, 0.52f, 1.5f, 0.85f, 1.3f, Color(0xFFFFE082)),
    CosmicStar(0.25f, 0.58f, 1.0f, 0.65f, 0.7f, Color(0xFFFFF8E7)),
    CosmicStar(0.42f, 0.54f, 1.6f, 0.90f, 1.4f, Color(0xFFFFFFFF)),
    CosmicStar(0.58f, 0.61f, 1.1f, 0.70f, 0.9f, Color(0xFFFFD54F)),
    CosmicStar(0.76f, 0.56f, 1.3f, 0.80f, 1.1f, Color(0xFFFFF8E7)),
    CosmicStar(0.89f, 0.64f, 0.9f, 0.55f, 0.6f, Color(0xFFFFFFFF)),
    CosmicStar(0.04f, 0.68f, 1.2f, 0.75f, 1.0f, Color(0xFFFFECC8)),
    CosmicStar(0.18f, 0.74f, 1.8f, 0.95f, 1.5f, Color(0xFFFFFFFF)),
    CosmicStar(0.35f, 0.70f, 0.8f, 0.50f, 0.5f, Color(0xFFFFE082)),
    CosmicStar(0.52f, 0.76f, 1.4f, 0.85f, 1.2f, Color(0xFFFFF8E7)),
    CosmicStar(0.70f, 0.72f, 1.0f, 0.65f, 0.8f, Color(0xFFFFFFFF)),
    CosmicStar(0.85f, 0.79f, 1.5f, 0.80f, 1.3f, Color(0xFFFFD54F)),
    CosmicStar(0.12f, 0.84f, 1.1f, 0.70f, 0.9f, Color(0xFFFFFFFF)),
    CosmicStar(0.29f, 0.88f, 1.6f, 0.90f, 1.4f, Color(0xFFFFECC8)),
    CosmicStar(0.46f, 0.82f, 0.9f, 0.55f, 0.6f, Color(0xFFFFF8E7)),
    CosmicStar(0.63f, 0.89f, 1.3f, 0.80f, 1.1f, Color(0xFFFFFFFF)),
    CosmicStar(0.79f, 0.85f, 1.7f, 0.90f, 1.5f, Color(0xFFFFE082)),
    CosmicStar(0.94f, 0.92f, 1.0f, 0.60f, 0.7f, Color(0xFFFFFFFF)),
    CosmicStar(0.07f, 0.95f, 1.2f, 0.75f, 1.0f, Color(0xFFFFD54F)),
    CosmicStar(0.24f, 0.98f, 0.8f, 0.50f, 0.5f, Color(0xFFFFF8E7)),
    CosmicStar(0.55f, 0.96f, 1.5f, 0.85f, 1.3f, Color(0xFFFFFFFF)),
    CosmicStar(0.72f, 0.97f, 1.1f, 0.70f, 0.9f, Color(0xFFFFECC8)),
    CosmicStar(0.88f, 0.98f, 1.4f, 0.80f, 1.2f, Color(0xFFFFFFFF))
)

/**
 * Luxury Gyroscope & Code-Animated Starfield Background.
 *
 * Features:
 * - Real-time device tilt parallax via Rotation Vector / Gyroscope sensor
 * - Continuous, serene autonomous drift animated via code
 * - Deep luxury cosmic obsidian background (NO cheap purple tints)
 * - Multi-depth optical parallax without visual overload
 * - Active only in dark mode; silent clean background in light mode
 */
@Composable
fun StarfieldBackground(
    modifier: Modifier = Modifier,
    showBackgroundGradient: Boolean = false,
    starCount: Int = 42,
    showNebula: Boolean = true,
    showMeteors: Boolean = true,
) {
    // Inside onboarding one shared CelestialEnvironment draws the sky behind every step; a
    // per-step starfield on top of it would re-seed on each step and break the continuity.
    if (com.orbitara.astrology.ui.onboarding.cinematic.LocalCinematicOnboarding.current) return
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = OrbitaraTheme.colors.isDark

    // Live Gyroscope Sensor Tracking with Low-Pass Smoothing
    var rawTiltX by remember { mutableFloatStateOf(0f) }
    var rawTiltY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context, lifecycleOwner, isDark) {
        if (!isDark) return@DisposableEffect onDispose {}

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val listener = object : SensorEventListener {
            val rotationMatrix = FloatArray(9)
            val orientation = FloatArray(3)

            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientation)
                    // orientation[2] = roll (x-tilt), orientation[1] = pitch (y-tilt)
                    rawTiltX = (orientation[2] * 28f).coerceIn(-35f, 35f)
                    rawTiltY = (orientation[1] * 24f).coerceIn(-30f, 30f)
                } else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                    rawTiltX = (-event.values[0] * 3.5f).coerceIn(-35f, 35f)
                    rawTiltY = (event.values[1] * 3.0f).coerceIn(-30f, 30f)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                rotationSensor?.let {
                    sensorManager?.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
                }
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                sensorManager?.unregisterListener(listener)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        rotationSensor?.let {
            sensorManager?.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorManager?.unregisterListener(listener)
        }
    }

    // Continuous Serene Code-Driven Celestial Drift
    val infiniteTransition = rememberInfiniteTransition(label = "celestial_code_drift")
    val codeDriftAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(42000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "code_drift_angle"
    )

    // Subtle star twinkle phase
    val twinklePhase by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "star_twinkle"
    )

    // Deep Luxury Cosmic Obsidian Gradient (True Black / Dark Charcoal, Zero Purple)
    val backgroundColors = if (isDark) {
        listOf(
            Color(0xFF080808), // Obsidian
            Color(0xFF0D0C0B), // Warm Deep Charcoal
            Color(0xFF070707)  // Pure Void Black
        )
    } else {
        listOf(
            Color(0xFFFAF7F2),
            Color(0xFFF3ECE0),
            Color(0xFFFAF7F2)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(backgroundColors))
    ) {
        if (isDark) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height

                // Code-driven continuous autonomous drift
                val driftOffsetX = sin(codeDriftAngle) * 16f
                val driftOffsetY = sin(codeDriftAngle * 0.7f) * 12f

                // Combined Tilt + Code Movement
                val totalMotionX = rawTiltX + driftOffsetX
                val totalMotionY = rawTiltY + driftOffsetY

                for (star in curatedStars) {
                    val parallaxX = totalMotionX * star.zDepth
                    val parallaxY = totalMotionY * star.zDepth

                    // Wrap coordinates within screen bounds
                    var posX = (star.relX * width + parallaxX) % width
                    if (posX < 0) posX += width
                    var posY = (star.relY * height + parallaxY) % height
                    if (posY < 0) posY += height

                    val alpha = (star.baseAlpha * twinklePhase).coerceIn(0.2f, 1f)

                    // Draw serene celestial star
                    drawCircle(
                        color = star.color.copy(alpha = alpha),
                        radius = star.radius,
                        center = Offset(posX, posY)
                    )

                    // Subtle radiant halo for prominent stars
                    if (star.radius >= 1.6f) {
                        drawCircle(
                            color = star.color.copy(alpha = alpha * 0.25f),
                            radius = star.radius * 2.4f,
                            center = Offset(posX, posY)
                        )
                    }
                }
            }
        }
    }
}

