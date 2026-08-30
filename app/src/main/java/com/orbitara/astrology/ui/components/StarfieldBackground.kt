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
    val twinkleSpeed: Float,
    val twinkleOffset: Float,
    val zDepth: Float
)

@Composable
fun StarfieldBackground(
    modifier: Modifier = Modifier,
    showBackgroundGradient: Boolean = false,
    starCount: Int = 85,
    @Suppress("UNUSED_PARAMETER") showNebula: Boolean = false,
) {
    val tier = rememberEffectiveTier()
    val context = LocalContext.current

    val actualStarCount = remember(tier, starCount) {
        when (tier) {
            DeviceCapabilityTier.High -> minOf(starCount, 100)
            DeviceCapabilityTier.Medium -> minOf(starCount, 85)
            DeviceCapabilityTier.Low -> minOf(starCount, 60)
        }
    }

    // Gyroscope / Tilt State for real-time 3D star steering
    var rawTiltX by remember { mutableFloatStateOf(0f) }
    var rawTiltY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context) {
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
                val maxOffset = 160f
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        val pitch = -orientationAngles[1]
                        val roll = orientationAngles[2]
                        rawTiltX = (roll * maxOffset).coerceIn(-maxOffset, maxOffset)
                        rawTiltY = (pitch * maxOffset).coerceIn(-maxOffset, maxOffset)
                    }
                    Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                        val roll = (-event.values[0] / 9.81f)
                        val pitch = (event.values[1] / 9.81f)
                        rawTiltX = (roll * maxOffset).coerceIn(-maxOffset, maxOffset)
                        rawTiltY = (pitch * maxOffset).coerceIn(-maxOffset, maxOffset)
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        rotationSensor?.let {
            sensorManager?.registerListener(sensorEventListener, it, SensorManager.SENSOR_DELAY_UI)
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
        List(actualStarCount) {
            val depth = random.nextFloat() * 1.5f + 0.5f
            val angle = random.nextFloat() * 2f * PI.toFloat()
            val speed = (random.nextFloat() * 0.006f + 0.002f) * depth
            Star(
                initialX = random.nextFloat(),
                initialY = random.nextFloat(),
                speedX = cos(angle) * speed,
                speedY = sin(angle) * speed,
                radius = random.nextFloat() * 1.3f + 0.6f,
                baseAlpha = random.nextFloat() * 0.45f + 0.25f,
                twinkleSpeed = random.nextFloat() * 3200f + 2000f,
                twinkleOffset = random.nextFloat() * 2f * PI.toFloat(),
                zDepth = depth
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "starfield_motion")
    val ambientDrift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ambient_drift",
    )
    val twinkleTime by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "twinkle",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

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

        stars.forEach { star ->
            val twinkle = sin(twinkleTime * (2f * PI.toFloat() / star.twinkleSpeed * 1000f) + star.twinkleOffset)
            val alpha = (star.baseAlpha * (0.65f + 0.35f * twinkle)).coerceIn(0.12f, 0.85f)

            // Dynamic Gyroscope steering + Ambient Cosmic drift
            val gyroOffsetX = (animatedTiltX / (w.takeIf { it > 0f } ?: 1f)) * star.zDepth
            val gyroOffsetY = (animatedTiltY / (h.takeIf { it > 0f } ?: 1f)) * star.zDepth

            // Stars continuously float in space and steer along with tilt
            val driftFactor = ambientDrift * 8f
            val rawNormX = (star.initialX + (star.speedX * driftFactor) + gyroOffsetX).mod(1f)
            val rawNormY = (star.initialY + (star.speedY * driftFactor) + gyroOffsetY).mod(1f)

            val normX = if (rawNormX < 0f) rawNormX + 1f else rawNormX
            val normY = if (rawNormY < 0f) rawNormY + 1f else rawNormY

            val px = normX * w
            val py = normY * h

            drawCircle(
                color = Color.White,
                alpha = alpha,
                radius = star.radius,
                center = Offset(px, py),
            )
        }
    }
}
