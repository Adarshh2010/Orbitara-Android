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
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float,
    val twinkleSpeed: Float,
    val twinkleOffset: Float,
    val zDepth: Float
)

@Composable
fun StarfieldBackground(
    modifier: Modifier = Modifier,
    showBackgroundGradient: Boolean = false,
    starCount: Int = 75,
    @Suppress("UNUSED_PARAMETER") showNebula: Boolean = false,
) {
    val tier = rememberEffectiveTier()
    val context = LocalContext.current

    val actualStarCount = remember(tier, starCount) {
        when (tier) {
            DeviceCapabilityTier.High -> minOf(starCount, 70)
            DeviceCapabilityTier.Medium -> minOf(starCount, 40)
            DeviceCapabilityTier.Low -> minOf(starCount, 22)
        }
    }

    // Gyroscope / Tilt State — High tier only.
    // Medium and Low tiers avoid waking sensor listeners at 60Hz.
    var tiltOffset by remember { mutableStateOf(Offset.Zero) }

    if (tier.allowSensorParallax) {
        DisposableEffect(context) {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

            val sensorEventListener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    event?.let {
                        if (it.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                            val rotationMatrix = FloatArray(9)
                            SensorManager.getRotationMatrixFromVector(rotationMatrix, it.values)
                            val orientationAngles = FloatArray(3)
                            SensorManager.getOrientation(rotationMatrix, orientationAngles)

                            val pitch = -orientationAngles[1]
                            val roll = orientationAngles[2]
                            val maxOffset = 180f
                            tiltOffset = Offset(
                                x = (roll * maxOffset).coerceIn(-maxOffset, maxOffset),
                                y = (pitch * maxOffset).coerceIn(-maxOffset, maxOffset)
                            )
                        } else if (it.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                            val maxOffset = 180f
                            val roll = (it.values[0] / 9.8f)
                            val pitch = (it.values[1] / 9.8f)
                            tiltOffset = Offset(
                                x = (roll * maxOffset).coerceIn(-maxOffset, maxOffset),
                                y = (pitch * maxOffset).coerceIn(-maxOffset, maxOffset)
                            )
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
    }

    val animatedTiltX by animateFloatAsState(
        targetValue = if (tier.allowSensorParallax) tiltOffset.x else 0f,
        animationSpec = tween(150),
        label = "tiltX"
    )
    val animatedTiltY by animateFloatAsState(
        targetValue = if (tier.allowSensorParallax) tiltOffset.y else 0f,
        animationSpec = tween(150),
        label = "tiltY"
    )

    val stars = remember(actualStarCount) {
        val random = Random(42L)
        List(actualStarCount) {
            Star(
                x = random.nextFloat(),
                y = random.nextFloat(),
                radius = random.nextFloat() * 1.3f + 0.5f,
                alpha = random.nextFloat() * 0.4f + 0.2f,
                twinkleSpeed = random.nextFloat() * 3500f + 2500f,
                twinkleOffset = random.nextFloat() * 2f * PI.toFloat(),
                zDepth = random.nextFloat() * 1.5f + 0.3f
            )
        }
    }

    val time = if (tier.allowAmbientMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "starfield")
        val animatedTime by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(10000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "time",
        )
        animatedTime
    } else {
        0f
    }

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

        val hasMotion = tier.allowAmbientMotion
        val hasParallax = tier.allowSensorParallax

        stars.forEach { star ->
            val alpha = if (hasMotion) {
                val twinkle = sin(time * (2f * PI.toFloat() / star.twinkleSpeed * 1000f) + star.twinkleOffset)
                (star.alpha * (0.6f + 0.4f * twinkle)).coerceIn(0.08f, 0.75f)
            } else {
                star.alpha
            }

            val pX = if (hasParallax) animatedTiltX * star.zDepth else 0f
            val pY = if (hasParallax) animatedTiltY * star.zDepth else 0f

            drawCircle(
                color = Color.White,
                alpha = alpha,
                radius = star.radius,
                center = Offset(star.x * w + pX, star.y * h + pY),
            )
        }
    }
}
